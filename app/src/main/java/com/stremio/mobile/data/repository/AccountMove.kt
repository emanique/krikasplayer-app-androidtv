package com.stremio.mobile.data.repository

import android.content.Context
import com.stremio.mobile.data.repository.AccountOffer.Person
import com.stremio.mobile.server.ServerSelectionStore
import java.io.File
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

/** What an account has on the server at [from], to add to the account of another one. The main profile comes first. */
data class AccountOffer(val from: String, val people: List<Person>) {
    /** One profile. [data] has its library and add-ons, as in an exported file. With a PIN it stays, and [data] is empty. */
    data class Person(val id: String, val name: String, val avatar: Int?, val gravatar: String?, val hasPin: Boolean, val items: Int, val data: JSONArray)
}

/**
 * Each server has its own accounts. Whoever goes on to another one can take the library, the positions
 * and the add-ons along, and nothing changes on the server that is left.
 */
class AccountMove(context: Context, private val sessions: AccountSessions) {
    private val folder = File(context.filesDir, "stream-server/accounts")
    private val preferences = context.getSharedPreferences("account_move", Context.MODE_PRIVATE)

    /** [server] is being left for another one. Who said "not now" is asked again. */
    fun leaving(server: String) {
        val editor = preferences.edit().putString(PREVIOUS, server)
        preferences.all.filterValues { it == false }.keys.forEach(editor::remove)
        editor.apply()
    }

    /** From the server used before, or else from the one of this device. Null when there is nothing, or it was already answered. Blocking. */
    fun offer(server: String): AccountOffer? = listOfNotNull(preferences.getString(PREVIOUS, null), ServerSelectionStore.LOCAL_URL)
        .distinctBy(AccountSessions::hostOf)
        .filter { AccountSessions.hostOf(it) != AccountSessions.hostOf(server) }
        .firstNotNullOfOrNull { from ->
            runCatching { AccountOffer(from, if (from == ServerSelectionStore.LOCAL_URL) ofDevice() else ofServer(from)) }.getOrNull()
                ?.takeIf { offer -> offer.people.any { it.items > 0 } && !preferences.contains(answerName(server, offer)) }
        }
        ?.takeIf { hasNews(it, server) }

    /** Who goes back to a server that already has everything is not asked. */
    private fun hasNews(offer: AccountOffer, server: String): Boolean {
        val key = sessions.savedKey(server) ?: return true
        val user = ask(server, "getUser", JSONObject().put("authKey", key)) as JSONObject
        val names = AccountProfilesRepository.parseProfiles(user, currentId = user.getString("_id")).map { it.name }
        return isNews(offer, libraryOf(server, key), names)
    }

    private fun ask(server: String, method: String, body: JSONObject) = AccountApi.request(method, body, server, timeoutMs = SERVER_MS)

    private fun libraryOf(server: String, key: String) =
        ask(server, "datastoreGet", JSONObject().put("authKey", key).put("collection", "libraryItem").put("all", true)) as JSONArray

    fun answered(server: String, offer: AccountOffer, isBrought: Boolean) =
        preferences.edit().putBoolean(answerName(server, offer), isBrought).apply()

    private fun answerName(server: String, offer: AccountOffer) = "answer:${AccountSessions.hostOf(server)}:${offer.people.first().id}"

    /** Read from the files: that server is off while another one is in use. */
    private fun ofDevice(): List<Person> {
        fun content(name: String) = File(folder, name).takeIf { it.isFile }?.readText()
        val index = content("index.json") ?: return emptyList()
        return read(index, sessions.savedKey(ServerSelectionStore.LOCAL_URL)) { content("$it.json") }
    }

