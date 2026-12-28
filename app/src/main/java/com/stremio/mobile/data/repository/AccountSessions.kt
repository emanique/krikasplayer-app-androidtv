package com.stremio.mobile.data.repository

import com.stremio.mobile.core.tr
import android.content.Context
import com.stremio.mobile.core.StremioCore
import com.stremio.mobile.data.model.LocalStreamSelection
import com.stremio.mobile.data.model.StreamOption
import com.stremio.mobile.server.ServerCertificates
import com.stremio.mobile.server.ServerSelectionStore
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/**
 * The accounts are of the servers: each one has its own. The core only knows one account at a
 * time, so the key of every server used from this device is kept here, and a key is never sent to
 * a server that did not give it.
 */
class AccountSessions(context: Context, private val core: StremioCore) {
    private val preferences = context.getSharedPreferences("server_sessions", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val mutableServer = MutableStateFlow<String?>(null)

    /** Address of the server whose account the core has, or null between servers. */
    val server: StateFlow<String?> = mutableServer

    /** Before the core starts: it already asks for the account it has. */
    fun begin(selected: String) {
        if (preferences.getString(OWNER, null) == hostOf(selected)) connect(selected) else disconnect()
    }

    /** Leaves the account in the core, which goes on valid in its server for the next time. */
    suspend fun leave(next: String) = mutex.withLock {
        if (preferences.getString(OWNER, null) != hostOf(next)) close()
    }

    /** The server at [address] answers. Returns the key saved for it when the person has to go in with it. */
    suspend fun enter(address: String): String? = mutex.withLock {
        val host = hostOf(address)
        if (preferences.getString(OWNER, null) != host) {
            close()
            preferences.edit().putString(OWNER, host).commit()
        }
        connect(address)
        savedKey(address)?.takeIf { !core.isAuthenticated() }
    }

    fun savedKey(address: String): String? = preferences.getString(KEY + hostOf(address), null)

    /** Keeps the key of the account the core has now. */
    fun save() {
        val owner = preferences.getString(OWNER, null) ?: return
        if (mutableServer.value == null) return
        val key = runCatching { core.getCtx().profile.auth?.key }.getOrNull() ?: return
        preferences.edit().putString(KEY + owner, key).apply()
    }

    fun forget() {
        val owner = preferences.getString(OWNER, null) ?: return
        preferences.edit().remove(KEY + owner).apply()
    }

    private suspend fun close() {
        // Without a server the request to end the session goes nowhere, so the key stays valid.
        disconnect()
        if (core.isAuthenticated()) {
            core.logout()
            withTimeoutOrNull(LEAVE_MS) { while (core.isAuthenticated()) delay(50) }
                ?: throw IOException(tr("The account of the other server could not be closed"))
        }
        preferences.edit().remove(OWNER).commit()
    }

    private fun connect(address: String) {
        core.setServers(address, ServerCertificates.all())
        mutableServer.value = address
    }

    private fun disconnect() {
        mutableServer.value = null
        core.setServers(null, ServerCertificates.all())
    }

    companion object {
        private const val OWNER = "owner"
        private const val KEY = "key:"
        private const val LEAVE_MS = 10_000L

        /** A server is the same with and without https. */
        internal fun hostOf(address: String): String =
            runCatching { URI(address).host }.getOrNull()?.lowercase() ?: address
    }
}

/** What the server says when it refuses something about the accounts. */
class AccountException(message: String) : IOException(message)

/** The requests about accounts that do not go through the core. All of them are blocking. */
object AccountApi {
    fun call(
        path: String,
        body: JSONObject,
        server: String = ServerSelectionStore.current,
        timeoutMs: Int = 20_000,
    ): JSONObject = request(path, body, server, timeoutMs) as? JSONObject ?: JSONObject()

    /** The same, for what may also answer with a list. */
    fun request(path: String, body: JSONObject, server: String, timeoutMs: Int): Any? {
        val connection = URL("$server/api/$path").openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.connectTimeout = minOf(timeoutMs, 15_000)
        connection.readTimeout = timeoutMs
        connection.setRequestProperty("Content-Type", "application/json")
        val response = try {
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            val stream = if (connection.responseCode < 400) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            runCatching { JSONObject(text) }.getOrNull() ?: throw IOException(tr("This server has no accounts: update it first"))
        } finally {
            connection.disconnect()
        }
        if (response.has("result")) return response.get("result")
        throw AccountException(tr(response.optJSONObject("error")?.optString("message") ?: "Unexpected answer from the server"))
    }

    /** False when nobody made an account on the server yet. */
    fun hasAccounts(server: String): Boolean = call("getState", JSONObject(), server).optBoolean("hasAccounts")

    /**
     * The source played last for a film or episode with this account, on any device. Null when there
     * is none, and in the servers before 1.1.2, which do not keep it.
     */
    fun lastSource(authKey: String, videoId: String): LocalStreamSelection? {
        val body = JSONObject().put("authKey", authKey).put("videoId", videoId)
        val source = call("getLastSource", body, timeoutMs = LAST_SOURCE_MS).optJSONObject("source") ?: return null
        fun text(name: String) = if (source.isNull(name)) null else source.optString(name).ifEmpty { null }
        return LocalStreamSelection(
            // It says nothing outside the device that wrote it.
            key = "",
            addonTitle = text("addonTitle").orEmpty(),
            name = text("name").orEmpty(),
            description = text("description"),
            quality = text("quality"),
            sourceId = text("sourceId"),
            addon = text("addon"),
            fileName = text("fileName"),
        )
    }

    fun saveLastSource(authKey: String, videoId: String, option: StreamOption, sourceId: String?) {
        val source = JSONObject()
            // For the web player: what comes after #/player/ in its address.
            .put("link", option.core.stream.deepLinks.player.substringAfter("/player/", "").ifEmpty { null })
            .put("sourceId", sourceId)
            .put("addon", option.core.streamRequest.base)
            .put("addonTitle", option.addonTitle)
            .put("name", option.name)
            .put("description", option.description)
            .put("quality", option.quality)
            .put("fileName", option.core.stream.behaviorHints.filename)
        call("saveLastSource", JSONObject().put("authKey", authKey).put("videoId", videoId).put("source", source))
    }

    private const val LAST_SOURCE_MS = 3_000

    /** The server writes a code in a file and answers with its place: only who runs the server reads it. */
    fun askReset(email: String, server: String): String =
        call("requestPasswordReset", JSONObject().put("email", email.trim()), server).optString("file")

    fun reset(email: String, code: String, newPassword: String, server: String) {
        val body = JSONObject().put("email", email.trim()).put("code", code.trim()).put("newPassword", newPassword)
        call("resetPassword", body, server)
    }
}
