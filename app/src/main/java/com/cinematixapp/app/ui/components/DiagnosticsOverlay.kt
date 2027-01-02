package com.cinematixapp.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.R
import com.cinematixapp.app.data.Diagnostics
import kotlinx.coroutines.delay

/**
 * لوحة التشخيص: حبّة صغيرة، وعند فتحها نصّ الطبقة كاملاً.
 *
 * لا تحجب ولا تستهلك لمساً إلا على نفسها: الحبّة فقط، واللوحة حين تُفتح.
 * النص كله منقول كما هو، ومعه زر نسخ وزر حفظ، فلا حاجة لالتقاط صورة.
 */
@Composable
fun DiagnosticsOverlay(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Diagnostics.attach(context) }
    var open by remember { mutableStateOf(false) }
    val openRequest by Diagnostics.openRequest.collectAsState()
    LaunchedEffect(openRequest) { if (openRequest > 0) open = true }
    var copied by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    // السجل يتغيّر مع كل انبعاث؛ ونبضة كل ثانية تُحرّك «قبل كم»
    val lines by Diagnostics.lines.collectAsState()
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(open) {
        while (open) {
            delay(1000)
            tick++
        }
    }
    val clipboard = LocalClipboardManager.current
    val text = remember(lines, tick, open) { Diagnostics.report(context) }

    // لا حبّة ظاهرة على الشاشة: اللوحة تُفتح بطلب — فشلٌ نهائي بلا شيء
    // يُعرض — أو بضغطة مطوّلة على عنوان الرئيسية
    if (!open) return

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xF2101014))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.diagnostics_panel_title),
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(text))
                    copied = true
                }) {
                    Text(
                        text = if (copied) stringResource(R.string.diagnostics_copied) else stringResource(R.string.diagnostics_copy),
                        color = if (copied) Color(0xFF7EE787) else Color(0xFF8AB4F8),
                        fontSize = 12.sp
                    )
                }
                TextButton(onClick = {
                    Diagnostics.dump(context, "manual")
                    saved = true
                }) {
                    Text(
                        text = if (saved) stringResource(R.string.diagnostics_saved) else stringResource(R.string.diagnostics_save),
                        color = if (saved) Color(0xFF7EE787) else Color(0xFF8AB4F8),
                        fontSize = 12.sp
                    )
                }
                TextButton(onClick = { open = false }) {
                    Text(text = stringResource(R.string.diagnostics_close), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                }
            }
            SelectionContainer {
                Text(
                    text = text,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 640.dp)
                        .verticalScroll(rememberScrollState())
                )
            }
        }
    }
}
