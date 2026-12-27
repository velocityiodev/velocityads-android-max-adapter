package com.applovin.mediation.adapters

import android.content.Context
import android.os.Bundle
import com.applovin.communicator.AppLovinCommunicatorMessage
import com.applovin.communicator.AppLovinCommunicatorSubscriber
import io.velocityads.sdk.MediationImpressionRevenue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MaxRevenueSourceTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val reported = mutableListOf<MediationImpressionRevenue>()

    @Before
    fun setUp() {
        MaxRevenueSource.resetForTest()
        MaxRevenueSource.report = { reported.add(it) }
    }

    @After
    fun tearDown() {
        MaxRevenueSource.resetForTest()
    }

    private fun message(
        topic: String,
        data: Bundle,
    ): AppLovinCommunicatorMessage {
        val m = mock(AppLovinCommunicatorMessage::class.java)
        `when`(m.topic).thenReturn(topic)
        `when`(m.messageData).thenReturn(data)
        return m
    }

    @Test
    fun `communicator id`() {
        assertEquals("velocity_ads_max_adapter", MaxRevenueSource.communicatorId)
    }

    @Test
    fun `register twice subscribes once`() {
        val topics = mutableListOf<String>()
        val sub: (Context, AppLovinCommunicatorSubscriber, String) -> Unit = { _, _, t -> topics.add(t) }

        MaxRevenueSource.register(context, sub)
        MaxRevenueSource.register(context, sub)

        assertEquals(listOf("max_revenue_events"), topics)
    }

    @Test
    fun `register survives a missing communicator class`() {
        MaxRevenueSource.register(context) { _, _, _ -> throw NoClassDefFoundError("x") }
    }

    @Test
    fun `a failed subscribe leaves the source unregistered so a later register retries`() {
        var calls = 0
        MaxRevenueSource.register(context) { _, _, _ ->
            calls++
            throw NoClassDefFoundError("x")
        }
        assertEquals(1, calls)

        MaxRevenueSource.register(context) { _, _, _ -> calls++ }
        assertEquals(2, calls)

        // and once it succeeded, it does not subscribe again
        MaxRevenueSource.register(context) { _, _, _ -> calls++ }
        assertEquals(2, calls)
    }

    @Test
    fun `overlapping registers subscribe once`() {
        val calls = AtomicInteger()
        val inFirstSubscribe = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        val first = Thread {
            MaxRevenueSource.register(context) { _, _, _ ->
                calls.incrementAndGet()
                inFirstSubscribe.countDown()
                releaseFirst.await(5, TimeUnit.SECONDS)
            }
        }
        first.start()
        assertTrue(inFirstSubscribe.await(5, TimeUnit.SECONDS))

        // A second initialize overlaps the first one's subscribe.
        MaxRevenueSource.register(context) { _, _, _ -> calls.incrementAndGet() }
        releaseFirst.countDown()
        first.join(5_000)

        assertEquals(1, calls.get())
    }

    @Test
    fun `message on matching topic is mapped and reported`() {
        MaxRevenueSource.onMessageReceived(message("max_revenue_events", Bundle().apply { putString("id", "s1") }))

        assertEquals(1, reported.size)
        assertEquals("s1", reported[0].serveId)
        assertEquals("max", reported[0].source)
    }

    @Test
    fun `message on another topic does nothing`() {
        MaxRevenueSource.onMessageReceived(message("other", Bundle()))

        assertTrue(reported.isEmpty())
    }

    @Test
    fun `onMessageReceived survives an Error from the bridge`() {
        MaxRevenueSource.report = { throw NoClassDefFoundError("bridge") }

        MaxRevenueSource.onMessageReceived(message("max_revenue_events", Bundle()))
    }

    @Test
    fun `onMessageReceived survives a mapper exception`() {
        val m = mock(AppLovinCommunicatorMessage::class.java)
        `when`(m.topic).thenReturn("max_revenue_events")
        `when`(m.messageData).thenThrow(IllegalStateException("boom"))

        MaxRevenueSource.onMessageReceived(m)

        assertTrue(reported.isEmpty())
    }
}
