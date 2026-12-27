package com.stremio.mobile.presentation.screens.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Build
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer

/** The video in a small window over the other apps, on the devices that have it. */
class PictureInPicture(
    val isSupported: Boolean,
    val isActive: Boolean,
    val enter: () -> Unit,
)

@Composable
fun rememberPictureInPicture(activity: Activity?, videoWidth: Int, videoHeight: Int): PictureInPicture {
    val isSupported = remember(activity) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            activity?.packageManager?.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) == true
    }
    var isActive by remember { mutableStateOf(false) }
    DisposableEffect(activity) {
        val listener = Consumer<PictureInPictureModeChangedInfo> { isActive = it.isInPictureInPictureMode }
        (activity as? ComponentActivity)?.addOnPictureInPictureModeChangedListener(listener)
        onDispose { (activity as? ComponentActivity)?.removeOnPictureInPictureModeChangedListener(listener) }
    }
    return PictureInPicture(isSupported, isActive) {
        if (isSupported && activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder().setAspectRatio(aspectRatio(videoWidth, videoHeight)).build()
            // The person can turn it off for this app in the settings of the system.
            runCatching { activity.enterPictureInPictureMode(params) }
        }
    }
}

/** The system refuses windows that are too long. */
private fun aspectRatio(width: Int, height: Int): Rational {
    val ratio = if (width > 0 && height > 0) width.toFloat() / height else 16f / 9f
    return if (ratio in 0.42f..2.39f && width > 0) Rational(width, height) else Rational(16, 9)
}
