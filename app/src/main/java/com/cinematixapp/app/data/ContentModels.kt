@file:Suppress("SpellCheckingInspection")
package com.cinematixapp.app.data

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import androidx.compose.ui.graphics.Color

val DEFAULT_EXCLUDED_DISPLAY_CATEGORIES = listOf(
    "افلام عربية", "افلام تركية", "افلام اجنبية", "افلام هندية", "افلام أنميشن", "افلام العيد",
    "مسلسلات عربية", "مسلسلات تركية", "مسلسلات اجنبية", "رمضان", "حصرياً لرمضان", "مسلسلات رمضان",
    "قريباً", "برامج تلفزيونية", "برامج رمضان", "مسرحيات", "حفلات", "مسلسلات أنيميشن", "مسلسلات أنميشن",
    "مسلسلات انميشن", "مسلسلات أطفال", "مسلسلات اطفال", "أفلام أنيميشن", "افلام أنميشن", "افلام انميشن",
    "أفلام أطفال", "افلام اطفال", "تركي مدبلج", "أجنبي", "اجنبي", "عربي", "تركي", "برامج",
    "مسلسلات آسيوية", "مسلسلات اسيوية", "أفلام آسيوية", "افلام اسيوية", "أفلام آسيويه", "افلام اسيويه",
    "Netflix", "Disney+", "MBC شاهد", "WATCH IT", "HBO max", "apple tv", "hulu", "OSN+",
    "Amazon Prime", "Paramount+", "Starzplay", "Crunchyroll", "TOD", "Yango Play", "Peacock", "Discovery+"
)

/**
 * قائمة التصنيفات المخفية أصبحت قابلة للتغيير من لوحة التحكم (settings/site).
 * هذه هي القيمة الافتراضية إن لم يكتبها الخادم.
 */
object DisplayCategories {
    @Volatile
    var excluded: List<String> = DEFAULT_EXCLUDED_DISPLAY_CATEGORIES
}


/**
 * زمن التعليق، من عمود كتب أرقاماً وكتب نصوصاً رقمية أيضاً (صفوف قديمة، وصفوف كتبها
 * عميل آخر). كان النوع Long مباشرة، فصف واحد فيه "1700000000000" كنص يُفشل فك ترميز
 * الصفحة كلها: لا تعليق واحد يظهر، ولا رسالة تقول لماذا. القيمة غير المقروءة تصير صفراً
 * فتُرتَّب في آخر القائمة، وهي النتيجة الوحيدة التي تُبقي بقية التعليقات على الشاشة.
 */
object EpochMillisSerializer : KSerializer<Long> {
    override val descriptor = PrimitiveSerialDescriptor("EpochMillis", PrimitiveKind.LONG)

    override fun deserialize(decoder: Decoder): Long {
        val json = decoder as? JsonDecoder ?: return decoder.decodeLong()
        return when (val element = json.decodeJsonElement()) {
            // content هو النصّ في الحالتين: الرقم 1700000000000 والنصّ "1700000000000"
            // يعطيان النصّ نفسه، فيُقرأ مرة واحدة. "1700000000000.0" يُقرأ كعدد ثم يُقطع.
            is JsonPrimitive -> element.content.trim().toLongOrNull()
                ?: element.content.trim().toDoubleOrNull()?.toLong()
                ?: 0L
            else -> 0L
        }
    }

    override fun serialize(encoder: Encoder, value: Long) {
        if (encoder is JsonEncoder) encoder.encodeJsonElement(JsonPrimitive(value))
        else encoder.encodeLong(value)
    }
}

@Serializable
@IgnoreExtraProperties
data class Comment(
    @SerialName("id") val id: String = "",
    @SerialName("content_id") val contentId: String = "",
    @SerialName("user_id") val userId: String = "",
    @SerialName("user_name") val userName: String = "مستخدم",
    @SerialName("user_image") val userImage: String = "",
    @SerialName("comment_text") val text: String = "",
    @SerialName("timestamp") @Serializable(with = EpochMillisSerializer::class) val safeTimestamp: Long = System.currentTimeMillis(),
    @SerialName("parent_id") val parentId: String? = null
)

@Serializable
data class NewComment(
    @SerialName("id") val id: String = java.util.UUID.randomUUID().toString(),
    @SerialName("content_id") val contentId: String,
    @SerialName("user_id") val userId: String = "",
    @SerialName("user_name") val userName: String,
    @SerialName("user_image") val userImage: String,
    @SerialName("comment_text") val text: String,
    @SerialName("timestamp") val safeTimestamp: Long = System.currentTimeMillis(),
    @SerialName("parent_id") val parentId: String? = null
)

@Serializable
data class NewNotification(
    @SerialName("id") val id: String = java.util.UUID.randomUUID().toString(),
    @SerialName("user_id") val userId: String, // Recipient ID
    @SerialName("title") val title: String,
    @SerialName("message") val message: String,
    @SerialName("content_id") val contentId: String? = null,
    @SerialName("parent_comment_id") val parentCommentId: String? = null,
    @SerialName("timestamp") val timestamp: Long = System.currentTimeMillis(),
    @SerialName("is_read") val isRead: Boolean = false
)

@Serializable
data class Profile(
    @SerialName("id") val id: String,
    @SerialName("fcm_token") val fcmToken: String? = null,
    @SerialName("updated_at") val updatedAt: Long = System.currentTimeMillis()
)

data class DataWithMetadata<T>(
    val data: T,
    val isFromCache: Boolean
)

@IgnoreExtraProperties
data class Trailer(
    @get:PropertyName("id") @set:PropertyName("id") var id: String = "",
    @get:PropertyName("title") @set:PropertyName("title") var title: String? = null,
    @get:PropertyName("thumbnail") @set:PropertyName("thumbnail") var thumbnail: String? = null,
    @get:PropertyName("url") @set:PropertyName("url") var url: String = "",
    @get:PropertyName("duration") @set:PropertyName("duration") var duration: String? = null
)

