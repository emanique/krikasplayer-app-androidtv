package com.stremio.mobile.server

import com.stremio.mobile.core.tr
import android.content.Context
import android.content.SharedPreferences
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.Socket
import java.net.URI
import java.net.URL
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import org.json.JSONObject

/** The server shows an authority that is not the one this device accepted before. */
class CertificateChangedException : IOException(
    tr("The certificate of this server changed. If the server was installed again, accept the new certificate."),
)

/**
 * Each server signs its own certificate. The authority that signs it is read from the server on
 * the first connection, kept on this device, and from then on it is the only one accepted for that
 * server. It is good for nothing else: every other address follows the rules of the system.
 */
object ServerCertificates {
    private const val HTTP_PORT = 11470
    private const val TIMEOUT_MS = 5_000

    private var preferences: SharedPreferences? = null
    private val authorities = ConcurrentHashMap<String, String>()
    private val factories = ConcurrentHashMap<String, SSLSocketFactory>()

    /** The socket factory for all the connections of the app. */
    val socketFactory: SSLSocketFactory = PerServerSocketFactory(
        HttpsURLConnection.getDefaultSSLSocketFactory(),
    ) { host, port -> factories["$host:$port"] }

    fun install(context: Context) {
        val saved = context.getSharedPreferences("server_certificates", Context.MODE_PRIVATE)
        preferences = saved
        saved.all.forEach { (address, pem) -> if (pem is String) runCatching { remember(address, pem) } }
        HttpsURLConnection.setDefaultSSLSocketFactory(socketFactory)
    }

    /** The PEM of the authority of each server, by "https://host:port". */
    fun all(): Map<String, String> = authorities.mapKeys { "https://${it.key}" }

    fun isKnown(url: String): Boolean = keyOf(url)?.let { authorities.containsKey(it) } ?: false

    fun forget(url: String) {
        val key = keyOf(url) ?: return
        authorities.remove(key)
        factories.remove(key)
        preferences?.edit()?.remove(key)?.apply()
    }

    /**
     * The address to use for the server at [url]: the https one when the server has it, after its
     * authority was accepted. Blocking.
     *
     * @throws CertificateChangedException when it is not the authority accepted before.
     */
    fun secure(url: String): String {
        if (url == ServerSelectionStore.LOCAL_URL) return url
        val host = runCatching { URI(url).host }.getOrNull() ?: return url
        if (isKnown(url) && runCatching { get("$url/heartbeat") }.isSuccess) return url
        val plain = if (url.startsWith("https://")) "http://$host:$HTTP_PORT" else url
        val server = try {
            JSONObject(String(get("$plain/dashboard.json"))).getJSONObject("server")
        } catch (_: Exception) {
            return url
        }
        val expected = server.text("httpsAuthority")?.lowercase() ?: return url
        val offered = server.text("httpsAddress")?.let(ServerSelectionStore::normalize) ?: return url
        val port = URI(offered).port.takeIf { it > 0 } ?: 443
        // First as the person wrote it: the server may have more than one address.
        for (address in listOf("https://$host:$port", offered).distinct()) {
            val key = keyOf(address) ?: continue
            val known = authorities[key]
            if (known != null && fingerprint(parse(known)) != expected) throw CertificateChangedException()
            if (known == null) {
                val pem = String(get("$plain/https/ca.pem"))
                if (fingerprint(parse(pem)) != expected) throw CertificateChangedException()
                remember(key, pem)
            }
            if (runCatching { get("$address/heartbeat") }.isSuccess) {
                authorities[key]?.let { preferences?.edit()?.putString(key, it)?.apply() }
                return address
            }
            if (known == null) forget(address)
        }
        // Its secure port does not answer: a server never used with it goes on in http for now.
        return url
    }

    /** The same server without https. */
    fun plainAddress(url: String): String = "http://${URI(url).host}:$HTTP_PORT"

    private fun remember(key: String, pem: String) {
        factories[key] = factoryFor(parse(pem))
        authorities[key] = pem
    }

    internal fun keyOf(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        return "$host:${if (uri.port > 0) uri.port else 443}"
    }

    internal fun parse(pem: String): X509Certificate =
        CertificateFactory.getInstance("X.509").generateCertificate(pem.byteInputStream()) as X509Certificate

    internal fun fingerprint(certificate: X509Certificate): String =
        MessageDigest.getInstance("SHA-256").digest(certificate.encoded).joinToString("") { "%02x".format(it) }

    /** Accepts what [authority] signed and nothing else, not even a public certificate. */
    internal fun factoryFor(authority: X509Certificate): SSLSocketFactory {
        val store = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null)
            setCertificateEntry("server", authority)
        }
        val trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(store) }
        return SSLContext.getInstance("TLS").apply { init(null, trust.trustManagers, null) }.socketFactory
    }

    private fun get(url: String): ByteArray {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.useCaches = false
        connection.instanceFollowRedirects = false
        try {
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            return connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONObject.text(name: String): String? = if (isNull(name)) null else optString(name).ifEmpty { null }
}

/** Uses the factory that [own] gives for an address, and [system] for all the others. */
internal class PerServerSocketFactory(
    private val system: SSLSocketFactory,
    private val own: (host: String, port: Int) -> SSLSocketFactory?,
) : SSLSocketFactory() {
    private fun at(host: String?, port: Int) = host?.let { own(it.lowercase(), port) } ?: system

    override fun getDefaultCipherSuites(): Array<String> = system.defaultCipherSuites
    override fun getSupportedCipherSuites(): Array<String> = system.supportedCipherSuites
    override fun createSocket(): Socket = system.createSocket()
    override fun createSocket(socket: Socket, host: String?, port: Int, autoClose: Boolean): Socket =
        at(host, port).createSocket(socket, host, port, autoClose)
    override fun createSocket(host: String, port: Int): Socket = at(host, port).createSocket(host, port)
    override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket =
        at(host, port).createSocket(host, port, localHost, localPort)
    override fun createSocket(host: InetAddress, port: Int): Socket = at(host.hostAddress, port).createSocket(host, port)
    override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket =
        at(address.hostAddress, port).createSocket(address, port, localAddress, localPort)
}
