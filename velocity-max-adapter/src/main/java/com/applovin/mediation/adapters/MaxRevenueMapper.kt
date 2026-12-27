package com.applovin.mediation.adapters

import android.os.Bundle
import io.velocityads.sdk.MediationImpressionRevenue
import io.velocityads.sdk.MediationRevenuePrecision

/** Maps a MAX revenue event. */
internal object MaxRevenueMapper {
    const val TOPIC = "max_revenue_events"

    private const val SOURCE = "max"
    private const val ID_KEY = "id"
    private const val AD_UNIT_KEY = "max_ad_unit_id"
    private const val PLACEMENT_KEY = "third_party_ad_placement_id"
    private const val FORMAT_KEY = "ad_format"
    private const val COUNTRY_KEY = "country_code"
    private const val CREATIVE_KEY = "creative_id"
    private const val CUSTOM_NETWORK_KEY = "custom_sdk_network_name"
    private const val NETWORK_KEY = "network_name"
    private const val REVENUE_KEY = "revenue"
    private val PRECISION_KEYS = listOf("precision", "revenue_precision")

    private const val MAX_RAW_VALUE_LENGTH = 256

    /** The only keys kept in `raw`; every other key is dropped. */
    private val RAW_KEYS = listOf("network_placement", PLACEMENT_KEY, "revenue_event", "dsp_name")

    fun map(data: Bundle): MediationImpressionRevenue {
        val rawPrecision = PRECISION_KEYS.firstNotNullOfOrNull { text(data, it) }
        return MediationImpressionRevenue(
            source = SOURCE,
            serveId = text(data, ID_KEY),
            revenueUsd = revenue(data),
            precision = precision(rawPrecision),
            rawPrecision = rawPrecision,
            network = text(data, CUSTOM_NETWORK_KEY) ?: text(data, NETWORK_KEY),
            adUnitId = text(data, AD_UNIT_KEY),
            placement = text(data, PLACEMENT_KEY),
            format = text(data, FORMAT_KEY),
            country = text(data, COUNTRY_KEY),
            creativeId = text(data, CREATIVE_KEY),
            raw = raw(data),
        )
    }

    @Suppress("DEPRECATION")
    private fun scalar(
        data: Bundle,
        key: String,
    ): String? =
        when (val v = data.get(key)) {
            is String -> v
            is Number, is Boolean -> v.toString()
            else -> null
        }

    private fun text(
        data: Bundle,
        key: String,
    ): String? = scalar(data, key)?.takeIf { it.isNotBlank() }

    private fun revenue(data: Bundle): Double? =
        scalar(data, REVENUE_KEY)
            ?.trim()
            ?.toDoubleOrNull()
            ?.takeIf { it.isFinite() && it >= 0.0 }

    private fun precision(raw: String?): MediationRevenuePrecision =
        when (raw) {
            "exact" -> MediationRevenuePrecision.EXACT
            "publisher_defined" -> MediationRevenuePrecision.PUBLISHER_DEFINED
            "estimated" -> MediationRevenuePrecision.ESTIMATED
            else -> MediationRevenuePrecision.UNKNOWN
        }

    private fun raw(data: Bundle): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for (key in RAW_KEYS) {
            scalar(data, key)?.let { out[key] = truncateUtf16(it, MAX_RAW_VALUE_LENGTH) }
        }
        return out
    }
}

/** [value] cut to at most [max] UTF-16 units; a cut between a high and a low surrogate is made one unit earlier. */
internal fun truncateUtf16(
    value: String,
    max: Int,
): String {
    if (value.length <= max) return value
    var end = max
    if (end > 0 && Character.isHighSurrogate(value[end - 1]) && Character.isLowSurrogate(value[end])) end--
    return value.substring(0, end)
}
