package com.synosoftware.battery.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.synosoftware.battery.domain.FULL_PERCENT
import com.synosoftware.battery.ui.theme.FigureFont
import com.synosoftware.battery.ui.theme.InkOnLight
import com.synosoftware.battery.ui.theme.LightDepth
import com.synosoftware.battery.ui.theme.glass
import com.synosoftware.battery.ui.theme.isDark
import com.synosoftware.battery.ui.theme.rim

val BATTERY_WIDTH = 150.dp
val BATTERY_HEIGHT = 292.dp

/** How far below the top of the drawing a level stands, so a text beside the battery can stand at it. */
fun levelOffset(percent: Int): Dp = BODY_TOP + BODY_HEIGHT * (1 - drawnPercent(percent) / 100f)

/** A new battery can hold a little more than its data sheet says, and its light ends at the outline. */
private fun drawnPercent(percent: Int): Int = percent.coerceAtMost(FULL_PERCENT)

/** The dashed line of the alarm. It bends to [textCenter], the middle of the text at its right. */
class AlarmLine(
    val percent: Int,
    val textCenter: Dp,
    val isOff: Boolean,
)

/**
 * The battery as a body of light: the height of the light is [percent]. It moves while [moves] is
 * true, and it stands still when the person turned animations off in Android. Without a percent
 * the battery is empty, or evenly lit when a figure without a height, such as mAh, stands in it.
 */
@Composable
fun LightBattery(
    percent: Int?,
    color: Color,
    figure: String,
    description: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    alarm: AlarmLine? = null,
    moves: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val transition = if (moves) rememberInfiniteTransition(label = "light") else null
    val wave = transition?.animateFloat(0f, 1f, infiniteRepeatable(tween(7_000, easing = LinearEasing)), label = "wave")
    val rise = transition?.animateFloat(0f, 1f, infiniteRepeatable(tween(4_500, easing = LinearEasing)), label = "rise")

    Canvas(
        modifier
            .size(BATTERY_WIDTH, BATTERY_HEIGHT)
            .semantics { contentDescription = description },
    ) {
        val surfaceY = levelOffset(percent ?: 0).toPx()
        val light = lightPath(surfaceY, wave?.value)
        val inside = Path().apply {
            addRoundRect(
                RoundRect(4.dp.toPx(), 18.dp.toPx(), 146.dp.toPx(), 286.dp.toPx(), CornerRadius(34.dp.toPx())),
            )
        }

        drawRoundRect(scheme.rim, Offset(51.dp.toPx(), 2.dp.toPx()), Size(48.dp.toPx(), 16.dp.toPx()), CornerRadius(7.dp.toPx()))
        val body = Offset(1.5.dp.toPx(), BODY_TOP.toPx())
        val bodySize = Size(147.dp.toPx(), BODY_HEIGHT.toPx())
        drawRoundRect(scheme.glass, body, bodySize, CornerRadius(38.dp.toPx()))
        clipPath(inside) {
            if (percent != null) {
                drawPath(
                    light,
                    Brush.verticalGradient(
                        0f to lerp(color, Color.White, 0.38f),
                        0.35f to color,
                        1f to lerp(color, LightDepth, 0.14f),
                        startY = surfaceY,
                        endY = size.height,
                    ),
                )
            } else if (figure.isNotEmpty()) {
                drawRect(color.copy(alpha = 0.16f))
            }
            if (rise != null) drawMotes(rise.value, surfaceY)
            drawRoundRect(
                Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = if (scheme.isDark) 0.14f else 0.3f), Color.Transparent),
                    startX = 14.dp.toPx(),
                    endX = 30.dp.toPx(),
                ),
                Offset(14.dp.toPx(), 30.dp.toPx()),
                Size(16.dp.toPx(), 236.dp.toPx()),
                CornerRadius(8.dp.toPx()),
            )
        }
        drawRoundRect(scheme.rim, body, bodySize, CornerRadius(38.dp.toPx()), Stroke(2.5.dp.toPx()))

        // What stands in the light is dark, and what stands above it has the colour of the text.
        fun inTwoInks(draw: DrawScope.(Color) -> Unit) {
            if (percent == null) return draw(scheme.onSurface)
            clipPath(light, ClipOp.Difference) { draw(scheme.onSurface) }
            clipPath(light) { draw(InkOnLight) }
        }
        inTwoInks { ink ->
            if (caption != null) drawCentered(measurer, caption, captionStyle(ink), centerY = 137.dp.toPx())
            drawCentered(measurer, figure, figureStyle(figure, ink), centerY = (if (caption != null) 170 else 188).dp.toPx())
        }
        if (alarm != null) {
            val y = levelOffset(alarm.percent).toPx()
            val dashes = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
            val stroke = Stroke(2.dp.toPx(), pathEffect = dashes)
            val alpha = if (alarm.isOff) 0.35f else 1f
            val outside = Path().apply {
                moveTo((-6).dp.toPx(), y)
                lineTo(2.dp.toPx(), y)
                moveTo(148.dp.toPx(), y)
                lineTo(153.dp.toPx(), y)
                lineTo(166.dp.toPx(), alarm.textCenter.toPx())
            }
            drawPath(outside, scheme.onSurface, alpha, stroke)
            inTwoInks { ink ->
                drawLine(ink, Offset(2.dp.toPx(), y), Offset(148.dp.toPx(), y), stroke.width, pathEffect = dashes, alpha = alpha)
            }
        }
    }
}

