package com.sixlink.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        runCatching { Shizuku.addRequestPermissionResultListener(permissionListener) }

        val filter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            addAction(Ds3UsbPermission.ACTION)
        }
        ContextCompat.registerReceiver(this, usbReceiver, filter, ContextCompat.RECEIVER_EXPORTED)

        setContent {
            MaterialTheme {
                val state by viewModel.ui.collectAsStateWithLifecycle()
                Phase1Screen(
                    state = state,
                    onStart = viewModel::start,
                    onStop = viewModel::stop,
                    onShizukuPermission = viewModel::requestShizukuPermission,
                    onUsbPermission = viewModel::requestUsbPermission
                )
            }
        }

        viewModel.onUsbChanged()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(usbReceiver) }
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionListener) }
        super.onDestroy()
    }
}
