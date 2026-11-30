package com.anto426.uniapp.ui.settings

import androidx.compose.ui.graphics.Color
import com.anto426.uniapp.ui.theme.hsvToColor as sharedHsvToColor
import com.anto426.uniapp.ui.theme.toHsv
import kotlin.math.roundToInt
import kotlin.random.Random

internal data class HsvColor(
    val hue: Float,
    val saturation: Float,
    val value: Float,
)

internal fun hsvToColor(hue: Float, saturation: Float, value: Float): Color =
    sharedHsvToColor(hue, saturation, value)

internal fun colorToHsv(color: Color, fallbackHue: Float = 210f): HsvColor {
    val (h, s, v) = color.toHsv(fallbackHue = fallbackHue)
    return HsvColor(hue = h, saturation = s, value = v)
}

internal fun colorToHex(color: Color): String {
    val r = (color.red * 255f).roundToInt().coerceIn(0, 255)
    val g = (color.green * 255f).roundToInt().coerceIn(0, 255)
    val b = (color.blue * 255f).roundToInt().coerceIn(0, 255)
    return "#${r.toHexByte()}${g.toHexByte()}${b.toHexByte()}"
}

internal fun parseHexColor(input: String): Color? {
    val clean = input.trim().removePrefix("#")
    if (clean.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) return null
    return when (clean.length) {
        3 -> {
            val r = clean.substring(0, 1).repeat(2).toInt(16) / 255f
            val g = clean.substring(1, 2).repeat(2).toInt(16) / 255f
            val b = clean.substring(2, 3).repeat(2).toInt(16) / 255f
            Color(r, g, b, 1f)
        }
        6 -> {
            val r = clean.substring(0, 2).toInt(16) / 255f
            val g = clean.substring(2, 4).toInt(16) / 255f
            val b = clean.substring(4, 6).toInt(16) / 255f
            Color(r, g, b, 1f)
        }
        else -> null
    }
}

internal fun randomHarmoniousColor(random: Random = Random.Default): Color {
    val hue = random.nextFloat() * 360f
    val saturation = 0.56f + random.nextFloat() * 0.34f
    val brightness = 0.62f + random.nextFloat() * 0.30f
    return hsvToColor(hue, saturation, brightness)
}

internal fun Color.sameRgbAs(other: Color): Boolean {
    val r1 = (red * 255f).roundToInt()
    val g1 = (green * 255f).roundToInt()
    val b1 = (blue * 255f).roundToInt()
    val r2 = (other.red * 255f).roundToInt()
    val g2 = (other.green * 255f).roundToInt()
    val b2 = (other.blue * 255f).roundToInt()
    return r1 == r2 && g1 == g2 && b1 == b2
}

private fun Int.toHexByte(): String {
    val digits = "0123456789ABCDEF"
    return "${digits[(this ushr 4) and 0x0F]}${digits[this and 0x0F]}"
}
