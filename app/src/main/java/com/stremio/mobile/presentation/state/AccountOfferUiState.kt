package com.stremio.mobile.presentation.state

import com.stremio.mobile.data.repository.AccountOffer

data class AccountOfferUiState(
    val offer: AccountOffer? = null,
    val isBringing: Boolean = false,
    val error: String? = null,
)
