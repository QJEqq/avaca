package com.mydrop.vpn.vpn

import com.mydrop.vpn.core.model.AppSettings
import com.mydrop.vpn.core.model.SplitTunnelMode
import com.mydrop.vpn.core.xray.XrayConfigFactory
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The per-UID guard the core asks about every connection entering the tunnel (QJEqq/avaca#1).
 * Adapted from Yumi's tests for the same guard (GXUser7/yumi#12); the one deliberate difference is
 * an allow-list that resolves to nobody, which Avaca treats as the mode being off, as it does for
 * the platform tunnel.
 */
class SplitTunnelUidPolicyTest {

    private val ownPkg = "app.avaca.vpn"
    private val myUid = 10050
    private val phoneUid = 1001
    private val imsUid = 10099
    private val allowedAppUid = 10111
    private val excludedAppUid = 10222
    private val bystanderAppUid = 10333

    private val packageMap = mapOf(
        ownPkg to myUid,
        "com.android.phone" to phoneUid,
        "com.shannon.imsservice" to imsUid,
        "com.example.allowed" to allowedAppUid,
        "com.example.excluded" to excludedAppUid,
        "com.example.sharedradio" to phoneUid,
    )

    private val tunSrcV4 = InetAddress.getByName(XrayConfigFactory.TUN_ADDRESS_V4).address
    private val tunDnsV4 = InetAddress.getByName(XrayConfigFactory.TUN_DNS_V4).address
    private val tunSrcV6 = InetAddress.getByName(XrayConfigFactory.TUN_ADDRESS_V6).address
    private val dstExternalV4 = byteArrayOf(1, 1, 1, 1)
    private val dstExternalV6 = InetAddress.getByName("2606:4700:4700::1111").address

    private fun policy(
        settings: AppSettings,
        sdkInt: Int = 34,
        owner: (Int, InetSocketAddress, InetSocketAddress) -> Int,
    ) = SplitTunnelUidPolicy.create(
        settings = settings,
        packageUidResolver = packageMap::get,
        sdkInt = sdkInt,
        myUid = myUid,
        ownPackageName = ownPkg,
        ownerUidResolver = owner,
    )

    @Test
    fun `off mode carries other apps and refuses the app itself, telephony and unknown owners`() {
        val open = policy(AppSettings(splitTunnelMode = SplitTunnelMode.Off)) { _, _, _ -> bystanderAppUid }
        assertTrue(open.allowConnection(6, tunSrcV4, 41000, dstExternalV4, 443))
        assertTrue(open.allowConnection(17, tunSrcV6, 51000, dstExternalV6, 443))

        for (refused in listOf(myUid, phoneUid, imsUid, -1)) {
            val guarded = policy(AppSettings(splitTunnelMode = SplitTunnelMode.Off)) { _, _, _ -> refused }
            assertFalse("UID $refused", guarded.allowConnection(6, tunSrcV4, 41000, dstExternalV4, 443))
        }
    }

    @Test
    fun `block list refuses the listed apps, the app itself and telephony`() {
        var owner = excludedAppUid
        val guard = policy(
            AppSettings(splitTunnelMode = SplitTunnelMode.BlockList, splitTunnelPackages = setOf("com.example.excluded")),
        ) { _, _, _ -> owner }

        assertFalse(guard.allowConnection(6, tunSrcV4, 12345, dstExternalV4, 443))
        for (refused in listOf(myUid, phoneUid, imsUid)) {
            owner = refused
            assertFalse("UID $refused", guard.allowConnection(17, tunSrcV4, 12345, dstExternalV4, 443))
        }
        owner = bystanderAppUid
        assertTrue(guard.allowConnection(6, tunSrcV4, 12345, dstExternalV4, 443))
        assertTrue(guard.allowConnection(17, tunSrcV4, 12345, tunDnsV4, 53))
    }

    @Test
    fun `allow list carries only the chosen apps, never the app itself or telephony, and netd only to the tunnel resolver`() {
        var owner = allowedAppUid
        val guard = policy(
            AppSettings(
                splitTunnelMode = SplitTunnelMode.AllowList,
                splitTunnelPackages = setOf(
                    "com.example.allowed",
                    ownPkg,
                    "com.android.phone",
                    "com.shannon.imsservice",
                    "com.example.sharedradio",
                ),
            ),
        ) { _, _, _ -> owner }

        assertEquals(setOf(allowedAppUid), guard.allowedUids)
        assertTrue(guard.allowConnection(6, tunSrcV4, 22222, dstExternalV4, 443))

        // RKNHardering's case: an app outside the list binds to the tunnel and asks for its IP.
        for (refused in listOf(bystanderAppUid, myUid, phoneUid, imsUid, -1)) {
            owner = refused
            assertFalse("UID $refused on 443", guard.allowConnection(6, tunSrcV4, 22222, dstExternalV4, 443))
            assertFalse("UID $refused on the resolver", guard.allowConnection(17, tunSrcV4, 22222, tunDnsV4, 53))
        }

        for (netd in listOf(0, 1051)) {
            owner = netd
            assertTrue(guard.allowConnection(17, tunSrcV4, 33333, tunDnsV4, 53))
            assertFalse(guard.allowConnection(6, tunSrcV4, 33333, tunDnsV4, 443))
            assertFalse(guard.allowConnection(17, tunSrcV4, 33333, dstExternalV4, 53))
            assertFalse(guard.allowConnection(6, tunSrcV4, 33333, dstExternalV4, 80))
        }
    }

    @Test
    fun `an allow list that resolves to nobody is the mode being off`() {
        // The platform tunnel is handed no list at all then, so every app is in it; the guard must
        // not drop what the routing deliberately let in — but still refuses the app and telephony.
        for (packages in listOf(emptySet(), setOf("com.missing.app", ownPkg, "com.android.phone"))) {
            var owner = bystanderAppUid
            val guard = policy(
                AppSettings(splitTunnelMode = SplitTunnelMode.AllowList, splitTunnelPackages = packages),
            ) { _, _, _ -> owner }
            assertTrue(guard.allowedUids.isEmpty())
            assertTrue("$packages", guard.allowConnection(6, tunSrcV4, 44444, dstExternalV4, 443))
            for (refused in listOf(myUid, phoneUid, imsUid, -1)) {
                owner = refused
                assertFalse("$packages, UID $refused", guard.allowConnection(6, tunSrcV4, 44444, dstExternalV4, 443))
            }
        }
    }

    @Test
    fun `mapped IPv6 is unmapped, compatible IPv6 is kept, and malformed input never reaches the platform`() {
        val captured = mutableListOf<Pair<InetSocketAddress, InetSocketAddress>>()
        val guard = policy(
            AppSettings(splitTunnelMode = SplitTunnelMode.AllowList, splitTunnelPackages = setOf("com.example.allowed")),
        ) { _, src, dst ->
            captured += src to dst
            1051
        }

        val mappedSrc = byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -1, -1) + tunSrcV4
        val mappedDns = byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -1, -1) + tunDnsV4
        assertTrue(guard.allowConnection(17, mappedSrc, 55555, mappedDns, 53))
        assertTrue(captured.single().first.address is Inet4Address)
        assertEquals(XrayConfigFactory.TUN_DNS_V4, captured.single().second.address.hostAddress)

        captured.clear()
        val compatibleSrc = ByteArray(12) + tunSrcV4
        assertFalse(guard.allowConnection(6, compatibleSrc, 55555, dstExternalV6, 443))
        assertTrue(captured.single().first.address is Inet6Address)

        var calls = 0
        val throwing = policy(AppSettings()) { _, _, _ ->
            calls++
            throw SecurityException("not the active VPN")
        }
        assertFalse(throwing.allowConnection(1, tunSrcV4, 1000, dstExternalV4, 443))
        assertFalse(throwing.allowConnection(6, tunSrcV4, 0, dstExternalV4, 443))
        assertFalse(throwing.allowConnection(6, tunSrcV4, 1000, dstExternalV4, 65536))
        assertFalse(throwing.allowConnection(6, byteArrayOf(1, 2, 3), 1000, dstExternalV4, 443))
        assertFalse(throwing.allowConnection(6, byteArrayOf(0, 0, 0, 0), 1000, dstExternalV4, 443))
        assertFalse(throwing.allowConnection(6, tunSrcV6, 1000, ByteArray(16), 443))
        assertEquals(0, calls)

        assertFalse(throwing.allowConnection(6, tunSrcV4, 1000, dstExternalV4, 443))
        assertEquals(1, calls)
    }

    @Test
    fun `before Android 10 everything is carried and the platform is never asked`() {
        var calls = 0
        val allowList = AppSettings(splitTunnelMode = SplitTunnelMode.AllowList, splitTunnelPackages = setOf("com.example.allowed"))
        for (sdk in 26..28) {
            val legacy = policy(allowList, sdkInt = sdk) { _, _, _ ->
                calls++
                -1
            }
            assertTrue("API $sdk", legacy.allowConnection(6, tunSrcV4, 1000, dstExternalV4, 443))
        }
        assertEquals(0, calls)

        val q = policy(allowList, sdkInt = 29) { _, _, _ ->
            calls++
            bystanderAppUid
        }
        assertFalse(q.allowConnection(6, tunSrcV4, 1000, dstExternalV4, 443))
        assertEquals(1, calls)
    }
}
