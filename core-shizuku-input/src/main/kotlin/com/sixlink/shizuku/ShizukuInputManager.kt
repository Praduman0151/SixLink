package com.sixlink.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log
import rikka.shizuku.Shizuku

/**
 * Owns the Shizuku user-service binding. Shizuku runs [SixLinkUserService] in its
 * own shell-UID process, which is the only place /dev/uhid may be writable.
 */
class ShizukuInputManager(private val context: Context) {

    @Volatile
    private var client: InputServiceClient? = null

    private val args = Shizuku.UserServiceArgs(
        ComponentName(context.packageName, SixLinkUserService::class.java.name)
    ).daemon(false)
        .processNameSuffix("sixlink-input")
        .debuggable(false)
        .version(1)
        .tag("sixlink-input-v1")

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Log.i(TAG, "user service connected")
            client = service?.let { InputServiceClient(it) }
            onConnected?.invoke(client)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.w(TAG, "user service disconnected")
            client = null
            onConnected?.invoke(null)
        }
    }

    var onConnected: ((InputService?) -> Unit)? = null

    fun availability(): ShizukuAvailability = resolveShizukuAvailability(
        installed = isShizukuInstalled(),
        binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false),
        versionProvider = { Shizuku.getVersion() },
        permissionGrantedProvider = {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }
    )

    fun ensurePermission(): Boolean {
        if (availability() != ShizukuAvailability.PERMISSION_REQUIRED) return true
        return runCatching {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun connect() {
        if (client?.isAlive() == true) return
        if (availability() != ShizukuAvailability.READY) return
        runCatching { Shizuku.bindUserService(args, connection) }
            .onFailure { Log.w(TAG, "bindUserService failed", it) }
    }

    fun currentService(): InputService? = client?.takeIf { it.isAlive() }

    fun disconnect() {
        client?.stop()
        client = null
        runCatching { Shizuku.unbindUserService(args, connection, true) }
    }

    private fun isShizukuInstalled(): Boolean =
        runCatching { context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0) != null }
            .getOrDefault(false)

    companion object {
        private const val TAG = "ShizukuInputManager"
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val PERMISSION_REQUEST_CODE = 4101
    }
}
