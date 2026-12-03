package com.sixlink.core.model

/**
 * Standard USB HID gamepad report descriptor for the Xbox 360 identity
 * (VID 0x045E / PID 0x028E, USB bus) so Android applies
 * Vendor_045e_Product_028e.kl.
 *
 * Axis order matches that key layout: X, Y, Z (L2), Rx, Ry, Rz (R2).
 */
object Xbox360HidDescriptor {
    const val VENDOR_ID = 0x045E
    const val PRODUCT_ID = 0x028E
    const val BUS_USB = 0x03
    const val REPORT_ID = 0x01
    const val REPORT_LENGTH = 14

    val bytes: ByteArray = byteArrayOf(
        0x05, 0x01,             // Usage Page (Generic Desktop)
        0x09, 0x05,             // Usage (Game Pad)
        0xA1.toByte(), 0x01,    // Collection (Application)
        0x85.toByte(), 0x01,    //   Report ID (1)
        0x09, 0x01,             //   Usage (Pointer)
        0xA1.toByte(), 0x00,    //   Collection (Physical)
        0x09, 0x30,             //     Usage (X)
        0x09, 0x31,             //     Usage (Y)
        0x16, 0x00, 0x80.toByte(), //     Logical Minimum (-32768)
        0x26, 0xFF.toByte(), 0x7F, //     Logical Maximum (32767)
        0x75, 0x10,             //     Report Size (16)
        0x95.toByte(), 0x02,             //     Report Count (2)
        0x81.toByte(), 0x02,    //     Input (Data,Var,Abs)
        0x09, 0x32,             //     Usage (Z) - L2 trigger
        0x15, 0x00,             //     Logical Minimum (0)
        0x26, 0xFF.toByte(), 0x00, //     Logical Maximum (255)
        0x75, 0x08,             //     Report Size (8)
        0x95.toByte(), 0x01,             //     Report Count (1)
        0x81.toByte(), 0x02,    //     Input (Data,Var,Abs)
        0x09, 0x33,             //     Usage (Rx)
        0x09, 0x34,             //     Usage (Ry)
        0x16, 0x00, 0x80.toByte(), //     Logical Minimum (-32768)
        0x26, 0xFF.toByte(), 0x7F, //     Logical Maximum (32767)
        0x75, 0x10,             //     Report Size (16)
        0x95.toByte(), 0x02,             //     Report Count (2)
        0x81.toByte(), 0x02,    //     Input (Data,Var,Abs)
        0x09, 0x35,             //     Usage (Rz) - R2 trigger
        0x15, 0x00,             //     Logical Minimum (0)
        0x26, 0xFF.toByte(), 0x00, //     Logical Maximum (255)
        0x75, 0x08,             //     Report Size (8)
        0x95.toByte(), 0x01,             //     Report Count (1)
        0x81.toByte(), 0x02,    //     Input (Data,Var,Abs)
        0x09, 0x39,             //     Usage (Hat switch) - D-pad
        0x15, 0x00,             //     Logical Minimum (0)
        0x25, 0x07,             //     Logical Maximum (7)
        0x35, 0x00,             //     Physical Minimum (0)
        0x46, 0x3B, 0x01,       //     Physical Maximum (315)
        0x65, 0x14,             //     Unit (English rotation)
        0x75, 0x04,             //     Report Size (4)
        0x95.toByte(), 0x01,             //     Report Count (1)
        0x81.toByte(), 0x42,    //     Input (Data,Var,Abs,Null)
        0x65, 0x00,             //     Unit (None)
        0x75, 0x04,             //     Report Size (4)
        0x95.toByte(), 0x01,             //     Report Count (1)
        0x81.toByte(), 0x03,    //     Input (Const,Var,Abs)
        0x05, 0x09,             //     Usage Page (Button)
        0x19, 0x01,             //     Usage Minimum (Button 1)
        0x29, 0x10,             //     Usage Maximum (Button 16)
        0x15, 0x00,             //     Logical Minimum (0)
        0x25, 0x01,             //     Logical Maximum (1)
        0x75, 0x01,             //     Report Size (1)
        0x95.toByte(), 0x10,             //     Report Count (16)
        0x81.toByte(), 0x02,    //     Input (Data,Var,Abs)
        0xC0.toByte(),          //   End Collection (Physical)
        0xC0.toByte()           // End Collection (Application)
    )
}
