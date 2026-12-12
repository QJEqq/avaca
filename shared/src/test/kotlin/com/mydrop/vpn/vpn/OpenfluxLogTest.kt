package com.mydrop.vpn.vpn

import com.mydrop.vpn.core.model.AppSettings
import com.mydrop.vpn.core.model.LogLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the engine is told to say, and how its lines are told apart on the way to the journal. */
class OpenfluxLogTest {

    @Test
    fun `a line for every packet is written only when somebody asks for a trace`() {
        assertEquals(OpenfluxLog.STATUS_ONLY, OpenfluxLog.engineLevel(AppSettings().logLevel))
        LogLevel.entries.forEach { level ->
            val expected =
                if (level == LogLevel.Trace) OpenfluxLog.OPERATIONAL else OpenfluxLog.STATUS_ONLY
            assertEquals("$level", expected, OpenfluxLog.engineLevel(level))
        }
    }

    @Test
    fun `the buffer comes apart into its lines`() {
        assertEquals(emptyList<String>(), OpenfluxLog.lines(""))
        assertEquals(
            listOf("[SESSION] carrier \"boards\" up after 3 retries", "[BOARDS] the board is gone"),
            OpenfluxLog.lines("[SESSION] carrier \"boards\" up after 3 retries\n\n[BOARDS] the board is gone"),
        )
    }

    @Test
    fun `an operational line on stderr is the buffer's twin`() {
        assertTrue(
            OpenfluxLog.isBuffered("2026/12/12 18:05:02.466018 [BOARDS] join snapshot: 84201 bytes"),
        )
        // A message that is not tagged is still the engine's own.
        assertTrue(OpenfluxLog.isBuffered("2026/12/12 18:05:02.466018 retry 3"))
    }

    @Test
    fun `what exists on stderr alone is kept`() {
        listOf(
            // The standard logger, with the operational log on and off.
            "2026/12/12 18:05:02.466018 session.go:123: listener closed",
            "2026/12/12 18:05:02 listener closed",
            // A crash, which the capture exists for.
            "panic: runtime error: invalid memory address or nil pointer dereference",
            "goroutine 17 [running]:",
            "\t/go/src/transport/session.go:610 +0x1c4",
            "fatal error: concurrent map writes",
            "",
        ).forEach { line -> assertFalse(line, OpenfluxLog.isBuffered(line)) }
    }
}
