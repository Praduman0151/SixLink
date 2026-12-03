package com.sixlink.core.model

data class EndpointPlan(
    val inEndpoint: UsbEndpointInfo,
    val outEndpoint: UsbEndpointInfo?,
    val controlFallback: Boolean
)

object Ds3EndpointResolver {
    private const val HID_CLASS = 3
    private const val DIR_IN = 0x80

    /**
     * DS3 clones do not always expose the same endpoints. The interrupt pipe is
     * preferred; a control-only output path is legal, so it is recorded rather
     * than treated as a failure. No IN endpoint means no reports at all.
     */
    fun resolve(device: UsbFingerprint): EndpointPlan? {
        val endpoints = device.interfaces
            .filter { it.interfaceClass == HID_CLASS }
            .flatMap { it.endpoints }

        val inEndpoint = endpoints.firstOrNull { it.isIn() && it.type == UsbEndpointInfo.TYPE_INTERRUPT }
            ?: endpoints.firstOrNull { it.isIn() && it.type == UsbEndpointInfo.TYPE_BULK }
            ?: return null

        val outEndpoint = endpoints.firstOrNull { !it.isIn() && it.type == UsbEndpointInfo.TYPE_INTERRUPT }
            ?: endpoints.firstOrNull { !it.isIn() && it.type == UsbEndpointInfo.TYPE_BULK }

        return EndpointPlan(
            inEndpoint = inEndpoint,
            outEndpoint = outEndpoint,
            controlFallback = outEndpoint == null
        )
    }

    private fun UsbEndpointInfo.isIn(): Boolean = (address and DIR_IN) != 0
}
