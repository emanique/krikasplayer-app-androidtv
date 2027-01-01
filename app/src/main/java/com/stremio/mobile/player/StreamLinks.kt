package com.stremio.mobile.player

import com.stremio.mobile.core.tr
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import java.net.URLEncoder

/** What can be done with a stream outside the player. */
data class StreamLinks(
    /** Its address, one that other apps can open too. */
    val url: String,
    val magnet: String?,
    val fileName: String,
    val isLive: Boolean,
) {
    /** A broadcast has no end, and a playlist is not the film. */
    val canDownload: Boolean get() = !isLive && url.startsWith("http") && ".m3u8" !in url && ".mpd" !in url

    companion object {
        fun magnet(infoHash: String, name: String, trackers: List<String>): String {
            val parts = listOf("xt=urn:btih:$infoHash", "dn=${encode(name)}") +
                trackers.map { it.removePrefix("tracker:") }.filterNot { it.startsWith("dht:") }.map { "tr=${encode(it)}" }
            return "magnet:?${parts.joinToString("&")}"
        }

        /** The trackers of a source, for the server: without them it may never find who has the film. */
        fun trackersQuery(trackers: List<String>): String =
            if (trackers.isEmpty()) "" else trackers.joinToString("&", prefix = "?") { "tr=${encode(it)}" }

        /** A name that every file system accepts, with the extension that [url] shows. */
        fun fileName(title: String, url: String, defaultExtension: String): String {
            val extension = url.substringBefore('?').substringAfterLast('/').substringAfterLast('.', "")
                .takeIf { it.length in 2..4 && it.all(Char::isLetterOrDigit) } ?: defaultExtension
            val name = title.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}\\s]+"), " ").trim().take(100).ifEmpty { "video" }
            return if (name.endsWith(".$extension", ignoreCase = true)) name else "$name.$extension"
        }

        private fun encode(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }
}

/** Opens [address] in the app that is for it. False when there is none. */
private fun Context.openLink(address: String): Boolean = try {
    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
}

/** Opens a page in the browser. An address that an add-on gives can be of any kind, and only web pages are opened. */
fun Context.openWebPage(address: String): Boolean = isWebPage(address) && openLink(address)

internal fun isWebPage(address: String): Boolean =
    address.startsWith("https://", ignoreCase = true) || address.startsWith("http://", ignoreCase = true)

fun Context.copyLink(label: String, value: String) {
    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
        .setPrimaryClip(ClipData.newPlainText(label, value))
}

/** The system downloads it, and shows how it goes in its notifications. */
fun Context.downloadFile(url: String, fileName: String) {
    val request = DownloadManager.Request(Uri.parse(url))
        .setTitle(fileName)
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
    } else {
        // Before Android 10 the shared folder needs a permission that this app does not ask for.
        request.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, fileName)
    }
    (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
}

/** False when no other app plays videos. */
fun Context.openInOtherPlayer(url: String, title: String): Boolean {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(Uri.parse(url), "video/*")
        .putExtra("title", title)
    return runCatching { startActivity(Intent.createChooser(intent, tr("Play in"))) }.isSuccess
}
