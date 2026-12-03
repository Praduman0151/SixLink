package com.sixlink.shizuku

enum class ShizukuAvailability {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_REQUIRED,
    READY
}

/** Pure decision table so the UI can distinguish "not installed" from "denied". */
fun resolveShizukuAvailability(
    installed: Boolean,
    binderAlive: Boolean,
    versionProvider: () -> Int,
    permissionGrantedProvider: () -> Boolean
): ShizukuAvailability {
    if (!installed) return ShizukuAvailability.NOT_INSTALLED
    if (!binderAlive) return ShizukuAvailability.NOT_RUNNING
    val version = runCatching { versionProvider() }.getOrDefault(-1)
    if (version <= 0) return ShizukuAvailability.NOT_RUNNING
    val granted = runCatching { permissionGrantedProvider() }.getOrDefault(false)
    return if (granted) ShizukuAvailability.READY else ShizukuAvailability.PERMISSION_REQUIRED
}
