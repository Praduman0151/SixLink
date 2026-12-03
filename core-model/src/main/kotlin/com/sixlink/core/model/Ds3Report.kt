package com.sixlink.core.model

data class Ds3Buttons(
    val select: Boolean = false,
    val start: Boolean = false,
    val mode: Boolean = false,
    val l1: Boolean = false,
    val r1: Boolean = false,
    val l2: Boolean = false,
    val r2: Boolean = false,
    val l3: Boolean = false,
    val r3: Boolean = false,
    val cross: Boolean = false,
    val circle: Boolean = false,
    val square: Boolean = false,
    val triangle: Boolean = false,
    val dpadUp: Boolean = false,
    val dpadDown: Boolean = false,
    val dpadLeft: Boolean = false,
    val dpadRight: Boolean = false
)

data class Ds3State(
    val buttons: Ds3Buttons,
    val leftX: Int,
    val leftY: Int,
    val rightX: Int,
    val rightY: Int,
    val l2Pressure: Int,
    val r2Pressure: Int,
    val pressures: ByteArray,
    val batteryRaw: Int,
    val raw: ByteArray
)
