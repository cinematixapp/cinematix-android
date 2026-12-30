package com.cinematixapp.app.ui.details.components

import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
// runtime.* does not carry rememberSaveable; it lives in runtime.saveable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cinematixapp.app.data.Comment
import com.cinematixapp.app.ui.theme.CairoFontFamily
import com.cinematixapp.app.ui.theme.CinematixCyan
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.appLayoutDirection
import com.cinematixapp.app.util.num

// حالات الإبلاغ عن التعليق
enum class ReportStep { NONE, INITIAL, REASONS, SUCCESS, DELETE_CONFIRM }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    comments: List<Comment>,
    userAvatar: String,
    currentUserId: String,
    isLoading: Boolean = false, // تمت إضافة حالة التحميل لعرض التخطيط الوهمي
    isSubmitting: Boolean,
    initialParentCommentId: String? = null,
    error: String? = null,
    onRetry: () -> Unit = {},
    onReportComment: suspend (String, String) -> Boolean = { _, _ -> false },
    onDismiss: () -> Unit,
    onPostComment: (String, String?) -> Unit,
    onDeleteComment: (String) -> Unit
) {
    // حالة الشاشة تعيش دوران الشاشة: كانت remember فتضيع المسودة والرد والورقة
    // كلها عند الدوران — يكتب تعليقاً فيدور الهاتف فيجده فارغاً.
    var commentText by rememberSaveable { mutableStateOf("") }
    var replyingToRootId by rememberSaveable { mutableStateOf<String?>(null) }
    var replyingToUserName by rememberSaveable { mutableStateOf<String?>(null) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // الخطوة تُحفظ باسمها لا بكائنها: الاسم نصّ فيُحفظ دائماً، والقيمة المجهولة
    // تُقرأ كـ NONE فلا تُفتح ورقة على لا شيء.
    var reportStepName by rememberSaveable { mutableStateOf(ReportStep.NONE.name) }
    val reportStep = ReportStep.values().firstOrNull { it.name == reportStepName } ?: ReportStep.NONE
    // التعليق المختار يُحفظ بمعرّفه لا بكائنـه: الكائن ليس قابلاً للحفظ،
    // والمعرّف يُعاد إيجاده من القائمة بعد الدوران. ومعرّف لا صف له يُغلق الورقة.
    var selectedCommentId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedComment = selectedCommentId?.let { id -> comments.firstOrNull { it.id == id } }
    val isMyComment = selectedComment?.userId == currentUserId && currentUserId.isNotEmpty()

    LaunchedEffect(reportStep, selectedCommentId, comments) {
        if (reportStep != ReportStep.NONE && selectedComment == null) {
            reportStepName = ReportStep.NONE.name
            selectedCommentId = null
        }
    }

    val sheetBackgroundColor = Color(0xFF141B29)
    val cardBackgroundColor = Color(0xFF232A37)

    // إجبار تطبيق اتجاه اليمين لليسار RTL في النافذة
    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        // تنظيم التعليقات بشكل شجري
        // الجذر يُحسب بالصعود في السلسلة لا بخطوة واحدة، وهذا يُصلح حالتين معاً:
        // ردٌّ حُذف أصله (parent_id يشير إلى صفّ لم يبق) يصير جذراً فيبقى كلام
        // الناس على الشاشة، وردٌّ أبوه ردّ (يكتبه الموقع أو بناء أقدم، والبوابة
        // تقبله) يُعرض تحت الجذر بدل أن يسقط من الشجرة. قاعدة واحدة تُصلح
        // الصفوف الموجودة، وهذا أفضل من أن يرفض الخادم كتابة كان يمكن عرضها.
        val byId = remember(comments) { comments.associateBy { it.id } }
        val rootOf: (Comment) -> Comment = { start ->
            // حلقة من صفّين (أب كلٍّ منهما الآخر) كانت تمرّ من فحص «أب هو نفسه»
            // وتستهلك الـ32 خطوة وتعود بصفّ ليس جذراً، فيُسقطه الفلتر مع صاحبه:
            // تعليقان يختفيان. مجموعة المزارة تُغلق ذلك: صفّ داخل حلقة جذر نفسه.
            val seen = HashSet<String>()
            var cur = start
            var hops = 0
            while (hops++ < 32) {
                if (!seen.add(cur.id)) break
                val parent = cur.parentId?.let { byId[it] } ?: break
                if (parent.id == cur.id) break
                cur = parent
            }
            cur
        }
        val rootComments = comments.filter { rootOf(it).id == it.id }

        LaunchedEffect(initialParentCommentId, rootComments) {
            if (initialParentCommentId != null && rootComments.isNotEmpty()) {
                val index = rootComments.indexOfFirst { it.id == initialParentCommentId }
                if (index != -1) {
                    listState.animateScrollToItem(index)
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = sheetBackgroundColor,
            scrimColor = Color.Black.copy(alpha = 0.7f),
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.75f)
                    .imePadding()
            ) {
                // 1. شريط العنوان (Header)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.comments_title),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CairoFontFamily
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = CupIcons.Close,
                                contentDescription = "Close",
                                tint = Color.White
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                // تحديث فشل والقائمة فيها كلام قديم: يُقال بهدوء فوق القائمة، وإلا
                // بدت القائمة كأنها محدَّثة وتعليق واحد على اتصال مقطوع يشبه تعليقاً
                // واحداً على اتصال سليم — نفس الكذبة بشكل آخر.
                if (error != null && comments.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF3A2027))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.comments_stale),
                            color = Color(0xFFFFB4B4),
                            fontSize = 12.sp,
                            fontFamily = CairoFontFamily
                        )
                        TextButton(onClick = onRetry) {
                            Text(
                                text = stringResource(R.string.common_retry),
                                color = CinematixCyan,
                                fontSize = 12.sp,
                                fontFamily = CairoFontFamily
                            )
                        }
                    }
                }

                // 2. منطقة عرض التعليقات أو التخطيط الوهمي (Skeleton) أو الحالة الفارغة
                Box(modifier = Modifier.weight(1f)) {
                    when {
                        // الحالة الأولى: خطأ حقيقي (انقطع الاتصال أو فشل الطلب) وفي الشاشة لا شيء
                        error != null && comments.isEmpty() -> {
                            CommentsErrorState(message = error, onRetry = onRetry)
                        }
                        // الحالة الثانية: جلب البيانات (عرض تأثير التحميل الهيكلي)
                        isLoading -> {
                            CommentsSkeletonList(cardColor = cardBackgroundColor)
                        }
                        // الحالة الثالثة: القائمة فارغة برمجياً بعد التحميل أو بعد حذف التعليق الوحيد
                        rootComments.isEmpty() -> {
                            EmptyCommentsState()
                        }
                        // الحالة الثالثة: عرض قائمة التعليقات الطبيعية
                        else -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(rootComments, key = { it.id }) { rootComment ->
                                    val replies = comments.filter {
                                        it.id != rootComment.id && rootOf(it).id == rootComment.id
                                    }

                                    CommentItemWrapper(
                                        comment = rootComment,
                                        replies = replies,
                                        currentUserId = currentUserId,
                                        cardColor = cardBackgroundColor,
                                        onMoreClick = { commentClicked ->
                                            selectedCommentId = commentClicked.id
                                            reportStepName = ReportStep.INITIAL.name
                                        },
                                        onReplyClick = { targetComment ->
                                            // الأب قد يكون محذوفاً (ردّ صار جذراً) أو ردّاً بنفسه،
                                            // وكلاهما كان يُرسل parent_id لا صفّ له فتردّ البوابة
                                            // 400 لا يستطيع المستخدم فعل شيء حياله. الهدف جذر
                                            // موجود دائماً.
                                            replyingToRootId = rootOf(targetComment).id
                                            replyingToUserName = targetComment.userName

                                            // تحويل المسافات إلى مسافات غير قابلة للتقسيم لضمان تلوين الاسم بالكامل باللون الأزرق
                                            val mentionName = targetComment.userName.replace(" ", "\u00A0")
                                            // الإشارة تُضاف ولا تستبدل ما كُتب: كان الضغط على
                                            // «ردّ» يمحو المسودة كلها بلا رجعة، وصار المحو
                                            // يعيش الدوران أيضاً بعد أن صارت المسودة محفوظة.
                                            val mention = "@$mentionName: "
                                            // حقل فيه إشارات فقط يُستبدل لا يُكدَّس:
                                            // «@أ: @ب: » لا يقول شيئاً لأحد.
                                            val onlyMentions = commentText.isBlank() ||
                                                commentText.trim().matches(Regex("^(\\s*@\\S+:\\s*)+$"))
                                            commentText = if (onlyMentions) mention
                                            else commentText.trimEnd() + " " + mention
                                            focusRequester.requestFocus()
                                            keyboardController?.show()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. شريط إدخال التعليق
                Surface(
                    color = Color(0xFF1F2937),
                    tonalElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        if (replyingToRootId != null && replyingToUserName != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.comments_replying_to),
                                    color = CinematixCyan,
                                    fontSize = 12.sp,
                                    fontFamily = CairoFontFamily
                                )
                                Text(
                                    text = replyingToUserName ?: "",
                                    color = CinematixCyan,
                                    fontSize = 12.sp,
                                    fontFamily = CairoFontFamily,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = CupIcons.Close,
                                    contentDescription = null,
                                    tint = Color.Gray,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable {
                                            replyingToRootId = null
                                            replyingToUserName = null
                                        }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (currentUserId.isNotEmpty()) {
                                AsyncImage(
                                    model = userAvatar,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.1f)),
                                    contentScale = ContentScale.Crop
                                )

                                Spacer(modifier = Modifier.width(12.dp))
                            }

                            BasicTextField(
                                value = commentText,
                                onValueChange = { commentText = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(focusRequester)
                                    .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(24.dp))
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontFamily = CairoFontFamily
                                ),
                                cursorBrush = SolidColor(CinematixCyan),
                                decorationBox = { innerTextField ->
                                    Box {
                                        if (commentText.isEmpty()) {
                                            Text(
                                                stringResource(R.string.comments_add_hint),
                                                color = Color.Gray,
                                                fontSize = 14.sp,
                                                fontFamily = CairoFontFamily
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            IconButton(
                                onClick = {
                                    if (commentText.isNotBlank()) {
                                        onPostComment(commentText, replyingToRootId)
                                        commentText = ""
                                        replyingToRootId = null
                                        replyingToUserName = null
                                    }
                                },
                                enabled = commentText.isNotBlank() && !isSubmitting,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (commentText.isNotBlank() && !isSubmitting) CinematixCyan else Color.White.copy(alpha = 0.1f))
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.Black,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = CupIcons.Send,
                                        contentDescription = "Send",
                                        tint = if (commentText.isNotBlank()) Color.Black else Color.White.copy(alpha = 0.4f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. نوافذ الإبلاغ والحذف
            if (reportStep != ReportStep.NONE) {
                ReportBottomSheet(
                    step = reportStep,
                    isMyComment = isMyComment,
                    commentId = selectedCommentId,
                    onReport = { reason ->
                        val id = selectedCommentId
                        if (id == null) false else onReportComment(id, reason)
                    },
                    onStepChange = { reportStepName = it.name },
                    onDismiss = { reportStepName = ReportStep.NONE.name },
                    onDeleteConfirm = {
                        selectedCommentId?.let { id -> onDeleteComment(id) }
                        reportStepName = ReportStep.NONE.name
                        selectedCommentId = null
                    }
                )
            }
        }
    }
}

/**
 * مكونات التخطيط الوهمي (Skeleton Loading with Shimmer Effect)
 */
@Composable
fun CommentsSkeletonList(cardColor: Color) {
    val shimmerBrush = rememberShimmerBrush()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        userScrollEnabled = false
    ) {
        items(4) {
            CommentSkeletonItem(shimmerBrush = shimmerBrush, cardColor = cardColor)
        }
    }
}

@Composable
fun CommentSkeletonItem(shimmerBrush: Brush, cardColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // دائرة الأفاتار الوهمية
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(shimmerBrush)
        )

        // كارت النص الوهمي
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardColor)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // سطر الاسم والتاريخ الوهمي (قصير)
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(shimmerBrush)
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    // سطر التعليق الوهمي الأول (طويل)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(shimmerBrush)
                    )

                    // سطر التعليق الوهمي الثاني (متوسط)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.5f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(shimmerBrush)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // سطر زر الرد الوهمي
            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .width(30.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(shimmerBrush)
            )
        }
    }
}

