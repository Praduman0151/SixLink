package com.sixlink.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class BridgeDiscoveryListTest {

    @Test
    fun `upserts by bleAddress and sorts strongest signal first`() {
        val far = DiscoveredBridge(
            name = "SixLink-Bridge",
            bleAddress = "11:22:33:44:55:66",
            classicMac = "A4:CF:12:34:56:78",
            rssi = -78
        )
        val near = DiscoveredBridge(
            name = "SixLink-Bridge",
            bleAddress = "AA:BB:CC:DD:EE:FF",
            classicMac = "24:6F:28:11:22:33",
            rssi = -48
        )
        val updatedFar = far.copy(rssi = -41)

        val first = BridgeDiscoveryList.upsert(emptyList(), far)
        val second = BridgeDiscoveryList.upsert(first, near)
        assertEquals(listOf(near, far), second)

        val third = BridgeDiscoveryList.upsert(second, updatedFar)
        assertEquals(listOf(updatedFar, near), third)
    }
}
