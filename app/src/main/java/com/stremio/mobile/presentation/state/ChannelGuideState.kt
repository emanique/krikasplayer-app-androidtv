package com.stremio.mobile.presentation.state

import com.stremio.mobile.data.model.ChannelGuide

data class ChannelGuideState(
    val isChannel: Boolean = false,
    val guide: ChannelGuide? = null,
    val isLoading: Boolean = false,
)