@Composable
fun rememberShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_animation"
    )
    val shimmerColors = listOf(
        Color.White.copy(alpha = 0.03f),
        Color.White.copy(alpha = 0.12f),
        Color.White.copy(alpha = 0.03f),
    )
    return Brush.linearGradient(
        colors = shimmerColors,
        start = Offset.Zero,
        end = Offset(x = translateAnim, y = translateAnim)
    )
}

@Composable
fun CommentItemWrapper(
    comment: Comment,
    replies: List<Comment>,
    currentUserId: String,
    cardColor: Color,
    onMoreClick: (Comment) -> Unit,
    onReplyClick: (Comment) -> Unit
) {
    var showReplies by remember { mutableStateOf(false) }

    val hasOptimisticReply = remember(replies) { replies.any { it.id.startsWith("temp_") } }
    LaunchedEffect(hasOptimisticReply) {
        if (hasOptimisticReply) showReplies = true
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        CommentItem(
            comment = comment,
            cardColor = cardColor,
            isReply = false,
            repliesCount = replies.size,
            showReplies = showReplies,
            onToggleReplies = { showReplies = !showReplies },
            onMoreClick = { onMoreClick(comment) },
            onReplyClick = { onReplyClick(comment) },
        )

        if (showReplies && replies.isNotEmpty()) {
            replies.forEachIndexed { index, reply ->
                val isLastReply = index == replies.lastIndex

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 36.dp, top = 8.dp)
                        .drawBehind {
                            val strokeWidth = 1.5.dp.toPx()
                            val color = Color.White.copy(alpha = 0.15f)

                            val avatarCenterY = 14.dp.toPx()
                            val lineX = size.width + 15.dp.toPx()
                            val lineEndX = size.width - 2.dp.toPx()

                            drawLine(
                                color = color,
                                start = Offset(lineX, -20.dp.toPx()),
                                end = Offset(lineX, avatarCenterY),
                                strokeWidth = strokeWidth
                            )

                            drawLine(
                                color = color,
                                start = Offset(lineX, avatarCenterY),
                                end = Offset(lineEndX, avatarCenterY),
                                strokeWidth = strokeWidth
                            )

                            if (!isLastReply) {
                                drawLine(
                                    color = color,
                                    start = Offset(lineX, avatarCenterY),
                                    end = Offset(lineX, size.height + 8.dp.toPx()),
                                    strokeWidth = strokeWidth
                                )
                            }
                        }
                ) {
                    CommentItem(
                        comment = reply,
                        cardColor = cardColor,
                        isReply = true,
                        repliesCount = 0,
                        showReplies = false,
                        onToggleReplies = {},
                        onMoreClick = { onMoreClick(reply) },
                        onReplyClick = { onReplyClick(reply) },
                    )
                }
            }
        }
    }
}

