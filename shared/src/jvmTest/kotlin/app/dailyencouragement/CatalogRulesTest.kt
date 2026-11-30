package app.dailyencouragement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CatalogRulesTest {
    @Test fun platformReadersResolveTheSameSourcesAndLeapDates() {
        assertEquals("dailywisdom", CatalogRules.defaultSourceId)
        assertEquals("For Today and Tomorrow", CatalogRules.sourceLabel("ftt"))
        assertEquals(2104, CatalogRules.excerptYear(2, 29, 2100))
        assertEquals(2000, CatalogRules.excerptYear(2, 29, 2000))
        assertEquals(2100, CatalogRules.excerptYear(3, 1, 2100))
        assertEquals("Cobalt", CatalogRules.preferredPalette("System", "Sage", "Cobalt", true))
    }

    @Test fun bothReadersUseTheSameCitationAndSearchMarkers() {
        assertEquals("WND p. 1079", citationLabel(1079))
        assertEquals("https://www.nichirenlibrary.org/en/wnd-1/Content/155#p1079", citationUrl(155, 1079))
        assertNull(citationUrl(0, 1079))
        assertEquals(
            listOf(SnippetPart("Use ", false), SnippetPart("faith", true), SnippetPart(".", false)),
            snippetParts("Use \u0001faith\u0002."),
        )
        assertEquals("\"café*\" \"信心*\"", keywordQuery("Café 信心"))
    }
}