@IgnoreExtraProperties
data class Server(
    @get:PropertyName("id") @set:PropertyName("id") var id: Any? = null,
    @get:PropertyName("isActive") @set:PropertyName("isActive") var isActive: Boolean = true,
    @get:PropertyName("name") @set:PropertyName("name") var name: String = "",
    @get:PropertyName("url") @set:PropertyName("url") var url: String = "",
    @get:PropertyName("downloadUrl") @set:PropertyName("downloadUrl") var downloadUrl: String = "",
    @get:PropertyName("headers") @set:PropertyName("headers") var headers: Map<String, String>? = null
) {
    val safeId: String get() = safeString(id)
}

@IgnoreExtraProperties
data class Episode(
    @get:PropertyName("id") @set:PropertyName("id") var id: Any? = null,
    @get:PropertyName("seriesId") @set:PropertyName("seriesId") var seriesId: Any? = null,
    @get:PropertyName("title") @set:PropertyName("title") var title: String = "",
    @get:PropertyName("description") @set:PropertyName("description") var description: String = "",
    @get:PropertyName("episodeNumber") @set:PropertyName("episodeNumber") var episodeNumber: Any? = null,
    @get:PropertyName("seasonNumber") @set:PropertyName("seasonNumber") var seasonNumber: Any? = null,
    @get:PropertyName("poster") @set:PropertyName("poster") var poster: String = "",
    @get:PropertyName("thumbnail") @set:PropertyName("thumbnail") var thumbnail: String = "",
    @get:PropertyName("duration") @set:PropertyName("duration") var duration: Any? = null,
    @get:PropertyName("servers") @set:PropertyName("servers") var servers: List<Server> = emptyList(),
    @get:PropertyName("createdAt") @set:PropertyName("createdAt") var createdAt: Any? = null,
    @get:PropertyName("updatedAt") @set:PropertyName("updatedAt") var updatedAt: Any? = null,
    @get:PropertyName("scheduledAt") @set:PropertyName("scheduledAt") var scheduledAt: Any? = null,
    @get:PropertyName("publishDate") @set:PropertyName("publishDate") var publishDate: Any? = null,
    @get:PropertyName("isScheduled") @set:PropertyName("isScheduled") var isScheduled: Any? = false,
    @get:PropertyName("notifyOnPublish") @set:PropertyName("notifyOnPublish") var notifyOnPublish: Boolean = false,

    // UI Badges & Logic
    var isNew: Boolean = false,
    @get:PropertyName("isLastEpisode") @set:PropertyName("isLastEpisode") var isLastEpisode: Boolean = false,
    var isTranslated: Boolean = true,
    var badgeText: String = "",
    var progress: Float = 0f,
    var isWatched: Boolean = false
) {
    val safeId: String get() = safeString(id)
    val safeSeriesId: String get() = safeString(seriesId)

    val safeEpisodeNumber: Int get() = try {
        val num = safeInt(episodeNumber)
        if (num > 0) num else {
            val safeTitle = (title as String?) ?: ""
            val extracted = safeTitle.filter { it.isDigit() }.toIntOrNull()
            extracted ?: 0
        }
    } catch (_: Exception) { 0 }

    val safeSeasonNumber: Int get() = safeInt(seasonNumber)

    val displayDuration: String get() = try {
        when (val d = duration) {
            is Number -> d.toString()
            is String -> d
            else -> ""
        }
    } catch (_: Exception) { "" }

    fun shouldDisplay(isAdmin: Boolean = false): Boolean {
        // قاعدة الظهور الواحدة موجودة في SchedulerHelper فقط
        return try {
            com.cinematixapp.app.utils.SchedulerHelper.shouldDisplay(safeBoolean(isScheduled), scheduledAt, isAdmin)
        } catch (_: Exception) {
            // عند فشل قراءة التاريخ: لا نكشف عملاً مجدولاً بالخطأ
            try { isAdmin || !safeBoolean(isScheduled) } catch (_: Exception) { false }
        }
    }
}

@IgnoreExtraProperties
data class Season(
    @get:PropertyName("id") @set:PropertyName("id") var id: Any? = null,
    @get:PropertyName("seasonNumber") @set:PropertyName("seasonNumber") var seasonNumber: Any? = null,
    @get:PropertyName("title") @set:PropertyName("title") var title: String = "",
    @get:PropertyName("description") @set:PropertyName("description") var description: String = "",
    @get:PropertyName("backdrop") @set:PropertyName("backdrop") var backdrop: String = "",
    @get:PropertyName("poster") @set:PropertyName("poster") var poster: String = "",
    @get:PropertyName("logoUrl") @set:PropertyName("logoUrl") var logoUrl: String = "",
    @get:PropertyName("releaseYear") @set:PropertyName("releaseYear") var releaseYear: Any? = null,
    @get:PropertyName("mobileImageUrl") @set:PropertyName("mobileImageUrl") var mobileImageUrl: String = "",
    @get:PropertyName("trailerUrl") @set:PropertyName("trailerUrl") var trailerUrl: String? = null,
    @get:PropertyName("adLink") @set:PropertyName("adLink") var adLink: String = "",
    @get:PropertyName("isUpcoming") @set:PropertyName("isUpcoming") var isUpcoming: Boolean? = false,
    @get:PropertyName("status") @set:PropertyName("status") var status: String? = null,
    @get:PropertyName("enableMobileCrop") @set:PropertyName("enableMobileCrop") var enableMobileCrop: Boolean = false,
    @get:PropertyName("mobileCropPositionX") @set:PropertyName("mobileCropPositionX") var mobileCropPositionX: Double? = null,
    @get:PropertyName("mobileCropPositionY") @set:PropertyName("mobileCropPositionY") var mobileCropPositionY: Double? = null,
    @get:PropertyName("horizontalPoster") @set:PropertyName("horizontalPoster") var horizontalPoster: String? = null,
    @get:PropertyName("flipBackdrop") @set:PropertyName("flipBackdrop") var flipBackdrop: Boolean = false,
    @get:PropertyName("trailers") @set:PropertyName("trailers") var trailers: List<Trailer> = emptyList(),
    @get:PropertyName("episodes") var episodes: List<Episode> = emptyList()
) {
    val safeId: String get() = safeString(id)
    val safeSeasonNumber: Int get() = safeInt(seasonNumber)
    val safeReleaseYear: Int get() = safeInt(releaseYear)
    val displayBackdrop: String get() = try {
        val mobile = (mobileImageUrl as String?) ?: ""
        val back = (backdrop as String?) ?: ""
        mobile.ifEmpty { back }
    } catch (_: Exception) { "" }
}