    /** With the session that this device keeps there. */
    private fun ofServer(address: String): List<Person> {
        val key = sessions.savedKey(address) ?: return emptyList()
        val user = ask(address, "getUser", JSONObject().put("authKey", key)) as JSONObject
        val id = user.getString("_id")
        fun person(profile: AccountProfile, ownKey: String): Person {
            val library = libraryOf(address, ownKey)
            val addons = (ask(address, "addonCollectionGet", JSONObject().put("authKey", ownKey)) as JSONObject).optJSONArray("addons")
            return Person(profile.id, profile.name, profile.avatar, profile.gravatar, profile.hasPin, library.length(), dataOf(library, addons, address))
        }
        val profiles = AccountProfilesRepository.parseProfiles(user, currentId = id)
        val own = person(profiles.first { it.isCurrent }, key)
        if (!user.isNull("parent_id")) return listOf(own)
        return listOf(own) + profiles.filterNot { it.isCurrent }.map { profile ->
            if (profile.hasPin) return@map Person(profile.id, profile.name, profile.avatar, profile.gravatar, true, 0, JSONArray())
            val opened = ask(address, "premiumPrefs/authenticateProfile", JSONObject().put("authKey", key).put("profileId", profile.id).put("pin", "")) as JSONObject
            val profileKey = opened.getString("authKey")
            person(profile, profileKey).also { runCatching { ask(address, "logout", JSONObject().put("authKey", profileKey)) } }
        }
    }

    companion object {
        private const val PREVIOUS = "previous"
        private const val SERVER_MS = 5_000

        /** [index] and [belongings] are files of the server (accounts.rs), and [key] the session of this device. */
        internal fun read(index: String, key: String?, belongings: (id: String) -> String?): List<Person> {
            val root = JSONObject(index)
            val users = root.optJSONObject("users") ?: return emptyList()
            val all = users.keys().asSequence().mapNotNull(users::optJSONObject).toList()
            val current = key?.let { root.optJSONObject("sessions")?.optString(sha256(it)) }?.let(users::optJSONObject)
            val main = if (current != null) {
                current.text("parent")?.let(users::optJSONObject) ?: current
            } else {
                // Nobody is logged in: it is only clear whose it is with a single account.
                all.singleOrNull { it.text("parent") == null } ?: return emptyList()
            }
            val profiles = all.filter { it.text("parent") == main.getString("id") }.sortedBy { it.optString("registered") }
            return (listOf(main) + profiles).map { user ->
                val isLocked = user !== main && user.text("pin") != null
                val own = belongings(user.getString("id"))?.takeUnless { isLocked }?.let(::JSONObject) ?: JSONObject()
                val library = own.optJSONObject("library") ?: JSONObject()
                val items = JSONArray(library.keys().asSequence().map(library::get).toList())
                Person(
                    id = user.getString("id"),
                    name = user.text("name") ?: user.optString("email").substringBefore('@'),
                    avatar = if (user.isNull("avatar")) null else user.optInt("avatar"),
                    gravatar = user.text("gravatar"),
                    hasPin = isLocked,
                    items = library.length(),
                    data = dataOf(items, own.optJSONArray("addons"), ServerSelectionStore.LOCAL_URL),
                )
            }
        }

        /** Something in the main profile that [library] does not have, or has older, or a profile that is not among [names]. */
        internal fun isNews(offer: AccountOffer, library: JSONArray, names: List<String>): Boolean {
            fun changes(items: JSONArray) = (0 until items.length()).mapNotNull(items::optJSONObject).filter { it.has("_id") }
                .associate { it.getString("_id") to it.optString("_mtime") }
            val known = changes(library)
            val isNewer = changes(offer.people.first().data).any { (id, changed) -> known[id]?.let { it < changed } ?: true }
            return isNewer || offer.people.drop(1).any { !it.hasPin && it.items > 0 && it.name !in names }
        }

        /** The add-ons of the server that is left, at [from], stay with it: the new one brings its own. */
        internal fun dataOf(library: JSONArray, addons: JSONArray?, from: String): JSONArray {
            val left = listOf("127.0.0.1", "localhost", AccountSessions.hostOf(from))
            val data = JSONArray()
            (0 until library.length()).forEach { data.put(library.get(it)) }
            (0 until (addons?.length() ?: 0)).mapNotNull { addons?.optJSONObject(it) }
                .filterNot { AccountSessions.hostOf(it.optString("transportUrl")) in left }.forEach(data::put)
            return data
        }

        private fun sha256(text: String) =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

        private fun JSONObject.text(name: String): String? = if (isNull(name)) null else optString(name).ifEmpty { null }
    }
}
