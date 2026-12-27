package com.applovin.mediation.adapters

import io.velocityads.sdk.models.VelocityBannerAd
import io.velocityads.sdk.models.VelocityFullscreenAd

/** Test double that records every bridge call, in order, into [events]. */
internal class RecordingMediationBridge(
    val events: MutableList<String> = mutableListOf(),
) : MediationBridgeCalls {
    override fun reportDisplay(
        maxAdUnitId: String,
        ad: VelocityFullscreenAd,
    ) {
        events += "reportDisplay:$maxAdUnitId"
    }

    override fun reportDisplay(
        maxAdUnitId: String,
        ad: VelocityBannerAd,
    ) {
        events += "reportDisplay:$maxAdUnitId"
    }

    override fun recordPlacement(
        maxAdUnitId: String,
        velocityPlacement: String,
    ) {
        events += "recordPlacement:$maxAdUnitId->$velocityPlacement"
    }
}
