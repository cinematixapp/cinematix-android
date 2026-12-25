package com.cinematixapp.app.network

import android.content.Context
import android.os.Build
import android.util.Log
import com.cinematixapp.app.BuildConfig
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

/**
 * نبضة الحضور التي يقرأها لوحة التحكم.
 *
 * - عنوان الخدمة والمفتاح يُقرآن من local.properties وقت البناء، لا من المصدر.
 * - معرّف الجهاز أصبح معرّف تثبيت عشوائياً يُخزَّن محلياً، بدلاً من ANDROID_ID
 *   الذي كان يربط الاستخدام بجهاز المستخدم عبر التطبيقات.
 */
object CinematixAnalytics {
    private const val TAG = "CinematixAnalytics"
    private const val PREFS = "cinematix_analytics"
    private const val KEY_INSTALL_ID = "install_id"

    private val API_URL: String = BuildConfig.ANALYTICS_URL
    private val API_KEY: String = BuildConfig.ANALYTICS_KEY
    private val client = OkHttpClient()

    private var lastScreenName: String = "Home"

    // Generate ONCE per app launch (persistent for the entire session)
    private val appSessionId: String by lazy {
        "app_sess_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
    }

    private fun installId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY_INSTALL_ID, null)?.let { return it }
        val id = "inst_${UUID.randomUUID()}"
        prefs.edit().putString(KEY_INSTALL_ID, id).apply()
        return id
    }

    fun sendHeartbeat(
        context: Context,
        userId: String = "guest",
        userName: String = "زائر التطبيق",
        currentScreenName: String = lastScreenName
    ) {
        if (API_URL.isEmpty()) return
        lastScreenName = currentScreenName

        val deviceId = installId(context)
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
