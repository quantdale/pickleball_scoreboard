package com.example.pickleballscoreboard.ble

import org.junit.Assert.*
import org.junit.Test

class ScanGenerationTest {
    @Test
    fun stopDetachesBeforeSdkCallEvenIfRadioTurnsOff() {
        val generation = ScanGeneration()
        lateinit var scan: ScanGeneration.Scan
        var deadlineRemoved = false
        scan =
            generation.start {
                deadlineRemoved = true
                assertFalse(generation.record(scan))
                throw IllegalStateException("radio off")
            }
        assertTrue(generation.record(scan))
        assertEquals(ScanGeneration.Stop.RadioUnavailable, generation.stop(scan))
        assertTrue(deadlineRemoved)
        assertFalse(generation.record(scan))
        assertNull(generation.stop(scan))
    }

    @Test
    fun revokedPermissionDoesNotPreventRescanAndLateCallbacksAreIgnored() {
        val generation = ScanGeneration()
        val first = generation.start { throw SecurityException("revoked") }
        assertEquals(ScanGeneration.Stop.PermissionDenied, generation.stop(first))
        val second = generation.start { }
        assertNull(generation.stop(first))
        assertFalse(generation.record(first))
        assertTrue(generation.record(second))
        assertEquals(ScanGeneration.Stop.Finished, generation.stop(second))
        assertTrue(second.found) // deadline can leave populated results selectable
    }
}
