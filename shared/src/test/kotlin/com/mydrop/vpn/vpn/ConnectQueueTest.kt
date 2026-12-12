package com.mydrop.vpn.vpn

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The engine here is a stand-in with the two properties that matter: a start that gets no answer
 * takes [HANDSHAKE_MILLIS] to say so, and [giveWay] ends only a start that has already begun.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ConnectQueueTest {

    private var pending: CompletableDeferred<Unit>? = null
    private val log = mutableListOf<String>()
    private val queue = ConnectQueue { giveWay() }

    private fun giveWay() {
        pending?.complete(Unit)
    }

    /** True when the handshake ran its course, false when it was told to give up. */
    private suspend fun handshake(): Boolean {
        val cancelled = CompletableDeferred<Unit>()
        pending = cancelled
        val gaveWay = withTimeoutOrNull(HANDSHAKE_MILLIS) { cancelled.await() } != null
        pending = null
        return !gaveWay
    }

    /** What the service does with a request: skip it if it is stale, else start its server. */
    private fun TestScope.connect(name: String, beforeEngineMillis: Long = 0) {
        val request = queue.file()
        launch {
            queue.serve(request) {
                if (!queue.isCurrent(request)) {
                    log += "$name skipped"
                    return@serve
                }
                delay(beforeEngineMillis)
                val ran = handshake()
                log += when {
                    ran -> "$name timed out at $currentTime"
                    queue.isCurrent(request) -> "$name cancelled although nobody asked for another"
                    else -> "$name gave way"
                }
            }
        }
    }

    @Test
    fun `a server that does not answer holds nobody up once another is picked`() = runTest {
        connect("silent")
        delay(3_000)
        val request = queue.file()
        var servedAt = -1L
        launch { queue.serve(request) { servedAt = currentTime } }
        delay(1_000)

        assertEquals(listOf("silent gave way"), log)
        assertTrue("served at $servedAt", servedAt in 3_000L..3_200L)
    }

    @Test
    fun `a start that had not reached the engine yet gives way too`() = runTest {
        connect("silent", beforeEngineMillis = 450)
        delay(100)
        val request = queue.file()
        var servedAt = -1L
        launch { queue.serve(request) { servedAt = currentTime } }
        delay(2_000)

        assertEquals(listOf("silent gave way"), log)
        assertTrue("served at $servedAt", servedAt in 450L..650L)
    }

    @Test
    fun `left alone a start has all the time it needs`() = runTest {
        connect("slow")
        delay(HANDSHAKE_MILLIS + 1_000)

        assertEquals(listOf("slow timed out at $HANDSHAKE_MILLIS"), log)
    }

    @Test
    fun `of several taps only the last one is served and nothing cancels it`() = runTest {
        connect("first")
        runCurrent()
        connect("second")
        connect("third")
        delay(HANDSHAKE_MILLIS + 1_000)

        assertEquals(
            listOf("first gave way", "second skipped", "third timed out at $HANDSHAKE_MILLIS"),
            log,
        )
    }

    @Test
    fun `an older request still queued does not cancel the newest`() = runTest {
        // The newest can overtake an older one on the way to the lock: they come from different
        // threads. Here the older one queues up behind the newest one's start.
        val older = queue.file()
        connect("newest")
        runCurrent()
        launch { queue.serve(older) { log += if (queue.isCurrent(older)) "older ran" else "older skipped" } }
        delay(HANDSHAKE_MILLIS + 1_000)

        assertEquals(listOf("newest timed out at $HANDSHAKE_MILLIS", "older skipped"), log)
    }

    @Test
    fun `work nobody asked for waits its turn`() = runTest {
        connect("slow")
        runCurrent()
        var ranAt = -1L
        launch { queue.whenIdle { ranAt = currentTime } }
        delay(HANDSHAKE_MILLIS + 1_000)

        assertEquals(listOf("slow timed out at $HANDSHAKE_MILLIS"), log)
        assertEquals(HANDSHAKE_MILLIS, ranAt)
    }

    @Test
    fun `a request is current until the next one`() {
        val first = queue.file()
        assertTrue(queue.isCurrent(first))
        val second = queue.file()
        assertFalse(queue.isCurrent(first))
        assertTrue(queue.isCurrent(second))
    }

    private companion object {
        const val HANDSHAKE_MILLIS = 20_000L
    }
}
