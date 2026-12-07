package com.example.pickleballscoreboard.ble

import org.junit.Assert.*
import org.junit.Test

class GattSessionTest {
    @Test
    fun subscriptionBeforeSnapshot() {
        val state = GattReadiness()
        assertFalse(state.ready)
        state.subscribed()
        assertFalse(state.announceOnce())
        state.receivedState()
        assertTrue(state.ready)
        assertTrue(state.announceOnce())
        assertFalse(state.announceOnce())
    }

    @Test
    fun snapshotBeforeDescriptorCallback() {
        val state = GattReadiness()
        state.receivedState()
        assertFalse(state.announceOnce())
        state.subscribed()
        assertTrue(state.announceOnce())
        state.receivedState()
        assertFalse(state.announceOnce())
    }

    @Test
    fun disconnectClearsReadinessAndRequiresFreshSnapshot() {
        val state = GattReadiness()
        state.subscribed()
        state.receivedState()
        assertTrue(state.announceOnce())
        state.clear()
        assertFalse(state.ready)
        state.subscribed()
        assertFalse(state.announceOnce())
        state.receivedState()
        assertTrue(state.announceOnce())
    }

    @Test
    fun writesRemainOrderedAtomicAndCopiedUntilAcknowledged() {
        // A04: current landscape reset commands are two bytes (Spec 02 §4), not the retired
        // portrait three-byte resets.
        val queue = CommandWriteQueue()
        val reset = "0D".toByteArray()
        assertTrue(queue.enqueue(reset))
        reset[0] = 'X'.code.toByte()
        assertTrue(queue.enqueue("S".toByteArray()))
        assertTrue(queue.enqueue("U".toByteArray()))
        assertArrayEquals("0D".toByteArray(), queue.next())
        assertNull(queue.next())
        queue.complete()
        assertArrayEquals("S".toByteArray(), queue.next())
        assertNull(queue.next())
        queue.complete()
        assertArrayEquals("U".toByteArray(), queue.next())
        queue.complete()
        assertNull(queue.next())
    }

    @Test
    fun rapidIdenticalTapsAreDistinctAndBacklogIncludesInFlightWrite() {
        val queue = CommandWriteQueue()
        assertFalse(queue.complete())
        assertTrue(queue.enqueue("+L".toByteArray()))
        assertArrayEquals("+L".toByteArray(), queue.next())
        assertTrue(queue.enqueue("+L".toByteArray()))
        assertTrue(queue.enqueue("+R".toByteArray()))
        assertEquals(3, queue.size)
        assertNull(queue.next())
        assertTrue(queue.complete())
        assertEquals(2, queue.size)
        assertFalse(queue.complete())
        assertArrayEquals("+L".toByteArray(), queue.next())
        assertTrue(queue.complete())
        assertArrayEquals("+R".toByteArray(), queue.next())
        queue.clear()
        assertFalse(queue.complete())
        assertEquals(0, queue.size)
    }

    @Test
    fun capacityIncludesTheOutstandingGattWrite() {
        val queue = CommandWriteQueue(2)
        assertTrue(queue.enqueue("+L".toByteArray()))
        assertArrayEquals("+L".toByteArray(), queue.next())
        assertTrue(queue.enqueue("+R".toByteArray()))
        assertFalse(queue.enqueue("U".toByteArray()))
        assertEquals(2, queue.size)
        assertTrue(queue.complete())
        assertTrue(queue.enqueue("U".toByteArray()))
        assertArrayEquals("+R".toByteArray(), queue.next())
    }

    @Test
    fun failedOrClosedSessionClearsPendingWrites() {
        val queue = CommandWriteQueue(2)
        assertTrue(queue.enqueue("+L".toByteArray()))
        assertTrue(queue.enqueue("+R".toByteArray()))
        assertFalse(queue.enqueue("E".toByteArray()))
        assertArrayEquals("+L".toByteArray(), queue.next())
        queue.clear()
        assertNull(queue.next())
        assertTrue(queue.enqueue("0D".toByteArray()))
        assertArrayEquals("0D".toByteArray(), queue.next())
    }

    // A04: settings have two reserved slots of their own; a saturated scoring FIFO must
    // still admit both coalesced setting targets and must never silently drop scoring.
    @Test
    fun settingsReserveTheirOwnSlotsAtScoringSaturation() {
        val queue = CommandWriteQueue(2)
        assertTrue(queue.enqueue("+L".toByteArray()))
        assertTrue(queue.enqueue("+R".toByteArray()))
        assertFalse(queue.enqueue("U".toByteArray())) // scoring saturates
        assertEquals(2, queue.scoringBacklog)
        queue.offerSetting("B2".toByteArray())
        queue.offerSetting("KR".toByteArray())
        assertEquals(2, queue.settingSlotCount)
        assertEquals(CommandWriteQueue.SETTING_SLOTS, queue.settingSlotCount)
        assertTrue(queue.settingPending('B'))
        assertTrue(queue.settingPending('K'))
        assertFalse(queue.enqueue("U".toByteArray())) // still refused: no scoring loss
    }