@IgnoreExtraProperties
data class StartupAd(
    @get:PropertyName("id") @set:PropertyName("id") var id: String = "",
    @get:PropertyName("name") @set:PropertyName("name") var name: String = "",
    @get:PropertyName("imageUrlPc") @set:PropertyName("imageUrlPc") var imageUrlPc: String = "",
    @get:PropertyName("imageUrlMobile") @set:PropertyName("imageUrlMobile") var imageUrlMobile: String = "",
    @get:PropertyName("isActive") @set:PropertyName("isActive") var isActive: Boolean = true,
    @get:PropertyName("linkType") @set:PropertyName("linkType") var linkType: String = "none",
    @get:PropertyName("targetContentId") @set:PropertyName("targetContentId") var targetContentId: String? = null,
    @get:PropertyName("externalUrl") @set:PropertyName("externalUrl") var externalUrl: String? = null,
    @get:PropertyName("updatedAt") @set:PropertyName("updatedAt") var updatedAt: Any? = null,
    @get:PropertyName("logoUrl") @set:PropertyName("logoUrl") var logoUrl: String = "",
    @get:PropertyName("subtitle") @set:PropertyName("subtitle") var subtitle: String = "",
    @get:PropertyName("description") @set:PropertyName("description") var description: String = "",
    @get:PropertyName("genres") @set:PropertyName("genres") var genres: String = "",
    @get:PropertyName("isExclusive") @set:PropertyName("isExclusive") var isExclusive: Boolean = false
)

@IgnoreExtraProperties
data class AppConfig(
    @get:PropertyName("isMaintenanceModeEnabled") @set:PropertyName("isMaintenanceModeEnabled") var isMaintenanceModeEnabled: Boolean = false,
    @get:PropertyName("enableDynamicColors") @set:PropertyName("enableDynamicColors") var enableDynamicColors: Boolean = true,
    @get:PropertyName("showDetailPageComments") @set:PropertyName("showDetailPageComments") var showDetailPageComments: Boolean = true,
    @get:PropertyName("showTelegramBadge") @set:PropertyName("showTelegramBadge") var showTelegramBadge: Boolean = true,
    @get:PropertyName("telegramChannelUrl") @set:PropertyName("telegramChannelUrl") var telegramChannelUrl: String = ""
)

@IgnoreExtraProperties
data class MaintenanceConfig(
    @get:PropertyName("isMaintenance") @set:PropertyName("isMaintenance") var isMaintenance: Boolean = false,
    @get:PropertyName("maintenanceTitle") @set:PropertyName("maintenanceTitle") var maintenanceTitle: String = "وضع الصيانة",
    @get:PropertyName("maintenanceMessage") @set:PropertyName("maintenanceMessage") var maintenanceMessage: String = "التطبيق يخضع لعملية صيانة وتحديث شامل، سنعود قريباً!",
    @get:PropertyName("expectedEndTime") @set:PropertyName("expectedEndTime") var expectedEndTime: String? = null,
    @get:PropertyName("supportUrl") @set:PropertyName("supportUrl") var supportUrl: String? = null,
    @get:PropertyName("minAppVersion") @set:PropertyName("minAppVersion") var minAppVersion: String? = null
)

@IgnoreExtraProperties
data class SiteSettings(
    @get:PropertyName("showTop10Home") @set:PropertyName("showTop10Home") var showTop10Home: Boolean = false,
    @get:PropertyName("showTop10Movies") @set:PropertyName("showTop10Movies") var showTop10Movies: Boolean = false,
    @get:PropertyName("showTop10Series") @set:PropertyName("showTop10Series") var showTop10Series: Boolean = false,
    @get:PropertyName("showTop10Kids") @set:PropertyName("showTop10Kids") var showTop10Kids: Boolean = false,
    @get:PropertyName("showTop10Ramadan") @set:PropertyName("showTop10Ramadan") var showTop10Ramadan: Boolean = false,
    @get:PropertyName("showTop10Soon") @set:PropertyName("showTop10Soon") var showTop10Soon: Boolean = false,
    @get:PropertyName("enableDynamicColors") @set:PropertyName("enableDynamicColors") var enableDynamicColors: Boolean = true,
    @get:PropertyName("appConfig") @set:PropertyName("appConfig") var appConfig: AppConfig = AppConfig(),
    @get:PropertyName("startupAds") @set:PropertyName("startupAds") var startupAds: List<StartupAd> = emptyList(),
    /** تصنيفات لا تُعرض في الواجهة (تُدار من لوحة التحكم) */
    @get:PropertyName("excludedDisplayCategories") @set:PropertyName("excludedDisplayCategories")
    var excludedDisplayCategories: List<String> = emptyList()
) {
    fun isTop10EnabledForPage(pageKey: String): Boolean {
        return when (pageKey) {
            "home" -> showTop10Home
            "movies" -> showTop10Movies
            "series" -> showTop10Series
            "kids" -> showTop10Kids
            "ramadan" -> showTop10Ramadan
            "soon" -> showTop10Soon
            else -> false
        }
    }
}

