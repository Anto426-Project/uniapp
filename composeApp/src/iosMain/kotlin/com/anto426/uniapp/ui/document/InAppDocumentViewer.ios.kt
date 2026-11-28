package com.anto426.uniapp.ui.document

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.uniapp.ui.document.viewer.DocumentViewerFloatingHeader
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import org.jetbrains.compose.resources.stringResource
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import uniapp.composeapp.generated.resources.*

@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun InAppDocumentViewer(
    url: String,
    title: String,
    onBack: () -> Unit,
    onOpenExternally: (String) -> Unit,
    modifier: Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        UIKitView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                val config = WKWebViewConfiguration()
                WKWebView(frame = CGRectZero.readValue(), configuration = config).apply {
                    NSURL.URLWithString(url)?.let { nsUrl ->
                        loadRequest(NSURLRequest.requestWithURL(nsUrl))
                    }
                }
            },
            update = { webView ->
                val current = webView.URL?.absoluteString
                if (current != url) {
                    NSURL.URLWithString(url)?.let { nsUrl ->
                        webView.loadRequest(NSURLRequest.requestWithURL(nsUrl))
                    }
                }
            },
        )

        DocumentViewerFloatingHeader(
            title = title,
            subtitle = stringResource(Res.string.nav_route_document_viewer_subtitle),
            onBack = onBack,
            trailingIcon = LiquidIcons.OpenInNew,
            trailingContentDescription = stringResource(Res.string.ui_document_viewer_open_external),
            onTrailingClick = { onOpenExternally(url) },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}
