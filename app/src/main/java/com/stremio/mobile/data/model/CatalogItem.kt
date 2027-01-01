package com.stremio.mobile.data.model

data class CatalogItem(
    val id: String,
    val type: String,
    val name: String,
    val poster: String?,
    val background: String?,
    val releaseInfo: String?,
    val imdbRating: String?,
    val progress: Float? = null,
    val inCinema: Boolean = false,
    val watched: Boolean = false,
    val remainingEpisodes: Int? = null,
    val continueWatchingVideoId: String? = null,
    val isContinueWatching: Boolean = false,
    val description: String? = null,
    val runtime: String? = null,
    val logo: String? = null,
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    /** What is on now in a channel, and its picture. */
    val programme: String? = null,
    val programmePicture: String? = null,
) {
    /** A television channel: its picture is a logo, not the poster of a film. */
    val isChannel: Boolean get() = type == "tv"
}
