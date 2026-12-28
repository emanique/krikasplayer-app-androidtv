package com.stremio.mobile.data.model

data class LocalStreamSelection(
    val key: String,
    val addonTitle: String,
    val name: String,
    val description: String?,
    val quality: String?,
    val sourceId: String? = null,
    /** Address of the add-on and name of the file, when the source was played last on another device. */
    val addon: String? = null,
    val fileName: String? = null,
) {
    /** [optionSourceId] says it best: the text of a source changes, for example with its seeds. */
    fun matches(option: StreamOption, optionSourceId: String?): Boolean {
        if (option.key == key) return true
        if (sourceId != null && sourceId == optionSourceId) return true
        if (fileName != null && addon == option.core.streamRequest.base && fileName == option.core.stream.behaviorHints.filename) {
            return true
        }
        return option.addonTitle == addonTitle &&
            option.name == name &&
            option.description == description &&
            option.quality == quality
    }
}
