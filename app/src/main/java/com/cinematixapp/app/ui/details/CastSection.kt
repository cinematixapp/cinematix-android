package com.cinematixapp.app.ui.details

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cinematixapp.app.R
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.ImageUrls
import com.cinematixapp.app.data.remote.CreditsEndpoint

/**
 * «الأبطال»: صفّ صور دائرية لطاقم العمل في تبويب التفاصيل.
 *
 * الشكل من مرجع المستخدم حرفياً: شريط أزرق صغير على يمين العنوان، صورة دائرية
 * ٩٦dp بإطار فاتح رفيع، الاسم بولد تحتها، اسم الشخصية رمادياً تحته، كروت
 * متساوية العرض بمسافة ١٢dp، وشيمر مكان الكروت أثناء الجلب. لا شيء غير ذلك:
 * لا تدرجات ولا شارات ولا نص إضافي.
 *
 * البيانات من `/api/credits` على الموقع (انظر CreditsEndpoint). القسم كلّه يختفي
 * إن لم يكن للعمل طاقم — لا عنوان بلا محتوى، ولا صندوق فارغ.
 */
/**
 * الطاقم المحلول لعمل واحد، مرة واحدة وبمفتاح اللوحة:
 *   المفتاح مُشغَّل → TMDB (كما كان)، وإن فشل الطلب يُعرض ما كُتب في العمل
 *   المفتاح مُطفأ → ما كُتب في العمل وحده، ولا اسم من TMDB
 * السطحان (الشريط العلوي وتبويب التفاصيل) يقرآن هذه القيمة نفسها، فلا يفترقان
 */
@Composable
fun rememberResolvedCast(content: Content): List<CreditsEndpoint.Member>? {
    val context = LocalContext.current
    var members by remember(content.safeId, content.castFromTmdb, content.cast) {
        mutableStateOf<List<CreditsEndpoint.Member>?>(null)
    }
    LaunchedEffect(content.safeId, content.castFromTmdb, content.cast) {
        if (content.safeId.isBlank()) {
            members = CreditsEndpoint.merge(content.cast, emptyList())
            return@LaunchedEffect
        }
        members = if (content.castFromTmdb) {
            val remote = CreditsEndpoint.castFor(context, content.safeId).cast
            if (remote.isEmpty()) CreditsEndpoint.merge(content.cast, emptyList()) else remote
        } else {
            CreditsEndpoint.merge(content.cast, emptyList())
        }
    }
    return members
}

@Composable
fun CastSection(
    contentId: String,
    /**
     * الطاقم المحلول من rememberResolvedCast. يُمرَّر من الشاشة كي يقرأ
     * السطحان القيمة نفسها ولا يفترقا مرة أخرى
     */
    resolved: List<CreditsEndpoint.Member>?,
    modifier: Modifier = Modifier
) {
    val members = resolved

    Column(modifier = modifier.fillMaxWidth()) {
        // عنوان واحد لكل التبويب: نفس الدالة التي يستخدمها القسمان الآخران
        com.cinematixapp.app.ui.details.components.DetailsSectionHeader(
            title = stringResource(R.string.details_cast_title)
        )

        Spacer(Modifier.height(12.dp))

        if (members != null && members.isEmpty()) {
            // لا طاقم لهذا العمل: يُقال، ولا يُخفى القسم ولا يُملأ من TMDB
            Text(
                text = stringResource(R.string.details_cast_empty),
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
        } else if (members == null) {
            CastShimmer()
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(members) { member -> CastCard(member) }
            }
        }
    }
}

private val CastAccent = Color(0xFF00A7F8)
private val CastRing = Color.White.copy(alpha = 0.35f)
private val CastPlaceholder = Color.White.copy(alpha = 0.08f)

@Composable
private fun CastCard(member: CreditsEndpoint.Member) {
    Column(
        modifier = Modifier.width(96.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(CastPlaceholder)
                .border(1.dp, CastRing, CircleShape)
        ) {
            if (member.profilePath.isNotBlank()) {
                // نفس مسار بقية الصور في التطبيق: المقاس يُطلب من TMDB نفسه
                val full = "https://image.tmdb.org/t/p/w185" + member.profilePath
                AsyncImage(
                    model = ImageUrls.resolve(full, 185, allowProxy = false) ?: full,
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // بلا صورة: دائرة بأول حرف من الاسم، لا فراغ ولا أيقونة
                Text(
                    text = member.name.take(1),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = member.name,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )

        if (member.character.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = member.character,
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** شيمر بنفس مقاسات الكروت: لا يقفز الشكل حين تصل الصور */
@Composable
private fun CastShimmer() {
    val transition = rememberInfiniteTransition(label = "cast-shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cast-shimmer-alpha"
    )
    val block = Color.White.copy(alpha = alpha)

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(5) {
            Column(
                modifier = Modifier.width(96.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(block)
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(block)
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(52.dp)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(block.copy(alpha = alpha * 0.7f))
                )
            }
        }
    }
}
