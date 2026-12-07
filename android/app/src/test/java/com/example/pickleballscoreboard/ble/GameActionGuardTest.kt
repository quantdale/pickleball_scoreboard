package com.example.pickleballscoreboard.ble

import com.example.pickleballscoreboard.state.ScoreboardState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameActionGuardTest {
    private val live = ScoreboardState(leftScore = 7, rightScore = 5, canUndo = true)
    private val ended = live.copy(gameEnded = true)

    @Test
    fun endedResetRefusesUndoEvenIfEndedReportIsRepeated() {
        val guard = GameActionGuard()
        guard.report(ended)
        assertTrue(guard.accept(BoardCommand.NewSinglesGame))
        guard.report(ended)
        assertFalse(guard.accept(BoardCommand.Undo))
        assertFalse(guard.accept(BoardCommand.NewDoublesGame))
        guard.report(ScoreboardState(canUndo = true))
        assertTrue(guard.canReset)
        assertFalse(guard.canResume)
    }

    @Test
    fun endAndResumeNeedAuthoritativeReportsAndDoNotLockScoring() {
        val guard = GameActionGuard()
        guard.report(live)
        assertTrue(guard.accept(BoardCommand.EndGame))
        assertFalse(guard.accept(BoardCommand.EndGame))
        assertFalse(guard.accept(BoardCommand.NewDoublesGame))
        assertTrue(guard.accept(BoardCommand.LeftPlus))
        guard.report(ended)
        assertTrue(guard.accept(BoardCommand.Undo))
        assertFalse(guard.accept(BoardCommand.Undo))
        assertFalse(guard.accept(BoardCommand.NewDoublesGame))
        guard.report(live)
        assertTrue(guard.accept(BoardCommand.EndGame))
    }

    @Test
    fun samePositionLiveResetDoesNotRequireANotifyToAllowLaterEnd() {
        val guard = GameActionGuard()
        guard.report(ScoreboardState(canUndo = true))
        assertTrue(guard.accept(BoardCommand.NewDoublesGame))
        assertTrue(guard.accept(BoardCommand.EndGame))
        assertFalse(guard.accept(BoardCommand.Undo))
        guard.report(ScoreboardState(gameEnded = true, canUndo = true))
        assertTrue(guard.accept(BoardCommand.Undo))
    }

    @Test
    fun resyncStartsFromFreshHistoryAndNotPreviousIntent() {
        val guard = GameActionGuard()
        guard.report(ended)
        assertTrue(guard.accept(BoardCommand.NewDoublesGame))
        guard.clear()
        assertFalse(guard.canResume)
        guard.report(ended.copy(canUndo = false))
        assertFalse(guard.canResume)
        guard.report(ended)
        assertTrue(guard.canResume)
    }
}
