package com.sixlink.shizuku

import com.sixlink.core.model.Ds3Buttons
import com.sixlink.core.model.Ds3State
import com.sixlink.core.model.Xbox360HidDescriptor
import com.sixlink.core.model.Xbox360ReportDecoder
import com.sixlink.core.model.Xbox360ReportEncoder
import com.sixlink.core.model.Xbox360State
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UhidControllerTest {

    private class FakeService(
        var uhidResult: Int = 0,
        var uinputResult: Int = 0
    ) : InputService {
        var startUhidCalls = 0
        var startUinputCalls = 0
        var lastLibraryPath: String? = null
        var descriptor: ByteArray? = null
        val reports = mutableListOf<ByteArray>()
        var uinputState: Xbox360State? = null
        var stopped = false

        override fun startUhid(descriptor: ByteArray, libraryPath: String): Int {
            startUhidCalls++
            this.descriptor = descriptor
            lastLibraryPath = libraryPath
            return uhidResult
        }

        override fun sendUhidReport(report: ByteArray): Int {
            reports += report
            return 0
        }

        override fun startUinput(libraryPath: String): Int {
            startUinputCalls++
            lastLibraryPath = libraryPath
            return uinputResult
        }

        override fun sendUinputState(
            buttons: Int,
            x: Int,
            y: Int,
            z: Int,
            rx: Int,
            ry: Int,
            rz: Int,
            hat: Int
        ): Int {
            uinputState = Xbox360State(x, y, rx, ry, z, rz, hat, buttons)
            return 0
        }

        override fun stop() {
            stopped = true
        }
    }

    private fun state(
        buttons: Ds3Buttons = Ds3Buttons(),
        leftX: Int = 0x7F,
        leftY: Int = 0x7F,
        rightX: Int = 0x7F,
        rightY: Int = 0x7F,
        l2: Int = 0,
        r2: Int = 0
    ) = Ds3State(
        buttons = buttons,
        leftX = leftX,
        leftY = leftY,
        rightX = rightX,
        rightY = rightY,
        l2Pressure = l2,
        r2Pressure = r2,
        pressures = ByteArray(12),
        batteryRaw = 0,
        raw = ByteArray(49)
    )

    @Test
    fun prefersUhidAndSendsTheStandardDescriptor() {
        val service = FakeService(uhidResult = 0, uinputResult = 0)
        val controller = UhidController(service)

        val result = controller.start("/data/app/lib/libuhid_bridge.so")

        assertTrue(result is GamepadState.Active && result.mode == GamepadMode.UHID)
        assertEquals(1, service.startUhidCalls)
        assertEquals(0, service.startUinputCalls)
        assertArrayEquals(Xbox360HidDescriptor.bytes, service.descriptor)
        assertEquals("/data/app/lib/libuhid_bridge.so", service.lastLibraryPath)
    }

    @Test
    fun fallsBackToUinputWhenUhidIsDenied() {
        val service = FakeService(uhidResult = -13, uinputResult = 0)
        val controller = UhidController(service)

        val result = controller.start("/data/app/lib/libuhid_bridge.so")

        assertTrue(result is GamepadState.Active && result.mode == GamepadMode.UINPUT)
        assertEquals(1, service.startUhidCalls)
        assertEquals(1, service.startUinputCalls)
    }

    @Test
    fun reportsFailureWhenBothPathsFail() {
        val service = FakeService(uhidResult = -13, uinputResult = -1)
        val controller = UhidController(service)

        val result = controller.start("/lib")

        assertTrue(result is GamepadState.Failed)
        assertTrue((result as GamepadState.Failed).reason.contains("-13"))
        assertTrue(result.reason.contains("-1"))
    }

    @Test
    fun sendsThePackedHidReportOverUhid() {
        val service = FakeService()
        val controller = UhidController(service)
        controller.start("/lib")

        assertTrue(controller.send(state(buttons = Ds3Buttons(cross = true))))

        val report = service.reports.single()
        assertEquals(14, report.size)
        assertEquals(0x01, report[0].toInt())
        assertEquals(0x01, report[12].toInt())
    }

    @Test
    fun sendsDecodedStateOverUinput() {
        val service = FakeService(uhidResult = -13, uinputResult = 0)
        val controller = UhidController(service)
        controller.start("/lib")

        assertTrue(
            controller.send(
                state(buttons = Ds3Buttons(cross = true), leftX = 0x00, l2 = 0xAA)
            )
        )

        val sent = service.uinputState!!
        assertEquals(0x01, sent.buttons and 0x01)
        assertEquals(0, sent.leftX)
        assertEquals(0xAA, sent.l2)
        assertEquals(8, sent.hat)
    }

    @Test
    fun stopReleasesTheRemoteDeviceAndResetsState() {
        val service = FakeService()
        val controller = UhidController(service)
        controller.start("/lib")

        controller.stop()

        assertTrue(service.stopped)
        assertTrue(controller.state.value is GamepadState.Stopped)
    }

    @Test
    fun decodedReportMatchesTheEncoderLayout() {
        val report = Xbox360ReportEncoder.encode(state(l2 = 0x11))

        assertEquals(0x11, Xbox360ReportDecoder.decode(report)!!.l2)
    }
}