@IgnoreExtraProperties
data class Top10Document(
    @get:PropertyName("home") @set:PropertyName("home") var home: List<PinnedItem> = emptyList(),
    @get:PropertyName("movies") @set:PropertyName("movies") var movies: List<PinnedItem> = emptyList(),
    @get:PropertyName("series") @set:PropertyName("series") var series: List<PinnedItem> = emptyList(),
    @get:PropertyName("kids") @set:PropertyName("kids") var kids: List<PinnedItem> = emptyList(),
    @get:PropertyName("ramadan") @set:PropertyName("ramadan") var ramadan: List<PinnedItem> = emptyList(),
    @get:PropertyName("soon") @set:PropertyName("soon") var soon: List<PinnedItem> = emptyList()
) {
    fun getItemsForPage(pageKey: String): List<PinnedItem> {
        return when (pageKey) {
            "home" -> home
            "movies" -> movies
            "series" -> series
            "kids" -> kids
            "ramadan" -> ramadan
            "soon" -> soon
            else -> emptyList()
        }
    }
}

@IgnoreExtraProperties
data class PinnedItem(
    @get:PropertyName("contentId") @set:PropertyName("contentId") var contentId: Any? = null,
    @get:PropertyName("bannerNote") @set:PropertyName("bannerNote") var bannerNote: String = ""
) {
    val safeContentId: String get() = safeString(contentId)
}

@IgnoreExtraProperties
data class PinnedDocument(
    @get:PropertyName("home") @set:PropertyName("home") var home: List<PinnedItem> = emptyList(),
    @get:PropertyName("movies") @set:PropertyName("movies") var movies: List<PinnedItem> = emptyList(),
    @get:PropertyName("series") @set:PropertyName("series") var series: List<PinnedItem> = emptyList(),
    @get:PropertyName("kids") @set:PropertyName("kids") var kids: List<PinnedItem> = emptyList(),
    @get:PropertyName("ramadan") @set:PropertyName("ramadan") var ramadan: List<PinnedItem> = emptyList(),
    @get:PropertyName("soon") @set:PropertyName("soon") var soon: List<PinnedItem> = emptyList()
) {
    fun getItemsForPage(pageKey: String): List<PinnedItem> {
        return when (pageKey) {
            "home" -> home
            "movies" -> movies
            "series" -> series
            "kids" -> kids
            "ramadan" -> ramadan
            "soon" -> soon
            else -> emptyList()
        }
    }
}

@IgnoreExtraProperties
data class Person(
    @get:PropertyName("id") @set:PropertyName("id") var id: Any? = null,
    @get:PropertyName("name") @set:PropertyName("name") var name: String = "",
    @get:PropertyName("image") @set:PropertyName("image") var image: String = ""
) {
    val safeId: String get() = safeString(id)
}

