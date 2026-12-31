package com.focusguard.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.focusguard.app.ui.theme.OpalCyan
import com.focusguard.app.ui.theme.OpalLilac
import com.focusguard.app.ui.theme.OpalLime
import com.focusguard.app.ui.theme.OpalMint
import com.focusguard.app.ui.theme.OpalPeach
import com.focusguard.app.ui.theme.OpalRose
import com.focusguard.app.ui.theme.OpalSky
import com.focusguard.app.ui.theme.OpalViolet

data class GemTier(
    val name: String,
    val primary: Color,
    val secondary: Color,
    val highlight: Color
)

fun gemTierForScore(score: Int): GemTier = when {
    score >= 85 -> GemTier("Prism Opal", OpalMint, OpalLilac, Color(0xFFFFFFFF))
    score >= 70 -> GemTier("Sapphire", OpalCyan, OpalSky, Color(0xFFEAF6FF))
    score >= 55 -> GemTier("Amethyst", OpalViolet, OpalLilac, Color(0xFFF6EEFF))
    score >= 40 -> GemTier("Citrine", OpalLime, OpalPeach, Color(0xFFFFFBE6))
    else -> GemTier("Rose Quartz", OpalPeach, OpalRose, Color(0xFFFFEDF0))
}

/**
 * Animated iridescent faceted Focus Gem rendered natively with Canvas.
 * Glows and subtly floats to act as the living centerpiece of FocusGuard's Home & Focus screens.
 */
@Composable
fun FocusGem(
    score: Int,
    modifier: Modifier = Modifier,
    size: Dp = 152.dp,
    pulseActive: Boolean = true
) {
    val tier = gemTierForScore(score)
    val transition = rememberInfiniteTransition(label = "focusGem")
    val pulse by transition.animateFloat(
        initialValue = if (pulseActive) 0.94f else 1f,
        targetValue = if (pulseActive) 1.06f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gemPulse"
    )
    val drift by transition.animateFloat(
        initialValue = if (pulseActive) -4f else 0f,
        targetValue = if (pulseActive) 4f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gemDrift"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f + drift
        val r = (w.coerceAtMost(h) / 2f) * 0.68f

        // Outer ambient aurora halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    tier.primary.copy(alpha = 0.30f),
                    tier.secondary.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r * 1.65f * pulse
            ),
            radius = r * 1.65f * pulse,
            center = Offset(cx, cy)
        )

        // Octagonal / cut-diamond crystal points
        val top = Offset(cx, cy - r * 1.06f)
        val topRight = Offset(cx + r * 0.72f, cy - r * 0.36f)
        val bottomRight = Offset(cx + r * 0.56f, cy + r * 0.56f)
        val bottom = Offset(cx, cy + r * 1.06f)
        val bottomLeft = Offset(cx - r * 0.56f, cy + r * 0.56f)
        val topLeft = Offset(cx - r * 0.72f, cy - r * 0.36f)

        val innerTop = Offset(cx, cy - r * 0.48f)
        val innerRight = Offset(cx + r * 0.34f, cy - r * 0.04f)
        val innerBottom = Offset(cx, cy + r * 0.48f)
        val innerLeft = Offset(cx - r * 0.34f, cy - r * 0.04f)

        // Base silhouette fill
        val outerPath = Path().apply {
            moveTo(top.x, top.y)
            lineTo(topRight.x, topRight.y)
            lineTo(bottomRight.x, bottomRight.y)
            lineTo(bottom.x, bottom.y)
            lineTo(bottomLeft.x, bottomLeft.y)
            lineTo(topLeft.x, topLeft.y)
            close()
        }
        drawPath(
            path = outerPath,
            brush = Brush.linearGradient(
                colors = listOf(tier.secondary, tier.primary, tier.secondary.copy(alpha = 0.85f)),
                start = topLeft,
                end = bottomRight
            )
        )

        // Facet shading for crisp 3D gem refraction
        fun drawFacet(p1: Offset, p2: Offset, p3: Offset, color: Color) {
            drawPath(
                Path().apply {
                    moveTo(p1.x, p1.y)
                    lineTo(p2.x, p2.y)
                    lineTo(p3.x, p3.y)
                    close()
                },
                color = color
            )
        }

        drawFacet(top, topRight, innerTop, tier.highlight.copy(alpha = 0.45f))
        drawFacet(top, topLeft, innerTop, tier.highlight.copy(alpha = 0.25f))
        drawFacet(topRight, bottomRight, innerRight, Color.Black.copy(alpha = 0.16f))
        drawFacet(topLeft, bottomLeft, innerLeft, tier.highlight.copy(alpha = 0.18f))
        drawFacet(bottomRight, bottom, innerBottom, Color.Black.copy(alpha = 0.28f))
        drawFacet(bottomLeft, bottom, innerBottom, tier.primary.copy(alpha = 0.22f))

        // Inner diamond crown table
        val innerPath = Path().apply {
            moveTo(innerTop.x, innerTop.y)
            lineTo(innerRight.x, innerRight.y)
            lineTo(innerBottom.x, innerBottom.y)
            lineTo(innerLeft.x, innerLeft.y)
            close()
        }
        drawPath(
            path = innerPath,
            brush = Brush.linearGradient(
                colors = listOf(tier.highlight.copy(alpha = 0.65f), tier.primary.copy(alpha = 0.28f), tier.secondary.copy(alpha = 0.45f)),
                start = innerTop,
                end = innerBottom
            )
        )

        // Crisp translucent facet lines
        val edgeColor = Color.White.copy(alpha = 0.42f)
        val stroke = Stroke(width = 1.2.dp.toPx())
        drawPath(outerPath, color = Color.White.copy(alpha = 0.55f), style = stroke)
        drawPath(innerPath, color = edgeColor, style = Stroke(width = 0.9.dp.toPx()))
        drawLine(edgeColor, top, innerTop, strokeWidth = 0.9.dp.toPx())
        drawLine(edgeColor, topRight, innerRight, strokeWidth = 0.9.dp.toPx())
        drawLine(edgeColor, bottomRight, innerRight, strokeWidth = 0.8.dp.toPx())
        drawLine(edgeColor, bottom, innerBottom, strokeWidth = 0.9.dp.toPx())
        drawLine(edgeColor, bottomLeft, innerLeft, strokeWidth = 0.8.dp.toPx())
        drawLine(edgeColor, topLeft, innerLeft, strokeWidth = 0.9.dp.toPx())

        // Specular star glint on upper crown
        val glintCenter = Offset(cx - r * 0.20f, cy - r * 0.46f)
        val glintLen = r * 0.16f * pulse
        drawLine(Color.White.copy(alpha = 0.9f), Offset(glintCenter.x - glintLen, glintCenter.y), Offset(glintCenter.x + glintLen, glintCenter.y), strokeWidth = 1.4.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.9f), Offset(glintCenter.x, glintCenter.y - glintLen), Offset(glintCenter.x, glintCenter.y + glintLen), strokeWidth = 1.4.dp.toPx())
    }
}
