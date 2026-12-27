package com.applovin.mediation.adapters

import io.velocityads.sdk.models.VelocityBannerAd
import io.velocityads.sdk.models.VelocityFullscreenAd
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

/** The default object contains every SDK failure: MAX never sees a throw. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class DefaultMediationBridgeCallsTest {
    private val banner = mock(VelocityBannerAd::class.java)
    private val fullscreen = mock(VelocityFullscreenAd::class.java)

    @Test
    fun `reportDisplay and recordPlacement do not throw`() {
        DefaultMediationBridgeCalls.reportDisplay("max-unit", banner)
        DefaultMediationBridgeCalls.reportDisplay("max-unit", fullscreen)
        DefaultMediationBridgeCalls.recordPlacement("max-unit", "placement")
    }

    @Test
    fun `a failed call logs one neutral message that names no call`() {
        ShadowLog.clear()

        val result = DefaultMediationBridgeCalls.guarded("fallback") { throw IllegalStateException("sdk call failed") }

        assertEquals("fallback", result)

        val messages = ShadowLog.getLogs().filter { it.tag == "VelocityAdsAdapter" }.map { it.msg }
        assertEquals(listOf("Velocity SDK call failed"), messages)
    }
}
