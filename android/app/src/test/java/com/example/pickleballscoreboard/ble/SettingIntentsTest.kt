package com.example.pickleballscoreboard.ble

import org.junit.Assert.*
import org.junit.Test

class SettingIntentsTest {
    private val queue = CommandWriteQueue()
    private val intents = SettingIntents(queue)

    private fun submit(wire: String) {
        val bytes = checkNotNull(queue.next())
        assertArrayEquals(wire.encodeToByteArray(), bytes)
        intents.submitted(bytes)
    }

    @Test
    fun bothEndpointsCanReverseAfterAckBeforeReport() {
        for ((level, delta) in listOf(1 to 1, 4 to -1)) {
            val old = BoardBrightness(level, 4)
            val intermediate = BoardBrightness(level + delta, 4)
            assertTrue(intents.step(old, delta))
            submit("B${intermediate.level}")
            assertTrue(queue.complete())
            assertEquals(intermediate.level, intents.effectiveLevel(old))
            assertTrue(intents.step(old, -delta))
            intents.report(old) // stale report before reversal submission
            submit("B$level")
            intents.report(intermediate) // older report during the new flight
            assertEquals(level, intents.effectiveLevel(intermediate))
            intents.report(old) // report before ACK
            assertTrue(queue.complete())
            assertNull(queue.next())
        }
    }

    @Test
    fun unsentReversalProducesNoWrite() {
        val old = BoardBrightness(1, 4)
        intents.step(old, 1)
        intents.step(old, -1)
        assertNull(queue.next())
        assertEquals(1, intents.effectiveLevel(old))
    }

    @Test
    fun colorReversalIsWrittenWhenTheEarlierReportIsMissing() {
        assertTrue(intents.select(LedColor.White, LedColor.Red))
        submit("KR")
        assertTrue(queue.complete())
        assertTrue(intents.select(LedColor.White, LedColor.White))
        submit("KW")
        intents.report(LedColor.White)
        assertTrue(queue.complete())
        assertFalse(intents.select(LedColor.White, LedColor.White))
        assertNull(queue.next())
    }

    @Test
    fun firstMatchingReportDoesNotRetireMoreRecentIdenticalSubmission() {
        val old = BoardBrightness(1, 4)
        intents.step(old, 1)
        submit("B2")
        queue.complete()
        intents.step(old, 1)
        submit("B3")
        queue.complete()
        intents.step(old, -1)
        submit("B2")
        intents.report(BoardBrightness(2, 4))
        intents.report(BoardBrightness(3, 4))
        assertEquals(2, intents.effectiveLevel(BoardBrightness(3, 4)))
        intents.report(BoardBrightness(2, 4))
        queue.complete()
        assertNull(queue.next())
    }

    @Test
    fun noReplayAfterClear() {
        val reported = BoardBrightness(1, 4)
        assertTrue(intents.step(reported, 1))
        submit("B2")
        assertTrue(intents.step(reported, 1))
        assertTrue(intents.select(LedColor.White, LedColor.Red))
        queue.clear()
        intents.clear()
        assertNull(queue.next())
        assertEquals(1, intents.effectiveLevel(reported))
    }
}
