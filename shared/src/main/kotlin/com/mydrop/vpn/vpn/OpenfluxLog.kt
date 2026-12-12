package com.mydrop.vpn.vpn

import com.mydrop.vpn.core.model.LogLevel

/**
 * How much the OpenFlux engine says, and which of it belongs in the journal.
 *
 * The engine speaks in two voices. Its status lines — a carrier up or lost, a board gone, a peer
 * with another key — are a few a minute and always on; with an app around it they go into a buffer
 * that only `Mobile.readLogs` hands out. Its operational log is several lines for every packet,
 * goes to stderr, and is on unless somebody turns it off.
 *
 * Up to 1.0.3 nobody did, and nobody read the buffer either, so the journal had it backwards: four
 * to five hundred lines a second about packets, each filed as an error — 26 MB of file in six
 * minutes, and most of a CPU core while something was downloading — and not one word about the
 * board that had been deleted.
 *
 * Kept free of the binding and of `android.util.Log` so the unit tests run on the plain JVM.
 */
internal object OpenfluxLog {

    /** The engine's `LevelOff`: status lines only. */
    const val STATUS_ONLY = 0L

    /** The engine's `LevelDebug`: sessions, carriers, handshakes, and every packet. */
    const val OPERATIONAL = 2L

    /**
     * The engine's level for the one picked in the developer settings.
     *
     * [LogLevel.Trace] alone turns the operational log on. `Debug` is there to read Xray's routing
     * decisions, and hundreds of packet lines a second would bury them.
     */
    fun engineLevel(level: LogLevel): Long =
        if (level == LogLevel.Trace) OPERATIONAL else STATUS_ONLY

    /** The lines of one `Mobile.readLogs()`, oldest first. */
    fun lines(buffered: String): List<String> =
        buffered.lineSequence().filter { it.isNotBlank() }.toList()

    /**
     * Whether a line on the process's stderr is one the engine has put into its buffer as well.
     *
     * The operational log goes both ways, so with it on the journal would hold each line twice. On
     * stderr such a line is stamped to the microsecond and the message follows at once. The
     * standard logger puts `file.go:123:` between the two, and a panic has no stamp at all: both
     * exist on stderr alone and have to be kept.
     */
    fun isBuffered(stderrLine: String): Boolean = BUFFERED.containsMatchIn(stderrLine)

    private val BUFFERED =
        Regex("""^\d{4}/\d\d/\d\d \d\d:\d\d:\d\d\.\d{6} (?!\S+\.go:\d+: )""")
}
