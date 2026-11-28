package com.anto426.uniapp.ui.document

import com.anto426.docengine.OutlineEntry
import com.anto426.uniapp.ui.document.viewer.DOCUMENT_DOUBLE_TAP_ZOOM
import com.anto426.uniapp.ui.document.viewer.DOCUMENT_MIN_ZOOM
import com.anto426.uniapp.ui.document.viewer.computeNextDoubleTapZoom
import com.anto426.uniapp.ui.document.viewer.extractDispositionFilename
import com.anto426.uniapp.ui.document.viewer.flattenOutline
import com.anto426.uniapp.ui.document.viewer.formatDocumentFileSize
import com.anto426.uniapp.ui.document.viewer.hasSupportedDocumentExtension
import com.anto426.uniapp.ui.document.viewer.looksLikeHtmlPayload
import com.anto426.uniapp.ui.document.viewer.resolveZoomBucket
import com.anto426.uniapp.ui.document.viewer.sanitizeShareFileName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DocumentViewerModelsTest {

    @Test
    fun trustedUrlAllowsOnlyUnimolHostsOverHttpOrHttps() {
        assertTrue(isTrustedInAppDocumentUrl("https://www3.unimol.it/regolamento.pdf"))
        assertTrue(isTrustedInAppDocumentUrl("https://unimol.it/bando.pdf"))
        assertTrue(isTrustedInAppDocumentUrl("http://app.unimol.it/api/v1/tasse/quietanza.pdf"))
        assertFalse(isTrustedInAppDocumentUrl("https://evil-unimol.it/doc.pdf"))
        assertFalse(isTrustedInAppDocumentUrl("https://unimol.it.attacker.com/doc.pdf"))
        assertFalse(isTrustedInAppDocumentUrl("javascript:alert(1)"))
        assertFalse(isTrustedInAppDocumentUrl("file:///etc/passwd"))
        assertFalse(isTrustedInAppDocumentUrl("   "))
    }

    @Test
    fun zoomBucketsQuantizeScaleCleanlyForBitmapCache() {
        assertEquals(100, resolveZoomBucket(1.0f))
        assertEquals(100, resolveZoomBucket(1.24f))
        assertEquals(150, resolveZoomBucket(1.25f))
        assertEquals(200, resolveZoomBucket(1.8f))
        assertEquals(250, resolveZoomBucket(2.5f))
    }

    @Test
    fun doubleTapZoomTogglesBetweenDefaultAndFocusedZoom() {
        assertEquals(DOCUMENT_DOUBLE_TAP_ZOOM, computeNextDoubleTapZoom(1.0f))
        assertEquals(DOCUMENT_MIN_ZOOM, computeNextDoubleTapZoom(2.2f))
        assertEquals(DOCUMENT_MIN_ZOOM, computeNextDoubleTapZoom(1.5f))
    }

    @Test
    fun fileSizeFormattingHandlesBytesKilobytesAndMegabytes() {
        assertEquals("0 B", formatDocumentFileSize(-10))
        assertEquals("512 B", formatDocumentFileSize(512))
        assertEquals("2 KB", formatDocumentFileSize(2048))
        assertEquals("1.5 MB", formatDocumentFileSize(1_572_864))
    }

    @Test
    fun flattenOutlinePreservesOrderDepthCapAndSkipsBlankEntries() {
        val tree = listOf(
            OutlineEntry(
                title = "  Capitolo 1 ",
                page = 0,
                children = listOf(
                    OutlineEntry(title = "Sezione 1.1", page = 2),
                    OutlineEntry(title = "   ", page = 3),
                    OutlineEntry(title = "Senza pagina", page = null),
                ),
            ),
            OutlineEntry(title = "Capitolo 2", page = 5),
        )
        val flat = flattenOutline(tree)
        assertEquals(3, flat.size)
        assertEquals("Capitolo 1", flat[0].title)
        assertEquals(0, flat[0].depth)
        assertEquals("Sezione 1.1", flat[1].title)
        assertEquals(1, flat[1].depth)
        assertEquals(2, flat[1].page)
        assertEquals("Capitolo 2", flat[2].title)
        assertEquals(5, flat[2].page)
    }

    @Test
    fun dispositionFilenameAndExtensionsAndHtmlSniffingWorkReliably() {
        assertEquals(
            "regolamento_2026.pdf",
            extractDispositionFilename("""attachment; filename="regolamento_2026.pdf""""),
        )
        assertEquals(
            "bando.docx",
            extractDispositionFilename("inline; filename*=UTF-8''bando.docx"),
        )
        assertNull(extractDispositionFilename("inline"))

        assertTrue(hasSupportedDocumentExtension("piano_studi.PDF?v=2"))
        assertTrue(hasSupportedDocumentExtension("modulo.docx#top"))
        assertFalse(hasSupportedDocumentExtension("pagina.html"))

        assertTrue(looksLikeHtmlPayload("  <!DOCTYPE html><html><body>hi</body></html>".encodeToByteArray()))
        assertFalse(looksLikeHtmlPayload("%PDF-1.7\n...".encodeToByteArray()))
        assertFalse(looksLikeHtmlPayload(ByteArray(0)))
    }

    @Test
    fun sanitizeShareFileNameStripsUnsafeCharactersAndFallsBack() {
        assertEquals("Bando_2026_UniMol", sanitizeShareFileName("Bando 2026/UniMol?.pdf"))
        assertEquals("documento_unimol", sanitizeShareFileName("///"))
    }
}
