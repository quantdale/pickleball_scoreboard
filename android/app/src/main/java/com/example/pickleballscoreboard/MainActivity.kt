package com.example.pickleballscoreboard

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.pickleballscoreboard.ble.BleClient
import com.example.pickleballscoreboard.ble.BoardBrightness
import com.example.pickleballscoreboard.ble.BoardCommand
import com.example.pickleballscoreboard.ble.GameActionGuard
import com.example.pickleballscoreboard.ble.LedColor
import com.example.pickleballscoreboard.state.ScoreboardState
import com.example.pickleballscoreboard.ui.ConnectionPhase
import com.example.pickleballscoreboard.ui.ControllerStatus
import com.example.pickleballscoreboard.ui.CourtKey
import com.example.pickleballscoreboard.ui.CourtMark
import com.example.pickleballscoreboard.ui.CourtTheme
import com.example.pickleballscoreboard.ui.Lemon
import com.example.pickleballscoreboard.ui.ScoreboardScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, 0xFF152E2C.toInt()),
        )
        setContent { PickleballScoreboardApp() }
    }
}

@Composable
private fun PickleballScoreboardApp() {
    val context = LocalContext.current
    val bleClient = remember(context) { BleClient(context) }
    DisposableEffect(bleClient) {
        onDispose {
            bleClient.stopScan()
            bleClient.disconnect()
        }
    }

    var status by remember { mutableStateOf(ControllerStatus()) }
    var state by remember { mutableStateOf<ScoreboardState?>(null) }
    var brightness by remember { mutableStateOf<BoardBrightness?>(null) }
    var brightnessTarget by remember { mutableStateOf<Int?>(null) }
    var color by remember { mutableStateOf<LedColor?>(null) }
    // A02: arbitrates End Game, Resume and Reset against the board's authoritative state.
    val guard = remember { GameActionGuard() }
    val devices = remember { mutableStateListOf<BluetoothDevice>() }

    fun error(message: String) {
        state = null
        brightness = null
        color = null
        guard.clear()
        devices.clear()
        status = ControllerStatus(ConnectionPhase.ReconnectRequired, "$message. Scan again and check the board before scoring.")
    }

    fun scan() {
        devices.clear()
        status = ControllerStatus(ConnectionPhase.Scanning, "Select your PickleScore board when it appears.")
        bleClient.startScan(
            onFound = { if (it !in devices) devices.add(it) },
            onFinished = { failure ->
                if (failure == null) status = ControllerStatus(ConnectionPhase.ScanResults) else error(failure)
            },
        )
    }

    fun stopScan() {
        val failure = bleClient.stopScan()
        if (failure != null) error(failure)
        else status = ControllerStatus(if (devices.isEmpty()) ConnectionPhase.Disconnected else ConnectionPhase.ScanResults)
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (bleClient.hasPermissions()) scan() else error("Bluetooth permissions denied")
        }

    fun startScan() {
        if (bleClient.hasPermissions()) {
            scan()
        } else {
            val permissions =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
                } else {
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
                }
            permissionLauncher.launch(permissions)
        }
    }

    fun disconnect() {
        bleClient.stopScan()
        bleClient.disconnect()
        state = null
        brightness = null
        color = null
        guard.clear()
        devices.clear()
        status = ControllerStatus()
    }

    fun connect(device: BluetoothDevice) {
        if (status.phase != ConnectionPhase.Scanning && status.phase != ConnectionPhase.ScanResults) return
        state = null
        brightness = null
        color = null
        guard.clear()
        status = ControllerStatus(ConnectionPhase.Connecting, "Opening Bluetooth link")
        bleClient.connect(
            device = device,
            onState = {
                state = it
                guard.report(it)
                status = status.copy(gameActionPending = !guard.canReset)
            },
            onError = ::error,
            onSynchronizing = { status = ControllerStatus(ConnectionPhase.Synchronizing, "Waiting for the board’s score") },
            onConnected = { status = ControllerStatus(ConnectionPhase.Ready) },
            onPendingWrites = { status = status.copy(pendingWrites = it) },
            onBrightness = { reported, target ->
                brightness = reported
                brightnessTarget = target
            },
            onColor = { color = it },
        )
        devices.clear()
    }

    fun send(command: BoardCommand) {
        if (!status.ready || !guard.accept(command)) return
        status = status.copy(gameActionPending = !guard.canReset)
        bleClient.writeCommand(command)
    }

    fun adjustBrightness(delta: Int) {
        if (status.ready) bleClient.adjustBrightness(delta)
    }

    fun selectColor(choice: LedColor) {
        if (status.ready) bleClient.selectColor(choice)
    }

    CourtTheme {
        ScoreboardScreen(
            state = state,
            status = status,
            onDisconnect = ::disconnect,
            onCommand = ::send,
            brightness = brightness,
            brightnessTarget = brightnessTarget.takeIf { brightness != null },
            onBrightness = ::adjustBrightness,
            color = color,
            onColor = ::selectColor,
        ) {
            ConnectionActions(status.phase, devices, ::startScan, ::stopScan, ::connect)
        }
    }
}

@Composable
private fun ConnectionActions(
    phase: ConnectionPhase,
    devices: List<BluetoothDevice>,
    onScan: () -> Unit,
    onStop: () -> Unit,
    onSelect: (BluetoothDevice) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when (phase) {
            ConnectionPhase.Scanning, ConnectionPhase.ScanResults -> {
                val scanning = phase == ConnectionPhase.Scanning
                OutlinedButton(onClick = if (scanning) onStop else onScan, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(if (scanning) "Stop scan" else "Scan again")
                }
                for (device in devices) {
                    Button(onClick = { onSelect(device) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("${boardName(device)} · ${device.address}")
                    }
                }
            }

            ConnectionPhase.Disconnected, ConnectionPhase.ReconnectRequired -> {
                CourtKey(
                    "Scan for board",
                    onScan,
                    Modifier.fillMaxWidth(),
                    mark = CourtMark.Board,
                    face = Lemon,
                    edge =
                        androidx.compose.ui.graphics
                            .Color(0xFFB1BC4B),
                )
            }

            else -> {
                Unit
            } // Board menu offers cancellation during connect/sync.
        }
    }
}

@SuppressLint("MissingPermission") // Scan results are permission-gated; revocation can race a callback.
private fun boardName(device: BluetoothDevice): String =
    try {
        device.name ?: BleClient.DEVICE_NAME
    } catch (_: SecurityException) {
        BleClient.DEVICE_NAME
    }
