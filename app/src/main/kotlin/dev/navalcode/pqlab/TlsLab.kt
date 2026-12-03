package dev.navalcode.pqlab

import android.os.SystemClock
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.Proxy
import java.security.KeyStore
import java.security.Provider
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Date
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.TrustManager
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionSpec
import okhttp3.EventListener
import okhttp3.Handshake
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.TlsVersion
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.jsse.provider.BouncyCastleJsseProvider
import org.json.JSONObject

enum class LabEndpoint(val port: Int, val group: String) {
    CLASSICAL(8443, "X25519"),
    HYBRID(8444, "X25519MLKEM768"),
    PQ_LEAF(8445, "X25519MLKEM768"),
}

enum class LabHost(val address: String) {
    EMULATOR("10.0.2.2"),
    LOOPBACK("127.0.0.1"),
}

enum class LabTlsProvider {
    PLATFORM,
    BCJSSE,
}

enum class TlsError {
    INVALID_URL,
    INVALID_CA,
    HANDSHAKE,
    NETWORK,
    DIAGNOSTICS,
}

class TlsLabException(val reason: TlsError) : RuntimeException()

data class PeerCertificate(
    val subject: String,
    val issuer: String,
    val publicKey: String,
    val signature: String,
    val expiry: Date,
)

data class TlsObservation(
    val authority: String,
    val version: String,
    val cipher: String,
    val provider: String,
    val protocol: String,
    val status: Int,
    val connectionMs: Long?,
    val handshakeMs: Long?,
    val certificates: List<PeerCertificate>,
    val serverGroup: String?,
    val serverImplementation: String?,
)

class TlsLab {
    suspend fun inspectPublic(input: String): TlsObservation =
        inspect(httpsOrigin(input), trustManager(null), null, null)

    fun parseAuthority(encoded: ByteArray): X509Certificate {
        return try {
            val stream = ByteArrayInputStream(encoded)
            val certificate =
                CertificateFactory.getInstance("X.509").generateCertificates(stream).single()
                    as X509Certificate
            require(certificate.basicConstraints >= 0)
            certificate.checkValidity()
            certificate.verify(certificate.publicKey)
            certificate
        } catch (_: Exception) {
            throw TlsLabException(TlsError.INVALID_CA)
        }
    }

    suspend fun inspectLocal(
        host: LabHost,
        endpoint: LabEndpoint,
        authority: X509Certificate?,
        provider: LabTlsProvider = LabTlsProvider.PLATFORM,
    ): TlsObservation {
        check(BuildConfig.DEBUG)
        val store =
            KeyStore.getInstance(KeyStore.getDefaultType()).apply {
                load(null)
                if (authority != null) setCertificateEntry("pqlab-local", authority)
            }
        val implementation =
            when (provider) {
                LabTlsProvider.PLATFORM -> null
                LabTlsProvider.BCJSSE -> BouncyCastleJsseProvider(BouncyCastleProvider())
            }
        val url =
            HttpUrl.Builder()
                .scheme("https")
                .host(host.address)
                .port(endpoint.port)
                .addPathSegment("diagnostics")
                .build()
        return inspect(url, trustManager(store, implementation), endpoint, implementation)
    }

    private fun trustManager(store: KeyStore?, provider: Provider? = null): X509TrustManager {
        val factory =
            if (provider == null) {
                TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            } else {
                TrustManagerFactory.getInstance("PKIX", provider)
            }
        factory.init(store)
        return factory.trustManagers.filterIsInstance<X509TrustManager>().single()
    }

