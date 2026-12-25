package com.cinematixapp.app.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.unity3d.ads.*
import com.unity3d.services.banners.BannerErrorInfo
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize

class UnityAdsProvider : AdProvider {

    private var mInterstitialAd: InterstitialAd? = null
    private var mRewardedAd: RewardedAd? = null

    companion object {
        private const val TAG = "UnityAdsProvider"
        // Replace with your actual Game ID and Placement IDs
        private const val GAME_ID = "800079605"
        private const val TEST_MODE = false
        
        private const val BANNER_PLACEMENT = "Banner_Android"
        private const val INTERSTITIAL_PLACEMENT = "Interstitial_Android"
        private const val REWARDED_PLACEMENT = "Rewarded_Android"
    }

    override fun initialize(context: Context, appId: String) {
        val finalAppId = if (appId.isNotEmpty()) appId else GAME_ID
        
        val config = InitializationConfiguration.Builder(finalAppId)
            .withTestMode(TEST_MODE)
            .build()

        val listener = InitializationListener { error ->
            if (error == null) {
                Log.d(TAG, "Unity Ads Initialization Complete")
                // Pre-load ads
                loadInterstitial(context.applicationContext)
                loadRewarded(context.applicationContext)
            } else {
                Log.e(TAG, "Unity Ads Initialization Failed: ${error.message}")
            }
        }

        UnityAds.initialize(config, listener)
    }

    @Composable
    override fun BannerAd(modifier: Modifier) {
        AndroidView(
            modifier = modifier.fillMaxWidth(),
            factory = { context ->
                BannerView(context as Activity, BANNER_PLACEMENT, UnityBannerSize(320, 50)).apply {
                    listener = object : BannerView.IListener {
                        override fun onBannerLoaded(bannerView: BannerView?) {
                            Log.d(TAG, "Banner Ad Loaded")
                        }

                        override fun onBannerFailedToLoad(bannerView: BannerView?, errorInfo: BannerErrorInfo?) {
                            Log.e(TAG, "Banner Ad Failed to Load: ${errorInfo?.errorMessage}")
                        }

                        override fun onBannerClick(bannerView: BannerView?) {
                            Log.d(TAG, "Banner Ad Clicked")
                        }

                        override fun onBannerLeftApplication(bannerView: BannerView?) {
                            Log.d(TAG, "Banner Ad Left Application")
                        }

                        override fun onBannerShown(bannerView: BannerView?) {
                            Log.d(TAG, "Banner Ad Shown")
                        }
                    }
                    load()
                }
            }
        )
    }

    override fun loadInterstitial(context: Context) {
        val loadConfig = LoadConfiguration.Builder(INTERSTITIAL_PLACEMENT).build()
        InterstitialAd.load(loadConfig, object : LoadListener<InterstitialAd> {
            override fun onAdLoaded(unityAd: InterstitialAd?, error: UnityAdsError?) {
                if (unityAd != null) {
                    Log.d(TAG, "Interstitial Ad Loaded")
                    mInterstitialAd = unityAd
                } else {
                    Log.e(TAG, "Interstitial Ad Load Failed: ${error?.toString()}")
                    mInterstitialAd = null
                }
            }
        })
    }

    override fun showInterstitial(activity: Activity, onAdDismissed: () -> Unit) {
        mInterstitialAd?.let { ad ->
            ad.show(activity, ShowConfiguration.Builder().build(), object : InterstitialShowListener {
                override fun onStarted(ad: InterstitialAd) {
                    Log.d(TAG, "Interstitial Ad Started")
                }

                override fun onClicked(ad: InterstitialAd) {
                    Log.d(TAG, "Interstitial Ad Clicked")
                }

                override fun onCompleted(ad: InterstitialAd, state: ShowFinishState) {
                    Log.d(TAG, "Interstitial Ad Completed with state: $state")
                    mInterstitialAd = null
                    onAdDismissed()
                    loadInterstitial(activity.applicationContext)
                }

                override fun onFailed(ad: InterstitialAd, error: UnityAdsError) {
                    Log.e(TAG, "Interstitial Ad Show Failed: $error")
                    mInterstitialAd = null
                    onAdDismissed()
                    loadInterstitial(activity.applicationContext)
                }
            })
        } ?: run {
            Log.e(TAG, "Interstitial Ad not ready")
            onAdDismissed()
            loadInterstitial(activity.applicationContext)
        }
    }

    override fun loadRewarded(context: Context) {
        val loadConfig = LoadConfiguration.Builder(REWARDED_PLACEMENT).build()
        RewardedAd.load(loadConfig, object : LoadListener<RewardedAd> {
            override fun onAdLoaded(unityAd: RewardedAd?, error: UnityAdsError?) {
                if (unityAd != null) {
                    Log.d(TAG, "Rewarded Ad Loaded")
                    mRewardedAd = unityAd
                } else {
                    Log.e(TAG, "Rewarded Ad Load Failed: ${error?.toString()}")
                    mRewardedAd = null
                }
            }
        })
    }

    override fun showRewarded(
        activity: Activity,
        onRewarded: () -> Unit,
        onCanceled: () -> Unit,
        onFailed: () -> Unit
    ) {
        mRewardedAd?.let { ad ->
            ad.show(activity, ShowConfiguration.Builder().build(), object : RewardedShowListener {
                override fun onStarted(ad: RewardedAd) {
                    Log.d(TAG, "Rewarded Ad Started")
                }

                override fun onClicked(ad: RewardedAd) {
                    Log.d(TAG, "Rewarded Ad Clicked")
                }

                override fun onRewarded(ad: RewardedAd) {
                    Log.d(TAG, "User Earned Reward")
                    onRewarded()
                }

                override fun onCompleted(ad: RewardedAd, state: ShowFinishState) {
                    Log.d(TAG, "Rewarded Ad Completed with state: $state")
                    mRewardedAd = null
                    loadRewarded(activity.applicationContext)
                }

                override fun onFailed(ad: RewardedAd, error: UnityAdsError) {
                    Log.e(TAG, "Rewarded Ad Show Failed: $error")
                    mRewardedAd = null
                    onFailed()
                    loadRewarded(activity.applicationContext)
                }
            })
        } ?: run {
            Log.e(TAG, "Rewarded Ad not ready")
            onFailed()
            loadRewarded(activity.applicationContext)
        }
    }
}
