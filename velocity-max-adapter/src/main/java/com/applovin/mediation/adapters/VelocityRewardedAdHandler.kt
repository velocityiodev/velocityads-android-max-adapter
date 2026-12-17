package com.applovin.mediation.adapters

import com.applovin.mediation.MaxReward
import com.applovin.mediation.adapter.listeners.MaxRewardedAdapterListener
import io.velocityads.sdk.listeners.VelocityRewardedAdListener
import io.velocityads.sdk.models.VelocityAdsError
import io.velocityads.sdk.models.VelocityFullscreenAd

/**
 * Translates [VelocityRewardedAdListener] callbacks to [MaxRewardedAdapterListener] calls.
 *
 * MAX gets exactly one terminal callback per show: `displayFailed`, or `displayed` and then
 * `hidden`. Callbacks the SDK sends after that terminal callback are dropped. See
 * [FullscreenAdStateMachine].
 *
 * @param rewardSupplier Supplies the [MaxReward] delivered in [onUserRewarded]. The adapter
 *                       injects [com.applovin.mediation.adapters.MediationAdapterBase.getReward]
 *                       so the publisher's dashboard-configured amount/currency is honored;
 *                       the default falls back to MAX's default reward.
 * @param onFinished Invoked once, when the SDK first reports the ad dismissed, after any MAX callback for
 *                   that dismissal. Used by the adapter to destroy the spent ad. Never invoked
 *                   on a failed show: destroying there would close a surface that is still on
 *                   screen and suppress its dismissal. A dismissal that follows a failed show
 *                   still invokes it, without reaching MAX. A show that fails without opening
 *                   the ad surface is cleaned up by MAX calling the adapter's `onDestroy()`.
 */
internal class VelocityRewardedAdHandler(
    // Main-thread-confined: MAX and Velocity both deliver all callbacks on the main thread,
    // so no cross-thread visibility guarantee is needed here.
    private var listener: MaxRewardedAdapterListener,
    private val rewardSupplier: () -> MaxReward = {
        object : MaxReward {
            override fun getLabel(): String = MaxReward.DEFAULT_LABEL

            override fun getAmount(): Int = MaxReward.DEFAULT_AMOUNT
        }
    },
    private val onFinished: () -> Unit = {},
) : VelocityRewardedAdListener {
    private val stateMachine = FullscreenAdStateMachine()
    private var finished = false

    val state: FullscreenAdState
        get() = stateMachine.state

    /** `true` from the show request until the terminal show callback has been sent. */
    val isShowInProgress: Boolean
        get() = stateMachine.isShowInProgress

    /**
     * Marks the show as requested and wires the show-time listener, so display callbacks
     * (shown, rewarded, hidden) reach the listener MAX provides at show time, which may differ
     * from the load-time listener.
     */
    fun attachShowListener(showListener: MaxRewardedAdapterListener) {
        listener = showListener
        stateMachine.onShowRequested()
    }

    override fun onAdLoaded(ad: VelocityFullscreenAd) {
        if (!stateMachine.onLoaded()) return
        listener.onRewardedAdLoaded()
    }

    override fun onAdFailedToLoad(
        ad: VelocityFullscreenAd,
        error: VelocityAdsError,
    ) {
        if (!stateMachine.onLoadFailed()) return
        listener.onRewardedAdLoadFailed(VelocityAdsErrorMapper.toMaxAdapterError(error))
    }

    override fun onAdShown(ad: VelocityFullscreenAd) {
        if (!stateMachine.onShown()) return
        listener.onRewardedAdDisplayed()
    }

    override fun onAdImpression(ad: VelocityFullscreenAd) {
        // Velocity impression confirmed — no additional MAX signal needed here.
    }

    override fun onAdFailedToShow(
        ad: VelocityFullscreenAd,
        error: VelocityAdsError,
    ) {
        if (!stateMachine.onFailedToShow()) return
        listener.onRewardedAdDisplayFailed(VelocityAdsErrorMapper.toMaxAdapterError(error))
    }

    override fun onAdClicked(ad: VelocityFullscreenAd) {
        if (!stateMachine.allowsEngagement()) return
        listener.onRewardedAdClicked()
    }

    /**
     * Fires before [onAdDismissed]. The reward comes from [rewardSupplier] — by default MAX's
     * defaults, or the dashboard-configured reward when the adapter injects `getReward()`.
     */
    override fun onUserRewarded(ad: VelocityFullscreenAd) {
        if (!stateMachine.allowsEngagement()) return
        listener.onUserRewarded(rewardSupplier())
    }

    override fun onAdDismissed(ad: VelocityFullscreenAd) {
        when (stateMachine.onDismissed()) {
            DismissOutcome.HIDDEN -> listener.onRewardedAdHidden()
            DismissOutcome.DISPLAY_FAILED ->
                listener.onRewardedAdDisplayFailed(VelocityAdsErrorMapper.closedBeforeDisplayedError())
            // A terminal callback was already sent (a failed show): MAX gets nothing more, but
            // the ad is still released.
            DismissOutcome.IGNORED -> Unit
        }
        if (finished) return
        finished = true
        onFinished()
    }
}
