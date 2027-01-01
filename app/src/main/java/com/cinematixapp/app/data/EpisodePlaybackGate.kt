package com.cinematixapp.app.data

/**
 * البوابة الوحيدة بين «حلقة أُنتجت» و«حلقة تُشغَّل».
 *
 * السبب: الثابت كان مكتوباً على فرعٍ واحد في المشغّل — نجاح المحاولة الأولى —
 * فحين فشلت الأولى ونجحت الثانية لم يكن هناك فحص أصلاً. الحلقة الخاطئة التي
 * تصل من إعادة المحاولة أو من الكاش أو من أي مسار آخر كانت تُشغَّل بلا اعتراض،
 * ويظهر للمستخدم عملٌ لم يضغط عليه.
 *
 * القاعدة هنا واحدة: ما طُلب وما أُنتج يجب أن يكونا نفس الحلقة، وإلا فلا
 * تشغيل. لا استبدال، ولا «الأقرب»، ولا سقوط إلى حلقة أخرى.
 *
 * المقارنة تمرّ عبر [canonical] على الطرفين: الرقم بصيغته العشرية الكاملة،
 * بلا أُسّ وبلا أصفار زائدة. كان المعرّف نفسه يصل مرة `1766941646510.351`
 * ومرة `1.766941646510351E12`، فتفشل المقارنة النصّية على حلقة سليمة.
 */
object EpisodePlaybackGate {

    sealed class Resolution {
        /** الحلقة المطلوبة نفسها. */
        data class Accepted(val episode: Episode) : Resolution()

        /** لا جواب بعد: فشل قراءة، أو لا حلقة بهذا المعرّف. تُعاد المحاولة. */
        object Missing : Resolution()

        /** جواب، لكنه ليس ما طُلب. يُرفض التشغيل ويُسجَّل المعرّفان. */
        data class Mismatch(val tappedId: String, val resolvedId: String) : Resolution()
    }

    /** يقبل الحلقة إن كانت هي المطلوبة، ويصنّف كل نتيجة أخرى صراحة. */
    fun accept(tappedId: String, candidate: Episode?): Resolution {
        if (candidate == null) return Resolution.Missing
        val resolvedId = candidate.safeId
        return if (sameId(tappedId, resolvedId)) {
            Resolution.Accepted(candidate)
        } else {
            Resolution.Mismatch(tappedId.trim(), resolvedId)
        }
    }

    /** هل المعرّفان نفس الحلقة. فارغ لا يساوي فارغاً: لا تشغيل بمعرّف مجهول. */
    fun sameId(a: String, b: String): Boolean {
        val left = canonical(a)
        val right = canonical(b)
        return left.isNotEmpty() && left == right
    }

    /** الرقم بصيغته العشرية الكاملة، بلا أُسّ وبلا أصفار زائدة. */
    fun canonical(raw: String): String {
        val text = raw.trim()
        if (text.isEmpty()) return ""
        val asDouble = text.toDoubleOrNull() ?: return text
        return try {
            java.math.BigDecimal.valueOf(asDouble).stripTrailingZeros().toPlainString()
        } catch (_: Exception) {
            text
        }
    }
}
