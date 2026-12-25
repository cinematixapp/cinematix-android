package com.cinematixapp.app.ads

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

interface AdProvider {
    /**
     * Initialize the Ad SDK
     */
    fun initialize(context: Context, appId: String)

    /**
     * Composable Banner Ad
     */
    @Composable
    fun BannerAd(modifier: Modifier)

    /**
     * Load an Interstitial Ad
     */
    fun loadInterstitial(context: Context)

    /**
     * Show an Interstitial Ad
     * @param activity The activity context needed to show the ad
     * @param onAdDismissed callback when ad is closed or fails to show
     */
    fun showInterstitial(activity: Activity, onAdDismissed: () -> Unit)

    /**
     * Load a Rewarded Video Ad
     */
    fun loadRewarded(context: Context)

    /**
     * Show a Rewarded Video Ad
     */
    fun showRewarded(
        activity: Activity,
        onRewarded: () -> Unit,
        onCanceled: () -> Unit,
        onFailed: () -> Unit
    )
}
