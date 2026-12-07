package com.example.pickleballscoreboard.ble

// Spec 02 §§5a–6: reports (not ATT responses) confirm settings. Only remember
// submitted changes as possible reports; unsent targets are still coalescible.
private class SettingIntent<T : Any> {
    private val awaiting = ArrayDeque<T>()
    private var ambiguous = false
    var target: T? = null
        private set

    fun offer(
        reported: T,
        choice: T,
    ): Boolean {
        if (choice == (target ?: reported)) return false
        target = choice.takeUnless { it == reported && awaiting.isEmpty() && !ambiguous }
        return true
    }

    fun submitted(value: T) {
        // A no-op write does not generate a report. Coalescing also rules out an
        // equal in-flight write. Remember earlier values for A -> B -> A reversals.
        if (value == awaiting.lastOrNull()) return
        if (awaiting.size == CommandWriteQueue.SCORING_CAPACITY) {
            // The wire has no request IDs. If reports go missing for this long,
            // keep the user's intent, but don't infer confirmation until re-sync.
            awaiting.clear()
            ambiguous = true
        }
        awaiting.addLast(value)
    }

    fun report(
        value: T,
        hasUnsent: Boolean,
    ) {
        val index = awaiting.indexOf(value)
        if (index == -1) return
        repeat(index + 1) { awaiting.removeFirst() }
        if (awaiting.isEmpty() && !hasUnsent && !ambiguous && value == target) target = null
    }
}

internal class SettingIntents(
    private val writes: CommandWriteQueue,
) {
    private var brightness = SettingIntent<Int>()
    private var color = SettingIntent<LedColor>()

    fun effectiveLevel(reported: BoardBrightness): Int = (brightness.target ?: reported.level).coerceIn(1, reported.maxLevel)

    fun step(
        reported: BoardBrightness,
        delta: Int,
    ): Boolean {
        val next = stepBrightness(reported, effectiveLevel(reported), delta) ?: return false
        if (!brightness.offer(reported.level, next)) return false
        val target = brightness.target
        if (target == null) writes.cancelUnsentSetting('B') else writes.offerSetting(brightnessWire(target).encodeToByteArray())
        return true
    }

    fun select(
        reported: LedColor,
        choice: LedColor,
    ): Boolean {
        if (!color.offer(reported, choice)) return false
        val target = color.target
        if (target == null) writes.cancelUnsentSetting('K') else writes.offerSetting(target.wire.encodeToByteArray())
        return true
    }

    fun submitted(bytes: ByteArray) {
        when (bytes[0].toInt().toChar()) {
            'B' -> brightness.submitted(bytes[1].toInt() - '0'.code)
            'K' -> color.submitted(LedColor.entries.first { it.code.code == bytes[1].toInt() })
        }
    }

    fun report(reported: BoardBrightness) = brightness.report(reported.level, writes.settingQueued('B'))

    fun report(reported: LedColor) = color.report(reported, writes.settingQueued('K'))

    fun clear() {
        brightness = SettingIntent()
        color = SettingIntent()
    }
}
