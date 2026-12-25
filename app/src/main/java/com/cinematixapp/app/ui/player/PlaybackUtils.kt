package com.cinematixapp.app.ui.player

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.cinematixapp.app.data.Server
import com.cinematixapp.app.ui.theme.CinematixCyan

fun isAppInstalled(context: Context, packageName: String): Boolean {
    return try {
        context.packageManager.getPackageInfo(packageName, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }
}

enum class TdmAction { WATCH, DOWNLOAD }

/** ارتفاع الجودة من اسم السيرفر، مثل "1080p" أو "720" أو "Full HD". */
fun qualityHeight(serverName: String): Int {
    val lower = serverName.lowercase()
    Regex("(\\d{3,4})\\s*p").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    Regex("(\\d{3,4})").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    return when {
        lower.contains("4k") || lower.contains("2160") -> 2160
        lower.contains("full hd") || lower.contains("fhd") -> 1080
        lower.contains("hd") -> 720
        else -> 0
    }
}

/** الأعلى جودة أولاً، حتى يكون الافتراضي في التحميل هو أفضل نسخة متاحة. */
fun serversByQualityDesc(servers: List<Server>): List<Server> =
    servers.sortedByDescending { qualityHeight(it.name) }

fun shouldLaunchExternally(url: String): Boolean {
    return url.contains("cdn.seriesmp4.com", ignoreCase = true)
}

fun launchTdm(context: Context, url: String, title: String, action: TdmAction) {
    if (action == TdmAction.WATCH) {
        try {
            val intent = Intent().apply {
                // Explicitly targeting the VideoPlayerActivity as per Logcat/Reverse Engineering
                setClassName("com.tdm.manager", "com.tdm.manager.activity.VideoPlayerActivity")
                
                // Essential keys identified from Logcat and common player conventions
                putExtra("Title", title)
                putExtra("title", title)

                // Brute-forcing URL/Path keys to ensure compatibility with different versions
                putExtra("URL", url)
                putExtra("url", url)
                putExtra("Path", url)
                putExtra("path", url)
                putExtra("video_url", url)
                putExtra("videoUrl", url)
                putExtra("link", url)
                
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return
        } catch (e: Exception) {
            // Fallback to standard ACTION_VIEW if the explicit activity is not found or fails
        }
    }

    val mimeType = when {
        url.contains(".m3u8", ignoreCase = true) -> "application/x-mpegURL"
        else -> "video/*"
    }

    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(url), mimeType)
        setPackage("com.tdm.manager")
        putExtra("android.intent.extra.TITLE", title)
        putExtra("Title", title)
        putExtra("URL", url)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