    private suspend fun inspect(
        url: HttpUrl,
        trust: X509TrustManager,
        endpoint: LabEndpoint?,
        provider: Provider?,
    ): TlsObservation {
        val context =
            if (provider == null) SSLContext.getInstance("TLS")
            else SSLContext.getInstance("TLS", provider)
        context.init(null, arrayOf<TrustManager>(trust), null)
        val timings = ConnectionTiming()
        val builder =
            OkHttpClient.Builder()
                .sslSocketFactory(context.socketFactory, trust)
                .eventListener(timings)
                .connectTimeout(6, TimeUnit.SECONDS)
                .callTimeout(12, TimeUnit.SECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .retryOnConnectionFailure(false)
        if (endpoint != null) {
            builder
                .proxy(Proxy.NO_PROXY)
                .protocols(listOf(Protocol.HTTP_1_1))
                .connectionSpecs(
                    listOf(
                        ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
                            .tlsVersions(TlsVersion.TLS_1_3)
                            .build(),
                    ),
                )
        }
        val client = builder.build()
        val request = Request.Builder().url(url).header("User-Agent", "PQLab/1.0").get().build()
        return try {
            client.newCall(request).observe(url, context.provider.name, timings, endpoint)
        } finally {
            client.connectionPool.evictAll()
            client.dispatcher.executorService.shutdown()
        }
    }

    private suspend fun Call.observe(
        url: HttpUrl,
        provider: String,
        timings: ConnectionTiming,
        endpoint: LabEndpoint?,
    ): TlsObservation = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    val reason =
                        if (e is SSLException || timings.handshakeInProgress) {
                            TlsError.HANDSHAKE
                        } else {
                            TlsError.NETWORK
                        }
                    continuation.resumeWithException(TlsLabException(reason))
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = runCatching {
                        response.use {
                            val handshake =
                                it.handshake ?: throw TlsLabException(TlsError.HANDSHAKE)
                            val diagnostics = endpoint?.let { expected ->
                                readDiagnostics(it, handshake, expected)
                            }
                            TlsObservation(
                                authority = "${url.host}:${url.port}",
                                version = handshake.tlsVersion.javaName,
                                cipher = handshake.cipherSuite.javaName,
                                provider = provider,
                                protocol = it.protocol.toString(),
                                status = it.code,
                                connectionMs = timings.connectionMs,
                                handshakeMs = timings.handshakeMs,
                                certificates =
                                    handshake.peerCertificates
                                        .filterIsInstance<X509Certificate>()
                                        .map { cert ->
                                            PeerCertificate(
                                                cert.subjectX500Principal.name,
                                                cert.issuerX500Principal.name,
                                                cert.publicKey.algorithm,
                                                cert.sigAlgName,
                                                cert.notAfter,
                                            )
                                        },
                                serverGroup = diagnostics?.first,
                                serverImplementation = diagnostics?.second,
                            )
                        }
                    }
                    result.fold(continuation::resume) {
                        continuation.resumeWithException(
                            it as? TlsLabException ?: TlsLabException(TlsError.NETWORK),
                        )
                    }
                }
            },
        )
    }

    private fun readDiagnostics(
        response: Response,
        handshake: Handshake,
        endpoint: LabEndpoint,
    ): Pair<String, String> {
        try {
            require(response.isSuccessful && response.header("Content-Type") == "application/json")
            val body = response.peekBody(1025).bytes()
            require(body.size <= 1024)
            val json = JSONObject(body.decodeToString())
            require(json.getInt("schema") == 1)
            require(json.getString("tls") == handshake.tlsVersion.javaName)
            require(json.getString("cipher") == handshake.cipherSuite.javaName)
            val group = json.getString("group")
            require(group.equals(endpoint.group, ignoreCase = true))
            val implementation = json.getString("implementation")
            require(implementation.matches(Regex("OpenSSL [A-Za-z0-9 .()_-]{1,100}")))
            return endpoint.group to implementation
        } catch (_: Exception) {
            throw TlsLabException(TlsError.DIAGNOSTICS)
        }
    }
}

internal fun httpsOrigin(input: String): HttpUrl {
    val normalized = input.trim()
    val candidate = normalized.toHttpUrlOrNull()
    if (
        !normalized.startsWith("https://", ignoreCase = true) ||
            candidate == null ||
            candidate.encodedUsername.isNotEmpty() ||
            candidate.encodedPassword.isNotEmpty() ||
            candidate.encodedPath != "/" ||
            candidate.query != null ||
            candidate.fragment != null ||
            '@' in normalized ||
            '\\' in normalized
    ) {
        throw TlsLabException(TlsError.INVALID_URL)
    }
    return candidate
}

private class ConnectionTiming : EventListener() {
    private var connectionStart: Long? = null
    private var handshakeStart: Long? = null
    var connectionMs: Long? = null
        private set

    var handshakeMs: Long? = null
        private set

    val handshakeInProgress: Boolean
        get() = handshakeStart != null && handshakeMs == null

    override fun connectStart(
        call: Call,
        inetSocketAddress: java.net.InetSocketAddress,
        proxy: Proxy,
    ) {
        connectionStart = SystemClock.elapsedRealtimeNanos()
    }

    override fun secureConnectStart(call: Call) {
        handshakeStart = SystemClock.elapsedRealtimeNanos()
    }

    override fun secureConnectEnd(call: Call, handshake: Handshake?) {
        handshakeMs = elapsed(handshakeStart)
    }

    override fun connectEnd(
        call: Call,
        inetSocketAddress: java.net.InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
    ) {
        connectionMs = elapsed(connectionStart)
    }

    private fun elapsed(start: Long?): Long? = start?.let {
        TimeUnit.NANOSECONDS.toMillis(SystemClock.elapsedRealtimeNanos() - it)
    }
}
