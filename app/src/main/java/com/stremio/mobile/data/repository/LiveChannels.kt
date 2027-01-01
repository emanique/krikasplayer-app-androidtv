package com.stremio.mobile.data.repository

import com.stremio.core.types.addon.ResourcePath
import com.stremio.core.types.addon.ResourceRequest
import com.stremio.mobile.core.extensions.optNullableString
import com.stremio.mobile.core.extensions.optStringArray
import com.stremio.mobile.data.model.CatalogItem
import com.stremio.mobile.data.model.ChannelGuide
import com.stremio.mobile.server.ServerAddons
import com.stremio.mobile.server.ServerSelectionStore
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

/**
 * The television channels watched with the account, the last one first, as the web player shows
 * them. The core of this app only knows the ones it has a position for, so the account is asked.
 */
class LiveChannels {
    private class Guide(val value: ChannelGuide?, val askedMs: Long)

    private val guides = ConcurrentHashMap<String, Guide>()
    private val leaving = ConcurrentHashMap.newKeySet<String>()
    private var owner: String? = null
    private var channels = emptyList<CatalogItem>()
    private var addons = JSONArray()

    /** [known] are the channels the core of the app has, for when the account does not answer. */
    suspend fun load(authKey: String?, known: List<CatalogItem>) = withContext(Dispatchers.IO) {
        if (owner != authKey) channels = emptyList()
        owner = authKey
        if (authKey != null) runCatching { AccountApi.addons(authKey) }.onSuccess { addons = it }
        channels = if (authKey == null) emptyList() else {
            runCatching { watched(AccountApi.library(authKey)) }
                .onFailure { Timber.w("The channels of the account did not come: %s", it.javaClass.simpleName) }
                .getOrNull()
                // What was just watched here may not have reached the account yet.
                ?.let { ofAccount -> known.filter { channel -> ofAccount.none { it.id == channel.id } } + ofAccount }
                ?: channels.ifEmpty { known }
        }
    }

    suspend fun dismiss(authKey: String, id: String) {
        leaving += id
        try {
            withContext(Dispatchers.IO) { AccountApi.forgetChannel(authKey, id) }
            channels = channels.filterNot { it.id == id }
        } finally {
            leaving -= id
        }
    }

    fun hide(id: String) {
        leaving += id
    }

    /** Asks again for the schedules that are old or do not reach the present. */
    suspend fun loadGuides(nowMs: Long) = coroutineScope {
        channels.take(MAX_CHANNELS).mapNotNull { channel ->
            val base = addressOf(addons, channel, ServerSelectionStore.current) ?: return@mapNotNull null
            val guide = guides[channel.id]
            val ageMs = nowMs - (guide?.askedMs ?: 0)
            val isOld = ageMs >= GUIDE_MS || (ageMs >= GUIDE_RETRY_MS && guide?.value?.current(nowMs) == null)
            if (guide != null && !isOld) return@mapNotNull null
            async {
                val request = ResourceRequest(base, ResourcePath("meta", channel.type, channel.id))
                val loaded = runCatching { ChannelGuideSource.load(request) }.getOrNull()
                guides[channel.id] = Guide(loaded ?: guide?.value, nowMs)
            }
        }.awaitAll()
    }

    /** The cards to show now, each with the programme that is on. */
    fun cards(nowMs: Long): List<CatalogItem> {
        return channels.filter { it.id !in leaving && addressOf(addons, it, ServerSelectionStore.current) != null }.take(MAX_CHANNELS).map { channel ->
            val guide = guides[channel.id]?.value
            val programme = guide?.current(nowMs)?.takeIf { it.title.isNotBlank() }
            channel.copy(
                poster = guide?.logo ?: channel.poster,
                programme = programme?.title,
                programmePicture = programme?.thumbnail,
                progress = programme?.progress(nowMs),
            )
        }
    }

    companion object {
        private const val MAX_CHANNELS = 30
        private const val GUIDE_MS = 15 * 60_000L
        private const val GUIDE_RETRY_MS = 60_000L

        /**
         * The add-on that gives the details, and with them the schedule, of a channel. Without one
         * the channel cannot be seen here. The ones a server brings are always asked to [server].
         */
        internal fun addressOf(addons: JSONArray, channel: CatalogItem, server: String): String? =
            (0 until addons.length()).mapNotNull(addons::optJSONObject)
                .firstOrNull { describes(it.optJSONObject("manifest"), channel.type, channel.id) }
                ?.optString("transportUrl")
                ?.let { url -> ServerAddons.path(url)?.let { "${server.trimEnd('/')}/$it" } ?: url }

        private fun describes(manifest: JSONObject?, type: String, id: String): Boolean {
            val resources = manifest?.optJSONArray("resources") ?: return false
            // Only a name, when it is for all the types and ids of the add-on, or also its own ones.
            val meta = (0 until resources.length()).map(resources::get)
                .firstOrNull { it == "meta" || (it as? JSONObject)?.optString("name") == "meta" } ?: return false
            fun own(name: String) = (meta as? JSONObject)?.optStringArray(name).orEmpty().ifEmpty { manifest.optStringArray(name) }
            val prefixes = own("idPrefixes")
            return type in own("types") && (prefixes.isEmpty() || prefixes.any(id::startsWith))
        }

        /** The channels in the [library] of an account that were watched, the last one first. */
        internal fun watched(library: JSONArray): List<CatalogItem> =
            (0 until library.length()).mapNotNull(library::optJSONObject)
                .filter { it.optString("type") == "tv" && (!it.optBoolean("removed") || it.optBoolean("temp")) }
                .mapNotNull { item ->
                    val state = item.optJSONObject("state") ?: return@mapNotNull null
                    val watchedMs = ChannelGuide.parseTime(state.optNullableString("lastWatched")) ?: return@mapNotNull null
                    watchedMs to card(item, state)
                }
                .sortedByDescending { it.first }
                .map { it.second }

        private fun card(item: JSONObject, state: JSONObject) = CatalogItem(
            id = item.getString("_id"),
            type = "tv",
            name = item.optString("name"),
            poster = item.optNullableString("poster"),
            background = null,
            releaseInfo = null,
            imdbRating = null,
            continueWatchingVideoId = state.optNullableString("video_id") ?: state.optNullableString("videoId"),
            isContinueWatching = true,
        )
    }
}
