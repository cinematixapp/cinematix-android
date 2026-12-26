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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.ErrorReporter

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
                        text = shown.line,
                        color = Color.White,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(
                            text = if (expanded) "إخفاء" else "التفاصيل",
                            color = Color(0xFF8AB4F8),
                            fontSize = 12.sp
                        )
                    }
                    TextButton(onClick = { ErrorReporter.dismiss() }) {
                        Text(
                            text = "إغلاق",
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
