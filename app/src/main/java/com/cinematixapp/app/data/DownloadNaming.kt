package com.cinematixapp.app.data

import android.content.Context
import com.cinematixapp.app.R
import com.cinematixapp.app.util.num

/**
 * اسم بطاقة التنزيل — دالة واحدة للبطاقة وللإشعار، فلا يفترقان أبداً.
 *
 * المسلسل: «اسم المسلسل - الموسم 1 - الحلقة 1». الفيلم: اسمه وحده.
 * والاسم المُخزَّن وقت الطلب يبقى احتياطاً حين لا موسم ولا رقم حلقة.
 */
object DownloadNaming {

    fun displayName(
        context: Context,
        title: String,
        seriesTitle: String?,
        seasonNumber: Int,
        episodeNumber: Int
    ): String {
        val series = seriesTitle?.trim().orEmpty()
        if (series.isEmpty() || episodeNumber <= 0) return title.trim()
        val parts = ArrayList<String>(3)
        parts.add(series)
        if (seasonNumber > 0) {
            parts.add(context.getString(R.string.downloads_name_season, num(seasonNumber)))
        }
        parts.add(context.getString(R.string.downloads_name_episode, num(episodeNumber)))
        return parts.joinToString(" - ")
    }
}
