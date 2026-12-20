package com.alekseevich47.notes.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

/** Backdrop captured from the screen behind glass controls. */
val LocalAppBackdrop = staticCompositionLocalOf<Backdrop?> { null }

@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color = Color.Unspecified,
    surface: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.42f),
): Modifier {
    val backdrop = LocalAppBackdrop.current
    if (backdrop == null) {
        return background(surface.copy(alpha = 0.92f), shape)
    }
    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(6.dp.toPx())
            lens(10.dp.toPx(), 18.dp.toPx())
        },
        onDrawSurface = {
            if (tint != Color.Unspecified) {
                drawRect(tint, blendMode = BlendMode.Hue)
                drawRect(tint.copy(alpha = 0.62f))
            } else {
                drawRect(surface)
            }
        },
    )
}

@Composable
fun LiquidGlassPlate(
    modifier: Modifier = Modifier,
    shape: Shape,
    tint: Color = Color.Unspecified,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.liquidGlass(shape, tint), content = content)
}
