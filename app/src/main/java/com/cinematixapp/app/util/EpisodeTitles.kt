package com.cinematixapp.app.util

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.cinematixapp.app.R

/**
 * عنوان الحلقة كما يُعرض: العدد بلغة التطبيق، لا كما خُزّن.
 *
 * كل عنوان في الكتالوج الحالي مكتوب «الحلقة N» — 10,525 حلقة، ولا عنوان
 * حقيقي واحد — وهو نص مولَّد من رقم الحلقة، فوجب أن يُبنى في التطبيق بلغة
 * التطبيق: «الحلقة 4» بالعربية و"Episode 4" بالإنجليزية.
 *
 * العنوان الحقيقي (أي نص لا يطابق النمط) يُعرض كما خُزّن، بلا تغيير. والقيمة
 * المخزّنة لا تُمسّ.
 */
object EpisodeTitles {

    /** «الحلقة 12» أو «الحلقة ١٢» أو «الحلقة12» */
    private val PATTERN = Regex("^\\s*الحلقة\\s*([0-9٠-٩]+)\\s*$")

    private val ARABIC_DIGITS = mapOf(
        '٠' to 0, '١' to 1, '٢' to 2, '٣' to 3, '٤' to 4,
        '٥' to 5, '٦' to 6, '٧' to 7, '٨' to 8, '٩' to 9
    )

    fun isGenerated(title: String): Boolean = PATTERN.matches(title)

    private fun numberIn(title: String): Int {
        val raw = PATTERN.find(title)?.groupValues?.getOrNull(1) ?: return 0
        return raw.fold(0) { acc, c -> acc * 10 + (ARABIC_DIGITS[c] ?: (c - '0')) }
    }

    /**
     * الرقم الذي يُعرض للحلقة: من العنوان المولَّد إن حمل رقماً، وإلا رقم
     * الحلقة نفسه. صفر يعني «عنوان حقيقي، اعرضه كما هو».
     */
    fun displayNumber(title: String, episodeNumber: Int): Int {
        if (title.isNotBlank() && !isGenerated(title)) return 0
        val n = numberIn(title).let { if (it > 0) it else episodeNumber }
        return if (n > 0) n else 0
    }

    fun label(context: Context, title: String, episodeNumber: Int): String {
        val n = displayNumber(title, episodeNumber)
        if (n <= 0) return title
        return context.getString(R.string.player_episode_number, n.toString())
    }
}

@Composable
fun episodeTitleLabel(title: String, episodeNumber: Int): String {
    val context = LocalContext.current
    return remember(title, episodeNumber, context) { EpisodeTitles.label(context, title, episodeNumber) }
}
