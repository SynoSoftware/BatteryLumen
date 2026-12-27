package com.synosoftware.battery.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The light behind a screen, in the colour of the battery's temperature. [glows] adds the light
 * that the big battery throws, for a screen that shows it.
 */
@Composable
fun Modifier.heatBackdrop(temperatureC: Float?, glows: Boolean): Modifier {
    val heat = MaterialTheme.colorScheme.heatGlow(temperatureC)
    val fade = if (glows) backdropFade(heat, tint = 0.15f, height = 700.dp) else backdropFade(heat)
    return fillMaxSize().drawBehind {
        drawRect(fade)
        if (glows) {
            drawRect(
                Brush.radialGradient(
                    colors = listOf(heat.copy(alpha = 0.35f), Color.Transparent),
                    center = Offset(95.dp.toPx(), 370.dp.toPx()),
                    radius = 315.dp.toPx(),
                ),
            )
        }
    }
}

/** The backdrop without its glow, for a bar that stands [top] below the top of the screen and hides what scrolls under it. */
@Composable
fun Modifier.heatBackdropAt(top: Dp, temperatureC: Float?): Modifier {
    return background(backdropFade(MaterialTheme.colorScheme.heatGlow(temperatureC), top = top))
}

@Composable
private fun backdropFade(heat: Color, tint: Float = 0.12f, height: Dp = 320.dp, top: Dp = 0.dp): Brush {
    val background = MaterialTheme.colorScheme.background
    return with(LocalDensity.current) {
        Brush.verticalGradient(
            colors = listOf(heat.copy(alpha = tint).compositeOver(background), background),
            startY = -top.toPx(),
            endY = (height - top).toPx(),
        )
    }
}
