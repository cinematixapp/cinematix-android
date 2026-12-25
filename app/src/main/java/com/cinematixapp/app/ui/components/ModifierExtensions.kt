package com.cinematixapp.app.ui.components

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed

/**
 * A modifier that prevents multiple clicks within a specified debounce time.
 */
fun Modifier.singleClickable(
    debounceTime: Long = 500L,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    var lastClickTime by remember { mutableLongStateOf(0L) }
    val interactionSource = remember { MutableInteractionSource() }

    clickable(
        enabled = enabled,
        interactionSource = interactionSource,
        indication = ripple(),
        onClick = {
            val currentTime = SystemClock.elapsedRealtime()
            if (currentTime - lastClickTime >= debounceTime) {
                lastClickTime = currentTime
                onClick()
            }
        }
    )
}

/**
 * A modifier that prevents multiple clicks within a specified debounce time,
 * allowing customization of interaction source and indication.
 */
fun Modifier.singleClickable(
    interactionSource: MutableInteractionSource,
    indication: androidx.compose.foundation.Indication?,
    enabled: Boolean = true,
    debounceTime: Long = 500L,
    onClick: () -> Unit
): Modifier = composed {
    var lastClickTime by remember { mutableLongStateOf(0L) }
    clickable(
        enabled = enabled,
        interactionSource = interactionSource,
        indication = indication,
        onClick = {
            val currentTime = SystemClock.elapsedRealtime()
            if (currentTime - lastClickTime >= debounceTime) {
                lastClickTime = currentTime
                onClick()
            }
        }
    )
}
