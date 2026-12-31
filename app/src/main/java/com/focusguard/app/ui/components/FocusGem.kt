package com.focusguard.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.focusguard.app.R
import com.focusguard.app.ui.theme.OpalCyan
import com.focusguard.app.ui.theme.OpalLilac
import com.focusguard.app.ui.theme.OpalMint
import com.focusguard.app.ui.theme.OpalPeach
import com.focusguard.app.ui.theme.OpalRose
import com.focusguard.app.ui.theme.OpalSky
import com.focusguard.app.ui.theme.OpalViolet

data class GemTier(
    val name: String,
    val primary: Color,
    val secondary: Color,
    val highlight: Color,
    @DrawableRes val drawableRes: Int
)

fun gemTierForScore(score: Int): GemTier = when {
    score >= 85 -> GemTier("Prism Opal", OpalMint, OpalLilac, Color.White, R.drawable.gem_prism_opal)
    score >= 70 -> GemTier("Emerald Jade", Color(0xFF34D399), OpalCyan, Color.White, R.drawable.gem_emerald_jade)
    score >= 50 -> GemTier("Amethyst", OpalViolet, OpalSky, Color.White, R.drawable.gem_amethyst_sapphire)
    else -> GemTier("Rose Solar", OpalPeach, OpalRose, Color.White, R.drawable.gem_rose_solar)
}

/**
 * Photorealistic 3D iridescent Focus Gem rendered with pulsing aurora aura,
 * smooth vertical float drift, and circular vignette feathering so it melts
 * seamlessly onto pure #000000 AMOLED backgrounds.
 */
@Composable
fun FocusGem(
    score: Int,
    modifier: Modifier = Modifier,
    size: Dp = 188.dp,
    pulseActive: Boolean = true,
    overrideDrawable: Int? = null,
    locked: Boolean = false
) {
    val tier = gemTierForScore(score)
    val transition = rememberInfiniteTransition(label = "focusGem3D")
    val pulse by transition.animateFloat(
        initialValue = if (pulseActive && !locked) 0.96f else 1f,
        targetValue = if (pulseActive && !locked) 1.04f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gemScale"
    )
    val drift by transition.animateFloat(
        initialValue = if (pulseActive && !locked) -5f else 0f,
        targetValue = if (pulseActive && !locked) 5f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gemFloat"
    )
    val glowAlpha by transition.animateFloat(
        initialValue = if (pulseActive && !locked) 0.34f else 0.16f,
        targetValue = if (pulseActive && !locked) 0.56f else 0.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gemGlow"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (!locked) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tier.primary.copy(alpha = glowAlpha),
                            tier.secondary.copy(alpha = glowAlpha * 0.45f),
                            Color.Transparent
                        ),
                        radius = this.size.minDimension * 0.52f
                    )
                )
            }
        }
        Image(
            painter = painterResource(id = overrideDrawable ?: tier.drawableRes),
            contentDescription = "${tier.name} Focus Gem",
            contentScale = ContentScale.Crop,
            colorFilter = if (locked) ColorFilter.tint(Color(0xFF45454E), BlendMode.Modulate) else null,
            modifier = Modifier
                .size(size * 0.88f)
                .clip(CircleShape)
                .alpha(if (locked) 0.42f else 1f)
                .graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                    translationY = drift
                }
        )
    }
}
