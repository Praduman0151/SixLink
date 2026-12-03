package com.sixlink.app

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.sixlink.core.model.DiscoveredBridge
import com.sixlink.core.model.SixLinkBridgeBeacon

class BridgeBleScanner(context: Context) {
    private val appContext = context.applicationContext
    private var activeScanner: BluetoothLeScanner? = null
    private var activeCallback: ScanCallback? = null

    fun requiredPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        )
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun hasPermissions(): Boolean = requiredPermissions().all { perm ->
        ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun start(
        onBridgeFound: (DiscoveredBridge) -> Unit,
        onError: (String) -> Unit
    ): Boolean {
        stop()
        if (!hasPermissions()) {
            onError("Bluetooth scan permission is required")
            return false
        }
        val adapter = appContext.getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null) {
            onError("Bluetooth adapter unavailable on this device")
            return false
        }
        if (!adapter.isEnabled) {
            onError("Enable Bluetooth to scan for SixLink ESP32 bridges")
            return false
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            onError("BLE scanner unavailable")
            return false
        }

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val mfg = result.scanRecord
                    ?.getManufacturerSpecificData(SixLinkBridgeBeacon.COMPANY_ID)
                    ?: return
                val classicMac = SixLinkBridgeBeacon.parse(mfg) ?: return
                val advertisedName = result.scanRecord?.deviceName
                    ?: runCatching { result.device.name }.getOrNull()
                    ?: SixLinkBridgeBeacon.DEFAULT_ADVERTISED_NAME
                onBridgeFound(
                    DiscoveredBridge(
                        name = advertisedName,
                        bleAddress = result.device.address ?: classicMac,
                        classicMac = classicMac,
                        rssi = result.rssi
                    )
                )
            }

            override fun onScanFailed(errorCode: Int) {
                onError("BLE scan failed (code $errorCode)")
            }
        }

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        return try {
            scanner.startScan(null, settings, callback)
            activeScanner = scanner
            activeCallback = callback
            true
        } catch (sec: SecurityException) {
            onError("Bluetooth permission rejected: ${sec.message}")
            false
        } catch (err: Exception) {
            onError("Could not start BLE scan: ${err.message}")
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        val scanner = activeScanner
        val callback = activeCallback
        activeScanner = null
        activeCallback = null
        if (scanner != null && callback != null) {
            runCatching { scanner.stopScan(callback) }
        }
    }
}
