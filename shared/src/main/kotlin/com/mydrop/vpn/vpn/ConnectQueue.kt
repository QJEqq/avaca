package com.mydrop.vpn.vpn

import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Whose turn it is to bring the tunnel up or down.
 *
 * One at a time, first of all. Two taps in the server list used to race two starts through the same
 * fields; whichever finished last decided which server the UI claimed to be on.
 *
 * Then, only the newest request counts. Serialising a hundred taps means performing a hundred
 * switches, and a monkey test settled that one: the taps stopped at 17:57:53 and the tunnel went on
 * moving between servers by itself until 17:58:01, eight seconds of the screen naming countries
 * nobody was choosing any more, and thirty more cores raised and torn down for nothing. So every
 * request takes a number, and one that is no longer [isCurrent] when its turn comes gives it up.
 *
 * And the newest does not wait for a start nobody wants any more. An OpenFlux channel whose exit
 * does not answer keeps the tunnel busy for its whole handshake — twenty seconds, after the
 * carriers' own sign-in. A tap on another server, or on "off", sat behind that and looked ignored;
 * [giveWay] is what ends such a start.
 */
internal class ConnectQueue(private val giveWay: () -> Unit) {

    private val lock = Mutex()
    private val newest = AtomicLong(0)

    /** Takes the next number. From here on this request is the one that counts. */
    fun file(): Long = newest.incrementAndGet()

    /** Whether nothing newer has been asked for since [request]. */
    fun isCurrent(request: Long): Boolean = request == newest.get()

    /**
     * Runs [block] for [request] when its turn comes, and has whatever is starting in front of it
     * give way meanwhile.
     *
     * Asked for repeatedly, because once can be too early: the start in front may be a moment away
     * from the engine, and until it gets there nothing is there to be told. Only by the newest
     * request, because an older one still in the queue would end the very start that replaced it.
     * And never again once the turn has come, because the start under way is then this one's own.
     */
    suspend fun <T> serve(request: Long, block: suspend () -> T): T = coroutineScope {
        val nudge = launch {
            while (isCurrent(request)) {
                giveWay()
                delay(NUDGE_INTERVAL_MILLIS)
            }
        }
        lock.withLock {
            nudge.cancelAndJoin()
            block()
        }
    }

    /** Runs [block] when the tunnel is free, for work that nobody asked for and nobody waits for. */
    suspend fun <T> whenIdle(block: suspend () -> T): T = lock.withLock { block() }

    private companion object {
        /** Short enough not to be felt after a tap, and each one is only a call into the engine. */
        const val NUDGE_INTERVAL_MILLIS = 100L
    }
}