    // A04: the two setting kinds never exceed their reserved slots.
    @Test
    fun settingSlotsAreBoundedByCoalescingPerKind() {
        val queue = CommandWriteQueue()
        for (level in 1..9) queue.offerSetting("B$level".toByteArray())
        for (code in listOf("W", "R", "Y", "G", "C", "B")) queue.offerSetting("K$code".toByteArray())
        assertEquals(CommandWriteQueue.SETTING_SLOTS, queue.settingSlotCount)
        assertEquals(0, queue.scoringBacklog)
    }

    @Test
    fun disconnectClearsScoringAndSettingsTogether() {
        val queue = CommandWriteQueue()
        queue.enqueue("+L".toByteArray())
        queue.offerSetting("B2".toByteArray())
        queue.offerSetting("KR".toByteArray())
        assertEquals(3, queue.size)
        queue.clear()
        assertEquals(0, queue.size)
        assertEquals(0, queue.scoringBacklog)
        assertEquals(0, queue.settingSlotCount)
    }

    @Test
    fun settingsCoalesceAndYieldToEveryScoringWrite() {
        val queue = CommandWriteQueue()
        assertTrue(queue.enqueue("+L".toByteArray()))
        assertArrayEquals("+L".toByteArray(), queue.next())
        for (level in 2..4) queue.offerSetting("B$level".toByteArray())
        assertTrue(queue.enqueue("S".toByteArray()))
        assertEquals(3, queue.size) // in flight + one scoring + one coalesced setting
        assertTrue(queue.complete())
        assertArrayEquals("S".toByteArray(), queue.next()) // scoring first
        assertTrue(queue.complete())
        assertArrayEquals("B4".toByteArray(), queue.next()) // only the newest setting
        assertTrue(queue.settingPending('B'))
        assertTrue(queue.complete())
        assertFalse(queue.settingPending('B'))
        assertNull(queue.next())
    }

    @Test
    fun aSettingEqualToTheOneInFlightIsNotRepeated() {
        val queue = CommandWriteQueue()
        queue.offerSetting("B2".toByteArray())
        assertArrayEquals("B2".toByteArray(), queue.next())
        queue.offerSetting("B3".toByteArray())
        queue.offerSetting("B2".toByteArray()) // back to the value already being written
        assertEquals(1, queue.size)
        assertTrue(queue.settingPending('B'))
        assertTrue(queue.complete())
        assertNull(queue.next())
        assertFalse(queue.settingPending('B'))
    }

    @Test
    fun settingsAreCopiedAndClearedWithTheSession() {
        // A04: settings occupy their own reserved slots and no longer consume the scoring
        // bound, so a full scoring FIFO still admits a coalesced setting target. Spec 02 §6
        // defines no shared total; this keeps the established scoring capacity intact.
        val queue = CommandWriteQueue(1)
        val value = "B3".toByteArray()
        queue.offerSetting(value)
        value[1] = '9'.code.toByte()
        assertTrue(queue.enqueue("+L".toByteArray())) // the scoring slot is free
        assertEquals(1, queue.scoringBacklog)
        queue.clear()
        assertFalse(queue.settingPending('B'))
        assertEquals(0, queue.size)
        assertNull(queue.next())
        queue.offerSetting("B3".toByteArray())
        assertArrayEquals("B3".toByteArray(), queue.next())
    }

    @Test
    fun brightnessAndColorKeepSeparateSlots() {
        val queue = CommandWriteQueue()
        queue.offerSetting("B2".toByteArray())
        queue.offerSetting("KR".toByteArray())
        queue.offerSetting("B3".toByteArray()) // replaces B2 only, never the color
        queue.offerSetting("KG".toByteArray())
        assertTrue(queue.enqueue("+R".toByteArray()))
        assertEquals(3, queue.size)
        assertArrayEquals("+R".toByteArray(), queue.next())
        assertTrue(queue.complete())
        assertArrayEquals("B3".toByteArray(), queue.next())
        assertTrue(queue.settingPending('B'))
        assertTrue(queue.settingPending('K'))
        assertTrue(queue.complete())
        assertFalse(queue.settingPending('B'))
        assertArrayEquals("KG".toByteArray(), queue.next())
        queue.offerSetting("KG".toByteArray()) // equal to the one in flight
        assertTrue(queue.complete())
        assertNull(queue.next())
        assertFalse(queue.settingPending('K'))
    }

    @Test
    fun cancelUnsentSettingDropsQueuedValueWithoutStoppingInFlight() {
        val queue = CommandWriteQueue()
        assertFalse(queue.cancelUnsentSetting('B'))
        queue.offerSetting("B2".toByteArray())
        assertFalse(queue.settingInFlight('B'))
        assertTrue(queue.cancelUnsentSetting('B'))
        assertFalse(queue.settingPending('B'))
        assertNull(queue.next())

        queue.offerSetting("B2".toByteArray())
        assertArrayEquals("B2".toByteArray(), queue.next())
        assertTrue(queue.settingInFlight('B'))
        queue.offerSetting("B3".toByteArray())
        assertTrue(queue.cancelUnsentSetting('B'))
        assertTrue(queue.settingInFlight('B'))
        assertTrue(queue.complete())
        assertFalse(queue.settingInFlight('B'))
        assertNull(queue.next())
    }
}
