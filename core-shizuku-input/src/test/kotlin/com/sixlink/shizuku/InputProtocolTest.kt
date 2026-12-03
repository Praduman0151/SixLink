package com.sixlink.shizuku

import org.junit.Assert.assertEquals
import org.junit.Test

class InputProtocolTest {

    @Test
    fun transactionCodesAreStableAndUnique() {
        val codes = listOf(
            InputProtocol.TRANSACTION_START_UHID,
            InputProtocol.TRANSACTION_SEND_UHID_REPORT,
            InputProtocol.TRANSACTION_START_UINPUT,
            InputProtocol.TRANSACTION_SEND_UINPUT_STATE,
            InputProtocol.TRANSACTION_STOP
        )

        assertEquals(codes.size, codes.toSet().size)
        assertEquals(1, InputProtocol.TRANSACTION_START_UHID)
        assertEquals(2, InputProtocol.TRANSACTION_SEND_UHID_REPORT)
        assertEquals(3, InputProtocol.TRANSACTION_START_UINPUT)
        assertEquals(4, InputProtocol.TRANSACTION_SEND_UINPUT_STATE)
        assertEquals(5, InputProtocol.TRANSACTION_STOP)
        assertEquals("com.sixlink.shizuku.IInputService", InputProtocol.DESCRIPTOR)
    }
}
