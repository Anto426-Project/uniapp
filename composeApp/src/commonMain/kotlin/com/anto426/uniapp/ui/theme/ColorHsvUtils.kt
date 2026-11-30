package com.anto426.uniapp.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.abs

/**
 * Converts a Compose [Color] into HSV coordinates (`[hue 0..360, saturation 0..1, value 0..1]`).
 * When saturation is effectively zero, [fallbackHue] is returned for hue.
 */
internal fun Color.toHsv(fallbackHue: Float = 0f): FloatArray {
    val r = red.coerceIn(0f, 1f)
    val g = green.coerceIn(0f, 1f)
    val b = blue.coerceIn(0f, 1f)
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min

    val h = if (delta <= 0.0001f) {
        ((fallbackHue % 360f) + 360f) % 360f
    } else {
        val raw = when (max) {
            r -> 60f * (((g - b) / delta) % 6f)
            g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        if (raw < 0f) raw + 360f else raw
    }

    val s = if (max > 0.0001f) delta / max else 0f
    return floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), max.coerceIn(0f, 1f))
}

/**
 * Converts HSV coordinates (`hue 0..360`, `saturation 0..1`, `value 0..1`) into a Compose [Color].
 */
internal fun hsvToColor(hue: Float, saturation: Float, value: Float, alpha: Float = 1f): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val v = value.coerceIn(0f, 1f)
    val c = v * s
    val hPrime = h / 60f
    val x = c * (1f - abs((hPrime % 2f) - 1f))
    val m = v - c

    val (r1, g1, b1) = when {
        hPrime < 1f -> Triple(c, x, 0f)
        hPrime < 2f -> Triple(x, c, 0f)
        hPrime < 3f -> Triple(0f, c, x)
        hPrime < 4f -> Triple(0f, x, c)
        hPrime < 5f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }

    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = alpha,
    )
}
