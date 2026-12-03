package com.sixlink.core.model

import kotlin.math.abs

data class Ds3Calibration(
    val center: Int = 0x7F,
    val min: Int = 0x00,
    val max: Int = 0xFF,
    val deadzone: Float = 0.12f
) {
    /** Maps one raw axis byte to -1..1, with a symmetric deadzone around the center. */
    fun normalize(raw: Int): Float {
        val clamped = raw.coerceIn(min, max)
        val span = if (clamped >= center) max - center else center - min
        if (span <= 0) return 0f
        val value = (clamped - center).toFloat() / span.toFloat()
        return if (abs(value) < deadzone) 0f else value.coerceIn(-1f, 1f)
    }
}