/** The light below its surface. [phase] moves the wave by one length from 0 to 1; without it the surface is flat. */
private fun DrawScope.lightPath(surfaceY: Float, phase: Float?): Path = Path().apply {
    val length = BATTERY_WIDTH.toPx()
    val crest = if (phase == null) 0f else 10.dp.toPx()
    moveTo(-(phase ?: 0f) * length, surfaceY)
    repeat(2) {
        relativeQuadraticTo(length / 4, -crest, length / 2, 0f)
        relativeQuadraticTo(length / 4, crest, length / 2, 0f)
    }
    relativeLineTo(0f, size.height)
    relativeLineTo(-2 * length, 0f)
    close()
}

private class Mote(val x: Dp, val start: Float, val radius: Dp)

private val Motes = listOf(
    Mote(28.dp, 0f, 3.dp),
    Mote(58.dp, 0.36f, 2.dp),
    Mote(92.dp, 0.18f, 3.5.dp),
    Mote(120.dp, 0.6f, 2.5.dp),
    Mote(44.dp, 0.76f, 2.dp),
    Mote(106.dp, 0.87f, 2.dp),
)

/** Points of light that rise from the bottom to the surface and fade in and out on the way. */
private fun DrawScope.drawMotes(rise: Float, surfaceY: Float) {
    val bottom = 286.dp.toPx()
    Motes.forEach { mote ->
        val way = (rise + mote.start) % 1f
        val alpha = 0.75f * if (way < 0.2f) way / 0.2f else (1 - way) / 0.8f
        drawCircle(Color.White, mote.radius.toPx(), Offset(mote.x.toPx(), bottom + (surfaceY - bottom) * way), alpha)
    }
}

private fun DrawScope.captionStyle(ink: Color) = TextStyle(color = ink, fontSize = 14.dp.toSp())

/** The figure fills the battery and does not grow with the text size of the phone, which it exceeds anyway. */
private fun DrawScope.figureStyle(figure: String, ink: Color) = TextStyle(
    color = ink,
    fontFamily = FigureFont,
    fontWeight = FontWeight.SemiBold,
    fontSize = when {
        figure.length > 4 -> 34.dp
        figure.length > 3 -> 40.dp
        else -> 46.dp
    }.toSp(),
)

private fun DrawScope.drawCentered(measurer: TextMeasurer, text: String, style: TextStyle, centerY: Float) {
    val layout = measurer.measure(text, style)
    drawText(
        layout,
        topLeft = Offset((BATTERY_WIDTH.toPx() - layout.size.width) / 2, centerY - layout.size.height / 2),
    )
}

private val BODY_TOP = 14.dp
private val BODY_HEIGHT = 276.dp

/** The battery beside a row or a figure: filled to [percent], and empty without one. */
@Composable
fun SmallBattery(
    percent: Int?,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
) {
    val scheme = MaterialTheme.colorScheme
    Canvas(modifier.size(height / 2, height)) {
        val unit = 1.dp.toPx()
        val radius = CornerRadius(6 * unit)
        drawRoundRect(scheme.rim, Offset(size.width * 0.32f, 0f), Size(size.width * 0.36f, 4 * unit), CornerRadius(2 * unit))
        drawRoundRect(scheme.surfaceContainerHigh, Offset(unit, 3 * unit), Size(size.width - 2 * unit, size.height - 4 * unit), radius)
        if (percent != null) {
            val filled = (size.height - 7 * unit) * drawnPercent(percent) / 100
            drawRoundRect(
                color,
                Offset(3 * unit, size.height - 3 * unit - filled),
                Size(size.width - 6 * unit, filled),
                CornerRadius(4 * unit),
            )
        }
    }
}
