package com.sixlink.core.model

data class DiscoveredBridge(
    val name: String,
    val bleAddress: String,
    val classicMac: String,
    val rssi: Int
)

/** Maintains a deduplicated list of nearby ESP32 bridges ordered by signal strength. */
object BridgeDiscoveryList {

    fun upsert(existing: List<DiscoveredBridge>, candidate: DiscoveredBridge): List<DiscoveredBridge> {
        val byBle = existing.associateByTo(LinkedHashMap()) { it.bleAddress }
        byBle[candidate.bleAddress] = candidate
        return byBle.values.sortedByDescending { it.rssi }
    }
}
