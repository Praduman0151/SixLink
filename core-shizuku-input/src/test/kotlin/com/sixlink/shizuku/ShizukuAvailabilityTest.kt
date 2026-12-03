package com.sixlink.shizuku

import org.junit.Assert.assertEquals
import org.junit.Test

class ShizukuAvailabilityTest {

    @Test
    fun missingShizukuIsNotInstalled() {
        assertEquals(
            ShizukuAvailability.NOT_INSTALLED,
            resolveShizukuAvailability(false, false, { 13 }, { true })
        )
    }

    @Test
    fun deadBinderIsNotRunning() {
        assertEquals(
            ShizukuAvailability.NOT_RUNNING,
            resolveShizukuAvailability(true, false, { 13 }, { true })
        )
    }

    @Test
    fun unreadableVersionIsNotRunning() {
        assertEquals(
            ShizukuAvailability.NOT_RUNNING,
            resolveShizukuAvailability(true, true, { throw IllegalStateException("no binder") }, { true })
        )
        assertEquals(
            ShizukuAvailability.NOT_RUNNING,
            resolveShizukuAvailability(true, true, { 0 }, { true })
        )
    }

    @Test
    fun ungrantedPermissionIsPermissionRequired() {
        assertEquals(
            ShizukuAvailability.PERMISSION_REQUIRED,
            resolveShizukuAvailability(true, true, { 13 }, { false })
        )
    }

    @Test
    fun livingBinderWithPermissionIsReady() {
        assertEquals(
            ShizukuAvailability.READY,
            resolveShizukuAvailability(true, true, { 13 }, { true })
        )
    }
}
