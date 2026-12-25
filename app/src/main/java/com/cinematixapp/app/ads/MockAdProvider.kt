package com.cinematixapp.app.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

class MockAdProvider : AdProvider {
    private val TAG = "MockAdProvider"

    override fun initialize(context: Context, appId: String) {
        Log.d(TAG, "Initializing Mock Ads with ID: $appId")
    }

    @Composable
    override fun BannerAd(modifier: Modifier) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(50.dp)
                .background(Color.DarkGray),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "Banner Ad Placeholder", color = Color.White)
        }
    }

    override fun loadInterstitial(context: Context) {
        Log.d(TAG, "Loading Mock Interstitial Ad")
    }

    override fun showInterstitial(activity: Activity, onAdDismissed: () -> Unit) {
        Log.d(TAG, "Showing Mock Interstitial Ad")
        // Simulate immediate dismissal for mock
        onAdDismissed()
    }

    override fun loadRewarded(context: Context) {
        Log.d(TAG, "Loading Mock Rewarded Ad")
    }

    override fun showRewarded(
        activity: Activity,
        onRewarded: () -> Unit,
        onCanceled: () -> Unit,
        onFailed: () -> Unit
    ) {
        Log.d(TAG, "Showing Mock Rewarded Ad")
        // Simulate immediate reward for mock
        onRewarded()
    }
}
