package com.focusguard.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.focusguard.app.R
import com.focusguard.app.ui.theme.AtelierForest
import com.focusguard.app.ui.theme.GeodeChampagne
import com.focusguard.app.ui.theme.GeodeCopper
import com.focusguard.app.ui.theme.GeodeGold
import com.focusguard.app.ui.theme.GeodeSeafoam
import com.focusguard.app.ui.theme.LocalIsDarkTheme
import kotlin.math.cos
import kotlin.math.sin

data class GemTier(
    val name: String,
    val primary: Color,
    val secondary: Color,
    val highlight: Color,
    @DrawableRes val drawableRes: Int
)

fun gemTierForScore(score: Int): GemTier = when {
    score >= 85 -> GemTier("Prism Opal", GeodeSeafoam, GeodeGold, GeodeChampagne, R.drawable.gem_prism_opal)
    score >= 70 -> GemTier("Emerald Jade", Color(0xFF34D399), GeodeSeafoam, GeodeChampagne, R.drawable.gem_emerald_jade)
    score >= 50 -> GemTier("Amethyst", Color(0xFFB39AFF), Color(0xFFA9CBFF), GeodeChampagne, R.drawable.gem_amethyst_sapphire)
    else -> GemTier("Solar Seal", GeodeCopper, GeodeGold, GeodeChampagne, R.drawable.gem_rose_solar)
}

/**
 * FocusGuard signature 3D crystal stage combining:
 * - Real transparent RGBA 3D crystal WebP artwork
 * - Subtle engraved copper/gold astrolabe orbital rings with starlight beads
 * - Optional angled prism light beam (Midnight Geode dark mode)
 * - Soft colored-glass caustic light reflection (Sunlit Atelier light mode)
 */
@Composable
fun FocusGem(
    score: Int,
    modifier: Modifier = Modifier,
    size: Dp = 196.dp,
    pulseActive: Boolean = true,
    showOrbitals: Boolean = false,
    showBeam: Boolean = false,
    orbitalColor: Color? = null,
    overrideDrawable: Int? = null,
    locked: Boolean = false
) {
    val dark = LocalIsDarkTheme.current
    val tier = gemTierForScore(score)
    val ringColor = orbitalColor ?: if (dark) GeodeGold else AtelierForest
    val transition = rememberInfiniteTransition(label = "focusGemBlend")

    val pulse by transition.animateFloat(
        initialValue = if (pulseActive && !locked) 0.96f else 1f,
        targetValue = if (pulseActive && !locked) 1.04f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gemScale"
    )
    val drift by transition.animateFloat(
        initialValue = if (pulseActive && !locked) -5f else 0f,
        targetValue = if (pulseActive && !locked) 5f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gemFloat"
    )
    val orbitAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gemOrbit"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (!locked) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                val cx = w / 2f
                val cy = h / 2f
                val r = this.size.minDimension / 2f

                // Ambient halo (midnight prism glow vs sunlit caustic shadow)
                if (dark) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                tier.primary.copy(alpha = 0.28f),
                                tier.secondary.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = r * 0.98f
                        ),
                        radius = r * 0.98f,
                        center = Offset(cx, cy)
                    )
                } else {
                    // Colored-glass caustic reflection resting beneath the crystal on alabaster
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                tier.primary.copy(alpha = 0.40f),
                                tier.secondary.copy(alpha = 0.18f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy + r * 0.56f),
                            radius = r * 0.62f
                        ),
                        topLeft = Offset(cx - r * 0.62f, cy + r * 0.36f),
                        size = Size(r * 1.24f, r * 0.40f)
                    )
                }

                // Angled optical prism light beam
                if (showBeam && dark) {
                    rotate(degrees = -14f, pivot = Offset(cx, cy)) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    GeodeSeafoam.copy(alpha = 0.12f),
                                    GeodeChampagne.copy(alpha = 0.28f),
                                    GeodeCopper.copy(alpha = 0.12f),
                                    Color.Transparent
                                ),
                                startX = 0f,
                                endX = w
                            ),
                            topLeft = Offset(0f, cy - r * 0.09f),
                            size = Size(w, r * 0.18f)
                        )
                    }
                }

                // Engraved astrolabe orbital rings + starlight beads
                if (showOrbitals) {
                    drawCircle(
                        color = ringColor.copy(alpha = if (dark) 0.22f else 0.18f),
                        radius = r * 0.88f,
                        center = Offset(cx, cy),
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 10f))
                        )
                    )
                    rotate(degrees = -22f, pivot = Offset(cx, cy)) {
                        val rx = r * 0.86f
                        val ry = r * 0.40f
                        drawOval(
                            color = ringColor.copy(alpha = if (dark) 0.38f else 0.30f),
                            topLeft = Offset(cx - rx, cy - ry),
                            size = Size(rx * 2f, ry * 2f),
                            style = Stroke(width = 1.dp.toPx())
                        )
                        val rad = Math.toRadians(orbitAngle.toDouble())
                        val bx = cx + (rx * cos(rad)).toFloat()
                        val by = cy + (ry * sin(rad)).toFloat()
                        drawCircle(
                            color = if (dark) GeodeChampagne else AtelierForest,
                            radius = 2.8.dp.toPx(),
                            center = Offset(bx, by)
                        )
                    }
                    rotate(degrees = 28f, pivot = Offset(cx, cy)) {
                        val rx2 = r * 0.78f
                        val ry2 = r * 0.34f
                        drawOval(
                            color = (if (dark) GeodeSeafoam else GeodeGold).copy(alpha = 0.28f),
                            topLeft = Offset(cx - rx2, cy - ry2),
                            size = Size(rx2 * 2f, ry2 * 2f),
                            style = Stroke(width = 0.9.dp.toPx())
                        )
                        val rad2 = Math.toRadians((-orbitAngle + 140f).toDouble())
                        val bx2 = cx + (rx2 * cos(rad2)).toFloat()
                        val by2 = cy + (ry2 * sin(rad2)).toFloat()
                        drawCircle(
                            color = if (dark) GeodeSeafoam else GeodeCopper,
                            radius = 2.2.dp.toPx(),
                            center = Offset(bx2, by2)
                        )
                    }
                }
            }
        }

        Image(
            painter = painterResource(id = overrideDrawable ?: tier.drawableRes),
            contentDescription = "${tier.name} Focus Gem",
            contentScale = ContentScale.Fit,
            colorFilter = if (locked) ColorFilter.tint(Color(0xFF555E62), BlendMode.Modulate) else null,
            modifier = Modifier
                .size(if (showOrbitals) size * 0.68f else size * 0.86f)
                .alpha(if (locked) 0.42f else 1f)
                .graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                    translationY = drift
                }
        )
    }
}
