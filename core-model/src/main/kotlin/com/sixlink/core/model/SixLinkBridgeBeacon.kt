package com.sixlink.core.model

/**
 * Parses the 6-byte classic BD_ADDR that the ESP32 bridge puts in its BLE
 * manufacturer-specific data (company ID 0xFFFF). The address is the ESP32's
 * own Bluetooth Classic address, i.e. the one the DualShock 3 must be told in 0xF5.
 */
object SixLinkBridgeBeacon {
    const val COMPANY_ID = 0xFFFF
    const val DEFAULT_ADVERTISED_NAME = "SixLink-Bridge"

    fun parse(manufacturerData: ByteArray): String? {
        if (manufacturerData.size != 6) return null
        if (manufacturerData.all { it == 0.toByte() }) return null
        if (manufacturerData.contentEquals(byteArrayOf(0x02, 0, 0, 0, 0, 0))) return null
        return manufacturerData.joinToString(":") { "%02X".format(it.toInt() and 0xFF) }
    }
}
