package com.stremio.mobile.data.model

import com.stremio.mobile.core.CoreStream

data class StreamOption(
    val key: String,
    val name: String,
    val description: String?,
    val addonTitle: String,
    val quality: String?,
    val core: CoreStream,
    val seeds: String? = null,
    val size: String? = null,
    val origin: String? = null,
    val cleanDescription: String? = null,
) {
    /** A television channel, not a film or an episode. */
    val isChannel: Boolean get() = core.streamRequest.path.type == "tv"

    /** Not a video, but the page of a service, or the address of its app. */
    val page: String?
        get() = (core.stream.source as? com.stremio.core.types.resource.Stream.Source.External)?.value?.externalUrl
}
