package com.cinematixapp.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.ErrorReporter
import com.cinematixapp.app.R
import kotlinx.coroutines.delay

/**
 * سطح تشخيصي لا يحجب: سطر واحد، وتفاصيل عند الطلب، وإغلاق.
 *
 * النص داخل `SelectionContainer` ليقدر المستخدم على تحديده، والتفاصيل
 * مرتّبة كما يلزم لقطة شاشة واحدة: النوع، الرسالة، الموضع، الشاشة،
 * المكدس، الإصدار والكوميت، الوقت، ثم أول سطور من التتبّع.
 */
@Composable
fun ErrorSurfaceHost(modifier: Modifier = Modifier) {
    val model by ErrorReporter.current.collectAsState()
    val shown = model ?: return
    var expanded by remember(shown) { mutableStateOf(false) }
    // نسخة كاملة بدل لقطة مقصوصة: التتبّع كله وسجل التنقّل
    val clipboard = LocalClipboardManager.current
    var copied by remember(shown) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = Color(0xF21A1A1E),
            contentColor = Color.White,
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 12.dp,
            modifier = Modifier
                .padding(start = 12.dp, end = 12.dp, bottom = 96.dp)
                .fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = shown.lineRes?.let { stringResource(it, shown.lineArg ?: "") } ?: shown.line,
                        color = Color.White,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(
                            text = stringResource(if (expanded) R.string.error_surface_hide else R.string.error_surface_details),
                            color = Color(0xFF8AB4F8),
                            fontSize = 12.sp
                        )
                    }
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(shown.copyText))
                        copied = true
                    }) {
                        Text(
                            text = stringResource(if (copied) R.string.error_surface_copied else R.string.error_surface_copy),
                            color = if (copied) Color(0xFF7EE787) else Color(0xFF8AB4F8),
                            fontSize = 12.sp
                        )
                    }
                    TextButton(onClick = { ErrorReporter.dismiss() }) {
                        Text(
                            text = stringResource(R.string.error_surface_close),
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                }
                if (expanded) {
                    SelectionContainer {
                        Text(
                            text = shown.details,
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .heightIn(max = 280.dp)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        )
                    }
                }
            }
        }
    }
}
