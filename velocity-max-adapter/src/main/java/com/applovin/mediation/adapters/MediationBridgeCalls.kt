package com.applovin.mediation.adapters

import android.util.Log
import io.velocityads.sdk.VelocityAdsMediationBridge
import io.velocityads.sdk.models.VelocityBannerAd
import io.velocityads.sdk.models.VelocityFullscreenAd

/** SDK calls used by the handlers; injectable for tests. */
internal interface MediationBridgeCalls {
    fun reportDisplay(
        maxAdUnitId: String,
        ad: VelocityFullscreenAd,
    )

    fun reportDisplay(
        maxAdUnitId: String,
        ad: VelocityBannerAd,
    )

    fun recordPlacement(
        maxAdUnitId: String,
        velocityPlacement: String,
    )
}

/** Production implementation. Every call is contained so a failure never reaches MAX's callbacks. */
internal object DefaultMediationBridgeCalls : MediationBridgeCalls {
    private const val TAG = "VelocityAdsAdapter"

    internal inline fun <T> guarded(
        fallback: T,
        block: () -> T,
    ): T =
        try {
            block()
        } catch (t: Throwable) {
            Log.w(TAG, "Velocity SDK call failed", t)
            fallback
        }

    override fun reportDisplay(
        maxAdUnitId: String,
        ad: VelocityFullscreenAd,
    ) = guarded(Unit) { VelocityAdsMediationBridge.reportVelocityDisplay(maxAdUnitId, ad) }

    override fun reportDisplay(
        maxAdUnitId: String,
        ad: VelocityBannerAd,
    ) = guarded(Unit) { VelocityAdsMediationBridge.reportVelocityDisplay(maxAdUnitId, ad) }

    override fun recordPlacement(
        maxAdUnitId: String,
        velocityPlacement: String,
    ) = guarded(Unit) { VelocityAdsMediationBridge.recordPlacement(maxAdUnitId, velocityPlacement) }
}