@IgnoreExtraProperties
data class Content(
    @get:PropertyName("id") @set:PropertyName("id") var id: Any? = null,
    @get:PropertyName("title") @set:PropertyName("title") var title: String = "",
    @get:PropertyName("description") @set:PropertyName("description") var description: String = "",
    @get:PropertyName("poster") @set:PropertyName("poster") var poster: String = "",
    @get:PropertyName("backdrop") @set:PropertyName("backdrop") var backdrop: String = "",
    @get:PropertyName("mobileBackdropUrl") @set:PropertyName("mobileBackdropUrl") var mobileBackdropUrl: String = "",
    @get:PropertyName("logoUrl") @set:PropertyName("logoUrl") var logoUrl: String = "",
    @get:PropertyName("isLogoEnabled") @set:PropertyName("isLogoEnabled") var isLogoEnabled: Boolean = true,
    @get:PropertyName("rating") @set:PropertyName("rating") var rating: Any? = null,
    @get:PropertyName("releaseYear") @set:PropertyName("releaseYear") var releaseYear: Any? = null,
    @get:PropertyName("type") @set:PropertyName("type") var type: String = "movie",
    @get:PropertyName("categories") @set:PropertyName("categories") var categories: List<String> = emptyList(),
    @get:PropertyName("genres") @set:PropertyName("genres") var genres: List<String> = emptyList(),
    @get:PropertyName("cast") @set:PropertyName("cast") var cast: List<String> = emptyList(),
    /**
     * مفتاح اللوحة لكل عمل: true = الطاقم من TMDB، false = من هذا المستند وحده.
     * الغياب يعني true: كل عمل قديم بلا المفتاح يتصرّف كما كان
     */
    @get:PropertyName("castFromTmdb") @set:PropertyName("castFromTmdb") var castFromTmdb: Boolean = true,
    /**
     * هل لهذا العمل إعلان وسيرفر تحميل؟ يأتي الجواب مع الكارت، فصفّ الأزرار
     * يُبنى نهائياً من أول رسم — لا زر باهت ينتظر ولا زر يظهر ثم يختفي
     */
    @get:PropertyName("hasTrailer") @set:PropertyName("hasTrailer") var hasTrailer: Boolean = false,
    @get:PropertyName("hasDownload") @set:PropertyName("hasDownload") var hasDownload: Boolean = false,
    // كارت قديم بلا مفتاح لا يقول «لا يوجد»، بل «لا أعرف»
    @get:Exclude @set:Exclude var hasTrailerKnown: Boolean = true,
    @get:Exclude @set:Exclude var hasDownloadKnown: Boolean = true,
    @get:PropertyName("bannerNote") @set:PropertyName("bannerNote") var bannerNote: String = "",
    @get:PropertyName("ageRating") @set:PropertyName("ageRating") var ageRating: String? = null,
    @get:PropertyName("duration") @set:PropertyName("duration") var duration: String? = null,
    @get:PropertyName("episodeDuration") @set:PropertyName("episodeDuration") var episodeDuration: String? = null,
    @get:PropertyName("originalTitle") @set:PropertyName("originalTitle") var originalTitle: String = "",
    @get:PropertyName("alternativeTitles") @set:PropertyName("alternativeTitles") var alternativeTitles: List<String> = emptyList(),
    @get:PropertyName("seasons") @set:PropertyName("seasons") var seasons: List<Season> = emptyList(),
    @get:PropertyName("isNew") @set:PropertyName("isNew") var isNew: Boolean = false,
    @get:PropertyName("createdAt") @set:PropertyName("createdAt") var createdAt: Any? = null,
    @get:PropertyName("updatedAt") @set:PropertyName("updatedAt") var updatedAt: Any? = null,
    @get:PropertyName("lastEpisodeAt") @set:PropertyName("lastEpisodeAt") var lastEpisodeAt: Any? = null,
    @get:PropertyName("scheduledAt") @set:PropertyName("scheduledAt") var scheduledAt: Any? = null,
    @get:PropertyName("isScheduled") @set:PropertyName("isScheduled") var isScheduled: Any? = false,
    @get:PropertyName("servers") @set:PropertyName("servers") var servers: List<Server> = emptyList(),
    @get:PropertyName("slug") @set:PropertyName("slug") var slug: String = "",
    @get:PropertyName("tmdbId") @set:PropertyName("tmdbId") var tmdbId: Any? = null,
    @get:PropertyName("director") @set:PropertyName("director") var director: String? = null,
    @get:PropertyName("writer") @set:PropertyName("writer") var writer: String? = null,
    @get:PropertyName("country") @set:PropertyName("country") var country: String? = null,
    @get:PropertyName("trailerUrl") @set:PropertyName("trailerUrl") var trailerUrl: String? = null,
    @get:PropertyName("adLink") @set:PropertyName("adLink") var adLink: String = "",
    @get:PropertyName("isUpcoming") @set:PropertyName("isUpcoming") var isUpcoming: Boolean = false,
    @get:PropertyName("visibility") @set:PropertyName("visibility") var visibility: String? = null,
    @get:PropertyName("notifyOnPublish") @set:PropertyName("notifyOnPublish") var notifyOnPublish: Boolean = false,
    @get:PropertyName("top10Poster") @set:PropertyName("top10Poster") var top10Poster: String? = null,
    @get:PropertyName("horizontalPoster") @set:PropertyName("horizontalPoster") var horizontalPoster: String? = null,
    @get:PropertyName("flipBackdrop") @set:PropertyName("flipBackdrop") var flipBackdrop: Boolean = false,
    @get:PropertyName("enableMobileCrop") @set:PropertyName("enableMobileCrop") var enableMobileCrop: Boolean = false,
    @get:PropertyName("mobileCropPositionX") @set:PropertyName("mobileCropPositionX") var mobileCropPositionX: Double? = null,
    @get:PropertyName("mobileCropPositionY") @set:PropertyName("mobileCropPositionY") var mobileCropPositionY: Double? = null,
    @get:PropertyName("maxEpisodeNumber") @set:PropertyName("maxEpisodeNumber") var firestoreMaxEpisodeNumber: Any? = null,
    @get:PropertyName("trailers") @set:PropertyName("trailers") var trailers: List<Trailer> = emptyList(),
    @get:PropertyName("views") @set:PropertyName("views") var views: Any? = null,
    // حقول تأتي من الكارت وحده. مستند content لا يحملها، فتبقى بقيمها الافتراضية
    // عند القراءة الكاملة، وتُحمل عبر copy() كما هي.
    @get:PropertyName("cardEpisodic") @set:PropertyName("cardEpisodic") var cardEpisodic: Boolean = false,
    @get:PropertyName("cardHasUpcomingSeason") @set:PropertyName("cardHasUpcomingSeason") var cardHasUpcomingSeason: Boolean = false,
    @get:PropertyName("cardNextEpisodeAt") @set:PropertyName("cardNextEpisodeAt") var cardNextEpisodeAt: Long = 0L,
    @get:PropertyName("cardLatestSeasonNumber") @set:PropertyName("cardLatestSeasonNumber") var cardLatestSeasonNumber: Int = 0,
    @get:PropertyName("cardStatus") @set:PropertyName("cardStatus") var cardStatus: String = ""
) {
    val safeId: String get() = safeString(id)
    val safeRating: String get() = try { rating?.toString() ?: "0.0" } catch (_: Exception) { "0.0" }
    val safeReleaseYear: Int get() = safeInt(releaseYear)
    val safeViews: Long get() = safeLong(views)

    // الكارت يعرف الإجابة بدقة (يشمل الأنيمي والمسلسلات ذات المواسم)،
    // فنأخذها منه إن وُجدت وإلا نوع العمل كما كان
    val isEpisodic: Boolean get() = cardEpisodic || type == "series" || type == "program"

    /**
     * يحسب متوسط مدة الحلقات بشكل ذكي إذا كانت مدة العمل الأساسية غير متوفرة.
     * تم تحسينه لمنع الوميض وضمان دقة الحساب.
     */
    // getter لا `by lazy`: الخاصية المفوضة تُنشئ حقلاً مخفياً اسمه
    // smartDuration$delegate، وGson يكتبه في ملف الكاش ثم يرفض قراءته
    // ("Interfaces can't be instantiated ... kotlin.Lazy")، فيُحذف الملف
    // وتضيع نسخة الجهاز كلها. لا شيء يستحق التخزين المؤقت هنا: حساب نصّي
    // رخيص يُعاد في كل قراءة
    val smartDuration: String?
        get() = computeSmartDuration()

    /** المدة المعلنة، وإلا متوسط أول حلقتين، وإلا null. */
    private fun computeSmartDuration(): String? {
        val baseDuration = episodeDuration ?: duration
        if (baseDuration != null && baseDuration.toString().isNotBlank()) {
            return baseDuration.toString()
        }

        // Fallback: حساب المتوسط من أول حلقتين متوفرتين للمسلسلات
        if (!isEpisodic) return null
        val allEpisodes = seasons.flatMap { it.episodes }
        if (allEpisodes.isEmpty()) return null

        val durations = allEpisodes.take(2).mapNotNull { ep ->
            val d = ep.duration
            when (d) {
                is Number -> d.toInt()
                is String -> {
                    val clean = d.lowercase()
                    when {
                        clean.contains("h") || clean.contains("m") -> {
                            val hRegex = "(\\d+)\\s*h".toRegex()
                            val mRegex = "(\\d+)\\s*m".toRegex()
                            val h = hRegex.find(clean)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                            val m = mRegex.find(clean)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                            if (h > 0 || m > 0) h * 60 + m else null
                        }
                        clean.contains(":") -> {
                            val parts = clean.split(":")
                            if (parts.size >= 3) {
                                val h = parts[0].toIntOrNull() ?: 0
                                val m = parts[1].toIntOrNull() ?: 0
                                h * 60 + m
                            } else if (parts.size == 2) {
                                val m = parts[0].toIntOrNull() ?: 0
                                if (m > 0) m else null
                            } else null
                        }
                        else -> d.filter { it.isDigit() }.toIntOrNull()
                    }
                }
                else -> null
            }
        }.filter { it > 0 }

        if (durations.isEmpty()) return null
        return durations.average().toInt().toString()
    }

    fun toMyListContent(): Content {
        return Content(
            id = this.id,
            title = this.title,
            poster = this.poster,
            type = this.type,
            categories = this.categories,
            cast = this.cast,
            castFromTmdb = this.castFromTmdb,
            hasTrailer = this.hasTrailer,
            hasDownload = this.hasDownload
        )
    }

    /**
     * فلترة الحلقات المدمجة داخل مواسم العمل لإخفاء الحلقات المجدولة
     */
    fun filterEmbeddedEpisodes(isAdmin: Boolean = false): Content {
        if (!isEpisodic || seasons.isEmpty()) return this
        val filteredSeasons = seasons.map { season ->
            val filteredEpisodes = season.episodes.filter { it.shouldDisplay(isAdmin) }
            season.copy(episodes = filteredEpisodes)
        }
        return this.copy(seasons = filteredSeasons)
    }

    val effectiveUpdateDate: Long get() = try {
        val now = System.currentTimeMillis()

        val publishedEpisodesDates = seasons.flatMap { it.episodes }
            .filter { it.shouldDisplay(false) }
            .flatMap { ep ->
                listOf(
                    parseDate(ep.createdAt),
                    parseDate(ep.updatedAt),
                    parseDate(ep.scheduledAt) // موعد نشر الحلقة المجدول
                )
            }

        val contentDates = listOf(
            parseDate(updatedAt),
            parseDate(lastEpisodeAt),
            parseDate(createdAt),
            parseDate(scheduledAt) // موعد نشر العمل المجدول
        )

        (contentDates + publishedEpisodesDates)
            .filter { it in 1..now }
            .maxOrNull() ?: parseDate(createdAt).takeIf { it in 1..now } ?: 0L
    } catch (_: Exception) { 0L }

    fun applyLatestSeasonData(pinnedBannerNote: String? = null): Content = try {
        val finalBanner = if (!pinnedBannerNote.isNullOrEmpty()) pinnedBannerNote else this.bannerNote
        if (isEpisodic && seasons.isNotEmpty()) {
            val latestPublishedSeason = seasons
                .filter { it.isUpcoming != true && it.status != "قريباً" && it.status != "soon" }
                .maxByOrNull { it.safeSeasonNumber }

            if (latestPublishedSeason != null) {
                this.copy(
                    bannerNote = finalBanner,
                    backdrop = latestPublishedSeason.backdrop.ifEmpty { this.backdrop },
                    poster = latestPublishedSeason.poster.ifEmpty { this.poster },
                    mobileBackdropUrl = latestPublishedSeason.mobileImageUrl.ifEmpty { this.mobileBackdropUrl },
                    horizontalPoster = latestPublishedSeason.horizontalPoster ?: this.horizontalPoster,
                    trailerUrl = latestPublishedSeason.trailerUrl ?: this.trailerUrl,
                    adLink = latestPublishedSeason.adLink.ifEmpty { this.adLink },
                    releaseYear = if (latestPublishedSeason.safeReleaseYear > 0) latestPublishedSeason.releaseYear else this.releaseYear,
                    trailers = latestPublishedSeason.trailers.ifEmpty { this.trailers },
                    enableMobileCrop = latestPublishedSeason.enableMobileCrop,
                    mobileCropPositionX = latestPublishedSeason.mobileCropPositionX ?: this.mobileCropPositionX,
                    mobileCropPositionY = latestPublishedSeason.mobileCropPositionY ?: this.mobileCropPositionY,
                    description = latestPublishedSeason.description.ifEmpty { this.description },
                    logoUrl = latestPublishedSeason.logoUrl.ifEmpty { this.logoUrl }
                )
            } else {
                this.copy(bannerNote = finalBanner)
            }
        } else {
            this.copy(bannerNote = finalBanner)
        }
    } catch (_: Exception) { this }

    val displayBackdrop: String get() = try {
        val mobile = (mobileBackdropUrl as String?) ?: ""
        val back = (backdrop as String?) ?: ""
        mobile.ifEmpty { back }
    } catch (_: Exception) { "" }

    @Exclude
    fun getMaxEpisodeNumber(isAdmin: Boolean = false): Int = try {
        if (!isEpisodic) 0 else {
            if (seasons.isNotEmpty()) {
                val latestPublishedSeason = seasons
                    .filter { (it.isUpcoming != true && it.status != "قريباً" && it.status != "soon") || isAdmin }
                    .maxByOrNull { it.safeSeasonNumber }

                val epCount = latestPublishedSeason?.episodes?.filter { it.shouldDisplay(isAdmin) }?.size ?: 0
                if (epCount > 0) epCount else safeInt(firestoreMaxEpisodeNumber)
            } else {
                safeInt(firestoreMaxEpisodeNumber)
            }
        }
    } catch (_: Exception) { 0 }

    @get:Exclude
    val safeMaxEpisodeNumber: Int get() = getMaxEpisodeNumber(false)

    val displayGenres: List<String> get() = try {
        val safeList = (genres as List<String>?) ?: emptyList()
        safeList.filter { genre ->
            DisplayCategories.excluded.none { excluded -> genre.trim() == excluded || genre.contains(excluded) }
        }
    } catch (_: Exception) { emptyList() }

    val displayCategories: List<String> get() = try {
        val safeList = (categories as List<String>?) ?: emptyList()
        safeList.filter { cat ->
            DisplayCategories.excluded.none { excluded -> cat.trim() == excluded || cat.contains(excluded) }
        }
    } catch (_: Exception) { emptyList() }

    val languageBadge: String? get() = try { bannerNote.ifBlank { null } } catch (_: Exception) { null }

    val isConcert: Boolean get() = try { type == "concert" || categories.contains("حفلات") } catch (_: Exception) { false }

    @get:Exclude
    val maxUpdatedOrCreatedAt: Long get() = try {
        maxOf(parseDate(updatedAt), parseDate(createdAt))
    } catch (_: Exception) { 0L }

    fun shouldDisplay(isAdmin: Boolean = false): Boolean {
        // قاعدة الظهور الواحدة موجودة في SchedulerHelper فقط
        return try {
            com.cinematixapp.app.utils.SchedulerHelper.shouldDisplay(safeBoolean(isScheduled), scheduledAt, isAdmin)
        } catch (_: Exception) {
            // عند فشل قراءة التاريخ: لا نكشف عملاً مجدولاً بالخطأ
            try { isAdmin || !safeBoolean(isScheduled) } catch (_: Exception) { false }
        }
    }
}

