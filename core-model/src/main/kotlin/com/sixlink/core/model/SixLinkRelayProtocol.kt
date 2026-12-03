package com.sixlink.core.model

data class RelayPacket(
    val sequence: Long,
    val flags: Byte,
    val batteryPercent: Int,
    val state: Ds3State
)

/**
 * Fixed 22-byte binary UDP relay packet ("SLK1") for PC Wi-Fi controller streaming.
 */
object SixLinkRelayProtocol {
    const val DEFAULT_PORT = 26761
    const val PACKET_SIZE = 22
    const val FLAG_HEARTBEAT: Byte = 0x01
    const val FLAG_ACTIVE_INPUT: Byte = 0x02
    const val BATTERY_UNKNOWN = 0xFF

    private val MAGIC = byteArrayOf(0x53, 0x4C, 0x4B, 0x31) // "SLK1"

    fun neutralState(): Ds3State = Ds3State(
        buttons = Ds3Buttons(),
        leftX = 0x80,
        leftY = 0x80,
        rightX = 0x80,
        rightY = 0x80,
        l2Pressure = 0,
        r2Pressure = 0,
        pressures = ByteArray(Ds3UsbLayout.PRESSURES_LENGTH),
        batteryRaw = 0,
        raw = ByteArray(Ds3UsbLayout.REPORT_LENGTH)
    )

    fun encode(
        state: Ds3State,
        sequence: Long,
        flags: Byte = FLAG_ACTIVE_INPUT,
        batteryPercent: Int = BATTERY_UNKNOWN
    ): ByteArray {
        val out = ByteArray(PACKET_SIZE)
        MAGIC.copyInto(out, 0)
        val seq = sequence and 0xFFFF_FFFFL
        out[4] = ((seq ushr 24) and 0xFF).toByte()
        out[5] = ((seq ushr 16) and 0xFF).toByte()
        out[6] = ((seq ushr 8) and 0xFF).toByte()
        out[7] = (seq and 0xFF).toByte()
        out[8] = flags

        val b = state.buttons
        var b2 = 0
        if (b.select) b2 = b2 or 0x01
        if (b.l3) b2 = b2 or 0x02
        if (b.r3) b2 = b2 or 0x04
        if (b.start) b2 = b2 or 0x08
        if (b.dpadUp) b2 = b2 or 0x10
        if (b.dpadRight) b2 = b2 or 0x20
        if (b.dpadDown) b2 = b2 or 0x40
        if (b.dpadLeft) b2 = b2 or 0x80

        var b3 = 0
        if (b.l2) b3 = b3 or 0x01
        if (b.r2) b3 = b3 or 0x02
        if (b.l1) b3 = b3 or 0x04
        if (b.r1) b3 = b3 or 0x08
        if (b.triangle) b3 = b3 or 0x10
        if (b.circle) b3 = b3 or 0x20
        if (b.cross) b3 = b3 or 0x40
        if (b.square) b3 = b3 or 0x80

        val b4 = if (b.mode) 0x01 else 0x00

        out[9] = b2.toByte()
        out[10] = b3.toByte()
        out[11] = b4.toByte()
        out[12] = state.leftX.coerceIn(0, 255).toByte()
        out[13] = state.leftY.coerceIn(0, 255).toByte()
        out[14] = state.rightX.coerceIn(0, 255).toByte()
        out[15] = state.rightY.coerceIn(0, 255).toByte()
        out[16] = state.l2Pressure.coerceIn(0, 255).toByte()
        out[17] = state.r2Pressure.coerceIn(0, 255).toByte()
        out[18] = if (batteryPercent in 0..100) batteryPercent.toByte() else BATTERY_UNKNOWN.toByte()
        // Bytes 19..21 reserved (0x00)
        return out
    }

    fun parse(bytes: ByteArray, length: Int = bytes.size): RelayPacket? {
        if (length < PACKET_SIZE || bytes.size < PACKET_SIZE) return null
        for (i in MAGIC.indices) {
            if (bytes[i] != MAGIC[i]) return null
        }

        val sequence = ((bytes[4].toLong() and 0xFFL) shl 24) or
            ((bytes[5].toLong() and 0xFFL) shl 16) or
            ((bytes[6].toLong() and 0xFFL) shl 8) or
            (bytes[7].toLong() and 0xFFL)
        val flags = bytes[8]
        val b2 = bytes[9].toInt() and 0xFF
        val b3 = bytes[10].toInt() and 0xFF
        val b4 = bytes[11].toInt() and 0xFF
        val batteryRawByte = bytes[18].toInt() and 0xFF
        val batteryPercent = if (batteryRawByte in 0..100) batteryRawByte else BATTERY_UNKNOWN
        val ds3Battery = when {
            batteryPercent == BATTERY_UNKNOWN -> 0
            batteryPercent >= 95 -> 0xEE
            else -> (batteryPercent / 20).coerceIn(1, 5)
        }

        val state = Ds3State(
            buttons = Ds3Buttons(
                select = b2 and 0x01 != 0,
                l3 = b2 and 0x02 != 0,
                r3 = b2 and 0x04 != 0,
                start = b2 and 0x08 != 0,
                dpadUp = b2 and 0x10 != 0,
                dpadRight = b2 and 0x20 != 0,
                dpadDown = b2 and 0x40 != 0,
                dpadLeft = b2 and 0x80 != 0,
                l2 = b3 and 0x01 != 0,
                r2 = b3 and 0x02 != 0,
                l1 = b3 and 0x04 != 0,
                r1 = b3 and 0x08 != 0,
                triangle = b3 and 0x10 != 0,
                circle = b3 and 0x20 != 0,
                cross = b3 and 0x40 != 0,
                square = b3 and 0x80 != 0,
                mode = b4 and 0x01 != 0
            ),
            leftX = bytes[12].toInt() and 0xFF,
            leftY = bytes[13].toInt() and 0xFF,
            rightX = bytes[14].toInt() and 0xFF,
            rightY = bytes[15].toInt() and 0xFF,
            l2Pressure = bytes[16].toInt() and 0xFF,
            r2Pressure = bytes[17].toInt() and 0xFF,
            pressures = ByteArray(Ds3UsbLayout.PRESSURES_LENGTH),
            batteryRaw = ds3Battery,
            raw = ByteArray(Ds3UsbLayout.REPORT_LENGTH)
        )
        return RelayPacket(
            sequence = sequence,
            flags = flags,
            batteryPercent = batteryPercent,
            state = state
        )
    }

    fun isNewerSequence(incoming: Long, last: Long): Boolean {
        if (last < 0L) return true
        val delta = (incoming - last) and 0xFFFF_FFFFL
        return delta in 1L..0x7FFF_FFFFL
    }
}
