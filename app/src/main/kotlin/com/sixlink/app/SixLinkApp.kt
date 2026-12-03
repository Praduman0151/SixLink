package com.sixlink.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sixlink.core.model.Ds3Buttons
import com.sixlink.core.model.Ds3State
import com.sixlink.shizuku.GamepadMode
import com.sixlink.shizuku.GamepadState
import com.sixlink.shizuku.ShizukuAvailability
import com.sixlink.usb.ds3.Ds3MacAddress
import com.sixlink.usb.ds3.Ds3UsbState
import java.util.Locale

private val MidnightColors = darkColorScheme(
    primary = Color(0xFF7FD1FF),
    onPrimary = Color(0xFF00344A),
    secondary = Color(0xFFA9C7DA),
    background = Color(0xFF070B10),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF10161D),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF1A222B),
    onSurfaceVariant = Color(0xFF9FB0BF),
    outline = Color(0xFF33414F),
    error = Color(0xFFFF8B8B)
)

private val Good = Color(0xFF6BE3A4)
private val Warn = Color(0xFFFFC46B)
private val Bad = Color(0xFFFF7A7A)
private val Idle = Color(0xFF5E6C7A)

private enum class Tab(val label: String, val icon: ImageVector) {
    Dashboard("Home", SixLinkIcons.Home),
    Lab("Lab", SixLinkIcons.Gamepad),
    Bridge("Wireless", SixLinkIcons.Wifi),
    Diagnostics("Diag", SixLinkIcons.Diag)
}

