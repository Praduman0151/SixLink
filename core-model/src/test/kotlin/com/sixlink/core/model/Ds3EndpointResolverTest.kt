package com.sixlink.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Ds3EndpointResolverTest {

    @Test
    fun resolvesInterruptInAndOutEndpoints() {
        val plan = Ds3EndpointResolver.resolve(
            fingerprint(
                UsbInterfaceInfo(
                    0, 3, 0, 0,
                    listOf(
                        endpoint(0x81, UsbEndpointInfo.TYPE_INTERRUPT, UsbEndpointInfo.DIR_IN),
                        endpoint(0x02, UsbEndpointInfo.TYPE_INTERRUPT, UsbEndpointInfo.DIR_OUT)
                    )
                )
            )
        )

        assertNotNull(plan)
        assertEquals(0x81, plan!!.inEndpoint.address)
        assertEquals(0x02, plan.outEndpoint!!.address)
        assertFalse(plan.controlFallback)
    }

    @Test
    fun inOnlyDeviceUsesControlFallbackForOutput() {
        val plan = Ds3EndpointResolver.resolve(
            fingerprint(
                UsbInterfaceInfo(
                    0, 3, 0, 0,
                    listOf(endpoint(0x81, UsbEndpointInfo.TYPE_INTERRUPT, UsbEndpointInfo.DIR_IN))
                )
            )
        )

        assertNotNull(plan)
        assertNull(plan!!.outEndpoint)
        assertTrue(plan.controlFallback)
    }

    @Test
    fun bulkEndpointsAreAccepted() {
        val plan = Ds3EndpointResolver.resolve(
            fingerprint(
                UsbInterfaceInfo(
                    0, 3, 0, 0,
                    listOf(
                        endpoint(0x82, UsbEndpointInfo.TYPE_BULK, UsbEndpointInfo.DIR_IN),
                        endpoint(0x03, UsbEndpointInfo.TYPE_BULK, UsbEndpointInfo.DIR_OUT)
                    )
                )
            )
        )

        assertNotNull(plan)
        assertEquals(0x82, plan!!.inEndpoint.address)
        assertEquals(0x03, plan.outEndpoint!!.address)
    }

    @Test
    fun prefersInterruptOverBulk() {
        val plan = Ds3EndpointResolver.resolve(
            fingerprint(
                UsbInterfaceInfo(
                    0, 3, 0, 0,
                    listOf(
                        endpoint(0x82, UsbEndpointInfo.TYPE_BULK, UsbEndpointInfo.DIR_IN),
                        endpoint(0x81, UsbEndpointInfo.TYPE_INTERRUPT, UsbEndpointInfo.DIR_IN),
                        endpoint(0x02, UsbEndpointInfo.TYPE_INTERRUPT, UsbEndpointInfo.DIR_OUT)
                    )
                )
            )
        )

        assertEquals(0x81, plan!!.inEndpoint.address)
    }

    @Test
    fun nonHidInterfaceHasNoPlan() {
        val plan = Ds3EndpointResolver.resolve(
            fingerprint(
                UsbInterfaceInfo(
                    0, 8, 6, 80,
                    listOf(endpoint(0x81, UsbEndpointInfo.TYPE_BULK, UsbEndpointInfo.DIR_IN))
                )
            )
        )

        assertNull(plan)
    }

    @Test
    fun hidInterfaceWithoutInputEndpointHasNoPlan() {
        val plan = Ds3EndpointResolver.resolve(
            fingerprint(
                UsbInterfaceInfo(
                    0, 3, 0, 0,
                    listOf(endpoint(0x02, UsbEndpointInfo.TYPE_INTERRUPT, UsbEndpointInfo.DIR_OUT))
                )
            )
        )

        assertNull(plan)
    }

    private fun endpoint(address: Int, type: Int, direction: Int) =
        UsbEndpointInfo(address, type, direction, 64, 1)

    private fun fingerprint(vararg interfaces: UsbInterfaceInfo) = UsbFingerprint(
        vendorId = 0x054C,
        productId = 0x0268,
        manufacturer = null,
        product = null,
        serial = null,
        interfaces = interfaces.toList()
    )
}
