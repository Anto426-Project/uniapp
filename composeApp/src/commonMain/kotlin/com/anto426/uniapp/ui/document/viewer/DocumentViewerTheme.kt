package com.anto426.uniapp.ui.document.viewer

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.anto426.docengine.ReadingTheme

/**
 * Semantic reading-canvas palette derived from the active [ReadingTheme] and Material [ColorScheme].
 * Floating UI chrome always uses Liquid Monet tokens (`LiquidGlass`, `LiquidIconButton`, `LiquidCard`)
 * rather than ad-hoc hardcoded colors.
 */
internal data class DocumentCanvasPalette(
    val canvasBackground: Color,
    val pagePlaceholder: Color,
    val pageBorder: Color,
    val searchHighlight: Color,
    val activeSearchHighlight: Color,
    val selectionHighlight: Color,
    val selectionBorder: Color,
)

@Composable
internal fun rememberDocumentCanvasPalette(theme: ReadingTheme): DocumentCanvasPalette {
    val colorScheme = MaterialTheme.colorScheme
    return remember(theme, colorScheme) {
        resolveDocumentCanvasPalette(theme, colorScheme)
    }
}

internal fun resolveDocumentCanvasPalette(
    theme: ReadingTheme,
    colorScheme: ColorScheme,
): DocumentCanvasPalette = when (theme) {
    ReadingTheme.ORIGINAL -> DocumentCanvasPalette(
        canvasBackground = colorScheme.surfaceContainerLow,
        pagePlaceholder = colorScheme.surfaceContainerLowest,
        pageBorder = colorScheme.outlineVariant.copy(alpha = 0.28f),
        searchHighlight = colorScheme.tertiary.copy(alpha = 0.28f),
        activeSearchHighlight = colorScheme.primary.copy(alpha = 0.42f),
        selectionHighlight = colorScheme.primary.copy(alpha = 0.26f),
        selectionBorder = colorScheme.primary,
    )

    ReadingTheme.DARK -> DocumentCanvasPalette(
        canvasBackground = Color(0xFF14161A),
        pagePlaceholder = Color(0xFF1D2026),
        pageBorder = Color.White.copy(alpha = 0.10f),
        searchHighlight = colorScheme.tertiary.copy(alpha = 0.34f),
        activeSearchHighlight = colorScheme.primary.copy(alpha = 0.48f),
        selectionHighlight = colorScheme.primary.copy(alpha = 0.30f),
        selectionBorder = colorScheme.primary,
    )

    ReadingTheme.HIGH_CONTRAST_DARK -> DocumentCanvasPalette(
        canvasBackground = Color(0xFF000000),
        pagePlaceholder = Color(0xFF0E1014),
        pageBorder = Color.White.copy(alpha = 0.18f),
        searchHighlight = colorScheme.tertiary.copy(alpha = 0.40f),
        activeSearchHighlight = colorScheme.primary.copy(alpha = 0.56f),
        selectionHighlight = colorScheme.primary.copy(alpha = 0.36f),
        selectionBorder = colorScheme.primary,
    )

    ReadingTheme.SEPIA -> DocumentCanvasPalette(
        canvasBackground = Color(0xFFECE2CE),
        pagePlaceholder = Color(0xFFF6EFE0),
        pageBorder = Color(0xFF5D462B).copy(alpha = 0.16f),
        searchHighlight = colorScheme.tertiary.copy(alpha = 0.28f),
        activeSearchHighlight = colorScheme.primary.copy(alpha = 0.42f),
        selectionHighlight = colorScheme.primary.copy(alpha = 0.26f),
        selectionBorder = colorScheme.primary,
    )
}
