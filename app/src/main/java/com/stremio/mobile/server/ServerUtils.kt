package com.stremio.mobile.server

fun formatServerErrorMessage(message: String): String {
    return if (message.contains("failed to bind", ignoreCase = true) || message.contains("11470")) {
        "Port 11470 is already in use. Please close the other apps with a streaming server that are running on this device and try again."
    } else {
        message
    }
}
