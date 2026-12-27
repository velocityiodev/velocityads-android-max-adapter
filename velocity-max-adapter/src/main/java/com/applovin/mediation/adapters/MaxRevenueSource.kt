package com.applovin.mediation.adapters

import android.content.Context
import android.util.Log
import com.applovin.communicator.AppLovinCommunicator
import com.applovin.communicator.AppLovinCommunicatorMessage
import com.applovin.communicator.AppLovinCommunicatorSubscriber
import io.velocityads.sdk.MediationImpressionRevenue
import io.velocityads.sdk.VelocityAdsMediationBridge
import java.util.concurrent.atomic.AtomicBoolean

/** Subscribes to MAX impression-level revenue events. */
internal object MaxRevenueSource : AppLovinCommunicatorSubscriber {
    private const val TAG = "VelocityMaxAdapter"

    private val registered = AtomicBoolean(false)

    internal var report: (MediationImpressionRevenue) -> Unit = VelocityAdsMediationBridge::reportImpressionRevenue

    fun register(
        context: Context,
        subscribe: (Context, AppLovinCommunicatorSubscriber, String) -> Unit = { ctx, subscriber, topic ->
            AppLovinCommunicator.getInstance(ctx).subscribe(subscriber, topic)
        },
    ) {
        if (!registered.compareAndSet(false, true)) return
        try {
            subscribe(context, this, MaxRevenueMapper.TOPIC)
        } catch (t: Throwable) {
            // After a failure a later initialize tries again.
            registered.set(false)
            Log.w(TAG, "Could not subscribe to MAX revenue events", t)
        }
    }

    override fun getCommunicatorId(): String = "velocity_ads_max_adapter"

    override fun onMessageReceived(message: AppLovinCommunicatorMessage) {
        try {
            if (message.topic != MaxRevenueMapper.TOPIC) return
            report(MaxRevenueMapper.map(message.messageData))
        } catch (e: Throwable) {
            Log.w(TAG, "Could not process MAX revenue event", e)
        }
    }

    internal fun resetForTest() {
        registered.set(false)
        report = VelocityAdsMediationBridge::reportImpressionRevenue
    }
}