@Composable
fun CommentItem(
    comment: Comment,
    cardColor: Color = Color(0xFF232A37),
    isReply: Boolean = false,
    repliesCount: Int = 0,
    showReplies: Boolean = false,
    onToggleReplies: () -> Unit = {},
    onMoreClick: () -> Unit,
    onReplyClick: () -> Unit,
    // Whether the menu belongs on this comment at all. Reporting a comment has no server path
    // yet - the gateway's report op takes a content id, not a comment id - so the menu is only
    // shown where its one action is real: delete, on your own comment. It used to be shown on
    // every comment, and for someone else's it walked through the reasons to a thank-you screen
    // and sent nothing.
) {
    val avatarSize = if (isReply) 28.dp else 40.dp
    val nameFontSize = if (isReply) 11.sp else 12.sp
    val textFontSize = if (isReply) 12.sp else 13.sp
    val textLineHeight = if (isReply) 17.sp else 19.sp

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AsyncImage(
            model = comment.userImage,
            contentDescription = null,
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.1f)),
            contentScale = ContentScale.Crop
        )

        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardColor)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val arabicDate = formatSmartTimestamp(
                            androidx.compose.ui.platform.LocalContext.current,
                            comment.safeTimestamp
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = comment.userName,
                                color = Color(0xFF9CA3AF),
                                fontSize = nameFontSize,
                                fontFamily = CairoFontFamily
                            )
                            Text(
                                text = "•",
                                color = Color(0xFF9CA3AF),
                                fontSize = nameFontSize,
                                fontFamily = CairoFontFamily
                            )
                            Text(
                                text = arabicDate,
                                color = Color(0xFF9CA3AF),
                                fontSize = nameFontSize,
                                fontFamily = CairoFontFamily
                            )
                        }

                        // الزرّ على كل تعليق لا على تعليقي وحده. كان مشروطاً بـ
                        // canManage، وورقة الخيارات تعرض «الإبلاغ» في الفرع الآخر
                        // فقط — شرطان متعاكسان، فلم يكن ممكناً الوصول إلى الإبلاغ
                        // إطلاقاً، وبقي مسار البلاغ في الخادم بلا مستدعٍ. الورقة
                        // نفسها تقرّر الحذف من الإبلاغ عبر isMyComment.
                        Icon(
                            imageVector = CupIcons.MoreVert,
                            contentDescription = "More",
                            tint = Color(0xFF9CA3AF),
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .clickable { onMoreClick() }
                                .padding(2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = formatMentionText(comment.text),
                        fontSize = textFontSize,
                        fontWeight = FontWeight.Bold,
                        lineHeight = textLineHeight,
                        fontFamily = CairoFontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.comments_reply),
                    color = Color(0xFF9CA3AF),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CairoFontFamily,
                    modifier = Modifier
                        .clickable { onReplyClick() }
                        .padding(vertical = 2.dp)
                )

                if (!isReply && repliesCount > 0) {
                    Text(
                        text = if (showReplies) stringResource(R.string.comments_hide_replies) else stringResource(R.string.comments_show_replies, num(repliesCount)),
                        color = CinematixCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CairoFontFamily,
                        modifier = Modifier
                            .clickable { onToggleReplies() }
                            .padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun formatMentionText(text: String) = buildAnnotatedString {
    val words = text.split(" ")
    words.forEachIndexed { index, word ->
        // التحقق من المنشن مع مراعاة وجود نقطتين أو علامات ترقيم في النهاية
        if (word.startsWith("@") && word.length > 1) {
            withStyle(
                style = SpanStyle(
                    color = CinematixCyan,
                    fontWeight = FontWeight.ExtraBold
                )
            ) {
                append(word)
            }
        } else {
            withStyle(style = SpanStyle(color = Color.White)) {
                append(word)
            }
        }
        if (index < words.size - 1) append(" ")
    }
}

/**
 * أسباب البلاغ: معرّف ثابت تقبله البوابة، واسم عربي يُعرض في التطبيق.
 * نفس المعرّفات في api/_admin-handler.js، وهي المرجع: معرّف خارج القائمة يُرفض هناك.
 */
val CommentReportReasons: List<Pair<String, Int>> = listOf(
    "violence_hate" to R.string.comments_reason_violence_hate,
    "harassment" to R.string.comments_reason_harassment,
    "sexual" to R.string.comments_reason_sexual,
    "misleading" to R.string.comments_reason_misleading,
    "political_religious" to R.string.comments_reason_political_religious,
    "cultural" to R.string.comments_reason_cultural,
    "racial" to R.string.comments_reason_racial,
    "other_app_promo" to R.string.comments_reason_other_app_promo,
    "external_links" to R.string.comments_reason_external_links,
    "spam" to R.string.comments_reason_spam,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportBottomSheet(
    step: ReportStep,
    isMyComment: Boolean,
    commentId: String?,
    onReport: suspend (String) -> Boolean,
    onStepChange: (ReportStep) -> Unit,
    onDismiss: () -> Unit,
    onDeleteConfirm: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf(false) }
    var sendError by remember { mutableStateOf<String?>(null) }
    // داخل كوروتين: النص يُقرأ هنا
    val reportFailedMsg = stringResource(R.string.comments_report_failed)

    LaunchedEffect(step) {
        if (step == ReportStep.SUCCESS) {
            delay(2000)
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF1E2432),
        scrimColor = Color.Black.copy(alpha = 0.6f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.2f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp, start = 16.dp, end = 16.dp)
        ) {
            when (step) {
                ReportStep.INITIAL -> {
                    if (isMyComment) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onStepChange(ReportStep.DELETE_CONFIRM) }
                                .padding(vertical = 16.dp, horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.comments_delete),
                                color = Color(0xFFFF4B4B),
                                fontSize = 16.sp,
                                fontFamily = CairoFontFamily
                            )
                            Icon(
                                imageVector = CupIcons.DeleteOutline,
                                contentDescription = null,
                                tint = Color(0xFFFF4B4B),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onStepChange(ReportStep.REASONS) }
                                .padding(vertical = 16.dp, horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.comments_report),
                                color = Color.White,
                                fontSize = 16.sp,
                                fontFamily = CairoFontFamily
                            )
                            Icon(
                                imageVector = CupIcons.ErrorOutline,
                                contentDescription = null,
                                tint = Color(0xFF9CA3AF),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                ReportStep.DELETE_CONFIRM -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.comments_delete_confirm),
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CairoFontFamily,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.1f))
                            ) {
                                Text(stringResource(R.string.common_cancel), color = Color.White, fontFamily = CairoFontFamily)
                            }
                            Button(
                                onClick = onDeleteConfirm,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF4B4B))
                            ) {
                                Text(stringResource(R.string.common_delete), color = Color.White, fontFamily = CairoFontFamily)
                            }
                        }
                    }
                }

                ReportStep.REASONS -> {
                    Text(
                        text = stringResource(R.string.comments_report_reason_title),
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CairoFontFamily,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        textAlign = TextAlign.Center
                    )

                    // المعرّف يُرسل والاسم يُعرض: البوابة تقبل معرّفات من مجموعة
                    // ثابتة، فلو أرسل التطبيق جملة لصارت لوحة البلاغات مكاناً
                    // يكتب فيه أي شخص ما يقرأه المشرف.
                    Column(modifier = Modifier.fillMaxWidth()) {
                        CommentReportReasons.forEach { (reasonId, labelRes) ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !sending && commentId != null) {
                                        val target = commentId ?: return@clickable
                                        scope.launch {
                                            sending = true
                                            sendError = null
                                            val ok = onReport(reasonId)
                                            sending = false
                                            // الشكر على 200 فقط. أي شيء آخر يبقى هنا
                                            // برسالة، فلا يشكر التطبيق على بلاغ لم يُكتب.
                                            if (ok) onStepChange(ReportStep.SUCCESS)
                                            else sendError = reportFailedMsg
                                        }
                                    }
                            ) {
                                Text(
                                    text = stringResource(labelRes),
                                    color = if (sending) Color.White.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.9f),
                                    fontSize = 13.sp,
                                    fontFamily = CairoFontFamily,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 9.dp, horizontal = 8.dp),
                                    textAlign = TextAlign.End
                                )
                                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                            }
                        }

                        if (sending) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = CinematixCyan
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.comments_sending),
                                    color = Color.White.copy(alpha = 0.7f),
                                    fontSize = 12.sp,
                                    fontFamily = CairoFontFamily
                                )
                            }
                        }

                        sendError?.let { message ->
                            Text(
                                text = message,
                                color = Color(0xFFFF6B6B),
                                fontSize = 12.sp,
                                fontFamily = CairoFontFamily,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                ReportStep.SUCCESS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF00D9A5),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = CupIcons.Check,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = stringResource(R.string.comments_thanks),
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CairoFontFamily
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = stringResource(R.string.comments_thanks_body),
                            color = Color(0xFF9CA3AF),
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center,
                            fontFamily = CairoFontFamily
                        )
                    }
                }

                else -> {}
            }
        }
    }
}

