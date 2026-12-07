package com.example.pickleballscoreboard.ble

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import com.example.pickleballscoreboard.state.ScoreboardState
import java.util.UUID

// Spec 02 Sections 3..7. All session/queue/UI mutations run on the main thread.
@Suppress("DEPRECATION")
class BleClient(
    private val context: Context,
) {
    companion object {
        const val DEVICE_NAME = "PickleScore"
        val SERVICE_UUID: UUID = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c331914b")
        val COMMAND_UUID: UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26a8")
        val LEGACY_STATE_UUID: UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26a9")
        val MANUAL_STATE_UUID: UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26ac")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        const val PORTRAIT_FIRMWARE = "This board runs portrait firmware. Update the board before using this controller"
        private const val SCAN_TIMEOUT_MS = 15_000L
    }

    private val main = Handler(Looper.getMainLooper())
    private val adapter by lazy { (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter }
    // A03: one scan owns one generation; late platform callbacks are ignored.
    private val scanGeneration = ScanGeneration()
    private var gatt: BluetoothGatt? = null
    private var commandChar: BluetoothGattCharacteristic? = null
    private var stateUuid: UUID? = null
    private val readiness = GattReadiness()
    private val writes = CommandWriteQueue()

    // A01: desired targets are kept apart from the board's confirmed reports.
    private val intents = SettingIntents(writes)
    private var onStateCallback: ((ScoreboardState) -> Unit)? = null
    private var onErrorCallback: ((String) -> Unit)? = null
    private var onConnectedCallback: (() -> Unit)? = null
    private var onSynchronizingCallback: (() -> Unit)? = null
    private var onPendingWrites: ((Int) -> Unit)? = null
    private var onBrightnessCallback: ((BoardBrightness, Int) -> Unit)? = null
    private var onColorCallback: ((LedColor) -> Unit)? = null
    private var brightness: BoardBrightness? = null
    private var color: LedColor? = null
    private var syncDeadline: Runnable? = null
    private var writeDeadline: Runnable? = null

    fun hasPermissions(): Boolean {
        val permissions =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.BLUETOOTH)
            }
        return permissions.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    }

    fun startScan(
        onFound: (BluetoothDevice) -> Unit,
        onFinished: (String?) -> Unit,
    ) {
        stopScan()
        if (!hasPermissions()) {
            onFinished("Missing BLE permissions")
            return
        }
        try {
            val scanner = adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner
            if (scanner == null) {
                onFinished("Bluetooth is unavailable or disabled")
                return
            }
            lateinit var scan: ScanGeneration.Scan
            val callback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult?) {
                    val device = result?.device ?: return
                    val name = result.scanRecord?.deviceName
                    if (name == DEVICE_NAME || name == null) {
                        main.post { if (scanGeneration.record(scan)) onFound(device) }
                    }
                }

                override fun onScanFailed(errorCode: Int) {
                    main.post { if (scanGeneration.stop(scan) != null) onFinished("Scan failed: $errorCode") }
                }
            }
            val deadline = Runnable {
                val stopped = scanGeneration.stop(scan) ?: return@Runnable
                onFinished(stopped.error ?: if (scan.found) null else "No PickleScore board found")
            }
            scan = scanGeneration.start {
                main.removeCallbacks(deadline)
                scanner.stopScan(callback)
            }
            val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE_UUID)).build()
            scanner.startScan(listOf(filter), ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), callback)
            main.postDelayed(deadline, SCAN_TIMEOUT_MS)
        } catch (_: SecurityException) {
            stopScan()
            onFinished("BLE scan permission denied")
        } catch (_: IllegalStateException) {
            stopScan()
            onFinished("Bluetooth is unavailable or disabled")
        }
    }

    fun stopScan(): String? = scanGeneration.stop()?.error

    fun connect(
        device: BluetoothDevice,
        onState: (ScoreboardState) -> Unit,
        onError: (String) -> Unit,
        onConnected: () -> Unit,
        onSynchronizing: () -> Unit,
        onPendingWrites: (Int) -> Unit,
        onBrightness: (BoardBrightness, Int) -> Unit,
        onColor: (LedColor) -> Unit,
    ) {
        // Spec 02 Sections 6–7: a permission change must not leave the old scan/session active.
        stopScan()
        disconnect()
        if (!hasPermissions()) {
            onError("Missing BLE permissions")
            return
        }
        onStateCallback = onState
        onErrorCallback = onError
        onConnectedCallback = onConnected
        onSynchronizingCallback = onSynchronizing
        this.onPendingWrites = onPendingWrites
        onBrightnessCallback = onBrightness
        onColorCallback = onColor
        try {
            val connection = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
            gatt = connection
            if (connection == null) {
                disconnect()
                onError("Could not create BLE connection")
                return
            }
            val deadline =
                Runnable {
                    if (gatt === connection && !readiness.ready) fail(connection, "Timed out waiting for subscribed scoreboard state")
                }
            syncDeadline = deadline
            main.postDelayed(deadline, 15_000)
        } catch (_: SecurityException) {
            disconnect()
            onError("BLE connect permission denied")
        }
    }

    fun disconnect() {
        val old = gatt
        gatt = null // reject stale callbacks before asking the platform to close
        commandChar = null
        stateUuid = null
        readiness.clear()
        writes.clear()
        intents.clear()
        brightness = null
        color = null
        clearSyncDeadline()
        clearWriteDeadline()
        onBrightnessCallback = null
        onColorCallback = null
        onStateCallback = null
        onErrorCallback = null
        onConnectedCallback = null
        onSynchronizingCallback = null
        onPendingWrites = null
        try {
            old?.disconnect()
        } catch (_: SecurityException) {
            // Still attempt to release the platform client.
        }
        try {
            old?.close()
        } catch (_: SecurityException) {
            // permission revoked
        }
    }

    private fun fail(
        connection: BluetoothGatt,
        message: String,
    ) {
        if (connection !== gatt) return
        val reportError = onErrorCallback
        disconnect()
        reportError?.invoke(message)
    }

    fun writeCommand(command: BoardCommand) {
        if (gatt == null || !readiness.ready) {
            onErrorCallback?.invoke("Scoreboard is not synchronized")
            return
        }
        if (!writes.enqueue(command.bytes)) {
            gatt?.let { fail(it, "Command queue full") }
            return
        }
        onPendingWrites?.invoke(writes.size)
        pumpWrite()
    }

    // Spec 02 §§4–6: one coalesced write behind any scoring; the board's report is shown.
    // A01: the step starts from the newest accepted intent, never from a possibly stale
    // report, and an accepted target is not discarded by a reselected older value.
    fun adjustBrightness(delta: Int) {
        val reported = brightness ?: return
        if (gatt == null || !readiness.ready) return
        if (!intents.step(reported, delta)) return
        onBrightnessCallback?.invoke(reported, intents.effectiveLevel(reported))
        onPendingWrites?.invoke(writes.size)
        pumpWrite()
    }

    // Spec 02 §§4–6: the newest choice wins; the board's report selects the swatch.
    fun selectColor(choice: LedColor) {
        val reported = color ?: return
        if (gatt == null || !readiness.ready) return
        if (!intents.select(reported, choice)) return
        onPendingWrites?.invoke(writes.size)
        pumpWrite()
    }

    private fun clearWriteDeadline() {
        writeDeadline?.let(main::removeCallbacks)
        writeDeadline = null
    }

    private fun pumpWrite() {
        val connection = gatt ?: return
        val characteristic = commandChar ?: return
        val value = writes.next() ?: return
        characteristic.value = value
        characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        try {
            if (!connection.writeCharacteristic(characteristic)) {
                fail(connection, "Command write could not start")
                return
            }
            intents.submitted(value)
            // A missing platform callback must not stall the FIFO or cause a retry.
            val deadline = Runnable { fail(connection, "Command response timed out") }
            writeDeadline = deadline
            main.postDelayed(deadline, 5_000)
        } catch (_: SecurityException) {
            fail(connection, "BLE write permission denied")
        }
    }

    private fun clearSyncDeadline() {
        syncDeadline?.let(main::removeCallbacks)
        syncDeadline = null
    }

    private fun announceReady() {
        if (!readiness.announceOnce()) return
        clearSyncDeadline()
        onConnectedCallback?.invoke()
    }

    private val callback =
        object : BluetoothGattCallback() {
            override fun onConnectionStateChange(
                connection: BluetoothGatt,
                status: Int,
                newState: Int,
            ) {
                main.post {
                    if (connection !== gatt) return@post
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        fail(connection, "Connection failed: $status")
                        return@post
                    }
                    when (newState) {
                        BluetoothProfile.STATE_CONNECTED -> {
                            onSynchronizingCallback?.invoke()
                            try {
                                if (!connection.discoverServices()) fail(connection, "Service discovery could not start")
                            } catch (_: SecurityException) {
                                fail(connection, "BLE discovery permission denied")
                            }
                        }

                        BluetoothProfile.STATE_DISCONNECTED -> {
                            fail(connection, "Disconnected")
                        }
                    }
                }
            }

            override fun onServicesDiscovered(
                connection: BluetoothGatt,
                status: Int,
            ) {
                main.post {
                    if (connection !== gatt) return@post
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        fail(connection, "Service discovery failed: $status")
                        return@post
                    }
                    val service = connection.getService(SERVICE_UUID)
                    val command = service?.getCharacteristic(COMMAND_UUID)
                    // Spec 02 §3: only Manual State; never send commands to portrait firmware.
                    val state = service?.getCharacteristic(MANUAL_STATE_UUID)
                    if (state == null && service?.getCharacteristic(LEGACY_STATE_UUID) != null) {
                        fail(connection, PORTRAIT_FIRMWARE)
                        return@post
                    }
                    val descriptor = state?.getDescriptor(CCCD_UUID)
                    if (command == null || state == null || descriptor == null ||
                        command.properties and BluetoothGattCharacteristic.PROPERTY_WRITE == 0 ||
                        state.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY == 0
                    ) {
                        fail(connection, "Scoreboard command/state/CCCD unavailable")
                        return@post
                    }
                    commandChar = command
                    stateUuid = state.uuid
                    try {
                        if (!connection.setCharacteristicNotification(state, true)) {
                            fail(connection, "Could not enable local notifications")
                            return@post
                        }
                        descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        if (!connection.writeDescriptor(descriptor)) fail(connection, "CCCD write could not start")
                    } catch (_: SecurityException) {
                        fail(connection, "BLE subscription permission denied")
                    }
                }
            }

            override fun onDescriptorWrite(
                connection: BluetoothGatt,
                descriptor: BluetoothGattDescriptor,
                status: Int,
            ) {
                main.post {
                    if (connection !== gatt || descriptor.uuid != CCCD_UUID || descriptor.characteristic.uuid != stateUuid) return@post
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        fail(connection, "CCCD write failed: $status")
                        return@post
                    }
                    readiness.subscribed()
                    announceReady()
                }
            }

            override fun onCharacteristicChanged(
                connection: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray,
            ) {
                val payload = value.toString(Charsets.UTF_8)
                main.post {
                    if (connection !== gatt || characteristic.uuid != stateUuid) return@post
                    val state = parseStatePayload(payload)
                    if (state == null) {
                        // Spec 02 §5a: display settings share this stream; they never gate readiness.
                        // A01: a report retires only the intent it confirms, so a stale report
                        // cannot discard a newer accepted target.
                        parseBrightnessPayload(payload)?.let {
                            brightness = it
                            intents.report(it)
                            onBrightnessCallback?.invoke(it, intents.effectiveLevel(it))
                        }
                        parseColorPayload(payload)?.let {
                            color = it
                            intents.report(it)
                            onColorCallback?.invoke(it)
                        }
                        return@post
                    }
                    readiness.receivedState()
                    onStateCallback?.invoke(state)
                    announceReady()
                }
            }

            @Deprecated("Compatibility callback for Android 12 and earlier")
            override fun onCharacteristicChanged(
                connection: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
            ) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    onCharacteristicChanged(connection, characteristic, characteristic.value ?: return)
                }
            }

            override fun onCharacteristicWrite(
                connection: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                status: Int,
            ) {
                main.post {
                    if (connection !== gatt || characteristic.uuid != COMMAND_UUID) return@post
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        fail(connection, "Command write failed: $status")
                        return@post
                    }
                    if (!writes.complete()) return@post
                    clearWriteDeadline()
                    onPendingWrites?.invoke(writes.size)
                    pumpWrite()
                }
            }
        }
}
