package com.sixlink.core.model

/**
 * Clone vendors reuse the DS3 protocol but differ in how they wake and in
 * whether output reports go to EP0 or the interrupt OUT endpoint. These IDs are
 * heuristics; strings are checked first because clones frequently re-badge.
 */
object Ds3QuirkDetector {
    private const val SONY_VENDOR_ID = 0x054C
    private const val SHANWAN_VENDOR_ID = 0x20BC
    private const val GASIA_VENDOR_ID = 0x0E6F
    private const val HID_CLASS = 3

    fun detect(fingerprint: UsbFingerprint): Ds3Quirk {
        if (fingerprint.vendorId == SONY_VENDOR_ID) return Ds3Quirk.SONY

        val text = listOfNotNull(fingerprint.manufacturer, fingerprint.product)
            .joinToString(" ")
            .lowercase()

        if (fingerprint.vendorId == SHANWAN_VENDOR_ID || "shanwan" in text) return Ds3Quirk.SHANWAN
        if (fingerprint.vendorId == GASIA_VENDOR_ID || "gasia" in text) return Ds3Quirk.GASIA
        if (fingerprint.interfaces.any { it.interfaceClass == HID_CLASS }) return Ds3Quirk.GENERIC
        return Ds3Quirk.UNKNOWN
    }
}
