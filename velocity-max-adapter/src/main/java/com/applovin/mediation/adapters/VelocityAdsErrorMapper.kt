package com.applovin.mediation.adapters

import com.applovin.mediation.adapter.MaxAdapterError
import io.velocityads.sdk.models.VelocityAdsError
import io.velocityads.sdk.models.VelocityAdsErrorCode

internal object VelocityAdsErrorMapper {
    /**
     * `VelocityAdsErrorCode.PLAYBACK_FAILED`, added in Velocity Ads SDK 0.15.0. Use the SDK
     * constant once `velocitySdkVersion` is 0.15.0.
     */
    private const val PLAYBACK_FAILED_CODE = 2018

    /**
     * Sent as `displayFailed` when the SDK reports a dismiss for an ad that was never displayed,
     * for example when the host activity is destroyed before the ad appears. MAX never saw
     * `displayed`, so `hidden` would be out of order; a display failure closes the show attempt.
     */
    fun closedBeforeDisplayedError(): MaxAdapterError =
        MaxAdapterError(
            MaxAdapterError.ERROR_CODE_AD_DISPLAY_FAILED,
            "Ad was closed before it was displayed",
        )

    /**
     * Maps a [VelocityAdsError] to the closest [MaxAdapterError], passing the Velocity
     * code and message through as the third-party SDK error so both stay visible in
     * MAX logs and error reports.
     */
    fun toMaxAdapterError(error: VelocityAdsError): MaxAdapterError {
        val adapterError =
            when (error.code) {
                VelocityAdsErrorCode.INVALID_URL,
                VelocityAdsErrorCode.JSON_PARSE_ERROR,
                VelocityAdsErrorCode.INVALID_RESPONSE,
                VelocityAdsErrorCode.EMPTY_RESPONSE_BODY,
                VelocityAdsErrorCode.INVALID_AD_RESPONSE,
                -> MaxAdapterError.BAD_REQUEST

                VelocityAdsErrorCode.NETWORK_ERROR -> MaxAdapterError.NO_CONNECTION

                VelocityAdsErrorCode.SERVER_ERROR_FIELD,
                VelocityAdsErrorCode.HTTP_FAILURE,
                -> MaxAdapterError.SERVER_ERROR

                VelocityAdsErrorCode.INVALID_APP_KEY,
                VelocityAdsErrorCode.INVALID_AD_UNIT_ID,
                -> MaxAdapterError.INVALID_CONFIGURATION

                VelocityAdsErrorCode.SDK_NOT_INITIALIZED -> MaxAdapterError.NOT_INITIALIZED

                VelocityAdsErrorCode.SDK_INITIALIZATION_IN_PROGRESS -> MaxAdapterError.NOT_INITIALIZED

                VelocityAdsErrorCode.LOAD_ALREADY_IN_PROGRESS,
                VelocityAdsErrorCode.AD_ALREADY_LOADED,
                VelocityAdsErrorCode.AD_SPENT,
                -> MaxAdapterError.INVALID_LOAD_STATE

                VelocityAdsErrorCode.LOAD_SERVICE_UNAVAILABLE -> MaxAdapterError.NOT_INITIALIZED

                VelocityAdsErrorCode.NO_FILL -> MaxAdapterError.NO_FILL

                // The auction filled but the winning creative could not be loaded (media
                // unreachable, unparseable payload, …) — not a demand signal. The SDK names the
                // reason in the message; MAX has no finer category, so this stays a flat
                // INTERNAL_ERROR rather than NO_FILL, which would penalise eCPM ranking as if
                // Velocity had no inventory.
                VelocityAdsErrorCode.WATERFALL_LOAD_FAILED -> MaxAdapterError.INTERNAL_ERROR

                VelocityAdsErrorCode.AD_DESTROYED -> MaxAdapterError.INVALID_LOAD_STATE

                VelocityAdsErrorCode.INTERNAL_ERROR,
                PLAYBACK_FAILED_CODE,
                -> MaxAdapterError.INTERNAL_ERROR

                else -> MaxAdapterError.UNSPECIFIED
            }
        return MaxAdapterError(adapterError, error.code, error.message)
    }
}
