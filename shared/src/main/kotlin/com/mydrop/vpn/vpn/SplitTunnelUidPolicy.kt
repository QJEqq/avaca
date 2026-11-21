package com.mydrop.vpn.vpn

import android.os.Build
import com.mydrop.vpn.core.model.AppSettings
import com.mydrop.vpn.core.model.SplitTunnelMode
import com.mydrop.vpn.core.xray.XrayConfigFactory
import java.net.InetAddress
import java.net.InetSocketAddress

/**
 * Which application may have a connection carried through the tunnel, asked by the core for every
 * TCP SYN and every UDP flow that reaches it (`yumi.TrafficGuard`).
 *
 * `VpnService.Builder`'s per-app rules are routing and nothing more. An application kept out of the
 * tunnel can still put packets into it on purpose — bind a socket to the VPN's `Network`, or
 * `SO_BINDTODEVICE` it to tun0 — and the core used to carry them like any other, which told that
 * application the address the server exits from. That is how RKNHardering names the VPN IP from
 * outside the tunnel (QJEqq/avaca#1; the same hole in Yumi was GXUser7/yumi#12, and this class is
 * ported from its fix). So every connection is attributed to its owner with
 * `ConnectivityManager.getConnectionOwnerUid` and carried only if the per-app rules say it belongs
 * in the tunnel.
 *
 * Fail-closed: an owner that cannot be found (`-1`), a malformed address, a protocol other than TCP
 * or UDP and any exception all answer false. The platform itself answers `-1` for a UID the VPN does
 * not apply to (`ConnectivityService` filters on `Vpn.appliesToUid`), which is the very case this
 * exists for.
 *
 * Android 9 and older have no `getConnectionOwnerUid`; there every connection is carried as before,
 * and the per-app routing is the only rule.
 *
 * Kept free of `OsConstants` and `android.util.Log` so the unit tests run on the plain JVM.
 */
class SplitTunnelUidPolicy internal constructor(
    val mode: SplitTunnelMode,
    val allowedUids: Set<Int>,
    val excludedUids: Set<Int>,
    private val sdkInt: Int,
    private val myUid: Int,
    private val ownerUidResolver: (proto: Int, src: InetSocketAddress, dst: InetSocketAddress) -> Int,
) {

    fun allowConnection(
        proto: Int,
        srcIP: ByteArray,
        srcPort: Int,
        dstIP: ByteArray,
        dstPort: Int,
    ): Boolean = runCatching {
        if (sdkInt < Build.VERSION_CODES.Q) return@runCatching true
        if (proto != PROTO_TCP && proto != PROTO_UDP) return@runCatching false
        if (srcPort !in 1..65535 || dstPort !in 1..65535) return@runCatching false

        val srcBytes = normalizeIpBytes(srcIP) ?: return@runCatching false
        val dstBytes = normalizeIpBytes(dstIP) ?: return@runCatching false
        val srcAddr = InetAddress.getByAddress(srcBytes)
        val dstAddr = InetAddress.getByAddress(dstBytes)
        if (srcAddr.isAnyLocalAddress || dstAddr.isAnyLocalAddress) return@runCatching false

        val uid = ownerUidResolver(
            proto,
            InetSocketAddress(srcAddr, srcPort),
            InetSocketAddress(dstAddr, dstPort),
        )
        if (uid < 0) return@runCatching false
        if (uid == myUid || uid in excludedUids) return@runCatching false

        when (mode) {
            SplitTunnelMode.Off, SplitTunnelMode.BlockList -> true
            // An allow-list that resolved to nobody is the mode being off, as it is for the
            // platform tunnel: see `establishTunnel`, which hands VpnService no list at all then.
            SplitTunnelMode.AllowList ->
                allowedUids.isEmpty() || uid in allowedUids || isNetdTunDnsQuery(uid, dstBytes, dstPort)
        }
    }.getOrDefault(false)

    /** The platform resolver asking the tunnel's own resolver on an allowed app's behalf. */
    private fun isNetdTunDnsQuery(uid: Int, dstBytes: ByteArray, dstPort: Int): Boolean =
        (uid == NETD_ROOT_UID || uid == NETD_DNS_UID) &&
            dstPort == DNS_PORT &&
            dstBytes.contentEquals(TUN_DNS_V4_BYTES)

    /** 4 or 16 bytes; an IPv4-mapped IPv6 address comes back as the 4-byte IPv4 it carries. */
    private fun normalizeIpBytes(raw: ByteArray): ByteArray? = when (raw.size) {
        4 -> raw
        16 -> {
            val mapped = (0 until 10).all { raw[it].toInt() == 0 } &&
                raw[10] == 0xFF.toByte() && raw[11] == 0xFF.toByte()
            if (mapped) raw.copyOfRange(12, 16) else raw
        }
        else -> null
    }

    companion object {
        const val PROTO_TCP = 6
        const val PROTO_UDP = 17
        const val NETD_ROOT_UID = 0
        const val NETD_DNS_UID = 1051
        const val DNS_PORT = 53

        /**
         * Packages kept out of the tunnel whatever the user chose, because carrying them breaks the
         * phone rather than protecting it — see [MyDropVpnService.establishTunnel] for the evidence.
         *
         * AID_RADIO (1001) is `com.android.phone`: telephony, the SIM toolkit, the telephony
         * providers and the IMS media stack all share it. The vendor IMS service on Tensor Pixels is
         * an ordinary application UID, so it is named separately; absent on other hardware, which
         * costs one refused rule.
         */
        val ALWAYS_OUTSIDE_PACKAGES: List<String> = listOf(
            "com.android.phone",
            "com.shannon.imsservice",
        )

        private val TUN_DNS_V4_BYTES: ByteArray =
            InetAddress.getByName(XrayConfigFactory.TUN_DNS_V4).address

        /**
         * The policy for the tunnel [settings] describe, mirroring what `establishTunnel` hands
         * `VpnService.Builder`: the same packages in, the same packages out.
         */
        fun create(
            settings: AppSettings,
            packageUidResolver: (String) -> Int?,
            sdkInt: Int,
            myUid: Int,
            ownPackageName: String,
            ownerUidResolver: (proto: Int, src: InetSocketAddress, dst: InetSocketAddress) -> Int,
        ): SplitTunnelUidPolicy {
            val alwaysOutsidePackages = (ALWAYS_OUTSIDE_PACKAGES + ownPackageName).toSet()
            val alwaysOutside = alwaysOutsidePackages
                .mapNotNull(packageUidResolver)
                .filterTo(HashSet()) { it >= 0 }
            if (myUid >= 0) alwaysOutside.add(myUid)

            val (allowed, excluded) = when (settings.splitTunnelMode) {
                SplitTunnelMode.Off -> emptySet<Int>() to alwaysOutside
                SplitTunnelMode.BlockList -> emptySet<Int>() to settings.splitTunnelPackages
                    .mapNotNull(packageUidResolver)
                    .filterTo(HashSet(alwaysOutside)) { it >= 0 }
                SplitTunnelMode.AllowList -> (settings.splitTunnelPackages - alwaysOutsidePackages)
                    .mapNotNull(packageUidResolver)
                    .filterTo(HashSet()) { it >= 0 && it !in alwaysOutside } to alwaysOutside
            }
            return SplitTunnelUidPolicy(
                mode = settings.splitTunnelMode,
                allowedUids = allowed,
                excludedUids = excluded,
                sdkInt = sdkInt,
                myUid = myUid,
                ownerUidResolver = ownerUidResolver,
            )
        }
    }
}
