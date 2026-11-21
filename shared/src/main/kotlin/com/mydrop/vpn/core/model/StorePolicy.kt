package com.mydrop.vpn.core.model

/**
 * Where this build is distributed, and what that takes away.
 *
 * The Google Play build differs from the GitHub one only where Play's policies leave no choice:
 * - no HTTP or SOCKS5 servers without TLS — the VpnService policy wants traffic encrypted all the
 *   way to the tunnel's far end. OpenFlux is not one of them: its SOCKS hop is the engine on
 *   127.0.0.1, and what leaves the phone is encrypted by the channel;
 * - no direct request to be exempted from battery optimisation — Settings opens the system list;
 * - split tunnelling over apps with a launcher icon only, without QUERY_ALL_PACKAGES;
 * - no ad blocking — the policy forbids interfering with ads in other apps;
 * - a disclosure of what the VPN does before the first connection.
 *
 * Set once at start from the `play_store_build` resource, which the `play` flavour overrides.
 */
object StorePolicy {
    @Volatile
    var play: Boolean = false
        private set

    fun init(play: Boolean) {
        this.play = play
    }
}
