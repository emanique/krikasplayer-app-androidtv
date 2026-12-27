package com.stremio.mobile.player

import com.stremio.mobile.server.ServerCertificates
import java.io.BufferedInputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.SSLSocket
import kotlin.concurrent.thread
import timber.log.Timber

/**
 * mpv cannot check the certificate that a server made for itself. It reads from this address inside
 * the device instead, and the connection to the server is made here, with the certificate checked.
 * The addresses in a playlist have no host, so that mpv asks for them here too.
 */
class MpvRelay(server: String) : Closeable {
    private val host: String
    private val port: Int
    private val token = UUID.randomUUID().toString()
    private val listener = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    private val open = ConcurrentHashMap.newKeySet<Socket>()

    val address = "http://127.0.0.1:${listener.localPort}"

    /** Without it nothing is answered: other apps of the device reach this address too. */
    val header = "$TOKEN_HEADER: $token"

    init {
        val uri = URI(server)
        host = uri.host
        port = if (uri.port > 0) uri.port else 443
        thread(name = "mpv-relay", isDaemon = true) {
            while (!listener.isClosed) {
                val client = try {
                    listener.accept()
                } catch (_: IOException) {
                    break
                }
                thread(name = "mpv-relay-connection", isDaemon = true) { serve(client) }
            }
        }
    }

    override fun close() {
        listener.close()
        open.forEach { runCatching { it.close() } }
    }

    private fun serve(client: Socket) {
        open += client
        var upstream: Socket? = null
        try {
            client.soTimeout = HEAD_TIMEOUT_MS
            val input = BufferedInputStream(client.getInputStream())
            val request = rewriteHead(readHead(input), token, if (port == 443) host else "$host:$port")
            if (request == null) {
                client.getOutputStream().write("HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                return
            }
            client.soTimeout = 0
            val server = connect().also { upstream = it }
            open += server
            server.getOutputStream().run {
                write(request.toByteArray(Charsets.ISO_8859_1))
                flush()
            }
            // mpv closes the connection when it seeks: then the server has to stop sending.
            thread(name = "mpv-relay-watch", isDaemon = true) {
                runCatching { while (input.read() != -1) Unit }
                runCatching { server.close() }
            }
            server.getInputStream().copyTo(client.getOutputStream(), BUFFER_SIZE)
        } catch (error: IOException) {
            Timber.d(error, "A connection of mpv ended")
        } finally {
            listOfNotNull(client, upstream).forEach {
                open -= it
                runCatching { it.close() }
            }
        }
    }

    private fun connect(): Socket {
        val plain = Socket()
        plain.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
        val socket = ServerCertificates.socketFactory.createSocket(plain, host, port, true) as SSLSocket
        socket.sslParameters = socket.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
        socket.startHandshake()
        return socket
    }

    companion object {
        private const val TOKEN_HEADER = "X-Relay-Token"
        private const val HEAD_TIMEOUT_MS = 10_000
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val BUFFER_SIZE = 64 * 1024
        private const val MAX_HEAD_BYTES = 32 * 1024

        /** Only a server whose certificate this device keeps needs the relay. */
        fun isNeededFor(url: String): Boolean = url.startsWith("https://") && ServerCertificates.isKnown(url)

        private fun readHead(input: InputStream): String {
            val head = StringBuilder()
            while (!head.endsWith("\r\n\r\n")) {
                val byte = input.read()
                if (byte == -1 || head.length > MAX_HEAD_BYTES) throw IOException("Not a request")
                head.append(byte.toChar())
            }
            return head.toString()
        }

        /** The request as the server at [host] has to receive it, or null when it does not bring [token]. */
        internal fun rewriteHead(head: String, token: String, host: String): String? {
            val lines = head.trimEnd().split("\r\n")
            val headers = lines.drop(1).map { it.substringBefore(':').trim() to it.substringAfter(':').trim() }
            if (headers.none { (name, value) -> name.equals(TOKEN_HEADER, ignoreCase = true) && value == token }) return null
            val replaced = setOf(TOKEN_HEADER.lowercase(), "host", "connection")
            val kept = headers.filterNot { (name, _) -> name.lowercase() in replaced }.map { (name, value) -> "$name: $value" }
            return (listOf(lines.first(), "Host: $host") + kept + "Connection: close").joinToString("\r\n") + "\r\n\r\n"
        }
    }
}
