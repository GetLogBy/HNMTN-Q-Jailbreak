package com.getlogby.hnmtnq

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceGuardTest {

    private val fingerprint =
        "HONOR/X70/HNMTN-Q:16/HONORMTN-AN00/10DLDLD175C00E157:user/release-keys"
    private val display = "X70 10.0.0.175(C00E157R103P1)"
    private val kernel = "6.1.157-android14-11-g19a495a97bff"

    @Test
    fun acceptsTargetDevice() {
        val r = DeviceGuard.check(
            device = "HNMTN-Q",
            fingerprint = fingerprint,
            display = display,
            kernel = kernel,
            sdk = 36,
        )
        assertTrue(r.ok)
        assertTrue(r.reasons.isEmpty())
    }

    @Test
    fun rejectsOtherKernel() {
        val r = DeviceGuard.check(
            device = "HNMTN-Q",
            fingerprint = fingerprint,
            display = display,
            kernel = "6.1.157-android14-11-gdeadbeef",
            sdk = 36,
        )
        assertFalse(r.ok)
        assertTrue(r.reasons.any { it.contains("内核") })
    }

    @Test
    fun rejectsOtherDevice() {
        val r = DeviceGuard.check(
            device = "OTHER",
            fingerprint = "HONOR/OTHER/OTHER:16/OTHER/1:user/release-keys",
            display = display,
            kernel = kernel,
            sdk = 36,
        )
        assertFalse(r.ok)
        assertTrue(r.reasons.any { it.contains("设备代号") })
    }
}
