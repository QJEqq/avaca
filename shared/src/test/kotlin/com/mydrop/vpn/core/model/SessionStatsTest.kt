package com.mydrop.vpn.core.model

import com.mydrop.vpn.core.format.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionStatsTest {
    @Test
    fun timerUsesElapsedTimeAcrossSleepAndServerChanges() {
        val session = VpnState.Connected("first", 45_000L)
        assertEquals("00:00", formatDuration(session.durationMillis(45_000L)))
        assertEquals("59:59", formatDuration(session.durationMillis(45_000L + 3_599_999L)))
        val switched = session.copy(nodeId = "second")
        assertEquals("1:00:00", formatDuration(switched.durationMillis(45_000L + 3_600_000L)))
        assertEquals("25:00:00", formatDuration(switched.durationMillis(45_000L + 90_000_000L)))
    }

    @Test
    fun restartClearsRatesButKeepsBothTotals() {
        val sample = TrafficStats(1024, 4096, 40, 250)
        assertEquals(TrafficStats(1024, 4096), sample.withoutRates())
        assertEquals(TrafficStats.Zero, TrafficStats.Zero.withoutRates())
    }
}