data class PlaybackProgress(
    val contentId: String,
    val title: String,
    val poster: String,
    val type: String,
    val position: Long,
    val duration: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val episodeInfo: String? = null,
    // الأرقام تُحفظ كأرقام: النص المعروض كان يُخزَّن ويُقرأ بـ regex، فينكسر مع اللغة
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0,
    val logoUrl: String? = null,
    val seriesId: String? = null,
    val backdrop: String? = null
) {
    val progressAsFloat: Float get() = try { if (duration > 0) position.toFloat() / duration else 0f } catch (_: Exception) { 0f }
}

/**
 * المعرّف كما هو، بلا قطع. كان `Double -> toLong()` يقصّ كل معرّف حلقة كسري
 * (١٠٣٠٠ من ١٠٥٢٥ معرّفاً كسري)، فتتشابه حلقات مواسم مختلفة على نفس المعرّف:
 * حلقة في الموسم الثاني تفتح الأولى، والتقدّم يعلّم الحلقة الخطأ، و«التالي»
 * ينتقل موسماً للخلف. الرقم يُكتب بصيغته العشرية الكاملة لا بصيغة أُسّية،
 * فتتطابق كل المسارات على نفس النص.
 */
fun safeString(value: Any?): String = try {
    when (value) {
        is String -> value.trim()
        is Double -> java.math.BigDecimal.valueOf(value)
            .stripTrailingZeros()
            .toPlainString()
        is Float -> java.math.BigDecimal(value.toDouble())
            .stripTrailingZeros()
            .toPlainString()
        is Long -> value.toString()
        is Number -> value.toString()
        null -> ""
        else -> value.toString().trim()
    }
} catch (_: Exception) { "" }

