package com.example.pickleballscoreboard.ble

// Main-thread scan ownership, including timeout cleanup. Detach first so
// even a synchronous failure or late callback cannot revive this scan.
internal class ScanGeneration {
    enum class Stop(
        val error: String? = null,
    ) {
        Finished,
        PermissionDenied("BLE scan permission denied"),
        RadioUnavailable("Bluetooth is unavailable or disabled"),
    }

    internal class Scan(
        val cleanup: () -> Unit,
    ) {
        var found = false
    }

    private var active: Scan? = null

    fun start(cleanup: () -> Unit): Scan =
        Scan(cleanup).also {
            stop()
            active = it
        }

    fun record(scan: Scan): Boolean {
        if (scan !== active) return false
        scan.found = true
        return true
    }

    fun stop(scan: Scan? = active): Stop? {
        if (scan == null || scan !== active) return null
        active = null
        return try {
            scan.cleanup()
            Stop.Finished
        } catch (_: SecurityException) {
            Stop.PermissionDenied
        } catch (_: IllegalStateException) {
            Stop.RadioUnavailable
        }
    }
}
