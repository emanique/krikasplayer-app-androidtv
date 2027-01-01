package com.stremio.mobile.server

import org.json.JSONObject

/**
 * The add-ons a streaming server brings with it. They belong to the account, which other devices
 * use with other servers, so the ones of a server that is not in use here are only left out of
 * this device: they come back as soon as that server is selected again.
 */
object ServerAddons {
    /** What a server has when it does not say it, because it is older than [LIST]. */
    val KNOWN = listOf("myplaylist/manifest.json", "central-subtitles/manifest.json", "iptv/manifest.json")

    /** Where a server says which add-ons it has: `{"paths": [...]}`. */
    const val LIST = "server-addons.json"

    /** The place of the add-ons made from now on, so that a new one does not need a new version of the app. */
    private val NEW = Regex("server-addons/[^/]+/manifest\\.json$")

    /** The path of [transportUrl] in its server, or null when it is not an add-on of a server. */
    fun path(transportUrl: String?): String? {
        if (transportUrl == null) return null
        return KNOWN.firstOrNull { transportUrl.endsWith("/$it") }
            ?: NEW.find(transportUrl)?.value?.takeIf { transportUrl.endsWith("/$it") }
    }

    /**
     * The add-ons to ask a server for, from its [answer] to [LIST], null when it has none. The server
     * [onDevice], inside the app, has the films it keeps, and nothing to make subtitles or television with.
     */
    fun paths(answer: JSONObject?, onDevice: Boolean = false): List<String> {
        if (onDevice) return KNOWN.take(1)
        val list = answer?.optJSONArray("paths") ?: return KNOWN
        return List(list.length()) { list.optString(it).trimStart('/') }
            .filter { path("/$it") == it }
            .distinct()
    }

    /** True when [transportUrl] is an add-on of a server other than [selected]. */
    fun isOfAnotherServer(transportUrl: String?, selected: String = ServerSelectionStore.current): Boolean {
        val path = path(transportUrl) ?: return false
        return ServerSelectionStore.normalize(transportUrl!!.removeSuffix(path)) != selected
    }
}
