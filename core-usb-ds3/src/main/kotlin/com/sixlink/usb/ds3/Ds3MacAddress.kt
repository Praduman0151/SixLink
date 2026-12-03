package com.sixlink.usb.ds3

/** Parses and formats the 6-byte Bluetooth addresses used by the sixpair F5 feature. */
object Ds3MacAddress {

    fun parse(text: String): ByteArray? {
        val parts = text.trim().split(':', '-')
        if (parts.size != 6) return null
        val bytes = ByteArray(6)
        for (index in 0 until 6) {
            val part = parts[index]
            if (part.length != 2) return null
            bytes[index] = part.toIntOrNull(16)?.toByte() ?: return null
        }
        if (bytes.all { it == 0.toByte() }) return null
        if (bytes.contentEquals(byteArrayOf(0x02, 0, 0, 0, 0, 0))) return null
        return bytes
    }

    fun format(bytes: ByteArray): String =
        bytes.joinToString(":") { "%02X".format(it.toInt() and 0xFF) }
}
