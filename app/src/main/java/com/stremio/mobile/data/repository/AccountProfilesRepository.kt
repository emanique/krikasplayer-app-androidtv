package com.stremio.mobile.data.repository

import com.stremio.mobile.core.tr
import android.content.Context
import com.stremio.mobile.server.ServerAddons
import com.stremio.mobile.server.ServerSelectionStore
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

data class AccountProfile(
    val id: String,
    val name: String,
    val hasPin: Boolean,
    val canManageAddons: Boolean,
    val avatar: Int?,
    val gravatar: String?,
    val isMaster: Boolean,
    val isCurrent: Boolean,
) {
    val imageUrl: String?
        get() = when {
            avatar != null && avatar in 0 until AVATAR_COUNT -> avatarUrl(avatar)
            gravatar == null -> null
            gravatar.startsWith("https://") -> gravatar
            else -> "https://gravatar.com/avatar/$gravatar?s=256&r=g&d=404"
        }

    companion object {
        const val AVATAR_COUNT = 12
        fun avatarUrl(index: Int) = "file:///android_asset/avatars/avatar-$index.png"
    }
}

/**
 * The profiles of the account, the same ones the web player manages. They live on the server;
 * switching logs the core in with the profile's own key, and the key of the master
 * account is kept on the device so there is always a way back.
 */
class AccountProfilesRepository(context: Context) {
    private val preferences = context.getSharedPreferences("account_profiles", Context.MODE_PRIVATE)

    suspend fun list(currentKey: String): List<AccountProfile> = withContext(Dispatchers.IO) {
        val user = getUser(currentKey)
        val currentIsMaster = user.isNull("parent_id")
        // A sub-profile only sees itself in its own user record, so read the list from the master.
        val owner = if (currentIsMaster) {
            preferences.edit().putString(masterKeyName(), currentKey).apply()
            user
        } else {
            masterKey()?.let { key -> runCatching { getUser(key) }.getOrNull() } ?: user
        }
        parseProfiles(owner, currentId = user.optString("_id"))
    }

    /** Lets every sub-profile manage its own add-ons. Does nothing inside a sub-profile. */
    suspend fun allowAddons(profiles: List<AccountProfile>) {
        if (profiles.none { it.isMaster && it.isCurrent }) return
        runCatching {
            profiles.filter { !it.isMaster && !it.canManageAddons }.forEach { profile ->
                update(profile.id, profile.name, profile.avatar, pin = "", gravatar = profile.gravatar)
            }
        }.onFailure { Timber.w("Could not update the profiles: %s", it.javaClass.simpleName) }
    }

    /**
     * Gives the open account the add-ons it must have (see [AccountAddons]) and saves them when
     * something changed. The list always comes from the account, never from the copy on the device,
     * and nothing is saved when it cannot be read.
     */
    suspend fun syncAddons(currentKey: String, serverUrl: String?) = withContext(Dispatchers.IO) {
        runCatching {
            val own = addons(currentKey) ?: return@runCatching
            val user = getUser(currentKey)
            val main = if (user.isNull("parent_id")) null else masterKey()?.let { key ->
                runCatching {
                    // The saved key may be of another account.
                    if (getUser(key).optString("_id") == user.optString("parent_id")) addons(key) else null
                }.getOrNull()
            }
            val server = serverUrl?.let { url ->
                ServerAddons.paths(fromServer("$url/${ServerAddons.LIST}"), onDevice = url == ServerSelectionStore.LOCAL_URL)
                    .mapNotNull { serverAddon("$url/$it") }
            }.orEmpty()
            val next = AccountAddons.merge(own, main, server)
            if (AccountAddons.same(own, next)) return@runCatching
            call(
                "addonCollectionSet",
                JSONObject().put("type", "AddonCollectionSet").put("authKey", currentKey).put("addons", JSONArray(next)),
            )
            Timber.i("Saved the add-ons of the account: %d before, %d now", own.size, next.size)
        }.onFailure { Timber.w("Could not update the add-ons: %s", it.javaClass.simpleName) }
        Unit
    }

    /** Null when the list is missing or empty: an account always has add-ons. */
    private fun addons(key: String): List<JSONObject>? {
        val list = call(
            "addonCollectionGet",
            JSONObject().put("type", "AddonCollectionGet").put("authKey", key).put("update", true),
        ).optJSONArray("addons") ?: return null
        return List(list.length()) { list.getJSONObject(it) }.takeIf { it.isNotEmpty() }
    }

    private fun serverAddon(transportUrl: String): JSONObject? {
        val manifest = fromServer(transportUrl)?.takeIf { it.optString("id").isNotEmpty() } ?: return null
        return JSONObject().put("transportUrl", transportUrl).put("manifest", manifest)
            .put("flags", JSONObject().put("official", false).put("protected", false))
    }