@Composable
fun SixLinkApp(
    state: SixLinkUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onShizukuPermission: () -> Unit,
    onUsbPermission: () -> Unit,
    onPulse: () -> Unit,
    onDeadzone: (Float) -> Unit,
    onTriggerCurve: (Float) -> Unit,
    onReadMacs: () -> Unit,
    onPairMac: (String) -> Unit,
    onScanBridges: () -> Unit = {},
    onStopBridgeScan: () -> Unit = {},
    onStartWifiRelay: () -> Unit = {},
    onStopWifiRelay: () -> Unit = {},
    onRefreshWifiIp: () -> Unit = {},
    onDiagnostics: () -> String
) {
    MaterialTheme(colorScheme = MidnightColors) {
        var tab by remember { mutableStateOf(Tab.Dashboard) }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar {
                    Tab.entries.forEach { entry ->
                        NavigationBarItem(
                            selected = tab == entry,
                            onClick = {
                                if (entry == Tab.Bridge) onRefreshWifiIp()
                                tab = entry
                            },
                            icon = { Icon(entry.icon, contentDescription = entry.label) },
                            label = {
                                Text(
                                    entry.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (tab) {
                    Tab.Dashboard -> DashboardScreen(
                        state, onStart, onStop, onShizukuPermission, onUsbPermission
                    )
                    Tab.Lab -> LabScreen(
                        state, onPulse, onDeadzone, onTriggerCurve
                    )
                    Tab.Bridge -> BridgeScreen(
                        state,
                        onReadMacs,
                        onPairMac,
                        onScanBridges,
                        onStopBridgeScan,
                        onStartWifiRelay,
                        onStopWifiRelay,
                        onRefreshWifiIp
                    )
                    Tab.Diagnostics -> DiagnosticsScreen(state, onDiagnostics)
                }
            }
        }
    }
}

@Composable
private fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
private fun DashboardScreen(
    state: SixLinkUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onShizukuPermission: () -> Unit,
    onUsbPermission: () -> Unit
) {
    ScreenColumn {
        Text("SixLink", style = MaterialTheme.typography.headlineMedium)
        Text(
            "v1.0.0 · DualShock 3 USB & Wi-Fi Relay → virtual Xbox 360 gamepad",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            PreflightPill(
                "USB-OTG",
                if (state.deviceFingerprint != null) "Attached" else "No DS3",
                when {
                    state.usb is Ds3UsbState.Streaming -> Good
                    state.deviceFingerprint != null -> Warn
                    else -> Idle
                },
                Modifier.weight(1f)
            )
            PreflightPill(
                "Shizuku",
                shizukuPill(state),
                when {
                    state.gamepad is GamepadState.Active &&
                        (state.gamepad as GamepadState.Active).mode == GamepadMode.UHID -> Good
                    state.gamepad is GamepadState.Active -> Warn
                    state.gamepad is GamepadState.Failed -> Bad
                    else -> Idle
                },
                Modifier.weight(1f)
            )
            PreflightPill(
                "Input API",
                if (state.verified) "Verified" else "Standby",
                if (state.verified) Good else Idle,
                Modifier.weight(1f)
            )
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Controller", style = MaterialTheme.typography.titleSmall)
                Text(
                    state.deviceFingerprint ?: "No DualShock 3 attached",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Battery ${batteryLabel(state.live?.batteryRaw)}", style = MaterialTheme.typography.bodySmall)
                    Text("${state.reportHz} Hz", style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (state.bridgeRunning) "Bridge FGS on" else "Bridge FGS off",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                HorizontalDivider()
                Text(usbLabel(state.usb), style = MaterialTheme.typography.bodySmall)
                Text(gamepadLabel(state), style = MaterialTheme.typography.bodySmall)
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (state.verified) "Visible to Android as 045E:028E"
                    else "Not yet visible to Android",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    if (state.verified) {
                        "InputManager sees the virtual pad. Games can use it now."
                    } else {
                        "Android has not registered the virtual 045E:028E device. " +
                            "Nothing is claimed as working until it does."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        state.message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onStart, enabled = state.gamepad !is GamepadState.Active) {
                Text("Start")
            }
            OutlinedButton(onClick = onStop, enabled = state.gamepad !is GamepadState.Stopped) {
                Text("Stop")
            }
        }

        if (state.shizuku == ShizukuAvailability.PERMISSION_REQUIRED) {
            OutlinedButton(onClick = onShizukuPermission, modifier = Modifier.fillMaxWidth()) {
                Text("Grant Shizuku permission")
            }
        }
        if (state.usb is Ds3UsbState.PermissionRequired) {
            OutlinedButton(onClick = onUsbPermission, modifier = Modifier.fillMaxWidth()) {
                Text("Grant USB permission")
            }
        }
    }
}

@Composable
private fun PreflightPill(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(modifier.height(68.dp)) {
        Column(
            Modifier.fillMaxSize().padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(9.dp).background(color, CircleShape))
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LabScreen(
    state: SixLinkUiState,
    onPulse: () -> Unit,
    onDeadzone: (Float) -> Unit,
    onTriggerCurve: (Float) -> Unit
) {
    ScreenColumn {
        Text("Controller Lab", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Live DualShock 3 state, calibration and an end-to-end UHID test pulse.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ButtonStates(state.live)
        AxisBars(state.live)

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Deadzone ${"%.2f".format(state.deadzone)}", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = state.deadzone,
                    onValueChange = onDeadzone,
                    valueRange = 0f..0.4f
                )
                Text(
                    "Trigger curve ${"%.2f".format(state.triggerCurve)} (1.00 = linear)",
                    style = MaterialTheme.typography.titleSmall
                )
                Slider(
                    value = state.triggerCurve,
                    onValueChange = onTriggerCurve,
                    valueRange = 0.5f..2f
                )
                Text(
                    "Saved locally and applied to the Xbox 360 HID report.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Button(
            onClick = onPulse,
            enabled = state.verified && !state.syntheticBusy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                when {
                    state.syntheticBusy -> "Synthetic pulse running…"
                    !state.verified -> "Run Synthetic Test Pulse (needs 045E:028E)"
                    else -> "Run Synthetic Test Pulse"
                }
            )
        }

        CaptureBox()
    }
}

@Composable
private fun ButtonStates(live: Ds3State?) {
    val buttons = live?.buttons ?: Ds3Buttons()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Buttons", style = MaterialTheme.typography.titleSmall)
            ButtonRow(buttons.cross, "Cross", buttons.circle, "Circle", buttons.square, "Square")
            ButtonRow(buttons.triangle, "Triangle", buttons.l1, "L1", buttons.r1, "R1")
            ButtonRow(buttons.l2, "L2", buttons.r2, "R2", buttons.l3, "L3")
            ButtonRow(buttons.r3, "R3", buttons.select, "Select", buttons.start, "Start")
            ButtonRow(buttons.mode, "PS", buttons.dpadUp, "Up", buttons.dpadDown, "Down")
            ButtonRow(buttons.dpadLeft, "Left", buttons.dpadRight, "Right", null, "")
        }
    }
}

@Composable
private fun ButtonRow(vararg entries: Any?) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        var index = 0
        while (index + 1 < entries.size) {
            val pressed = entries[index] as? Boolean
            val label = entries[index + 1] as String
            if (label.isNotEmpty()) {
                Text(
                    "${if (pressed == true) "●" else "○"} $label",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (pressed == true) Good else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Box(Modifier.weight(1f))
            }
            index += 2
        }
    }
}

@Composable
private fun AxisBars(live: Ds3State?) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Axes", style = MaterialTheme.typography.titleSmall)
            AxisBar("Left X", live?.leftX)
            AxisBar("Left Y", live?.leftY)
            AxisBar("Right X", live?.rightX)
            AxisBar("Right Y", live?.rightY)
            TriggerBar("L2", live?.l2Pressure)
            TriggerBar("R2", live?.r2Pressure)
            Text(
                "Hat ${live?.let { hatLabel(it) } ?: "neutral"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AxisBar(label: String, raw: Int?) {
    val value = raw?.let { ((it - 127).toFloat() / 128f).coerceIn(-1f, 1f) } ?: 0f
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row {
            Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Text(
                raw?.let { "$it (${"%.2f".format(value)})" } ?: "n/a",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LinearProgressIndicator(
            progress = { (value + 1f) / 2f },
            modifier = Modifier.fillMaxWidth().height(4.dp)
        )
    }
}

@Composable
private fun TriggerBar(label: String, raw: Int?) {
    val value = (raw ?: 0) / 255f
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row {
            Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Text(
                raw?.let { "$it (${"%.2f".format(value)})" } ?: "n/a",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LinearProgressIndicator(
            progress = { value },
            modifier = Modifier.fillMaxWidth().height(4.dp)
        )
    }
}

@Composable
private fun CaptureBox() {
    val history = remember { mutableStateListOf("Tap here, then press a button or run pulse") }

    fun pushEvent(line: String) {
        if (history.lastOrNull() == line) return
        history.add(line)
        while (history.size > 4) history.removeAt(0)
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Live KeyEvent / MotionEvent capture", style = MaterialTheme.typography.titleSmall)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(128.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                AndroidView(
                    factory = { context ->
                        InputCaptureView(context).apply {
                            onKey = { event ->
                                pushEvent(
                                    "KEY ${KeyEvent.keyCodeToString(event.keyCode)} (${event.keyCode})"
                                )
                            }
                            onMotion = { event -> pushEvent(motionText(event)) }
                            post { requestFocus() }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                Column(
                    Modifier.align(Alignment.BottomStart).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    history.forEachIndexed { idx, line ->
                        Text(
                            line,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = if (idx == history.lastIndex) Good else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Text(
                "Rolling 4-line log from the virtual 045E:028E pad.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private class InputCaptureView(context: Context) : View(context) {
    var onKey: ((KeyEvent) -> Unit)? = null
    var onMotion: ((MotionEvent) -> Unit)? = null

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        onKey?.invoke(event)
        return true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.isFromSource(InputDevice.SOURCE_JOYSTICK) ||
            event.isFromSource(InputDevice.SOURCE_GAMEPAD)
        ) {
            onMotion?.invoke(event)
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        requestFocus()
        return true
    }
}

private fun motionText(event: MotionEvent): String {
    fun axis(value: Int): String = String.format(Locale.US, "%.2f", event.getAxisValue(value))
    return "${event.device?.name ?: "device"} " +
        "X=${axis(MotionEvent.AXIS_X)} Y=${axis(MotionEvent.AXIS_Y)} " +
        "RX=${axis(MotionEvent.AXIS_RX)} RY=${axis(MotionEvent.AXIS_RY)} " +
        "LT=${axis(MotionEvent.AXIS_LTRIGGER)} RT=${axis(MotionEvent.AXIS_RTRIGGER)} " +
        "HAT=${axis(MotionEvent.AXIS_HAT_X)},${axis(MotionEvent.AXIS_HAT_Y)}"
}

@Composable
private fun BridgeScreen(
    state: SixLinkUiState,
    onReadMacs: () -> Unit,
    onPairMac: (String) -> Unit,
    onScanBridges: () -> Unit,
    onStopBridgeScan: () -> Unit,
    onStartWifiRelay: () -> Unit,
    onStopWifiRelay: () -> Unit,
    onRefreshWifiIp: () -> Unit
) {
    val context = LocalContext.current
    var macText by remember { mutableStateOf("") }
    val parsed = Ds3MacAddress.parse(macText)
    val showError = macText.isNotBlank() && parsed == null
    val displayIp = state.wifiIp ?: "<PHONE_IP>"
    val relayCommand = "python sixlink_pc_relay.py $displayIp"

    ScreenColumn {
        Text("Wireless Bridge", style = MaterialTheme.typography.headlineSmall)

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        SixLinkIcons.Wifi,
                        contentDescription = null,
                        tint = if (state.wifiRelayActive) Good else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "PC Wi-Fi Wireless Relay (Free, No Hardware)",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Text(
                    "Connect your DS3 to Windows 10/11 (DsHidMini + BthPS3) and stream 250 Hz " +
                        "SLK1 UDP packets over 5 GHz Wi-Fi straight into /dev/uhid.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Phone: $displayIp:${state.relayPort}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    )
                    Text(
                        if (state.wifiRelayActive) {
                            "${state.relayHz} Hz · ${state.relaySenderIp ?: "waiting"}"
                        } else {
                            "Stopped"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.wifiRelayActive && state.relaySenderIp != null) Good else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = if (state.wifiRelayActive) onStopWifiRelay else onStartWifiRelay,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (state.wifiRelayActive) "Stop Wi-Fi Receiver" else "Start Wi-Fi Receiver")
                    }
                    OutlinedButton(
                        onClick = {
                            onRefreshWifiIp()
                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                            clipboard.setPrimaryClip(ClipData.newPlainText("SixLink PC Relay", relayCommand))
                        }
                    ) {
                        Icon(SixLinkIcons.Copy, contentDescription = "Copy command", modifier = Modifier.size(16.dp))
                        Text(" Copy", maxLines = 1)
                    }
                }
                Text(
                    relayCommand,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Hardware ESP32 / Adapter Wireless", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Unrooted Android drops the DualShock 3's unbonded L2CAP handshake. " +
                        "Flash an original ESP32 with firmware/esp32-bridge (or use a Mayflash Magic-NS 2), " +
                        "discover its Classic BD_ADDR below, write 0xF5 over USB, then pair via BLE HOGP.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Nearby ESP32 bridges (BLE 0xFFFF beacon)", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = if (state.scanningBridges) onStopBridgeScan else onScanBridges,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (state.scanningBridges) "Stop scan" else "Scan for SixLink Bridge")
                    }
                }
                if (state.scanningBridges) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (state.bridges.isEmpty()) {
                    Text(
                        if (state.scanningBridges) "Listening for SixLink-Bridge beacons…"
                        else "No ESP32 bridge scanned yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    state.bridges.forEach { bridge ->
                        HorizontalDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(bridge.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Classic BD_ADDR: ${bridge.classicMac} · BLE: ${bridge.bleAddress} (${bridge.rssi} dBm)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { macText = bridge.classicMac },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Autofill") }
                                Button(
                                    onClick = {
                                        macText = bridge.classicMac
                                        onPairMac(bridge.classicMac)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Pair (0xF5)") }
                            }
                        }
                    }
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Paired addresses", style = MaterialTheme.typography.titleSmall)
                Text(
                    "DS3 MAC (0xF2): ${state.macInfo?.deviceMac ?: "not read"}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Host MAC (0xF5): ${state.macInfo?.hostMac ?: "not read"}",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(onClick = onReadMacs, modifier = Modifier.fillMaxWidth()) {
                    Text("Read 0xF2 / 0xF5")
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Manual host MAC (sixpair)", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = macText,
                    onValueChange = { macText = it },
                    singleLine = true,
                    isError = showError,
                    label = { Text("AA:BB:CC:DD:EE:FF") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    when {
                        showError -> "Invalid MAC. 00:00:00:00:00:00 and 02:00:00:00:00:00 are rejected."
                        parsed != null -> "Valid MAC: ${Ds3MacAddress.format(parsed)}"
                        else -> "Write is followed by an 0xF5 read-back before success is reported."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (showError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { onPairMac(macText) },
                    enabled = parsed != null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Write 0xF5 + verify read-back")
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsScreen(state: SixLinkUiState, onDiagnostics: () -> String) {
    val context = LocalContext.current
    val report = remember(state) { onDiagnostics() }

    ScreenColumn {
        Text("Diagnostics", style = MaterialTheme.typography.headlineSmall)
        Text(state.inputDeviceInfo ?: "045E:028E not present in InputManager", style = MaterialTheme.typography.bodySmall)
        Card(Modifier.fillMaxWidth()) {
            Text(
                report,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.padding(14.dp)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = {
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard.setPrimaryClip(ClipData.newPlainText("SixLink diagnostics", report))
            }) { Text("Copy") }
            OutlinedButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, report)
                }
                context.startActivity(Intent.createChooser(send, "Share SixLink diagnostics"))
            }) { Text("Share report") }
        }
    }
}

private fun shizukuPill(state: SixLinkUiState): String = when (val gamepad = state.gamepad) {
    is GamepadState.Active -> gamepad.mode.name
    is GamepadState.Failed -> "Failed"
    GamepadState.Stopped -> when (state.shizuku) {
        ShizukuAvailability.READY -> "Ready"
        ShizukuAvailability.PERMISSION_REQUIRED -> "Permission"
        ShizukuAvailability.NOT_RUNNING -> "Stopped service"
        ShizukuAvailability.NOT_INSTALLED -> "Not installed"
    }
}

private fun usbLabel(state: Ds3UsbState): String = when (state) {
    Ds3UsbState.Idle -> "USB: not connected"
    is Ds3UsbState.PermissionRequired -> "USB: connected, permission required"
    Ds3UsbState.Unsupported -> "USB: device or endpoints not supported"
    Ds3UsbState.Waking -> "USB: waking controller…"
    is Ds3UsbState.Streaming -> "USB: streaming reports from ${state.deviceName}"
    is Ds3UsbState.Failed -> "USB failed: ${state.reason}"
}

private fun gamepadLabel(state: SixLinkUiState): String = when (val gamepad = state.gamepad) {
    GamepadState.Stopped -> "Virtual pad: not started"
    is GamepadState.Active ->
        "Virtual pad: ${gamepad.mode.name}" + if (state.verified) " (confirmed)" else " (unconfirmed)"
    is GamepadState.Failed -> "Virtual pad failed: ${gamepad.reason}"
}

private fun batteryLabel(raw: Int?): String {
    if (raw == null) return "n/a"
    return when (raw) {
        0xEE -> "full"
        0xEF -> "charging"
        else -> {
            val level = (raw and 0x0F).coerceAtMost(5)
            "${level * 20}% (0x%02X)".format(raw)
        }
    }
}

private fun hatLabel(state: Ds3State): String = when {
    state.buttons.dpadUp && state.buttons.dpadRight -> "NE"
    state.buttons.dpadRight && state.buttons.dpadDown -> "SE"
    state.buttons.dpadDown && state.buttons.dpadLeft -> "SW"
    state.buttons.dpadLeft && state.buttons.dpadUp -> "NW"
    state.buttons.dpadUp -> "N"
    state.buttons.dpadRight -> "E"
    state.buttons.dpadDown -> "S"
    state.buttons.dpadLeft -> "W"
    else -> "neutral"
}
