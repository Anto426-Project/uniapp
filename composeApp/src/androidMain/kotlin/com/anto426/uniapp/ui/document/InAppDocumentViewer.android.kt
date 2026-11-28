package com.anto426.uniapp.ui.document

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.anto426.docengine.DocumentEngine
import com.anto426.docengine.DocumentSession
import com.anto426.docengine.NeedsPasswordException
import com.anto426.docengine.UnsupportedFormatException
import com.anto426.docengine.WrongPasswordException
import com.anto426.uniapp.feedback.runtime.LocalAppToastSink
import com.anto426.uniapp.feedback.runtime.error
import com.anto426.uniapp.ui.document.viewer.AndroidDocumentReader
import com.anto426.uniapp.ui.document.viewer.AndroidWebFallbackScreen
import com.anto426.uniapp.ui.document.viewer.DOCUMENT_MAX_BYTES
import com.anto426.uniapp.ui.document.viewer.DOCUMENT_MAX_REDIRECTS
import com.anto426.uniapp.ui.document.viewer.DocumentViewerErrorView
import com.anto426.uniapp.ui.document.viewer.DocumentViewerLoadingView
import com.anto426.uniapp.ui.document.viewer.DocumentViewerPasswordView
import com.anto426.uniapp.ui.document.viewer.extractDispositionFilename
import com.anto426.uniapp.ui.document.viewer.hasSupportedDocumentExtension
import com.anto426.uniapp.ui.document.viewer.looksLikeHtmlPayload
import com.anto426.uniapp.ui.document.viewer.sanitizeShareFileName
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

private sealed interface AndroidDocumentState {
    data class Loading(val progress: Float?) : AndroidDocumentState
    data class Ready(val entry: CachedDocumentEntry) : AndroidDocumentState
    data class PasswordRequired(
        val rawBytes: ByteArray,
        val hint: String?,
        val resolvedUrl: String,
        val suggestedName: String,
        val wrongPassword: Boolean,
    ) : AndroidDocumentState

    data class WebPage(val resolvedUrl: String) : AndroidDocumentState
    data class Error(val message: String?) : AndroidDocumentState
}

