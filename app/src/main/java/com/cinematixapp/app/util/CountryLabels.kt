package com.cinematixapp.app.util

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.cinematixapp.app.R

/**
 * أسماء الدول: اللوحة تكتبها بالعربية، والتطبيق يعرضها بلغة التطبيق.
 *
 * جدول ثابت في الكود، لا ترجمة آلية ولا طلب شبكة. المفتاح يقبل الاسم العربي
 * والإنجليزي معاً، فلو وصل الاسم بأي اللغتين عُرض باللغة المطلوبة. والقيمة
 * التي ليست في الجدول تُعرض كما هي: لا تخمين ولا حذف ولا نقل حروف.
 *
 * القيمة المخزّنة لا تتغيّر أبداً — هذا يعمل عند الرسم فقط.
 */
object CountryLabels {

    private val RES: Map<String, Int> = mapOf(
        "مصر" to R.string.country_eg, "Egypt" to R.string.country_eg,
        "الولايات المتحدة" to R.string.country_us, "United States" to R.string.country_us,
        "الولايات المتحدة الأمريكية" to R.string.country_us, "USA" to R.string.country_us,
        "تركيا" to R.string.country_tr, "Turkey" to R.string.country_tr,
        "المملكة المتحدة" to R.string.country_gb, "United Kingdom" to R.string.country_gb,
        "لبنان" to R.string.country_lb, "Lebanon" to R.string.country_lb,
        "الهند" to R.string.country_in, "India" to R.string.country_in,
        "كوريا الجنوبية" to R.string.country_kr, "South Korea" to R.string.country_kr,
        "السعودية" to R.string.country_sa, "Saudi Arabia" to R.string.country_sa,
        "إسبانيا" to R.string.country_es, "Spain" to R.string.country_es,
        "الكويت" to R.string.country_kw, "Kuwait" to R.string.country_kw,
        "أستراليا" to R.string.country_au, "Australia" to R.string.country_au,
        "الإمارات" to R.string.country_ae, "United Arab Emirates" to R.string.country_ae,
        "فرنسا" to R.string.country_fr, "France" to R.string.country_fr,
        "الصين" to R.string.country_cn, "China" to R.string.country_cn,
        "سوريا" to R.string.country_sy, "Syria" to R.string.country_sy,
        "المغرب" to R.string.country_ma, "Morocco" to R.string.country_ma,
        "كندا" to R.string.country_ca, "Canada" to R.string.country_ca,
        "المكسيك" to R.string.country_mx, "Mexico" to R.string.country_mx,
        "العراق" to R.string.country_iq, "Iraq" to R.string.country_iq,
        "الأردن" to R.string.country_jo, "Jordan" to R.string.country_jo,
        "فلسطين" to R.string.country_ps, "Palestine" to R.string.country_ps,
        "روسيا" to R.string.country_ru, "Russia" to R.string.country_ru,
        "جنوب أفريقيا" to R.string.country_za, "South Africa" to R.string.country_za,
        "هونغ كونغ" to R.string.country_hk, "Hong Kong" to R.string.country_hk,
        "ألمانيا" to R.string.country_de, "Germany" to R.string.country_de,
        "قطر" to R.string.country_qa, "Qatar" to R.string.country_qa,
        "البحرين" to R.string.country_bh, "Bahrain" to R.string.country_bh,
        "عمان" to R.string.country_om, "Oman" to R.string.country_om,
        "اليمن" to R.string.country_ye, "Yemen" to R.string.country_ye,
        "السودان" to R.string.country_sd, "Sudan" to R.string.country_sd,
        "تونس" to R.string.country_tn, "Tunisia" to R.string.country_tn,
        "الجزائر" to R.string.country_dz, "Algeria" to R.string.country_dz,
        "ليبيا" to R.string.country_ly, "Libya" to R.string.country_ly,
        "اليونان" to R.string.country_gr, "Greece" to R.string.country_gr,
        "إيطاليا" to R.string.country_it, "Italy" to R.string.country_it,
        "البرتغال" to R.string.country_pt, "Portugal" to R.string.country_pt,
        "هولندا" to R.string.country_nl, "Netherlands" to R.string.country_nl,
        "بلجيكا" to R.string.country_be, "Belgium" to R.string.country_be,
        "السويد" to R.string.country_se, "Sweden" to R.string.country_se,
        "النرويج" to R.string.country_no, "Norway" to R.string.country_no,
        "الدنمارك" to R.string.country_dk, "Denmark" to R.string.country_dk,
        "فنلندا" to R.string.country_fi, "Finland" to R.string.country_fi,
        "سويسرا" to R.string.country_ch, "Switzerland" to R.string.country_ch,
        "النمسا" to R.string.country_at, "Austria" to R.string.country_at,
        "بولندا" to R.string.country_pl, "Poland" to R.string.country_pl,
        "أيرلندا" to R.string.country_ie, "Ireland" to R.string.country_ie,
        "الأرجنتين" to R.string.country_ar, "Argentina" to R.string.country_ar,
        "البرازيل" to R.string.country_br, "Brazil" to R.string.country_br,
        "تشيلي" to R.string.country_cl, "Chile" to R.string.country_cl,
        "كولومبيا" to R.string.country_co, "Colombia" to R.string.country_co,
        "بيرو" to R.string.country_pe, "Peru" to R.string.country_pe,
        "اليابان" to R.string.country_jp, "Japan" to R.string.country_jp,
        "تايلاند" to R.string.country_th, "Thailand" to R.string.country_th,
        "إندونيسيا" to R.string.country_id, "Indonesia" to R.string.country_id,
        "ماليزيا" to R.string.country_my, "Malaysia" to R.string.country_my,
        "الفلبين" to R.string.country_ph, "Philippines" to R.string.country_ph,
        "باكستان" to R.string.country_pk, "Pakistan" to R.string.country_pk,
        "إيران" to R.string.country_ir, "Iran" to R.string.country_ir,
        "نيجيريا" to R.string.country_ng, "Nigeria" to R.string.country_ng,
        "كينيا" to R.string.country_ke, "Kenya" to R.string.country_ke,
        "نيوزيلندا" to R.string.country_nz, "New Zealand" to R.string.country_nz,
        "سنغافورة" to R.string.country_sg, "Singapore" to R.string.country_sg,
        "أوكرانيا" to R.string.country_ua, "Ukraine" to R.string.country_ua,
        "رومانيا" to R.string.country_ro, "Romania" to R.string.country_ro,
        "التشيك" to R.string.country_cz, "Czechia" to R.string.country_cz,
        "أيسلندا" to R.string.country_is, "Iceland" to R.string.country_is,
        "تايوان" to R.string.country_tw, "Taiwan" to R.string.country_tw,
        "فيتنام" to R.string.country_vn, "Vietnam" to R.string.country_vn,
        "قبرص" to R.string.country_cy, "Cyprus" to R.string.country_cy
    )

    /** تصنيف العمر: «جميع الأعمار» عربية في المخزون وتُعرض بلغة التطبيق */
    private val AGE_RES: Map<String, Int> = mapOf(
        "جميع الأعمار" to R.string.details_age_all_ages,
        "All ages" to R.string.details_age_all_ages
    )

    fun resourceId(stored: String): Int? = RES[stored.trim()]

    /** الاسم بلغة التطبيق، أو كما هو إن لم يكن في الجدول */
    fun label(context: Context, stored: String): String {
        val id = RES[stored.trim()] ?: return stored
        return context.getString(id)
    }

    fun ageRating(context: Context, stored: String): String {
        val id = AGE_RES[stored.trim()] ?: return stored
        return context.getString(id)
    }
}

@Composable
fun countryLabel(stored: String): String {
    val context = LocalContext.current
    return remember(stored, context) { CountryLabels.label(context, stored) }
}

@Composable
fun ageRatingLabel(stored: String): String {
    val context = LocalContext.current
    return remember(stored, context) { CountryLabels.ageRating(context, stored) }
}
