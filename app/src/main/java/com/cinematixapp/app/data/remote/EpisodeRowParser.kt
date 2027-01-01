package com.cinematixapp.app.data.remote

import com.cinematixapp.app.data.Episode
import com.cinematixapp.app.data.Server
import org.json.JSONArray
import org.json.JSONObject

/**
 * قراءة حلقات عمل من صفّه، بلا شبكة وبلا أندرويد: مدخلها JSON، ومخرجها قائمة
 * حلقات. فُصلت عن قارئ الصفّ لتُختبر على الصفّ الحقيقي نفسه، لا على نسخة
 * مصنوعة باليد تُشبهه.
 *
 * القاعدة التي تحكم كل حقل هنا: ما يُقرأ مرة يُقرأ في مكان واحد. رقم الحلقة
 * يصبح خاصية على الكائن، والمعرّف يبقى نصّاً عشرياً كاملاً، فلا يُعاد تحويله
 * في مسار آخر فيتغيّر.
 */
object EpisodeRowParser {

    /**
     * الرقم بصيغته العشرية الكاملة، بلا أُسّ وبلا أصفار زائدة — من النصّ
     * نفسه لا من Double. `Double` يمحو آخر خانة من معرّف طويل، ومعرّفان
     * متجاوران في مسلسل واحد يفترقان في تلك الخانة وحدها.
     */
    fun keyOf(raw: Any?): String {
        val text = raw?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return ""
        return try {
            java.math.BigDecimal(text).stripTrailingZeros().toPlainString()
        } catch (_: Exception) {
            text
        }
    }

    /** سيرفرات حلقة: كل ما له رابط غير فارغ، مع بقية حقوله كما هي. */
    fun serversOf(array: JSONArray?): List<Server> {
        if (array == null || array.length() == 0) return emptyList()
        val servers = ArrayList<Server>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val url = item.optString("url")
            if (url.isBlank()) continue
            servers.add(
                Server(
                    id = item.opt("id"),
                    isActive = item.optBoolean("isActive", true),
                    name = item.optString("name"),
                    url = url,
                    downloadUrl = item.optString("downloadUrl"),
                    headers = null
                )
            )
        }
        return servers
    }

    /**
     * حلقات عمل، موزّعة على مواسمها. `null` تعني «لا مواسم في هذا الصفّ»،
     * وهي غير القائمة الفارغة.
     */
    fun parse(seriesId: String, data: JSONObject?): List<Episode>? {
        val seasons = data?.optJSONArray("seasons") ?: return null
        val episodes = ArrayList<Episode>()
        for (s in 0 until seasons.length()) {
            val season = seasons.optJSONObject(s) ?: continue
            val seasonNumber = season.optInt("seasonNumber", s + 1)
            val list = season.optJSONArray("episodes") ?: continue
            for (e in 0 until list.length()) {
                val item = list.optJSONObject(e) ?: continue
                // رقم الحلقة يصبح حقيقة على الكائن، لا شيئاً يُستنتج من عنوانها
                // عند الرسم. الصفّ لا يحمل episodeNumber لهذه المسلسلات، فكان
                // الرقم يُقرأ من أرقام العنوان، وأي عنوان بلا رقم يجعل كل
                // الصفوف «الحلقة 1» ويجعل الترتيب بلا معنى. الترتيب هنا: رقم
                // الصفّ إن وُجد، ثم موضعها داخل موسمها.
                val rowNumber = when {
                    !item.has("episodeNumber") || item.isNull("episodeNumber") -> 0
                    else -> item.optInt("episodeNumber", 0)
                }
                val resolvedNumber = if (rowNumber > 0) rowNumber else (e + 1)
                episodes.add(
                    Episode(
                        // المعرّف نصّ دقيق كما في الصفّ، لا Double يُعاد تحويله
                        // في كل مسار: التحويل المتكرر هو ما يُسقط الفروق بين
                        // الحلقات في نهاية المطاف
                        id = keyOf(item.opt("id")),
                        seriesId = seriesId,
                        title = item.optString("title"),
                        description = item.optString("description"),
                        episodeNumber = resolvedNumber,
                        seasonNumber = seasonNumber,
                        poster = item.optString("thumbnail"),
                        thumbnail = item.optString("thumbnail"),
                        duration = item.opt("duration"),
                        servers = serversOf(item.optJSONArray("servers")),
                        isScheduled = item.optBoolean("isScheduled", false),
                        isLastEpisode = item.optBoolean("isLastEpisode", false)
                    )
                )
            }
        }
        return if (episodes.isEmpty()) null else episodes
    }
}