@Composable
internal actual fun InAppDocumentViewer(
    url: String,
    title: String,
    onBack: () -> Unit,
    onOpenExternally: (String) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val toastSink = LocalAppToastSink.current
    val scope = rememberCoroutineScope()
    InMemoryDocumentCache.ensureRegistered(context)

    var reloadKey by remember { mutableIntStateOf(0) }
    var state by remember(url, reloadKey) {
        val cached = if (reloadKey == 0) InMemoryDocumentCache.get(url) else null
        mutableStateOf<AndroidDocumentState>(
            if (cached != null) AndroidDocumentState.Ready(cached) else AndroidDocumentState.Loading(null),
        )
    }

    LaunchedEffect(url, reloadKey) {
        if (reloadKey == 0) {
            val cached = InMemoryDocumentCache.get(url)
            if (cached != null) {
                state = AndroidDocumentState.Ready(cached)
                return@LaunchedEffect
            }
        } else {
            InMemoryDocumentCache.remove(url)
        }
        state = AndroidDocumentState.Loading(progress = null)
        state = try {
            loadDocumentOnAndroid(
                cacheKey = url,
                initialUrl = url,
                fallbackTitle = title,
                onProgress = { ratio ->
                    if (state is AndroidDocumentState.Loading) {
                        state = AndroidDocumentState.Loading(progress = ratio)
                    }
                },
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            AndroidDocumentState.Error(failure.message)
        }
    }

    DisposableEffect(url) {
        InMemoryDocumentCache.markActive(url)
        onDispose { InMemoryDocumentCache.markActive(null) }
    }

    when (val current = state) {
        is AndroidDocumentState.Loading -> {
            DocumentViewerLoadingView(
                title = title,
                progress = current.progress,
                onBack = onBack,
                modifier = modifier,
            )
        }

        is AndroidDocumentState.Ready -> {
            val entry = current.entry
            val displayTitle = remember(title, entry) {
                title.ifBlank {
                    entry.session.metadata.title?.trim()?.takeIf(String::isNotBlank)
                        ?: entry.suggestedName
                }
            }
            AndroidDocumentReader(
                entry = entry,
                displayTitle = displayTitle,
                onBack = onBack,
                onSharePdf = {
                    val shared = shareSessionAsPdf(context, entry.session, entry.suggestedName)
                    if (!shared) {
                        toastSink.error(Res.string.ui_document_viewer_share_error)
                    }
                },
                onOpenExternally = { onOpenExternally(entry.resolvedUrl) },
                onOpenLinkUrl = onOpenExternally,
                modifier = modifier,
            )
        }

        is AndroidDocumentState.PasswordRequired -> {
            DocumentViewerPasswordView(
                title = title.ifBlank { current.suggestedName },
                wrongPassword = current.wrongPassword,
                onBack = onBack,
                onUnlock = { enteredPassword ->
                    scope.launch {
                        state = AndroidDocumentState.Loading(progress = null)
                        state = withContext(Dispatchers.Default) {
                            try {
                                val session = DocumentEngine.open(
                                    bytes = current.rawBytes,
                                    hint = current.hint,
                                    password = enteredPassword,
                                )
                                val cachedEntry = InMemoryDocumentCache.put(
                                    cacheKey = url,
                                    session = session,
                                    resolvedUrl = current.resolvedUrl,
                                    suggestedName = current.suggestedName,
                                )
                                AndroidDocumentState.Ready(cachedEntry)
                            } catch (_: WrongPasswordException) {
                                current.copy(wrongPassword = true)
                            } catch (_: NeedsPasswordException) {
                                current.copy(wrongPassword = true)
                            } catch (failure: Throwable) {
                                AndroidDocumentState.Error(failure.message)
                            }
                        }
                    }
                },
                onOpenExternally = { onOpenExternally(current.resolvedUrl) },
                modifier = modifier,
            )
        }

        is AndroidDocumentState.WebPage -> {
            AndroidWebFallbackScreen(
                url = current.resolvedUrl,
                title = title,
                onBack = onBack,
                onOpenExternally = onOpenExternally,
                modifier = modifier,
            )
        }

        is AndroidDocumentState.Error -> {
            DocumentViewerErrorView(
                title = title,
                description = current.message?.takeIf(String::isNotBlank)
                    ?: stringResource(Res.string.ui_document_viewer_error),
                onBack = onBack,
                onRetry = { reloadKey++ },
                onOpenExternally = { onOpenExternally(url) },
                modifier = modifier,
            )
        }
    }
}

private suspend fun loadDocumentOnAndroid(
    cacheKey: String,
    initialUrl: String,
    fallbackTitle: String,
    onProgress: (Float?) -> Unit,
): AndroidDocumentState = withContext(Dispatchers.IO) {
    var currentUrl = initialUrl
    var connection: HttpURLConnection? = null
    try {
        var redirects = 0
        while (true) {
            if (!isTrustedInAppDocumentUrl(currentUrl)) {
                return@withContext AndroidDocumentState.Error(null)
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = "GET"
            }
            connection = conn
            val code = conn.responseCode
            if (code in 300..399 && redirects < DOCUMENT_MAX_REDIRECTS) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) break
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
                continue
            }
            if (code !in 200..299) {
                return@withContext AndroidDocumentState.WebPage(currentUrl)
            }

            val contentType = conn.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
            val disposition = conn.getHeaderField("Content-Disposition").orEmpty()
            val dispositionName = extractDispositionFilename(disposition)
            val urlFilename = currentUrl.substringBefore('?').substringBefore('#').substringAfterLast('/')
            val effectiveName = dispositionName ?: urlFilename.ifBlank { fallbackTitle }
            val isAttachment = disposition.lowercase().contains("attachment")
            val hasDocumentExt = hasSupportedDocumentExtension(effectiveName)

            if (contentType == "text/html" && !isAttachment && !hasDocumentExt) {
                conn.disconnect()
                return@withContext AndroidDocumentState.WebPage(currentUrl)
            }

            val expectedLength = conn.contentLengthLong.takeIf { it in 1..DOCUMENT_MAX_BYTES.toLong() }
            val bufferOut = ByteArrayOutputStream()
            conn.inputStream.use { input ->
                val chunk = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > DOCUMENT_MAX_BYTES) {
                        return@withContext AndroidDocumentState.Error(null)
                    }
                    bufferOut.write(chunk, 0, read)
                    if (expectedLength != null) {
                        onProgress((total.toFloat() / expectedLength.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }

            val bytes = bufferOut.toByteArray()
            if (bytes.isEmpty() || (!hasDocumentExt && looksLikeHtmlPayload(bytes))) {
                return@withContext AndroidDocumentState.WebPage(currentUrl)
            }

            val hint = dispositionName
                ?: urlFilename.takeIf { it.contains('.') }
                ?: contentType.takeIf(String::isNotBlank)

            return@withContext try {
                val session = DocumentEngine.open(bytes = bytes, hint = hint)
                val cachedEntry = InMemoryDocumentCache.put(
                    cacheKey = cacheKey,
                    session = session,
                    resolvedUrl = currentUrl,
                    suggestedName = effectiveName.ifBlank { "documento_unimol.pdf" },
                )
                AndroidDocumentState.Ready(cachedEntry)
            } catch (_: NeedsPasswordException) {
                AndroidDocumentState.PasswordRequired(
                    rawBytes = bytes,
                    hint = hint,
                    resolvedUrl = currentUrl,
                    suggestedName = effectiveName.ifBlank { "documento_unimol.pdf" },
                    wrongPassword = false,
                )
            } catch (_: UnsupportedFormatException) {
                AndroidDocumentState.WebPage(currentUrl)
            }
        }
        AndroidDocumentState.WebPage(currentUrl)
    } finally {
        connection?.disconnect()
    }
}

private suspend fun shareSessionAsPdf(
    context: Context,
    session: DocumentSession,
    suggestedName: String,
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val pdfBytes = session.exportPdf()
        val safeBase = sanitizeShareFileName(suggestedName)
        val shareDir = File(context.cacheDir, "shared_docs").apply { mkdirs() }
        val outFile = File(shareDir, "$safeBase.pdf")
        outFile.writeBytes(pdfBytes)
        val authority = "${context.packageName}.docviewer.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, outFile)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(sendIntent, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        withContext(Dispatchers.Main) {
            context.startActivity(chooser)
        }
        true
    }.getOrDefault(false)
}
