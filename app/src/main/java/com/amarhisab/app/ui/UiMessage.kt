package com.amarhisab.app.ui

import androidx.annotation.StringRes

/** A user-visible operation result, resolved in the current app language. */
data class UiMessage(
    @StringRes val textRes: Int,
    val isSuccess: Boolean = false
)
