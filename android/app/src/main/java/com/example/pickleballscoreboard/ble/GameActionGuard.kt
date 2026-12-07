package com.example.pickleballscoreboard.ble

import com.example.pickleballscoreboard.state.ScoreboardState

// Spec 01 §§3–4, 6: Resume is Undo, not a separate command. An ended snapshot
// cannot authorize it while a later Reset could already be in the board's FIFO.
internal class GameActionGuard {
    private enum class Transition { End, Resume, ResetEnded }

    private var waiting: Transition? = null
    private var state: ScoreboardState? = null
    val canReset: Boolean get() = state != null && waiting == null
    val canEnd: Boolean get() = state?.gameEnded == false && waiting == null
    val canResume: Boolean get() = state?.let { it.gameEnded && it.canUndo && waiting == null } == true

    fun report(reported: ScoreboardState) {
        state = reported
        val resolved =
            when (waiting) {
                Transition.End -> reported.gameEnded
                Transition.Resume, Transition.ResetEnded -> !reported.gameEnded
                null -> false
            }
        if (resolved) waiting = null
    }

    fun accept(command: BoardCommand): Boolean {
        when (command) {
            BoardCommand.EndGame -> {
                if (!canEnd) return false
                waiting = Transition.End
            }

            BoardCommand.Undo -> {
                if (!canResume) return false
                waiting = Transition.Resume
            }

            BoardCommand.NewDoublesGame, BoardCommand.NewSinglesGame -> {
                if (!canReset) return false
                // A live Reset need not change any notified field. Since no End
                // or Resume is outstanding, any later End goes after it in FIFO.
                if (state?.gameEnded == true) waiting = Transition.ResetEnded
            }

            else -> {
                Unit
            } // Preserve ordinary scoring cadence.
        }
        return true
    }

    fun clear() {
        state = null
        waiting = null
    }
}
