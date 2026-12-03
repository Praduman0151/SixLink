package com.sixlink.usb.ds3

import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object Ds3UsbPermission {
    const val ACTION = "com.sixlink.app.USB_PERMISSION"

    /** PendingIntent the USB stack broadcasts once the user answers the permission dialog. */
    fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(ACTION).setPackage(context.packageName)
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
