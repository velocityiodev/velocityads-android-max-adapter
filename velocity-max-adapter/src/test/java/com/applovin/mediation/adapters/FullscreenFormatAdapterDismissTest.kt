package com.applovin.mediation.adapters

import android.os.Bundle
import com.applovin.mediation.MaxReward
import com.applovin.mediation.adapter.listeners.MaxInterstitialAdapterListener
import com.applovin.mediation.adapter.listeners.MaxRewardedAdapterListener
import com.applovin.mediation.adapter.parameters.MaxAdapterResponseParameters
import io.velocityads.sdk.listeners.VelocityInterstitialAdListener
import io.velocityads.sdk.listeners.VelocityRewardedAdListener
import io.velocityads.sdk.models.VelocityFullscreenAd
import io.velocityads.sdk.models.VelocityInterstitialAd
import io.velocityads.sdk.models.VelocityRewardedAd
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockConstruction
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * VLC-3335: a fullscreen ad that MAX showed and the user dismissed must be destroyed, so the
 * SDK reports `*_destroy_api` with that ad's `request_id`. Before the fix the adapter only
 * dropped its reference on dismiss, so the later `onDestroy()` had nothing to destroy.
 *
 * The real SDK cannot be initialised in unit tests, so the format adapters get a fake
 * [FormatAdapterContext] that reports "initialised", and the Velocity ad objects are replaced
 * with construction mocks.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class FullscreenFormatAdapterDismissTest {
    private class FakeContext : FormatAdapterContext {
        override var isDestroyed = false

        override fun ensureInitialized(
            parameters: MaxAdapterResponseParameters,
            onReady: (Boolean) -> Unit,
        ) = onReady(true)

        override fun forwardPrivacySettings() = Unit
    }

    private fun loadParams(): MaxAdapterResponseParameters {
        val params = mock(MaxAdapterResponseParameters::class.java)
        `when`(params.getThirdPartyAdPlacementId()).thenReturn("test-ad-unit")
        `when`(params.getServerParameters()).thenReturn(Bundle())
        `when`(params.getCustomParameters()).thenReturn(Bundle())
        return params
    }

    /**
     * Returns the listener the format adapter passed to the ad's `load()`. Read from the
     * private `handler` field: an ArgumentCaptor cannot capture a non-null Kotlin parameter.
     */
    private inline fun <reified T> handlerOf(formatAdapter: Any): T {
        val field = formatAdapter.javaClass.getDeclaredField("handler")
        field.isAccessible = true
        return field.get(formatAdapter) as T
    }

    @Test
    fun `interstitial is destroyed when dismissed, and onDestroy does not destroy it twice`() {
        mockConstruction(VelocityInterstitialAd::class.java).use { construction ->
            // Given — a loaded interstitial
            val formatAdapter = VelocityInterstitialFormatAdapter(FakeContext())
            formatAdapter.load(loadParams(), null, mock(MaxInterstitialAdapterListener::class.java))
            assertEquals(1, construction.constructed().size)
            val ad = construction.constructed().single()
            val handler = handlerOf<VelocityInterstitialAdListener>(formatAdapter)
            verify(ad, never()).destroy()

            // When — the SDK reports the dismiss
            handler.onAdDismissed(mock(VelocityFullscreenAd::class.java))

            // Then — the ad is destroyed once, and MAX's later onDestroy finds nothing left
            verify(ad, times(1)).destroy()
            formatAdapter.destroy()
            verify(ad, times(1)).destroy()
        }
    }

    @Test
    fun `rewarded is destroyed when dismissed, and onDestroy does not destroy it twice`() {
        mockConstruction(VelocityRewardedAd::class.java).use { construction ->
            // Given — a loaded rewarded ad
            val formatAdapter =
                VelocityRewardedFormatAdapter(
                    ctx = FakeContext(),
                    rewardSupplier = { mock(MaxReward::class.java) },
                    configureReward = {},
                )
            formatAdapter.load(loadParams(), null, mock(MaxRewardedAdapterListener::class.java))
            assertEquals(1, construction.constructed().size)
            val ad = construction.constructed().single()
            val handler = handlerOf<VelocityRewardedAdListener>(formatAdapter)
            verify(ad, never()).destroy()

            // When — the SDK reports the dismiss
            handler.onAdDismissed(mock(VelocityFullscreenAd::class.java))

            // Then — the ad is destroyed once, and MAX's later onDestroy finds nothing left
            verify(ad, times(1)).destroy()
            formatAdapter.destroy()
            verify(ad, times(1)).destroy()
        }
    }

    @Test
    fun `dismiss of an older interstitial does not touch a newer loaded one`() {
        mockConstruction(VelocityInterstitialAd::class.java).use { construction ->
            // Given — two load cycles on the same adapter instance
            val formatAdapter = VelocityInterstitialFormatAdapter(FakeContext())
            formatAdapter.load(loadParams(), null, mock(MaxInterstitialAdapterListener::class.java))
            val first = construction.constructed()[0]
            val firstHandler = handlerOf<VelocityInterstitialAdListener>(formatAdapter)
            formatAdapter.load(loadParams(), null, mock(MaxInterstitialAdapterListener::class.java))
            val second = construction.constructed()[1]

            // When — a late dismiss arrives for the first ad
            firstHandler.onAdDismissed(mock(VelocityFullscreenAd::class.java))

            // Then — the second ad is still owned and is destroyed only by onDestroy
            verify(second, never()).destroy()
            formatAdapter.destroy()
            verify(second, times(1)).destroy()
        }
    }
}
