package com.sixlink.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sixlink.shizuku.ShizukuInputManager
import com.sixlink.usb.ds3.Ds3UsbPermission
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {
    private val viewModel: SixLinkViewModel by viewModels()

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            viewModel.onUsbChanged()
        }
    }

    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
            if (requestCode == ShizukuInputManager.PERMISSION_REQUEST_CODE) {
                viewModel.onShizukuPermissionResult()
            }
        }

    private val blePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.all { it } || viewModel.hasBlePermissions()) {
            viewModel.startBridgeScan()
        } else {
            viewModel.onBlePermissionDenied()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        runCatching { Shizuku.addRequestPermissionResultListener(permissionListener) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_REQUEST_CODE)
        }

        val filter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            addAction(Ds3UsbPermission.ACTION)
        }
        ContextCompat.registerReceiver(this, usbReceiver, filter, ContextCompat.RECEIVER_EXPORTED)

        setContent {
            val state by viewModel.ui.collectAsStateWithLifecycle()
            SixLinkApp(
                state = state,
                onStart = viewModel::start,
                onStop = viewModel::stop,
                onShizukuPermission = viewModel::requestShizukuPermission,
                onUsbPermission = viewModel::requestUsbPermission,
                onPulse = viewModel::runSyntheticPulse,
                onDeadzone = viewModel::setDeadzone,
                onTriggerCurve = viewModel::setTriggerCurve,
                onReadMacs = viewModel::readMacs,
                onPairMac = viewModel::pairHostMac,
                onScanBridges = {
                    if (viewModel.hasBlePermissions()) {
                        viewModel.startBridgeScan()
                    } else {
                        blePermissionLauncher.launch(viewModel.requiredBlePermissions())
                    }
                },
                onStopBridgeScan = viewModel::stopBridgeScan,
                onStartWifiRelay = viewModel::startWifiRelay,
                onStopWifiRelay = viewModel::stopWifiRelay,
                onRefreshWifiIp = viewModel::refreshWifiIp,
                onDiagnostics = viewModel::diagnosticReport
            )
        }

        viewModel.onUsbChanged()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(usbReceiver) }
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionListener) }
        super.onDestroy()
    }

    private companion object {
        const val NOTIFICATION_REQUEST_CODE = 4102
    }
}
