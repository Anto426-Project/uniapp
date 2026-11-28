package com.anto426.uniapp.ui.document.viewer

import com.anto426.docengine.OutlineEntry
import kotlin.math.roundToInt

internal const val DOCUMENT_MAX_BYTES = 25 * 1024 * 1024 // 25 MB safety cap
internal const val DOCUMENT_MAX_REDIRECTS = 5
internal const val DOCUMENT_MIN_ZOOM = 1f
internal const val DOCUMENT_MAX_ZOOM = 3.5f
internal const val DOCUMENT_DOUBLE_TAP_ZOOM = 2.2f

internal enum class ReaderViewMode {
    CONTINUOUS,
    SINGLE_PAGE,
}

internal enum class DocumentViewerSheet {
    NONE,
    NAVIGATOR,
    SETTINGS,
    SEARCH_RESULTS,
}

internal enum class DocumentNavigatorTab {
    PAGES,
    OUTLINE,
    NOTES,
}

internal data class FlatOutlineNode(
    val title: String,
    val page: Int,
    val depth: Int,
)

private val supportedDocumentExtensions = setOf(
    "pdf",
    "docx",
    "docm",
    "dotx",
    "doc",
    "odt",
    "ott",
    "fodt",
    "rtf",
    "md",
    "markdown",
    "txt",
    "tex",
    "latex",
)

private val contentDispositionFilenameRegex =
    Regex("""filename\*?=(?:UTF-8''|")?([^";\r\n]+)""", RegexOption.IGNORE_CASE)

private val unsafeFilenameCharsRegex = Regex("[^A-Za-z0-9._-]")

internal fun resolveZoomBucket(scale: Float): Int = when {
    scale >= 2.35f -> 250
    scale >= 1.75f -> 200
    scale >= 1.25f -> 150
    else -> 100
}

internal fun computeNextDoubleTapZoom(currentScale: Float): Float =
    if (currentScale > 1.15f) DOCUMENT_MIN_ZOOM else DOCUMENT_DOUBLE_TAP_ZOOM

internal fun formatDocumentFileSize(bytes: Int): String {
    val safeBytes = bytes.coerceAtLeast(0)
    return when {
        safeBytes >= 1024 * 1024 -> {
            val mbTenths = ((safeBytes / (1024.0 * 1024.0)) * 10.0).roundToInt()
            "${mbTenths / 10}.${mbTenths % 10} MB"
        }
        safeBytes >= 1024 -> "${(safeBytes / 1024.0).roundToInt()} KB"
        else -> "$safeBytes B"
    }
}

internal fun flattenOutline(
    entries: List<OutlineEntry>,
    depth: Int = 0,
): List<FlatOutlineNode> {
    if (entries.isEmpty()) return emptyList()
    val result = ArrayList<FlatOutlineNode>(entries.size)
    for (entry in entries) {
        val page = entry.page
        val cleanTitle = entry.title.trim()
        if (page != null && cleanTitle.isNotBlank()) {
            result += FlatOutlineNode(
                title = cleanTitle,
                page = page,
                depth = depth.coerceAtMost(4),
            )
        }
        if (entry.children.isNotEmpty()) {
            result += flattenOutline(entry.children, depth + 1)
        }
    }
    return result
}

internal fun extractDispositionFilename(disposition: String): String? {
    if (disposition.isBlank()) return null
    return contentDispositionFilenameRegex
        .find(disposition)
        ?.groupValues
        ?.getOrNull(1)
        ?.trim()
        ?.trim('"')
        ?.ifBlank { null }
}

internal fun hasSupportedDocumentExtension(name: String): Boolean {
    val ext = name
        .substringBefore('?')
        .substringBefore('#')
        .substringAfterLast('.', "")
        .lowercase()
    return ext in supportedDocumentExtensions
}

internal fun looksLikeHtmlPayload(bytes: ByteArray): Boolean {
    if (bytes.isEmpty()) return false
    val probe = bytes.copyOfRange(0, minOf(bytes.size, 256))
        .decodeToString()
        .trimStart()
        .lowercase()
    return probe.startsWith("<!doctype html") ||
        probe.startsWith("<html") ||
        probe.startsWith("<head")
}

internal fun sanitizeShareFileName(suggestedName: String): String =
    suggestedName
        .substringBeforeLast('.')
        .replace(unsafeFilenameCharsRegex, "_")
        .trim('_')
        .take(48)
        .ifBlank { "documento_unimol" }
