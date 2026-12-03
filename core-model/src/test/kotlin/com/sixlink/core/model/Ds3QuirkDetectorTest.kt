package com.sixlink.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class Ds3QuirkDetectorTest {

    @Test
    fun detectsGenuineSonyByVendorId() {
        assertEquals(Ds3Quirk.SONY, Ds3QuirkDetector.detect(fingerprint(0x054C, 0x0268, "Sony", "PLAYSTATION(R)3 Controller")))
    }

    @Test
    fun detectsShanWanByVendorId() {
        assertEquals(Ds3Quirk.SHANWAN, Ds3QuirkDetector.detect(fingerprint(0x20BC, 0x5500, null, null)))
    }

    @Test
    fun detectsShanWanByProductString() {
        assertEquals(
            Ds3Quirk.SHANWAN,
            Ds3QuirkDetector.detect(fingerprint(0x1234, 0x5678, "ShanWan", "PS3/PC Gamepad"))
        )
    }

    @Test
    fun detectsGasiaByVendorId() {
        assertEquals(Ds3Quirk.GASIA, Ds3QuirkDetector.detect(fingerprint(0x0E6F, 0x0101, null, null)))
    }

    @Test
    fun detectsGasiaByManufacturerString() {
        assertEquals(
            Ds3Quirk.GASIA,
            Ds3QuirkDetector.detect(fingerprint(0x1111, 0x2222, "GASIA CO., LTD.", "Gamepad"))
        )
    }

    @Test
    fun unknownVendorWithHidInterfaceIsGeneric() {
        assertEquals(Ds3Quirk.GENERIC, Ds3QuirkDetector.detect(fingerprint(0x1234, 0x5678, null, null, hid = true)))
    }

    @Test
    fun noUsableInterfaceIsUnknown() {
        assertEquals(Ds3Quirk.UNKNOWN, Ds3QuirkDetector.detect(fingerprint(0, 0, null, null, hid = false)))
    }

    private fun fingerprint(
        vendorId: Int,
        productId: Int,
        manufacturer: String?,
        product: String?,
        hid: Boolean = true
    ): UsbFingerprint = UsbFingerprint(
        vendorId = vendorId,
        productId = productId,
        manufacturer = manufacturer,
        product = product,
        serial = null,
        interfaces = if (hid) listOf(UsbInterfaceInfo(0, 3, 0, 0, emptyList())) else emptyList()
    )
}
