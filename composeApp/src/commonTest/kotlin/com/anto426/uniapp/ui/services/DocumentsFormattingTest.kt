package com.anto426.uniapp.ui.services

import com.anto426.uniapp.data.contract.NewsContentFormatter
import com.anto426.uniapp.ui.components.items.formatCompactNewsDate
import com.anto426.uniapp.ui.components.items.parseNewsDateParts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DocumentsFormattingTest {
    @Test
    fun formatDocumentTitleCleansFilenamesAndAllCapsWhilePreservingAcronyms() {
        assertEquals(
            "Regolamento didattico del corso LM-18 UNIMOL",
            formatDocumentTitle("REGOLAMENTO_DIDATTICO_DEL_CORSO_LM-18_UNIMOL.pdf"),
        )
        assertEquals(
            "Guida allo studente CFU e ISEE",
            formatDocumentTitle("  GUIDA ALLO STUDENTE CFU E ISEE  "),
        )
        assertEquals(
            "Calendario accademico 2025/2026",
            formatDocumentTitle("calendario accademico 2025/2026"),
        )
        assertEquals(
            "DR Approvazione Graduatoria Traineeship 2026",
            formatDocumentTitle("DR ApprovazioneGraduatoriaTraineeship2026.pdf"),
        )
        assertEquals(
            "Modulo Accettazione Rinuncia Traineeship 2026 2027",
            formatDocumentTitle("Modulo Accettazione Rinuncia Traineeship2026 2027"),
        )
    }

    @Test
    fun formatDocumentDateFormatsIsoDatesInItalianOrder() {
        assertEquals("14/10/2025", formatDocumentDate("2025-10-14"))
        assertEquals("05/03/2026", formatDocumentDate("2026-03-05T09:30:00Z"))
        assertEquals(null, formatDocumentDate("   "))
    }

    @Test
    fun resolveDocumentFormatTagNormalizesExplicitAndUrlFormats() {
        assertEquals("PDF", resolveDocumentFormatTag("pdf", null))
        assertEquals("PDF", resolveDocumentFormatTag(null, "https://www.unimol.it/files/bando_2026.pdf"))
        assertEquals("DOC", resolveDocumentFormatTag("docx", null))
        assertEquals("XLS", resolveDocumentFormatTag(null, "https://unimol.it/orari.xlsx"))
        assertEquals("WEB", resolveDocumentFormatTag(null, "https://www.unimol.it/didattica/regolamenti"))
    }

    @Test
    fun parseNewsDatePartsHandlesIsoAndItalianDates() {
        val iso = assertNotNull(parseNewsDateParts("2026-11-28T14:30:00Z"))
        assertEquals("28", iso.day)
        assertEquals("NOV", iso.monthShort)
        assertEquals("14:30", iso.time)

        val italian = assertNotNull(parseNewsDateParts("5/3/2026"))
        assertEquals("05", italian.day)
        assertEquals("MAR", italian.monthShort)
        assertNull(italian.time)
        assertEquals("05/03/2026", formatCompactNewsDate("5/3/2026", includeTime = false))

        assertNull(parseNewsDateParts("Avviso ufficiale"))
    }

    @Test
    fun newsTitleFormatterStripsLeadingNoiseAndNormalizesAllCaps() {
        assertEquals(
            "Bando di selezione per borse ISEE UNIMOL",
            NewsContentFormatter.formatTitle("[AVVISO] 28/11/2026 - BANDO DI SELEZIONE PER BORSE ISEE UNIMOL"),
        )
        assertEquals(
            "Sospensione attività didattiche corso LM-18",
            NewsContentFormatter.formatTitle("AVVISO: SOSPENSIONE ATTIVITÀ DIDATTICHE CORSO LM-18 -"),
        )
    }
}
