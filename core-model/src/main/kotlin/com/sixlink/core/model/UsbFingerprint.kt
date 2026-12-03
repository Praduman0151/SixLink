package com.sixlink.core.model

data class UsbEndpointInfo(
    val address: Int,
    val type: Int,
    val direction: Int,
    val maxPacketSize: Int,
    val interval: Int
) {
    companion object {
        const val DIR_IN = 0x80
        const val DIR_OUT = 0x00
        const val TYPE_BULK = 2
        const val TYPE_INTERRUPT = 3
    }
}

data class UsbInterfaceInfo(
    val id: Int,
    val interfaceClass: Int,
    val interfaceSubclass: Int,
    val interfaceProtocol: Int,
    val endpoints: List<UsbEndpointInfo>
)

data class UsbFingerprint(
    val vendorId: Int,
    val productId: Int,
    val manufacturer: String?,
    val product: String?,
    val serial: String?,
    val interfaces: List<UsbInterfaceInfo>
)
