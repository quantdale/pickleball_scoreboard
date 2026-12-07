package com.example.pickleballscoreboard.ble

// Spec 02 Section 6: Android callbacks may arrive in either order.
class GattReadiness {
    private var subscribed = false
    private var receivedState = false
    private var announced = false
    val ready: Boolean get() = subscribed && receivedState

    fun subscribed() {
        subscribed = true
    }

    fun receivedState() {
        receivedState = true
    }

    fun announceOnce(): Boolean {
        if (!ready || announced) return false
        announced = true
        return true
    }

    fun clear() {
        subscribed = false
        receivedState = false
        announced = false
    }
}

// Spec 02 §6: one acknowledged write at a time, through a bounded FIFO.
//
// Scoring and display settings have separate, explicit capacities (A04). Spec 02 §6
// bounds the scoring FIFO and says the two settings keep "at most one unsent write per
// setting"; it does not define a shared total. Settings therefore occupy their own two
// reserved slots and never reduce the established scoring capacity, while scoring
// writes still saturate at SCORING_CAPACITY and are refused (never silently dropped).
class CommandWriteQueue(
    private val scoringCapacity: Int = SCORING_CAPACITY,
) {
    companion object {
        // Spec 02 §6: the bound on accepted scoring writes, including the one in flight.
        const val SCORING_CAPACITY = 32

        // Spec 02 §6: one coalesced slot per setting; the queue holds both kinds at once.
        const val SETTING_SLOTS = 2
    }

    private val pending = ArrayDeque<ByteArray>()
    private var busy = false

    // One unsent write per setting, keyed by its command letter ('B' brightness, 'K' color).
    private val settings = LinkedHashMap<Byte, ByteArray>()
    private var settingInFlight: ByteArray? = null

    // Everything queued or in flight, for the "Sending n" status (Spec 02 §6).
    val size: Int get() = scoringBacklog + settings.size + if (settingInFlight != null) 1 else 0

    // Accepted scoring writes, including a scoring write already in flight.
    val scoringBacklog: Int get() = pending.size + if (busy && settingInFlight == null) 1 else 0

    val settingSlotCount: Int get() = settings.size + if (settingInFlight != null) 1 else 0

    // A write for this setting is queued or in flight; its report has not been superseded.
    fun settingPending(kind: Char): Boolean = settingQueued(kind) || settingInFlight(kind)

    fun settingQueued(kind: Char): Boolean = settings.containsKey(kind.code.toByte())

    fun settingInFlight(kind: Char): Boolean = settingInFlight?.first() == kind.code.toByte()

    fun cancelUnsentSetting(kind: Char): Boolean = settings.remove(kind.code.toByte()) != null

    fun enqueue(bytes: ByteArray): Boolean {
        // Spec 02 §§6–7: include the outstanding scoring write in the backlog bound.
        if (scoringBacklog >= scoringCapacity) return false
        pending.addLast(bytes.copyOf())
        return true
    }

    // Spec 02 §6: one coalesced slot per setting, yielding to every scoring write.
    // A newer value replaces an unsent one; the value already in flight needs no repeat.
    fun offerSetting(bytes: ByteArray) {
        require(bytes.size == 2 && (bytes[0] == 'B'.code.toByte() || bytes[0] == 'K'.code.toByte()))
        val kind = bytes.first()
        if (settingInFlight?.contentEquals(bytes) == true) settings.remove(kind) else settings[kind] = bytes.copyOf()
    }

    fun next(): ByteArray? {
        if (busy) return null
        val value =
            pending.removeFirstOrNull() ?: settings.keys.firstOrNull()?.let { kind ->
                settings.remove(kind)?.also { settingInFlight = it }
            } ?: return null
        busy = true
        return value
    }

    fun complete(): Boolean {
        if (!busy) return false
        busy = false
        settingInFlight = null
        return true
    }

    fun clear() {
        pending.clear()
        busy = false
        settings.clear()
        settingInFlight = null
    }
}
