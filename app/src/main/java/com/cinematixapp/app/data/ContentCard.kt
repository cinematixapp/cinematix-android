package com.cinematixapp.app.data

import com.google.firebase.firestore.DocumentSnapshot

/**
 * إسقاط حقول المحتوى — الإسقاط الوحيد في التطبيق.
 *
 * يُبنى من مستند `content/{id}` مباشرة عند القراءة، ومن وثيقة الحمولة
 * (`app_status/home_payload`) حين توجد، فمخرجه واحد في الحالتين. ولم يبق
 * له مخزن مشتق على الخادم: `content_cards` كان نسخة بلا مولّد تلقائي،
 * فبقيت الأعمال بلا كروت والتطبيق يقرأ مجموعة فارغة.
 *
 * 31 حقلاً بالضبط، نسخة المشروع [PROJECTION_VERSION]. لا يُضاف حقل هنا.
 * ما ليس في الإسقاط (الوصف، المواسم، الحلقات، السيرفرات، الإعلان) يأتي من
 * مستند `content/{id}` في شاشة التفاصيل وحدها.
 */
data class ContentCard(
    val v: Int = 0,
    val id: String = "",
    val slug: String = "",
    val tmdbId: String = "",
    val title: String = "",
    val originalTitle: String = "",
    val logoUrl: String = "",
    val isLogoEnabled: Boolean = true,
    val poster: String = "",
    val backdrop: String = "",
    /**
     * صورة الخلفية للموبايل: الحقل الذي يضبطه من لوحة التحكم لهذا العمل.
     *
     * الكارت لم يكن يحمله، فكان `displayBackdrop` يقع دائماً على الصورة الأفقية في
     * الهيرو والكاروسيل، مهما اختار. ٣١٠ وثيقة من ٦٣٣ فيها الحقل مضبوطاً وكانت
     * تُعرض بالأفقية.
     */
    val mobileBackdropUrl: String = "",
    val horizontalPoster: String = "",
    val top10Poster: String = "",
    val bannerNote: String = "",
    val description: String = "",
    val alternativeTitles: List<String> = emptyList(),
    val trailerUrl: String = "",
    val enableMobileCrop: Boolean = false,
    /**
     * نقطة التركيز للقص على الموبايل. كانت الوثيقة تحملها والكارت يسقطها، فيعود
     * الهيرو إلى منتصف الصورة مهما اختار من لوحة التحكم. null يعني غير مضبوطة.
     */
    val mobileCropPositionX: Double? = null,
    val mobileCropPositionY: Double? = null,
    val latestSeasonPoster: String = "",
    val latestSeasonBackdrop: String = "",
    val latestSeasonLogoUrl: String = "",
    val type: String = "movie",
    val categories: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    /** مفتاح اللوحة لمصدر الطاقم: الغياب يعني TMDB */
    val castFromTmdb: Boolean = true,
    /** جواب زرّي الإعلان والتحميل، يأتي مع الكارت قبل المستند */
    val hasTrailer: Boolean = false,
    val hasDownload: Boolean = false,
    // هل الكارت يعرف الجواب فعلاً؟ مفتاح غائب يعني «لا رأي»، لا «لا يوجد»
    val hasTrailerKnown: Boolean = true,
    val hasDownloadKnown: Boolean = true,
    val country: String = "",
    val releaseYear: Int = 0,
    val rating: Double = 0.0,
    val views: Long = 0L,
    val visibility: String = "general",
    val status: String = "",
    val isUpcoming: Boolean = false,
    val isEpisodic: Boolean = false,
    val seasonCount: Int = 0,
    val episodeCount: Int = 0,
    val latestSeasonNumber: Int = 0,
    val hasUpcomingSeason: Boolean = false,
    val nextEpisodeAt: String = "",
    val lastEpisodeAt: String = "",
    val isScheduled: Boolean = false,
    val scheduledAt: String = "",
    val createdAt: String = "",
    val updatedAt: String = ""
) {

    /** يحوّل الكارت إلى نموذج العرض نفسه الذي تستخدمه الشاشات، بلا مواسم ولا حلقات. */
    fun toContent(): Content = Content(
        id = id,
        title = title,
        // latestSeasonLogoUrl حين يصل من الدالة؛ وإن غاب يبقى logoUrl كما هو
        logoUrl = latestSeasonLogoUrl.ifEmpty { logoUrl },
        isLogoEnabled = isLogoEnabled,
        // فن الموسم الأخير جاهز في الكارت: هذا ما كان applyLatestSeasonData
        // يفعله بقراءة المواسم، فلا تحتاج القوائم مواسم بعد اليوم
        poster = latestSeasonPoster.ifEmpty { poster },
        backdrop = latestSeasonBackdrop.ifEmpty { backdrop },
        mobileBackdropUrl = mobileBackdropUrl,
        horizontalPoster = horizontalPoster,
        top10Poster = top10Poster,
        description = description,
        alternativeTitles = alternativeTitles,
        trailerUrl = trailerUrl,
        enableMobileCrop = enableMobileCrop,
        mobileCropPositionX = mobileCropPositionX,
        mobileCropPositionY = mobileCropPositionY,
        rating = rating,
        releaseYear = releaseYear,
        type = type,
        categories = categories,
        genres = genres,
        cast = cast,
        castFromTmdb = castFromTmdb,
        hasTrailer = hasTrailer,
        hasDownload = hasDownload,
        hasTrailerKnown = hasTrailerKnown,
        hasDownloadKnown = hasDownloadKnown,
        bannerNote = bannerNote,
        originalTitle = originalTitle,
        slug = slug,
        tmdbId = tmdbId,
        country = country,
        isUpcoming = isUpcoming,
        visibility = visibility,
        views = views,
        // شارة عدد الحلقات على بطاقة المسلسل تقرأ هذا الحقل، وهو الفرع
        // الاحتياطي في getMaxEpisodeNumber أصلاً
        firestoreMaxEpisodeNumber = episodeCount,
        // مفتاح ترتيب كل صف تلقائي: بلا هذا يصبح updatedAt وحده هو المدخل
        // لمسلسل، فلا ترفع حلقة جديدة مسلسلها في «أحدث الإضافات»
        lastEpisodeAt = lastEpisodeAt.ifEmpty { null },
        scheduledAt = scheduledAt,
        isScheduled = isScheduled,
        createdAt = createdAt,
        updatedAt = updatedAt,
        cardEpisodic = isEpisodic,
        cardHasUpcomingSeason = hasUpcomingSeason,
        cardNextEpisodeAt = parseDate(nextEpisodeAt),
        cardLatestSeasonNumber = latestSeasonNumber,
        cardStatus = status
    )

    companion object {
        /** النسخة التي بُني لها هذا التطبيق. كارت بنسخة أخرى يعني مساراً قديماً. */
        const val PROJECTION_VERSION = 2

        fun fromSnapshot(doc: DocumentSnapshot): ContentCard =
            fromData(doc.id, doc.data.orEmpty())

        /**
         * نفس التحليل، من خريطة جاهزة بدل وثيقة.
         *
         * يحتاجه مسار الحمولة الواحدة: الكتالوج كله يصل في وثيقة واحدة، كل
         * بطاقة فيه خريطة، فتُمرَّر هنا بدل أن تُقرأ وثيقةً وثيقة. الحقول
         * والقواعد هي نفسها في المسارين، فلا يختلف المعنى بينهما.
         */
        fun fromData(documentId: String, data: Map<String, Any?>): ContentCard {
            fun s(key: String): String = (data[key] as? String)?.trim() ?: ""
            fun b(key: String): Boolean = data[key] as? Boolean ?: false
            fun i(key: String): Int = (data[key] as? Number)?.toInt() ?: 0
            fun d(key: String): Double? = (data[key] as? Number)?.toDouble()
            fun names(key: String): List<String> =
                (data[key] as? List<*>)?.mapNotNull { it as? String }?.filter { it.isNotBlank() }
                    ?: emptyList()
            // نفس قاعدة SupabaseContent حرفياً، فلا يختلف معنى hasDownload
            // بين مسار الحمولة ومسار المستند
            fun anyDownload(): Boolean {
                val rows = data["servers"] as? List<*> ?: return false
                val isConcert = data["isConcert"] as? Boolean ?: false
                return rows.any { row ->
                    val m = row as? Map<*, *> ?: return@any false
                    val active = m["isActive"] as? Boolean ?: false
                    val url = (m["downloadUrl"] as? String)?.trim().orEmpty()
                    (active || isConcert) && url.isNotEmpty()
                }
            }

            return ContentCard(
                v = i("v"),
                id = s("id").ifEmpty { documentId },
                slug = s("slug"),
                tmdbId = s("tmdbId"),
                title = s("title"),
                originalTitle = s("originalTitle"),
                logoUrl = s("logoUrl"),
                isLogoEnabled = data["isLogoEnabled"] as? Boolean ?: true,
                poster = s("poster"),
                backdrop = s("backdrop"),
                mobileBackdropUrl = s("mobileBackdropUrl"),
                horizontalPoster = s("horizontalPoster"),
                top10Poster = s("top10Poster"),
                bannerNote = s("bannerNote"),
                description = s("description"),
                alternativeTitles = names("alternativeTitles"),
                trailerUrl = s("trailerUrl"),
                enableMobileCrop = b("enableMobileCrop"),
                mobileCropPositionX = d("mobileCropPositionX"),
                mobileCropPositionY = d("mobileCropPositionY"),
                latestSeasonPoster = s("latestSeasonPoster"),
                latestSeasonBackdrop = s("latestSeasonBackdrop"),
                latestSeasonLogoUrl = s("latestSeasonLogoUrl"),
                type = s("type").ifEmpty { "movie" },
                categories = names("categories"),
                genres = names("genres"),
                cast = names("cast"),
                castFromTmdb = if (data.containsKey("castFromTmdb")) b("castFromTmdb") else true,
                // الكارت يحمل الجوابين. وإن لم يحملهما (حمولة قديمة) يُحسب
                // الإعلان من حقوله الموجودة فعلاً، فلا يعتمد الزر على إعادة بناء
                hasTrailer = if (data.containsKey("hasTrailer")) b("hasTrailer")
                    else s("trailerUrl").isNotBlank() || s("adLink").isNotBlank(),
                hasDownload = if (data.containsKey("hasDownload")) b("hasDownload")
                    else anyDownload(),
                // الكارت يعرف الجواب إن حمل المفتاح، أو حمل ما يُحسب منه.
                // غير ذلك: لا رأي، والمستند هو الذي يحسم - مرة واحدة
                hasTrailerKnown = data.containsKey("hasTrailer") ||
                    s("trailerUrl").isNotBlank() || s("adLink").isNotBlank(),
                hasDownloadKnown = data.containsKey("hasDownload") ||
                    (data["servers"] as? List<*>)?.isNotEmpty() == true,
                country = s("country"),
                releaseYear = i("releaseYear"),
                rating = (data["rating"] as? Number)?.toDouble() ?: 0.0,
                views = (data["views"] as? Number)?.toLong() ?: 0L,
                visibility = s("visibility").ifEmpty { "general" },
                status = s("status"),
                isUpcoming = b("isUpcoming"),
                isEpisodic = b("isEpisodic"),
                seasonCount = i("seasonCount"),
                episodeCount = i("episodeCount"),
                latestSeasonNumber = i("latestSeasonNumber"),
                hasUpcomingSeason = b("hasUpcomingSeason"),
                nextEpisodeAt = s("nextEpisodeAt"),
                lastEpisodeAt = s("lastEpisodeAt"),
                isScheduled = b("isScheduled"),
                scheduledAt = s("scheduledAt"),
                createdAt = s("createdAt"),
                updatedAt = s("updatedAt")
            )
        }
    }
}
