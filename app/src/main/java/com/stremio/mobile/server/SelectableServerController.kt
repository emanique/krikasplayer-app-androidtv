package com.stremio.mobile.server

import com.stremio.mobile.core.tr
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Uses the server built into the app only when it is the selected one; otherwise the remote server. */
class SelectableServerController(
    private val local: StreamingServerController,
    private val store: ServerSelectionStore,
) : StreamingServerController {
    private val mutableState = MutableStateFlow<StreamingServerState>(StreamingServerState.Stopped)
    private val mutex = Mutex()
    override val state: StateFlow<StreamingServerState> = mutableState

    override suspend fun start() = mutex.withLock {
        val selection = store.selection.value
        if (selection.isLocal) {
            if (local.state.value !is StreamingServerState.Ready) mutableState.value = StreamingServerState.Starting
            local.start()
            mutableState.value = local.state.value
            return@withLock
        }

        if (local.state.value !is StreamingServerState.Stopped) local.stop()
        if (mutableState.value != StreamingServerState.Ready(selection.selected)) {
            mutableState.value = StreamingServerState.Starting
        }
        val address = try {
            withContext(Dispatchers.IO) { ServerCertificates.secure(selection.selected) }
        } catch (e: IOException) {
            mutableState.value = StreamingServerState.Failed(
                e.message ?: tr("The server did not answer."),
                isCertificateChanged = e is CertificateChangedException,
            )
            return@withLock
        }
        // Another one may have been chosen in the meantime: it has its own start.
        if (store.selection.value.selected != selection.selected) return@withLock
        if (address != selection.selected) store.replace(selection.selected, address)
        val ready = StreamingServerState.Ready(address)
        repeat(ATTEMPTS) { attempt ->
            if (isReachable(address)) {
                mutableState.value = ready
                return@withLock
            }
            if (attempt < ATTEMPTS - 1) delay(500)
        }
        mutableState.value = StreamingServerState.Failed(tr("Server %s is not reachable from this device.", address))
    }

    override suspend fun stop() = mutex.withLock {
        local.stop()
        mutableState.value = StreamingServerState.Stopped
    }

    private suspend fun isReachable(baseUrl: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val connection = URL("$baseUrl/settings").openConnection() as HttpURLConnection
            connection.connectTimeout = 3_000
            connection.readTimeout = 3_000
            try {
                connection.responseCode == 200
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(false)
    }

    private companion object {
        const val ATTEMPTS = 3
    }
}
