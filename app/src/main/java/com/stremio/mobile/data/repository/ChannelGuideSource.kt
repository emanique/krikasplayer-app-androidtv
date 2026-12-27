package com.stremio.mobile.data.repository

import com.stremio.core.types.addon.ResourceRequest
import com.stremio.mobile.core.extensions.use
import com.stremio.mobile.data.model.ChannelGuide
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Asks the add-on of a channel for its schedule: the core does not give the times of the programmes. */
object ChannelGuideSource {
    suspend fun load(request: ResourceRequest): ChannelGuide = withContext(Dispatchers.IO) {
        val connection = (URL(address(request.base, request.path.type, request.path.id)).openConnection() as HttpURLConnection)
            .apply {
                connectTimeout = 8_000
                readTimeout = 15_000
            }
        connection.use { ChannelGuide.parse(it.inputStream.bufferedReader().use { reader -> reader.readText() }) }
    }

    internal fun address(manifestUrl: String, type: String, id: String): String {
        val encodedId = URLEncoder.encode(id, "UTF-8").replace("+", "%20")
        return "${manifestUrl.substringBefore("/manifest.json").trimEnd('/')}/meta/$type/$encodedId.json"
    }
}
