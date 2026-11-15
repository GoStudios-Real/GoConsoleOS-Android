package com.gostudios.console.cloud

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val TvFocusBlue = Color(0xFF3385FF)

/**
 * D-pad / remote-control focus support for Android TV and Google TV Streamer.
 *
 * Use together with a focusable/clickable that shares the same
 * [MutableInteractionSource]:
 *
 * ```
 * val (source, ring) = rememberFocusRing()
 * Card(modifier = Modifier.then(ring).clickable(interactionSource = source, indication = null) { ... })
 * ```
 *
 * Returns the interaction source to pass to clickable/focusable and a Modifier
 * that paints a visible focus ring only while the element is focused.
 */
@Composable
fun rememberFocusRing(
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    width: Dp = 3.dp,
): Pair<MutableInteractionSource, Modifier> {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val ring = if (focused) {
        Modifier.border(width, TvFocusBlue, shape)
    } else {
        Modifier
    }
    return interactionSource to ring
}
