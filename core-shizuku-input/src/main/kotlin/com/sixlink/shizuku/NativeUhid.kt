package com.sixlink.shizuku

import android.util.Log
import java.io.File

/**
 * Loaded inside the Shizuku user service (UID 2000). The app's nativeLibraryDir
 * is tried first; /data/local/tmp is the shell-writable fallback when SELinux
 * blocks reading the app's lib directory.
 */
object NativeUhid {
    private const val TAG = "SixLinkNative"
    private const val LIBRARY_FILE = "libuhid_bridge.so"
    private const val FALLBACK_DIR = "/data/local/tmp/sixlink"

    @Volatile
    private var loaded = false

    /** Returns null on success, or a message describing both load attempts. */
    fun load(libraryPath: String): String? {
        if (loaded) return null

        val direct = runCatching { System.load(libraryPath) }.exceptionOrNull()
        if (direct == null) {
            loaded = true
            return null
        }
        Log.w(TAG, "System.load($libraryPath) failed", direct)

        val fallback = File(FALLBACK_DIR, LIBRARY_FILE)
        val copied = runCatching {
            fallback.parentFile?.mkdirs()
            File(libraryPath).copyTo(fallback, overwrite = true)
            fallback.setReadable(true, false)
            System.load(fallback.absolutePath)
        }.exceptionOrNull()

        if (copied == null) {
            loaded = true
            return null
        }
        Log.e(TAG, "Native bridge load failed", copied)
        return "${direct.message}; ${copied.message}"
    }

    external fun openUhid(): Int
    external fun openUinput(): Int
    external fun createUhid(
        fd: Int,
        descriptor: ByteArray,
        name: String,
        phys: String,
        uniq: String,
        bus: Int,
        vendor: Int,
        product: Int,
        version: Int
    ): Int
    external fun createUinput(fd: Int): Int
    external fun writeUhidReport(fd: Int, report: ByteArray): Int
    external fun writeUinputState(
        fd: Int,
        buttons: Int,
        x: Int,
        y: Int,
        z: Int,
        rx: Int,
        ry: Int,
        rz: Int,
        hat: Int
    ): Int
    external fun readEvent(fd: Int, buffer: ByteArray, timeoutMs: Int): Int
    external fun destroy(fd: Int)
}
