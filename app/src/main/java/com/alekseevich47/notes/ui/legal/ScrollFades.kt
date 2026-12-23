package com.alekseevich47.notes.ui.legal

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * Dissolves scrolled text into the dialog plate at the edges that still hide
 * lines. Alpha masking keeps the glass readable; a painted plate fade left a
 * white glow on the light theme.
 */
@Composable
internal fun Modifier.scrollEdgeFades(scroll: ScrollState, @Suppress("UNUSED_PARAMETER") color: Color): Modifier {
    val showTop by remember(scroll) { derivedStateOf { scroll.canScrollBackward } }
    val showBottom by remember(scroll) { derivedStateOf { scroll.canScrollForward } }
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawRect(Color.Transparent, blendMode = BlendMode.Clear)
            drawContent()
            val fadePx = 28.dp.toPx()
            if (fadePx <= 0f || fadePx >= size.height) return@drawWithContent
            if (showTop) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black),
                        startY = 0f,
                        endY = fadePx,
                    ),
                    size = androidx.compose.ui.geometry.Size(size.width, fadePx),
                    blendMode = BlendMode.DstIn,
                )
            }
            if (showBottom) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Black, Color.Transparent),
                        startY = size.height - fadePx,
                        endY = size.height,
                    ),
                    topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - fadePx),
                    size = androidx.compose.ui.geometry.Size(size.width, fadePx),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
}
