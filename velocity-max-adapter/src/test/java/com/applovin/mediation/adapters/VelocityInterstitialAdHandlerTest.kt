package com.applovin.mediation.adapters

import com.applovin.mediation.adapter.MaxAdapterError
import com.applovin.mediation.adapter.listeners.MaxInterstitialAdapterListener
import io.velocityads.sdk.models.VelocityAdsError
import io.velocityads.sdk.models.VelocityAdsErrorCode
import io.velocityads.sdk.models.VelocityFullscreenAd
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoMoreInteractions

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

    // ========== Terminal callbacks (VLC-3485) ==========

    @Test
    fun `normal show forwards displayed, click, then hidden and finishes once`() {
        // Given
        var finishedCount = 0
        val handler = VelocityInterstitialAdHandler(loadListener, onFinished = { finishedCount++ })
        val showListener = mock(MaxInterstitialAdapterListener::class.java)
        handler.onAdLoaded(ad)
        handler.attachShowListener(showListener)

        // When
        handler.onAdShown(ad)
        handler.onAdImpression(ad)
        handler.onAdClicked(ad)
        handler.onAdDismissed(ad)

        // Then
        val order = inOrder(showListener)
        order.verify(showListener).onInterstitialAdDisplayed()
        order.verify(showListener).onInterstitialAdClicked()
        order.verify(showListener).onInterstitialAdHidden()
        verifyNoMoreInteractions(showListener)
        assertEquals(1, finishedCount)
        assertEquals(FullscreenAdState.TERMINATED, handler.state)
    }

    @Test
    fun `failed show forwards exactly one displayFailed and drops the later dismiss`() {
        // Given — the SDK reports a show failure, then its guaranteed dismiss
        var finishedCount = 0
        val handler = VelocityInterstitialAdHandler(loadListener, onFinished = { finishedCount++ })
        val showListener = mock(MaxInterstitialAdapterListener::class.java)
        handler.onAdLoaded(ad)
        handler.attachShowListener(showListener)

        // When
        handler.onAdFailedToShow(ad, VelocityAdsError(VelocityAdsErrorCode.INTERNAL_ERROR, "boom"))
        handler.onAdDismissed(ad)

        // Then
        val errorCaptor = ArgumentCaptor.forClass(MaxAdapterError::class.java)
        verify(showListener, times(1)).onInterstitialAdDisplayFailed(errorCaptor.capture())
        assertEquals(MaxAdapterError.INTERNAL_ERROR.code, errorCaptor.value.code)
        verify(showListener, never()).onInterstitialAdHidden()
        verifyNoMoreInteractions(showListener)
        assertEquals(1, finishedCount, "onFinished should run once, on the failure")
    }

    @Test
    fun `dismiss without shown forwards one displayFailed instead of hidden`() {
        // Given — the host closed the ad before the SDK reported shown
        var finishedCount = 0
        val handler = VelocityInterstitialAdHandler(loadListener, onFinished = { finishedCount++ })
        val showListener = mock(MaxInterstitialAdapterListener::class.java)
        handler.onAdLoaded(ad)
        handler.attachShowListener(showListener)

        // When
        handler.onAdDismissed(ad)
        handler.onAdDismissed(ad)

        // Then
        val errorCaptor = ArgumentCaptor.forClass(MaxAdapterError::class.java)
        verify(showListener, times(1)).onInterstitialAdDisplayFailed(errorCaptor.capture())
        assertEquals(MaxAdapterError.AD_DISPLAY_FAILED.code, errorCaptor.value.code)
        verify(showListener, never()).onInterstitialAdHidden()
        verifyNoMoreInteractions(showListener)
        assertEquals(1, finishedCount)
    }

    @Test
    fun `callbacks after a failed show are ignored`() {
        // Given
        val handler = VelocityInterstitialAdHandler(loadListener)
        val showListener = mock(MaxInterstitialAdapterListener::class.java)
        handler.onAdLoaded(ad)
        handler.attachShowListener(showListener)
        handler.onAdFailedToShow(ad, VelocityAdsError(VelocityAdsErrorCode.INTERNAL_ERROR, "boom"))

        // When — late callbacks for the same ad
        handler.onAdShown(ad)
        handler.onAdClicked(ad)
        handler.onAdFailedToShow(ad, VelocityAdsError(VelocityAdsErrorCode.INTERNAL_ERROR, "again"))
        handler.onAdDismissed(ad)

        // Then
        verify(showListener, times(1)).onInterstitialAdDisplayFailed(any())
        verifyNoMoreInteractions(showListener)
    }

    @Test
    fun `callbacks after hidden are ignored`() {
        // Given
        var finishedCount = 0
        val handler = VelocityInterstitialAdHandler(loadListener, onFinished = { finishedCount++ })
        val showListener = mock(MaxInterstitialAdapterListener::class.java)
        handler.onAdLoaded(ad)
        handler.attachShowListener(showListener)
        handler.onAdShown(ad)
        handler.onAdDismissed(ad)

        // When
        handler.onAdShown(ad)
        handler.onAdClicked(ad)
        handler.onAdFailedToShow(ad, VelocityAdsError(VelocityAdsErrorCode.INTERNAL_ERROR, "late"))
        handler.onAdDismissed(ad)

        // Then
        verify(showListener, times(1)).onInterstitialAdDisplayed()
        verify(showListener, times(1)).onInterstitialAdHidden()
        verifyNoMoreInteractions(showListener)
        assertEquals(1, finishedCount)
    }

    @Test
    fun `failure reported after displayed is ignored and dismiss still sends hidden`() {
        // Given
        val handler = VelocityInterstitialAdHandler(loadListener)
        val showListener = mock(MaxInterstitialAdapterListener::class.java)
        handler.onAdLoaded(ad)
        handler.attachShowListener(showListener)
        handler.onAdShown(ad)

        // When
        handler.onAdFailedToShow(ad, VelocityAdsError(VelocityAdsErrorCode.INTERNAL_ERROR, "late"))
        handler.onAdDismissed(ad)

        // Then
        verify(showListener).onInterstitialAdDisplayed()
        verify(showListener).onInterstitialAdHidden()
        verifyNoMoreInteractions(showListener)
    }

    @Test
    fun `isShowInProgress is true from show request until the terminal callback`() {
        // Given
        val handler = VelocityInterstitialAdHandler(loadListener)
        handler.onAdLoaded(ad)
        assertFalse(handler.isShowInProgress)

        // When / Then
        handler.attachShowListener(mock(MaxInterstitialAdapterListener::class.java))
        assertTrue(handler.isShowInProgress)
        handler.onAdShown(ad)
        assertTrue(handler.isShowInProgress)
        handler.onAdDismissed(ad)
        assertFalse(handler.isShowInProgress)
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
}