    private fun fromServer(url: String): JSONObject? = runCatching {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 5_000
        connection.readTimeout = 5_000
        try {
            if (connection.responseCode != 200) return@runCatching null
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    suspend fun create(name: String, avatar: Int?, pin: String) {
        send(
            "premiumPrefs/createProfile",
            JSONObject().put("type", "CreateProfile").put("name", name).put("cloneAddons", true)
                .put("pin", pin.ifEmpty { JSONObject.NULL }).put("canManageAddons", true)
                .put("avatar", avatar ?: JSONObject.NULL).put("gravatarHash", JSONObject.NULL),
        )
    }

    suspend fun update(profileId: String, name: String, avatar: Int?, pin: String, gravatar: String? = null) {
        send(
            "premiumPrefs/updateProfile",
            JSONObject().put("type", "UpdateProfile").put("profileId", profileId).put("name", name)
                .put("pin", pin.ifEmpty { JSONObject.NULL }).put("canManageAddons", true)
                .put("avatar", avatar ?: JSONObject.NULL).put("gravatarHash", gravatar ?: JSONObject.NULL),
        )
    }

    suspend fun delete(profileId: String) {
        send(
            "premiumPrefs/deleteProfile",
            JSONObject().put("type", "DeleteProfile").put("profileId", profileId),
        )
    }

    suspend fun isMaster(key: String): Boolean = withContext(Dispatchers.IO) { getUser(key).isNull("parent_id") }

    /**
     * Adds what [people] have on another server to the main account of the server in use: the first one to
     * the account itself, and each other to the profile with the same name, or to a new one. What is
     * newer on the server stays, and so do the profiles with a PIN where they were.
     */
    suspend fun bring(people: List<AccountOffer.Person>) {
        val key = masterKey() ?: throw IOException(tr("Log in with the main account first"))
        people.firstOrNull()?.let { import(key, it) }
        people.drop(1).filterNot { it.hasPin }.forEach { person ->
            val profile = profileNamed(key, person.name) ?: run {
                create(person.name, person.avatar, pin = "")
                profileNamed(key, person.name) ?: throw IOException(tr("The profile %s could not be made", person.name))
            }
            // One with a PIN is of somebody, who may not be who is here now.
            if (profile.hasPin) return@forEach
            val own = authenticate(profile, pin = "")
            import(own, person)
            withContext(Dispatchers.IO) { runCatching { call("logout", JSONObject().put("authKey", own)) } }
        }
    }

    private suspend fun profileNamed(key: String, name: String): AccountProfile? = withContext(Dispatchers.IO) {
        parseProfiles(getUser(key), currentId = "").firstOrNull { !it.isMaster && it.name.equals(name.trim(), ignoreCase = true) }
    }

    private suspend fun import(key: String, person: AccountOffer.Person) {
        if (person.data.length() == 0) return
        withContext(Dispatchers.IO) { call("importData", JSONObject().put("authKey", key).put("data", person.data)) }
    }

    /** Returns the key to log in with as [profile]. */
    suspend fun authenticate(profile: AccountProfile, pin: String): String {
        if (profile.isMaster && !profile.hasPin) masterKey()?.let { return it }
        val result = send(
            "premiumPrefs/authenticateProfile",
            JSONObject().put("type", "AuthenticateProfile").put("profileId", profile.id).put("pin", pin),
        )
        return result.optString("authKey").ifEmpty { throw IOException("The API did not return a profile key") }
    }

    fun forgetMasterKey() = preferences.edit().remove(masterKeyName()).apply()

    private fun masterKey(): String? = preferences.getString(masterKeyName(), null)

    /** Each server has its own accounts. */
    private fun masterKeyName() = "$MASTER_KEY:${AccountSessions.hostOf(ServerSelectionStore.current)}"

    private suspend fun send(path: String, body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val key = masterKey() ?: throw IOException(tr("Log in with the main account to manage its profiles"))
        call(path, body.put("authKey", key))
    }

    private fun getUser(key: String): JSONObject =
        call("getUser", JSONObject().put("type", "GetUser").put("authKey", key))

    private fun call(path: String, body: JSONObject): JSONObject = AccountApi.call(path, body)

    companion object {
        private const val MASTER_KEY = "master_key"

        internal fun parseProfiles(owner: JSONObject, currentId: String): List<AccountProfile> {
            val masterId = owner.optString("_id")
            val stored = owner.optJSONObject("premiumPrefs")?.optJSONObject("userProfiles") ?: JSONObject()
            val profiles = stored.keys().asSequence().mapNotNull { id ->
                val data = stored.optJSONObject(id) ?: return@mapNotNull null
                AccountProfile(
                    id = id,
                    name = data.stringOrNull("name") ?: "Profile",
                    hasPin = data.optBoolean("hasPin", false),
                    canManageAddons = data.optBoolean("canManageAddons", id == masterId),
                    avatar = if (data.isNull("avatar")) null else data.optInt("avatar"),
                    gravatar = data.stringOrNull("gravatar"),
                    isMaster = id == masterId,
                    isCurrent = id == currentId,
                )
            }.toMutableList()
            if (masterId.isNotEmpty() && profiles.none { it.isMaster }) {
                profiles += AccountProfile(
                    id = masterId,
                    name = owner.optString("email").substringBefore('@').ifEmpty { "Admin" },
                    hasPin = false,
                    canManageAddons = true,
                    avatar = null,
                    gravatar = null,
                    isMaster = true,
                    isCurrent = masterId == currentId,
                )
            }
            return profiles.sortedWith(compareByDescending<AccountProfile> { it.isMaster }.thenBy { it.name.lowercase() })
        }

        private fun JSONObject.stringOrNull(key: String): String? =
            if (isNull(key)) null else optString(key).ifEmpty { null }
    }
}
