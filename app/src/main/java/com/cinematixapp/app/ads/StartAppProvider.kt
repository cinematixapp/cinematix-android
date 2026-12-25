package com.cinematixapp.app.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.startapp.sdk.ads.banner.Banner
import com.startapp.sdk.adsbase.Ad
import com.startapp.sdk.adsbase.StartAppAd
import com.startapp.sdk.adsbase.StartAppSDK
import com.startapp.sdk.adsbase.VideoListener
import com.startapp.sdk.adsbase.adlisteners.AdDisplayListener

class StartAppProvider : AdProvider {
    companion object {
        private const val TAG = "StartAppProvider"
        private const val DEFAULT_APP_ID = "205696278"
    }

    private var interstitialAd: StartAppAd? = null
    private var rewardedAd: StartAppAd? = null
    private var isVideoWatched = false

    override fun initialize(context: Context, appId: String) {
        val finalAppId = if (appId.isNotEmpty()) appId else DEFAULT_APP_ID
        // Initialize StartApp SDK with App ID and return ads disabled
        StartAppSDK.init(context, finalAppId, false)
        StartAppSDK.enableReturnAds(false)
        
        // Test mode disabled for production
        // StartAppSDK.setTestAdsEnabled(false)
        
        Log.d(TAG, "StartApp SDK initialized with ID: $finalAppId")
    }

    @Composable
    override fun BannerAd(modifier: Modifier) {
        // Use AndroidView to host the legacy View-based Banner
        AndroidView(
            modifier = modifier,
            factory = { context ->
                // Loading the ad inside the factory ensures it's done once per lifecycle
                Banner(context).apply {
                    loadAd()
                }
            },
            update = { 
                // No specific update logic needed for the banner usually
            }
        )
    }

    override fun loadInterstitial(context: Context) {
        if (interstitialAd == null) {
            interstitialAd = StartAppAd(context)
        }
        interstitialAd?.loadAd()
        Log.d(TAG, "Loading StartApp Interstitial Ad")
    }

    override fun showInterstitial(activity: Activity, onAdDismissed: () -> Unit) {
        val ad = interstitialAd
        if (ad != null && ad.isReady) {
            ad.showAd(object : AdDisplayListener {
                override fun adHidden(ad: Ad?) {
                    Log.d(TAG, "Ad Hidden")
                    onAdDismissed()
                }

                override fun adDisplayed(ad: Ad?) {
                    Log.d(TAG, "Ad Displayed")
                }

                override fun adClicked(ad: Ad?) {
                    Log.d(TAG, "Ad Clicked")
                }

                override fun adNotDisplayed(ad: Ad?) {
                    Log.e(TAG, "Ad Not Displayed")
                    // Critical UX fix: Ensure callback is called to avoid stuck screen
                    onAdDismissed()
                }
            })
        } else {
            Log.e(TAG, "Ad not ready or null")
            onAdDismissed()
        }
    }

    override fun loadRewarded(context: Context) {
        if (rewardedAd == null) {
            rewardedAd = StartAppAd(context)
        }
        rewardedAd?.loadAd(StartAppAd.AdMode.REWARDED_VIDEO)
        Log.d(TAG, "Loading StartApp Rewarded Video Ad")
    }

    override fun showRewarded(
        activity: Activity,
        onRewarded: () -> Unit,
        onCanceled: () -> Unit,
        onFailed: () -> Unit
    ) {
        val ad = rewardedAd
        Log.d(TAG, "Attempting to show rewarded ad. ad is null: ${ad == null}, isReady: ${ad?.isReady}")
        if (ad != null && ad.isReady) {
            isVideoWatched = false
            
            ad.setVideoListener(object : VideoListener {
                override fun onVideoCompleted() {
                    Log.d(TAG, "Video Completed callback triggered")
                    isVideoWatched = true
                }
            })

            ad.showAd(object : AdDisplayListener {
                override fun adHidden(ad: Ad?) {
                    Log.d(TAG, "Ad Hidden. isVideoWatched: $isVideoWatched")
                    if (isVideoWatched) {
                        onRewarded()
                    } else {
                        onCanceled()
                    }
                }

                override fun adDisplayed(ad: Ad?) {
                    Log.d(TAG, "Ad Displayed successfully")
                }

                override fun adClicked(ad: Ad?) {
                    Log.d(TAG, "Ad Clicked by user")
                }

                override fun adNotDisplayed(ad: Ad?) {
                    Log.e(TAG, "Ad Not Displayed. ad is null: ${ad == null}")
                    onFailed()
                }
            })
        } else {
            Log.e(TAG, "Rewarded Ad not ready or null (in showRewarded branch)")
            onFailed()
        }
    }
}
