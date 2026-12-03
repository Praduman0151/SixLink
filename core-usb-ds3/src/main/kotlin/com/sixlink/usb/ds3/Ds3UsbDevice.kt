package com.sixlink.usb.ds3

import android.hardware.usb.UsbDevice
import com.sixlink.core.model.UsbEndpointInfo
import com.sixlink.core.model.UsbFingerprint
import com.sixlink.core.model.UsbInterfaceInfo

object Ds3UsbDevice {
    const val VENDOR_ID = 0x054C
    const val PRODUCT_ID = 0x0268

    fun looksLikeDs3(device: UsbDevice): Boolean =
        device.vendorId == VENDOR_ID && device.productId == PRODUCT_ID

    fun fingerprint(device: UsbDevice): UsbFingerprint {
        val interfaces = (0 until device.interfaceCount).map { index ->
            val usbInterface = device.getInterface(index)
            val endpoints = (0 until usbInterface.endpointCount).map { endpointIndex ->
                val endpoint = usbInterface.getEndpoint(endpointIndex)
                UsbEndpointInfo(
                    address = endpoint.address,
                    type = endpoint.type,
                    direction = endpoint.direction,
                    maxPacketSize = endpoint.maxPacketSize,
                    interval = endpoint.interval
                )
            }
            UsbInterfaceInfo(
                id = usbInterface.id,
                interfaceClass = usbInterface.interfaceClass,
                interfaceSubclass = usbInterface.interfaceSubclass,
                interfaceProtocol = usbInterface.interfaceProtocol,
                endpoints = endpoints
            )
        }

        return UsbFingerprint(
            vendorId = device.vendorId,
            productId = device.productId,
            manufacturer = device.manufacturerName,
            product = device.productName,
            serial = device.serialNumber,
            interfaces = interfaces
        )
    }
}
