package com.anto426.uniapp.ui.document.viewer

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.anto426.liquidmonet.components.feedback.progressbar.LiquidLinearProgressIndicator
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.uniapp.ui.document.isTrustedInAppDocumentUrl
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

/**
 * Hardened in-app WebView fallback for trusted University of Molise HTML pages
 * or formats that cannot be rendered directly by [com.anto426.docengine.DocumentEngine].
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun AndroidWebFallbackScreen(
    url: String,
    title: String,
    onBack: () -> Unit,
    onOpenExternally: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var progress by remember { mutableIntStateOf(0) }
    val resolvedTitle = remember(title, url) {
        title.ifBlank { url.substringAfter("://").substringBefore('/') }
    }

    Column(modifier = modifier.fillMaxSize()) {
        DocumentViewerFloatingHeader(
            title = resolvedTitle,
            subtitle = stringResource(Res.string.nav_route_document_viewer_subtitle),
            onBack = onBack,
            trailingIcon = LiquidIcons.OpenInNew,
            trailingContentDescription = stringResource(Res.string.ui_document_viewer_open_external),
            onTrailingClick = { onOpenExternally(url) },
        )

        if (progress in 1..99) {
            LiquidLinearProgressIndicator(
                progress = progress / 100f,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .navigationBarsPadding(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val target = request?.url?.toString().orEmpty()
                            if (isTrustedInAppDocumentUrl(target)) {
                                return false
                            }
                            if (target.startsWith("https://", ignoreCase = true) ||
                                target.startsWith("http://", ignoreCase = true)
                            ) {
                                onOpenExternally(target)
                            }
                            return true
                        }
                    }
                    loadUrl(url)
                }
            },
            update = { webView ->
                if (webView.url != url) {
                    webView.loadUrl(url)
                }
            },
        )
    }
}