/**
 * التاريخ النسبي بلغة التطبيق: صيغ الجمع من الموارد (العربية فيها مثنى وفئات
 * few/many، والإنجليزية one/other)، والتقويم بلغة الجهاز لا بالعربية دائماً.
 * صفر يعني «لا نعرف»، ويبقى نصاً فارغاً بدل «1 يناير 1970».
 */
fun formatSmartTimestamp(context: android.content.Context, timestamp: Long): String {
    if (timestamp <= 0L) return ""
    return try {
        val now = System.currentTimeMillis()
        val diffInMinutes = ((now - timestamp) / (1000 * 60)).toInt()
        val diffInHours = diffInMinutes / 60

        val calendarNow = Calendar.getInstance().apply { timeInMillis = now }
        val calendarComment = Calendar.getInstance().apply { timeInMillis = timestamp }
        val isToday = calendarNow.get(Calendar.YEAR) == calendarComment.get(Calendar.YEAR) &&
                calendarNow.get(Calendar.DAY_OF_YEAR) == calendarComment.get(Calendar.DAY_OF_YEAR)
        val calendarYesterday = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val isYesterday = calendarYesterday.get(Calendar.YEAR) == calendarComment.get(Calendar.YEAR) &&
                calendarYesterday.get(Calendar.DAY_OF_YEAR) == calendarComment.get(Calendar.DAY_OF_YEAR)

        val locale = context.resources.configuration.locales.get(0)
        val res = context.resources
        when {
            diffInMinutes < 1 -> res.getString(R.string.comments_now)
            diffInMinutes < 60 ->
                res.getQuantityString(R.plurals.comments_minutes_ago, diffInMinutes, num(diffInMinutes))
            diffInHours < 12 ->
                res.getQuantityString(R.plurals.comments_hours_ago, diffInHours, num(diffInHours))
            isToday -> res.getString(
                R.string.comments_today_at,
                SimpleDateFormat("h:mm a", locale).format(Date(timestamp))
            )
            isYesterday -> res.getString(
                R.string.comments_yesterday_at,
                SimpleDateFormat("h:mm a", locale).format(Date(timestamp))
            )
            else -> SimpleDateFormat("dd MMMM yyyy", locale).format(Date(timestamp))
        }
    } catch (e: Exception) {
        ""
    }
}

@Composable
fun EmptyCommentsState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = CupIcons.ModeComment,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.2f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.comments_empty),
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = CairoFontFamily
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.comments_first),
            color = Color.Gray,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            fontFamily = CairoFontFamily
        )
    }
}

/**
 * حالة الخطأ: تُقال كما هي، ومعها طريق للخروج.
 * الحالة الفارغة كانت تُستخدم للخطأ أيضاً، فيقرأ المستخدم «لا توجد تعليقات» ويظنّ
 * أن أحداً لم يعلّق، والحقيقة أن الطلب لم يصل.
 */
@Composable
fun CommentsErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = CupIcons.ModeComment,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.2f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.comments_load_failed),
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = CairoFontFamily,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            color = Color.Gray,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            fontFamily = CairoFontFamily
        )
        Spacer(modifier = Modifier.height(16.dp))
        TextButton(
            onClick = onRetry,
            colors = ButtonDefaults.textButtonColors(contentColor = CinematixCyan)
        ) {
            Text(
                text = stringResource(R.string.common_retry),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CairoFontFamily
            )
        }
    }
}

