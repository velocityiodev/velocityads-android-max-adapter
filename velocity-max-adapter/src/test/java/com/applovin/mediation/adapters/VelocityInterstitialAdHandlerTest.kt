package com.applovin.mediation.adapters

import com.applovin.mediation.adapter.MaxAdapterError
import com.applovin.mediation.adapter.listeners.MaxInterstitialAdapterListener
import io.velocityads.sdk.models.VelocityAdsError
import io.velocityads.sdk.models.VelocityAdsErrorCode
import io.velocityads.sdk.models.VelocityFullscreenAd
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.doAnswer
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoMoreInteractions
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class VelocityInterstitialAdHandlerTest {
    private lateinit var loadListener: MaxInterstitialAdapterListener
    private lateinit var ad: VelocityFullscreenAd

    @Before
    fun setUp() {
        loadListener = mock(MaxInterstitialAdapterListener::class.java)
        ad = mock(VelocityFullscreenAd::class.java)
    }

    // ========== Listener forwarding ==========

    @Test
    fun `onAdLoaded forwards to onInterstitialAdLoaded`() {
        // Given
        val handler = VelocityInterstitialAdHandler(loadListener)

        // When
        handler.onAdLoaded(ad)

        // Then
        verify(loadListener).onInterstitialAdLoaded()
        verifyNoMoreInteractions(loadListener)
    }

    @Test
    fun `onAdFailedToLoad forwards mapped error to onInterstitialAdLoadFailed`() {
        // Given
        val handler = VelocityInterstitialAdHandler(loadListener)

        // When
        handler.onAdFailedToLoad(ad, VelocityAdsError(VelocityAdsErrorCode.NO_FILL, "no fill"))

        // Then
        val errorCaptor = ArgumentCaptor.forClass(MaxAdapterError::class.java)
        verify(loadListener).onInterstitialAdLoadFailed(errorCaptor.capture())
        assertEquals(MaxAdapterError.NO_FILL.code, errorCaptor.value.code)
        assertEquals(VelocityAdsErrorCode.NO_FILL, errorCaptor.value.mediatedNetworkErrorCode)
        assertEquals("no fill", errorCaptor.value.mediatedNetworkErrorMessage)
        verifyNoMoreInteractions(loadListener)
    }

    @Test
    fun `onAdShown forwards to onInterstitialAdDisplayed`() {
        // Given
        val handler = VelocityInterstitialAdHandler(loadListener)

        // When
        handler.onAdShown(ad)

        // Then
        verify(loadListener).onInterstitialAdDisplayed()
        verifyNoMoreInteractions(loadListener)
    }

    @Test
    fun `onAdImpression does not forward any MAX callback`() {
        // Given
        val handler = VelocityInterstitialAdHandler(loadListener)

        // When
        handler.onAdImpression(ad)

        // Then
        verifyNoMoreInteractions(loadListener)
    }

    @Test
    fun `onAdFailedToShow forwards mapped error to onInterstitialAdDisplayFailed`() {
        // Given
        val handler = VelocityInterstitialAdHandler(loadListener)

        // When
        handler.onAdFailedToShow(ad, VelocityAdsError(VelocityAdsErrorCode.AD_SPENT, "spent"))

        // Then
        val errorCaptor = ArgumentCaptor.forClass(MaxAdapterError::class.java)
        verify(loadListener).onInterstitialAdDisplayFailed(errorCaptor.capture())
        assertEquals(MaxAdapterError.INVALID_LOAD_STATE.code, errorCaptor.value.code)
        assertEquals(VelocityAdsErrorCode.AD_SPENT, errorCaptor.value.mediatedNetworkErrorCode)
        assertEquals("spent", errorCaptor.value.mediatedNetworkErrorMessage)
        verifyNoMoreInteractions(loadListener)
    }

    @Test
    fun `onAdClicked forwards to onInterstitialAdClicked`() {
        // Given
        val handler = VelocityInterstitialAdHandler(loadListener)

        // When
        handler.onAdClicked(ad)

        // Then
        verify(loadListener).onInterstitialAdClicked()
        verifyNoMoreInteractions(loadListener)
    }

    @Test
    fun `onAdDismissed forwards to onInterstitialAdHidden and invokes onDismissed exactly once`() {
        // Given
        var dismissedCount = 0
        val handler = VelocityInterstitialAdHandler(loadListener, onDismissed = { dismissedCount++ })

        // When
        handler.onAdDismissed(ad)

        // Then
        verify(loadListener).onInterstitialAdHidden()
        assertTrue(dismissedCount == 1, "onDismissed should be invoked exactly once")
    }

    // ========== Show-listener swap ==========

    @Test
    fun `attachShowListener routes display callbacks to show listener instead of load listener`() {
        // Given
        val handler = VelocityInterstitialAdHandler(loadListener)
        val showListener = mock(MaxInterstitialAdapterListener::class.java)

        // When
        handler.attachShowListener(showListener)
        handler.onAdShown(ad)
        handler.onAdClicked(ad)
        handler.onAdDismissed(ad)

        // Then
        verify(showListener).onInterstitialAdDisplayed()
        verify(showListener).onInterstitialAdClicked()
        verify(showListener).onInterstitialAdHidden()
        verify(loadListener, never()).onInterstitialAdDisplayed()
        verify(loadListener, never()).onInterstitialAdClicked()
        verify(loadListener, never()).onInterstitialAdHidden()
    }

    // ========== MAX callbacks, display report ==========

    @Test
    fun `loaded and displayed send MAX no extra info`() {
        val handler = VelocityInterstitialAdHandler(loadListener, bridge = RecordingMediationBridge())

        handler.onAdLoaded(ad)
        handler.onAdShown(ad)

        verify(loadListener).onInterstitialAdLoaded()
        verify(loadListener).onInterstitialAdDisplayed()
        verifyNoMoreInteractions(loadListener)
    }

    @Test
    fun `display is reported to the bridge before MAX's displayed callback`() {
        val bridge = RecordingMediationBridge()
        doAnswer { bridge.events += "max_displayed" }.`when`(loadListener).onInterstitialAdDisplayed()
        val handler = VelocityInterstitialAdHandler(loadListener, maxAdUnitId = "max-unit", bridge = bridge)

        handler.onAdShown(ad)

        assertEquals(listOf("reportDisplay:max-unit", "max_displayed"), bridge.events)
    }

    @Test
    fun `blank or null MAX ad unit skips the display report but still calls MAX's displayed callback`() {
        for (unit in listOf(null, "", "  ")) {
            val bridge = RecordingMediationBridge()
            val listener = mock(MaxInterstitialAdapterListener::class.java)
            val handler = VelocityInterstitialAdHandler(listener, maxAdUnitId = unit, bridge = bridge)

            handler.onAdShown(ad)

            assertTrue(bridge.events.isEmpty(), "unit=$unit events=${bridge.events}")
            verify(listener).onInterstitialAdDisplayed()
        }
    }

    @Test
    fun `MAX callbacks still fire when the real bridge fails on the ad`() {
        val handler = VelocityInterstitialAdHandler(loadListener, maxAdUnitId = "max-unit", bridge = DefaultMediationBridgeCalls)

        handler.onAdLoaded(ad)
        handler.onAdShown(ad)

        verify(loadListener).onInterstitialAdLoaded()
        verify(loadListener).onInterstitialAdDisplayed()
    }
}
