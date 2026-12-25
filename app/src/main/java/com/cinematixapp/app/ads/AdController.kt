package com.cinematixapp.app.ads

import android.app.Activity

object AdController {
    // Switch between providers here
    // Active provider: Unity Ads
    var provider: AdProvider = UnityAdsProvider()

    /**
     * Executes an action after showing an interstitial ad.
     */
    fun executeWithInterstitial(
        activity: Activity,
        onAction: () -> Unit
    ) {
        android.util.Log.d("AdController", "executeWithInterstitial called")
        provider.showInterstitial(
            activity = activity,
            onAdDismissed = {
                android.util.Log.d("AdController", "Interstitial dismissed, performing action")
                onAction()
            }
        )
    }

    /**
     * Executes an action after showing a rewarded video ad.
     * Pre-loads the next ad immediately after dismissal or failure.
     */
    fun executeWithAd(
        activity: Activity,
        onUserCanceled: () -> Unit = {},
        onAction: () -> Unit
    ) {
        android.util.Log.d("AdController", "executeWithAd called")
        provider.showRewarded(
            activity = activity,
            onRewarded = {
                android.util.Log.d("AdController", "onRewarded callback")
                // Execute the original action (Watch/Download)
                onAction()
                // Use applicationContext to prevent memory leaks
                provider.loadRewarded(activity.applicationContext)
            },
            onCanceled = {
                android.util.Log.d("AdController", "onCanceled callback")
                // User closed the ad before completion
                onUserCanceled()
                provider.loadRewarded(activity.applicationContext)
            },
            onFailed = {
                android.util.Log.e("AdController", "onFailed callback (falling back to action)")
                // Ad failed to show, proceed with action to ensure UX
                onAction()
                provider.loadRewarded(activity.applicationContext)
            }
        )
    }
}
