package com.cinematixapp.app.network

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Log
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

object CinematixAnalytics {
    private const val TAG = "CinematixAnalytics"
    private const val API_URL = "https://www.cinematix.watch/api/app-analytics"
    private const val API_KEY = "cinematix_mobile_app_sec_key_2026"
    private val client = OkHttpClient()

    private var lastScreenName: String = "Home"

    // Generate ONCE per app launch (persistent for the entire session)
    private val appSessionId: String by lazy {
        "app_sess_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
    }

    fun sendHeartbeat(
        context: Context,
        userId: String = "guest",
        userName: String = "زائر التطبيق",
        currentScreenName: String = lastScreenName
    ) {
        lastScreenName = currentScreenName
        
        val deviceId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "android_device"
        val deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}"
        val osVersion = "Android ${Build.VERSION.RELEASE}"
        
        // Get app version safely
        val appVersion = try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName ?: "1.0.2"
        } catch (e: Exception) {
            "1.0.2"
        }

        val jsonPayload = JSONObject().apply {
            put("apiKey", API_KEY)
            put("sessionId", appSessionId) // Use the persistent session ID
            put("deviceId", deviceId)
            put("userId", userId)
            put("userName", userName)
            put("platform", "android")
            put("appVersion", appVersion)
            put("deviceModel", deviceModel)
            put("osVersion", osVersion)
            put("currentScreen", currentScreenName)
            put("action", "heartbeat")
        }

        val body = jsonPayload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(API_URL)
            .addHeader("X-App-Key", API_KEY)
            .post(body)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e(TAG, "Heartbeat failed: ${e.message}")
            }

            override fun onResponse(call: Call, response: Response) {
                if (response.isSuccessful) {
                    Log.d(TAG, "Heartbeat sent successfully for screen: $currentScreenName (Session: $appSessionId, User: $userName)")
                } else {
                    Log.e(TAG, "Heartbeat error: ${response.code} ${response.message}")
                }
                response.close()
            }
        })
    }
}
