package com.applovin.mediation.adapters

/**
 * Lifecycle of one Velocity interstitial or rewarded ad, as seen by MAX.
 *
 * MAX expects exactly one terminal display callback per show attempt: `displayFailed`, or
 * `displayed` followed later by `hidden`. The Velocity SDK can report a dismiss after a failed
 * show, or a dismiss without a prior shown (for example when the host activity is torn down
 * first). [FullscreenAdState] decides which of those callbacks MAX may see.
 */
internal enum class FullscreenAdState {
    /** Created, load not finished. */
    IDLE,

    /** Loaded and ready to show. */
    LOADED,

    /** MAX asked the adapter to show the ad; the SDK has not reported shown yet. */
    SHOWING,

    /** MAX received `displayed`. The only state from which `hidden` may be sent. */
    DISPLAYED,

    /** A terminal callback was sent, or the load failed. Nothing more reaches MAX. */
    TERMINATED,
}

/** What to send MAX when the SDK reports a dismiss. */
internal enum class DismissOutcome {
    /** The ad was displayed: send `hidden`. */
    HIDDEN,

    /** The ad was never displayed: send `displayFailed` instead of `hidden`. */
    DISPLAY_FAILED,

    /** A terminal callback was already sent: send nothing. */
    IGNORED,
}

/**
 * Single-threaded state machine behind [VelocityInterstitialAdHandler] and
 * [VelocityRewardedAdHandler]. Every transition into [FullscreenAdState.TERMINATED] happens
 * before the adapter calls MAX or destroys the ad, so a callback the SDK delivers re-entrantly
 * from `destroy()` is already ignored.
 *
 * Main-thread-confined, like the handlers that own it.
 */
internal class FullscreenAdStateMachine {
    var state: FullscreenAdState = FullscreenAdState.IDLE
        private set

    /** `true` while MAX has asked to show the ad and no terminal callback has been sent. */
    val isShowInProgress: Boolean
        get() = state == FullscreenAdState.SHOWING || state == FullscreenAdState.DISPLAYED

    val isTerminated: Boolean
        get() = state == FullscreenAdState.TERMINATED

    fun onLoaded(): Boolean = transitionIf(FullscreenAdState.IDLE, FullscreenAdState.LOADED)

    fun onLoadFailed(): Boolean = transitionIf(FullscreenAdState.IDLE, FullscreenAdState.TERMINATED)

    fun onShowRequested() {
        if (state == FullscreenAdState.IDLE || state == FullscreenAdState.LOADED) {
            state = FullscreenAdState.SHOWING
        }
    }

    /** Returns `true` if MAX should receive `displayed`. */
    fun onShown(): Boolean {
        if (!isBeforeDisplay()) return false
        state = FullscreenAdState.DISPLAYED
        return true
    }

    /**
     * Returns `true` if MAX should receive `displayFailed`. A failure reported after `displayed`
     * is ignored: MAX already counts the ad as shown, so its terminal callback is `hidden`.
     */
    fun onFailedToShow(): Boolean {
        if (!isBeforeDisplay()) return false
        state = FullscreenAdState.TERMINATED
        return true
    }

    fun onDismissed(): DismissOutcome =
        when (state) {
            FullscreenAdState.DISPLAYED -> {
                state = FullscreenAdState.TERMINATED
                DismissOutcome.HIDDEN
            }
            FullscreenAdState.TERMINATED -> DismissOutcome.IGNORED
            else -> {
                state = FullscreenAdState.TERMINATED
                DismissOutcome.DISPLAY_FAILED
            }
        }

    /** Returns `true` if an engagement callback (click, reward) may reach MAX. */
    fun allowsEngagement(): Boolean = !isTerminated

    private fun isBeforeDisplay(): Boolean =
        state == FullscreenAdState.IDLE ||
            state == FullscreenAdState.LOADED ||
            state == FullscreenAdState.SHOWING

    private fun transitionIf(
        from: FullscreenAdState,
        to: FullscreenAdState,
    ): Boolean {
        if (state != from) return false
        state = to
        return true
    }
}
