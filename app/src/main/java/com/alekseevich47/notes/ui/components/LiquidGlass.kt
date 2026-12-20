package com.alekseevich47.notes.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.components.LocalPrismalParentGlassLayer
import com.styropyr0.prismal.depth.PrismalDepthShadow
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.prismalGlassEffects
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.sources.PrismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import com.styropyr0.prismal.specular.PrismalSpecular

/** Backdrop captured from the screen behind glass controls. */
val LocalAppBackdrop = staticCompositionLocalOf<PrismalBackdrop?> { null }

@Composable
fun rememberAppBackdrop(): PrismalGlassLayer = rememberPrismalGlassLayer()

@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color = Color.Unspecified,
    surface: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.42f),
    nestedGlassSource: PrismalGlassLayer? = null,
): Modifier {
    val backdrop = LocalAppBackdrop.current
    if (backdrop == null) {
        return background(surface.copy(alpha = 0.92f), shape)
    }
    val density = LocalDensity.current
    val glassShape = when {
        shape === CircleShape -> PrismalCapsule()
        shape is PrismalCapsule || shape is PrismalRoundedRectangle -> shape
        else -> shape
    }
    return drawPrismalGlass(
        backdrop = LocalPrismalParentGlassLayer.current ?: backdrop,
        shape = { glassShape },
        effects = prismalGlassEffects(density),
        specular = { PrismalSpecular.Default },
        depthShadow = { PrismalDepthShadow.Default },
        nestedGlassSource = nestedGlassSource,
        onDrawSurface = {
            if (tint != Color.Unspecified) {
                drawRect(tint, blendMode = BlendMode.Hue)
                drawRect(tint.copy(alpha = 0.28f))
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
    nested: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    if (!nested) {
        Box(modifier.liquidGlass(shape, tint), content = content)
        return
    }
    val panelLayer = rememberPrismalGlassLayer()
    CompositionLocalProvider(LocalPrismalParentGlassLayer provides panelLayer) {
        Box(modifier.liquidGlass(shape, tint, nestedGlassSource = panelLayer), content = content)
    }
}
