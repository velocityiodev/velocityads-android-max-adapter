package com.applovin.mediation.adapters

import android.os.Bundle
import io.velocityads.sdk.MediationRevenuePrecision
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MaxRevenueMapperTest {
    private fun fullBundle() =
        Bundle().apply {
            putString("id", "serve-1")
            putString("max_ad_unit_id", "unit-1")
            putString("third_party_ad_placement_id", "placement-1")
            putString("ad_format", "INTER")
            putString("country_code", "US")
            putString("creative_id", "creative-1")
            putString("network_name", "Velocity")
            putDouble("revenue", 0.0123)
            putString("precision", "exact")
            putString("extra", "value")
            putInt("count", 3)
            putBoolean("flag", true)
        }

    @Test
    fun `full bundle maps every field`() {
        val e = MaxRevenueMapper.map(fullBundle())

        assertEquals("max", e.source)
        assertEquals("serve-1", e.serveId)
        assertEquals("unit-1", e.adUnitId)
        assertEquals("placement-1", e.placement)
        assertEquals("INTER", e.format)
        assertEquals("US", e.country)
        assertEquals("creative-1", e.creativeId)
        assertEquals("Velocity", e.network)
        assertEquals(0.0123, e.revenueUsd)
        assertEquals(MediationRevenuePrecision.EXACT, e.precision)
        assertEquals("exact", e.rawPrecision)
        assertEquals(mapOf("third_party_ad_placement_id" to "placement-1"), e.raw)
    }

    @Test
    fun `custom network name wins over network name`() {
        val b = fullBundle().apply { putString("custom_sdk_network_name", "Custom") }
        assertEquals("Custom", MaxRevenueMapper.map(b).network)
    }

    @Test
    fun `blank custom network name falls back to network name`() {
        val b = fullBundle().apply { putString("custom_sdk_network_name", " ") }
        assertEquals("Velocity", MaxRevenueMapper.map(b).network)
    }

    @Test
    fun `revenue parsing`() {
        assertEquals(0.0123, MaxRevenueMapper.map(Bundle().apply { putString("revenue", "0.0123") }).revenueUsd)
        assertNull(MaxRevenueMapper.map(Bundle().apply { putDouble("revenue", -1.0) }).revenueUsd)
        assertNull(MaxRevenueMapper.map(Bundle().apply { putDouble("revenue", Double.NaN) }).revenueUsd)
        assertNull(MaxRevenueMapper.map(Bundle().apply { putDouble("revenue", Double.POSITIVE_INFINITY) }).revenueUsd)
        assertNull(MaxRevenueMapper.map(Bundle().apply { putString("revenue", "abc") }).revenueUsd)
        assertNull(MaxRevenueMapper.map(Bundle()).revenueUsd)
    }

    @Test
    fun `precision mapping`() {
        fun of(v: String) = MaxRevenueMapper.map(Bundle().apply { putString("precision", v) })
        assertEquals(MediationRevenuePrecision.EXACT, of("exact").precision)
        assertEquals(MediationRevenuePrecision.PUBLISHER_DEFINED, of("publisher_defined").precision)
        assertEquals(MediationRevenuePrecision.ESTIMATED, of("estimated").precision)
        val blank = of("")
        assertEquals(MediationRevenuePrecision.UNKNOWN, blank.precision)
        assertNull(blank.rawPrecision)
        val weird = of("weird")
        assertEquals(MediationRevenuePrecision.UNKNOWN, weird.precision)
        assertEquals("weird", weird.rawPrecision)
    }

    @Test
    fun `revenue_precision is the fallback key`() {
        val e = MaxRevenueMapper.map(Bundle().apply { putString("revenue_precision", "estimated") })
        assertEquals(MediationRevenuePrecision.ESTIMATED, e.precision)
        assertEquals("estimated", e.rawPrecision)
    }

    private fun allowListed() =
        Bundle().apply {
            putString("network_placement", "net-plc")
            putString("third_party_ad_placement_id", "third-plc")
            putString("revenue_event", "ad_revenue_paid")
            putString("dsp_name", "dsp-1")
        }

    @Test
    fun `raw keeps only the allow-listed keys, as strings`() {
        val b =
            allowListed().apply {
                putInt("network_placement", 7)
                putString("ad_view", "view-1")
                putString("video_view", "video-1")
                putString("user_id", "u-1")
                putString("idfa", "idfa-1")
                putString("gaid", "gaid-1")
                putString("future_key", "x")
                putInt("count", 3)
            }

        assertEquals(
            mapOf(
                "network_placement" to "7",
                "third_party_ad_placement_id" to "third-plc",
                "revenue_event" to "ad_revenue_paid",
                "dsp_name" to "dsp-1",
            ),
            MaxRevenueMapper.map(b).raw,
        )
    }

    @Test
    fun `raw drops unknown, id-like and ad_view keys`() {
        val b =
            Bundle().apply {
                putString("unknown", "x")
                putString("user_id", "u-1")
                putString("idfa", "idfa-1")
                putString("gaid", "gaid-1")
                putString("ad_view", "view-1")
            }

        assertEquals(emptyMap<String, String>(), MaxRevenueMapper.map(b).raw)
    }

    @Test
    fun `raw keeps allow-listed values truncated to 256 chars and skips non-scalar values`() {
        val b =
            Bundle().apply {
                putString("dsp_name", "x".repeat(1000))
                putStringArrayList("revenue_event", arrayListOf("x"))
            }

        val raw = MaxRevenueMapper.map(b).raw

        assertEquals(setOf("dsp_name"), raw.keys)
        assertEquals(256, raw.getValue("dsp_name").length)
    }

    @Test
    fun `a raw value is cut at 256 UTF-16 units without splitting a surrogate pair`() {
        val emoji = "\uD83D\uDE00"
        val data = Bundle().apply {
            putString("dsp_name", "a".repeat(255) + emoji)
            putString("revenue_event", "a".repeat(257))
            putString("network_placement", "e" + "\u0301".repeat(400))
            putString("third_party_ad_placement_id", "a".repeat(254) + emoji + "b")
        }

        val raw = MaxRevenueMapper.map(data).raw

        assertEquals("a".repeat(255), raw.getValue("dsp_name"))
        assertEquals("a".repeat(256), raw.getValue("revenue_event"))
        assertEquals(256, raw.getValue("network_placement").length)
        assertEquals("a".repeat(254) + emoji, raw.getValue("third_party_ad_placement_id"))
    }
}