fun safeInt(value: Any?): Int = try {
    when (value) {
        is Number -> value.toInt()
        is String -> {
            val cleanValue = value.trim()
            cleanValue.toIntOrNull() ?: cleanValue.toDoubleOrNull()?.toInt() ?: 0
        }
        else -> 0
    }
} catch (_: Exception) { 0 }

fun safeBoolean(value: Any?): Boolean = try {
    when (value) {
        is Boolean -> value
        is String -> value.lowercase() == "true" || value == "1"
        is Number -> value.toInt() == 1
        else -> false
    }
} catch (_: Exception) { false }

fun safeLong(value: Any?): Long = try {
    when (value) {
        is Number -> value.toLong()
        is String -> {
            val cleanValue = value.trim()
            cleanValue.toLongOrNull() ?: cleanValue.toDoubleOrNull()?.toLong() ?: 0L
        }
        else -> 0L
    }
} catch (_: Exception) { 0L }

fun parseDate(date: Any?): Long = try {
    when (date) {
        is com.google.firebase.Timestamp -> date.toDate().time
        is java.util.Date -> date.time
        is Long -> date
        is Double -> date.toLong()
        is String -> {
            com.cinematixapp.app.utils.SchedulerHelper.parseScheduledDateToMillis(date)
        }
        else -> 0L
    }
} catch (_: Exception) { 0L }

