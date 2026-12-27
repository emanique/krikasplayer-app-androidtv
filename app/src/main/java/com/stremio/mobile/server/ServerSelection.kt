package com.stremio.mobile.server

import android.content.Context
import java.net.URI
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class ServerSelection(
    val selected: String,
    val servers: List<String>,
) {
    val isLocal: Boolean get() = selected == ServerSelectionStore.LOCAL_URL
}

/**
 * The streaming server used by the app and the list of known ones. Kept on the device, apart from
 * the account preferences, so that it stays the same for every account and profile.
 */
class ServerSelectionStore(context: Context) {
    private val preferences = context.getSharedPreferences("streaming_server", Context.MODE_PRIVATE)
    private val mutableSelection = MutableStateFlow(load())
    val selection: StateFlow<ServerSelection> = mutableSelection

    init {
        current = mutableSelection.value.selected
    }

    fun use(url: String) {
        val normalized = normalize(url) ?: return
        save(ServerSelection(normalized, (mutableSelection.value.servers + normalized).distinct()))
    }

    /** Adds [url] and selects it. Returns false when it is not a valid http(s) address. */
    fun add(url: String): Boolean {
        val normalized = normalize(url) ?: return false
        use(normalized)
        return true
    }

    /** The local server and the one in use are never removed. */
    fun remove(url: String) {
        val value = mutableSelection.value
        if (url == LOCAL_URL || url == value.selected) return
        save(value.copy(servers = value.servers - url))
    }

    /** The same server at another address: the https one, once its certificate is accepted. */
    fun replace(old: String, new: String) {
        val value = mutableSelection.value
        val servers = value.servers.map { if (it == old) new else it }.distinct()
        save(ServerSelection(if (value.selected == old) new else value.selected, servers))
    }

    private fun load(): ServerSelection {
        val servers = preferences.getString(KEY_LIST, null)?.split('\n')?.filter { it.isNotBlank() }
            .orEmpty().map(::withoutCertificateName)
        val selected = preferences.getString(KEY_SELECTED, null)?.let(::withoutCertificateName) ?: LOCAL_URL
        return ServerSelection(selected, (listOf(LOCAL_URL) + servers + selected).distinct())
    }

    private fun save(value: ServerSelection) {
        preferences.edit()
            .putString(KEY_SELECTED, value.selected)
            .putString(KEY_LIST, value.servers.joinToString("\n"))
            .apply()
        current = value.selected
        mutableSelection.value = value
    }

    companion object {
        const val LOCAL_URL = "http://127.0.0.1:11470"
        private const val KEY_SELECTED = "selected"
        private const val KEY_LIST = "servers"

        /** Base address of the server in use, without a trailing slash. */
        @Volatile
        var current: String = LOCAL_URL
            private set

        private val CERTIFICATE_NAME = Regex("https://(\\d+)-(\\d+)-(\\d+)-(\\d+)\\.[^/]+:12470")

        /**
         * Up to version 1.4 a server had a name such as "192-168-1-5.example.net", good only with
         * the certificate of that time. Now it is reached by its address.
         */
        internal fun withoutCertificateName(url: String): String =
            CERTIFICATE_NAME.matchEntire(url)?.let { "http://${it.groupValues.drop(1).joinToString(".")}:11470" } ?: url

        /**
         * An address alone is the one of a server in its usual port, and "host:port" is http. Path,
         * query and default ports are dropped.
         */
        fun normalize(input: String): String? {
            val text = input.trim().let { if (it.contains("://")) it else "http://$it" }
            val uri = runCatching { URI(text) }.getOrNull() ?: return null
            val scheme = uri.scheme?.lowercase() ?: return null
            val host = uri.host?.lowercase() ?: return null
            val defaultPort = when (scheme) {
                "http" -> 80
                "https" -> 443
                else -> return null
            }
            val port = when {
                uri.port == -1 && !input.contains("://") -> ":11470"
                uri.port == -1 || uri.port == defaultPort -> ""
                else -> ":${uri.port}"
            }
            val local = host == "localhost" || host == "127.0.0.1"
            return if (local && port == ":11470") LOCAL_URL else "$scheme://$host$port"
        }
    }
}
