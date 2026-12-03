package com.sixlink.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sixlink.shizuku.GamepadState
import com.sixlink.shizuku.ShizukuAvailability
import com.sixlink.usb.ds3.Ds3UsbState

@Composable
fun Phase1Screen(
    state: SixLinkUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onShizukuPermission: () -> Unit,
    onUsbPermission: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("SixLink", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Phase 1: DualShock 3 over USB → virtual Xbox 360 gamepad",
            style = MaterialTheme.typography.bodyMedium
        )

        StatusCard("Shizuku", shizukuLabel(state.shizuku))
        StatusCard("DualShock 3 (USB)", usbLabel(state.usb))
        StatusCard("Virtual gamepad", gamepadLabel(state))

        val live = state.gamepad is GamepadState.Active && state.verified
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (live) "Visible to Android as 045E:028E" else "Not yet visible to Android",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    if (live) {
                        "InputManager sees the virtual pad. Games can use it now."
                    } else {
                        "Android has not registered the virtual 045E:028E device yet. " +
                            "Nothing is claimed as working until it does."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        state.message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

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
private fun StatusCard(title: String, value: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(value, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun shizukuLabel(availability: ShizukuAvailability): String = when (availability) {
    ShizukuAvailability.NOT_INSTALLED -> "Not installed"
    ShizukuAvailability.NOT_RUNNING -> "Installed, service not running"
    ShizukuAvailability.PERMISSION_REQUIRED -> "Installed, permission required"
    ShizukuAvailability.READY -> "Ready"
}

private fun usbLabel(state: Ds3UsbState): String = when (state) {
    Ds3UsbState.Idle -> "Not connected"
    is Ds3UsbState.PermissionRequired -> "Connected, USB permission required"
    Ds3UsbState.Unsupported -> "Device or endpoints not supported"
    Ds3UsbState.Waking -> "Waking controller…"
    is Ds3UsbState.Streaming -> "Streaming reports from ${state.deviceName}"
    is Ds3UsbState.Failed -> "Failed: ${state.reason}"
}

private fun gamepadLabel(state: SixLinkUiState): String = when (val gamepad = state.gamepad) {
    GamepadState.Stopped -> "Not started"
    is GamepadState.Active ->
        "Requested via ${gamepad.mode.name}" + if (state.verified) " (confirmed)" else " (unconfirmed)"
    is GamepadState.Failed -> "Failed: ${gamepad.reason}"
}