sealed class UiState {
    object Loading : UiState()
    data class Success(val data: List<Content>) : UiState()
    /**
     * الطلب انتهى بنجاح ولا يوجد شيء يُعرض. حالة نهائية مثل Success تماماً:
     * بقاء [Loading] بعد انتهاء الطلب هو العطل الذي أُضيفت هذه الحالة لتمنعه.
     */
    object Empty : UiState()
    /**
     * [messageRes] هو النص البديل حين لا يحمل الخطأ رسالة: يُحلّ في الشاشة،
     * لأن طبقة البيانات لا تقرأ الموارد ولا تعرف لغة التطبيق.
     */
    data class Error(val message: String, val messageRes: Int? = null) : UiState()
}

sealed class DetailsUiState {
    object Loading : DetailsUiState()
    data class Success(
        val content: Content,
        val episodes: List<Episode> = emptyList(),
        val similarContent: List<Content> = emptyList(),
        val isSimilarLastPage: Boolean = false,
        val isSimilarLoadingNextPage: Boolean = false,
        val isSimilarLoading: Boolean = false,
        /** فشل قراءة «ذات صلة»: الشاشة تقول ذلك وتتيح المحاولة، ولا تدّعي فراغاً */
        val similarFailed: Boolean = false,
        val isEpisodesLoading: Boolean = true,
        val primaryColor: Color? = null,
        val secondaryColor: Color? = null,
        val darkColor: Color? = null,
        val accentColor: Color? = null,
        val isPaletteReady: Boolean = false,
        /**
         * قرار صفّ الإجراءات (الإعلان والتنزيل)، محسوم مرة واحدة عند الفتح.
         * الشاشة تقرأ هذا ولا تقرأ content مباشرة، فلا يتغيّر الزر بعد رسمه
         */
        val actions: DetailsActions? = null,
        /**
         * هل وصل المستند الكامل؟ الإطار الأول يُرسم من كارت الإسقاط، وفيه لا
         * رابط موسم ولا رابط إعلان — فلا يجوز الحكم بغياب الفيديو قبل وصوله
         */
        val documentLoaded: Boolean = false
    ) : DetailsUiState()
    data class Error(
        val message: String,
        val messageRes: Int? = null,
        val messageArg: String? = null
    ) : DetailsUiState()
}

@IgnoreExtraProperties
data class HomeSection(
    @DocumentId var id: String = "",
    @get:PropertyName("title") @set:PropertyName("title") var title: String = "",
    @get:PropertyName("isVisible") @set:PropertyName("isVisible") var isVisible: Boolean = true,
    @get:PropertyName("positionIndex") @set:PropertyName("positionIndex") var positionIndex: Int = 1,
    @get:PropertyName("pageLocation") @set:PropertyName("pageLocation") var pageLocation: String = "home",
    @get:PropertyName("displayType") @set:PropertyName("displayType") var displayType: String = "vertical_poster",
    @get:PropertyName("contentType") @set:PropertyName("contentType") var contentType: String = "automatic",
    @get:PropertyName("sourceType") @set:PropertyName("sourceType") var sourceType: String? = "latest",
    @get:PropertyName("itemLimit") @set:PropertyName("itemLimit") var itemLimit: Int = 12,
    @get:PropertyName("selectedContentIds") @set:PropertyName("selectedContentIds") var selectedContentIds: List<String> = emptyList(),
    @get:PropertyName("filterType") @set:PropertyName("filterType") var filterType: String? = null,
    @get:PropertyName("filterCategory") @set:PropertyName("filterCategory") var filterCategory: List<String> = emptyList(),
    @get:PropertyName("filterGenre") @set:PropertyName("filterGenre") var filterGenre: List<String> = emptyList(),
    @get:PropertyName("showRanking") @set:PropertyName("showRanking") var showRanking: Boolean = false,
    /** معرّف عنوان القسم للأقسام المدمجة؛ أقسام الخادم تصل بعنوانها فقط */
    @get:Exclude val titleRes: Int? = null,
    @get:PropertyName("isNew") @set:PropertyName("isNew") var isNew: Boolean = false
)

data class ResolvedCarousel(
    val id: String,
    val title: String,
    /** معرّف عنوان القسم حين يكون القسم مدمجاً في التطبيق */
    val titleRes: Int? = null,
    val items: List<Content>,
    val displayType: String,
    val isNew: Boolean,
    val showRanking: Boolean,
    val positionIndex: Int,
    val filterType: String? = null,
    val filterCategory: String? = null,
    val sourceType: String? = null,
    val showEpisodeBadge: Boolean = false,
    val isKids: Boolean = false,
    val isRamadan: Boolean = false,
    val contentType: String? = "automatic",
    val selectedContentIds: List<String> = emptyList()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ResolvedCarousel) return false
        if (id != other.id) return false
        if (title != other.title) return false
        if (displayType != other.displayType) return false
        if (isNew != other.isNew) return false
        if (showRanking != other.showRanking) return false
        if (positionIndex != other.positionIndex) return false
        if (items.size != other.items.size) return false
        // المعرّف وحده كان يجعل ملصقاً جديداً أو شارة «جديد» تُسقطها
        // distinctUntilChanged: نفس العناصر، شكل مختلف، فلا يتحدث شيء
        return items.zip(other.items).all { (a, b) ->
            a.safeId == b.safeId &&
                a.poster == b.poster &&
                a.backdrop == b.backdrop &&
                a.horizontalPoster == b.horizontalPoster &&
                a.top10Poster == b.top10Poster &&
                a.logoUrl == b.logoUrl &&
                a.bannerNote == b.bannerNote &&
                a.isUpcoming == b.isUpcoming &&
                a.updatedAt == b.updatedAt
        }
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + displayType.hashCode()
        return result
    }
}