package com.cinematixapp.app.ui.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.cinematixapp.app.ui.theme.CairoFontFamily
import com.cinematixapp.app.ui.theme.CinematixCyan
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R

enum class ReportType { MOVIE, EPISODE }

/**
 * نافذة الإبلاغ بتصميم زجاجي (Glassmorphism).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportDialog(
    type: ReportType,
    onDismiss: () -> Unit,
    onSend: (reason: String, details: String) -> Unit
) {
    // القيمة المرسلة تبقى عربية (هي ما يستقبله الخادم) والتسمية من الموارد
    val options = when (type) {
        ReportType.MOVIE -> listOf(
            "رابط المشاهدة لا يعمل" to R.string.report_opt_playback,
            "رابط التحميل لا يعمل" to R.string.report_opt_download,
            "أخرى" to R.string.report_opt_other
        )
        ReportType.EPISODE -> listOf(
            "رابط المشاهدة لا يعمل" to R.string.report_opt_playback,
            "رابط التحميل لا يعمل" to R.string.report_opt_download,
            "الحلقة خاطئة" to R.string.report_opt_wrong_episode,
            "أخرى" to R.string.report_opt_other
        )
    }

    var selectedOption by remember { mutableStateOf(options[0].first) }
    var otherDetails by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        // --- تأثير التصميم الزجاجي (Glassmorphism) ---
        val glassBackground = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.05f)
            )
        )
        val glassBorder = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.2f),
                Color.White.copy(alpha = 0.05f)
            )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF1A2232).copy(alpha = 0.85f)) // خلفية داكنة شبه شفافة
                .background(glassBackground) // إضافة تأثير اللمعان الزجاجي
                .border(
                    width = 1.dp,
                    brush = glassBorder,
                    shape = RoundedCornerShape(28.dp)
                )
                .padding(24.dp)
        ) {
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = stringResource(R.string.report_title),
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black
                )
                
                Spacer(modifier = Modifier.height(20.dp))

                Column(Modifier.selectableGroup()) {
                    options.forEach { (value, labelRes) ->
                        val isSelected = (value == selectedOption)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .selectable(
                                    selected = isSelected,
                                    onClick = { selectedOption = value },
                                    role = Role.RadioButton
                                )
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = CinematixCyan,
                                    unselectedColor = Color.White.copy(alpha = 0.3f)
                                )
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(labelRes),
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.7f),
                                fontSize = 16.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                if (selectedOption == "أخرى") {
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = otherDetails,
                        onValueChange = { otherDetails = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.report_details_hint), color = Color.White.copy(alpha = 0.3f), fontSize = 14.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CinematixCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                            cursorColor = CinematixCyan,
                            focusedContainerColor = Color.White.copy(alpha = 0.05f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.05f)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        maxLines = 3,
                        textStyle = LocalTextStyle.current.copy(
                            fontFamily = CairoFontFamily,
                            color = Color.White
                        )
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(stringResource(R.string.report_cancel), color = Color.White.copy(alpha = 0.5f), fontWeight = FontWeight.Medium)
                    }
                    
                    Button(
                        onClick = { onSend(selectedOption, otherDetails) },
                        modifier = Modifier.weight(1.3f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CinematixCyan),
                        shape = RoundedCornerShape(14.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
                    ) {
                        Text(stringResource(R.string.report_send), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}
