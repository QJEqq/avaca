package com.mydrop.vpn.core.model

import java.security.SecureRandom

/**
 * The loopback SOCKS5 listener the OpenFlux engine serves, and the credentials it demands.
 *
 * Xray reaches the engine as an ordinary `socks` outbound on 127.0.0.1. Loopback is not private on
 * a phone: every application can connect to it, including the ones the user kept out of the
 * tunnel. An open listener let any of them hand its own requests to the engine and read the
 * address the OpenFlux exit shows the world — the leak VPN detectors such as RKNHardering report
 * (QJEqq/avaca#1). So the engine is started with RFC 1929 username/password authentication, and
 * the outbound in the document carries the same pair.
 *
 * Drawn once per process. The document and the engine are both made in this process — the VPN
 * service runs in the app's own — and a document is never kept across a restart, so the two
 * always agree, and nothing outside the process ever learns the pair.
 */
object OpenfluxSocks {
    const val HOST = "127.0.0.1"
    const val PORT = 1080

    /** `host:port` as the engine's start call takes it. */
    const val ADDRESS = "$HOST:$PORT"

    val username: String = token()
    val password: String = token()

    /** 24 random bytes as hex: far inside RFC 1929's 255-byte limit, far beyond guessing. */
    private fun token(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
