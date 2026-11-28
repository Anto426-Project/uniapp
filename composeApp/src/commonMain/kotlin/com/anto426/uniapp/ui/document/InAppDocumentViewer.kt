package com.anto426.uniapp.ui.document

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.anto426.liquidmonet.glass.LiquidGlassLegibility
import com.anto426.liquidmonet.glass.LiquidGlassLegibilityScope
import com.anto426.uniapp.ui.document.viewer.DocumentViewerErrorView
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

/**
 * Allows only trusted University of Molise origins inside the in-app document/PDF viewer.
 */
internal fun isTrustedInAppDocumentUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return false
    val parsed = runCatching { Url(trimmed) }.getOrNull() ?: return false
    if (parsed.protocol != URLProtocol.HTTPS && parsed.protocol != URLProtocol.HTTP) return false
    val host = parsed.host.lowercase()
    return host == "unimol.it" || host.endsWith(".unimol.it")
}

@Composable
internal expect fun InAppDocumentViewer(
    url: String,
    title: String,
    onBack: () -> Unit,
    onOpenExternally: (String) -> Unit,
    modifier: Modifier = Modifier,
)

@Composable
fun DocumentViewerScreen(
    url: String,
    title: String,
    onBack: () -> Unit,
    onOpenExternally: (String) -> Unit,
) {
    LiquidGlassLegibilityScope(LiquidGlassLegibility.Adaptive) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!isTrustedInAppDocumentUrl(url)) {
                DocumentViewerErrorView(
                    title = title,
                    description = stringResource(Res.string.ui_document_viewer_untrusted_url),
                    onBack = onBack,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                InAppDocumentViewer(
                    url = url.trim(),
                    title = title,
                    onBack = onBack,
                    onOpenExternally = onOpenExternally,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
