package app.dailyencouragement

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExcerptLogicTest {
    @Test fun themeSelectionRemembersAPaletteForEachMode() {
        val selection = ThemeSelection.fromPreferences(null, null, null)
            .withTheme(EncouragementTheme.Sage)
            .withTheme(EncouragementTheme.Cobalt)
        assertEquals(EncouragementTheme.Sage, selection.light)
        assertEquals(EncouragementTheme.Cobalt, selection.dark)
        assertEquals(EncouragementTheme.Cobalt, selection.palette(systemDark = false))
        val automatic = selection.withTheme(EncouragementTheme.System)
        assertEquals(EncouragementTheme.Sage, automatic.palette(systemDark = false))
        assertEquals(EncouragementTheme.Cobalt, automatic.palette(systemDark = true))
    }

    @Test fun existingSageAndInkPreferencesSurviveTheThemeUpdate() {
        val sage = ThemeSelection.fromPreferences("Sage", null, null)
        assertEquals(EncouragementTheme.Sage, sage.palette(systemDark = true))
        assertEquals(EncouragementTheme.Sage, sage.light)
        assertEquals(EncouragementTheme.Ink, sage.dark)
        val ink = ThemeSelection.fromPreferences("Ink", null, null)
        assertEquals(EncouragementTheme.Ink, ink.palette(systemDark = false))
        assertEquals(EncouragementTheme.Paper, ink.light)
    }

    @Test fun recurringDateResolvesToNextLeapYearWhenNecessary() {
        assertEquals(LocalDate.of(2028, 2, 29), dateForExcerpt(2, 29, 2026))
        assertEquals(LocalDate.of(2026, 12, 31), dateForExcerpt(12, 31, 2026))
    }

    @Test fun queryTreatsFtsOperatorsAsTextAndHandlesPunctuation() {
        assertEquals("\"compassion*\" \"or*\" \"peace*\"", keywordQuery("compassion OR (peace*)"))
        assertEquals("", keywordQuery(" ; * "))
    }

    @Test fun automaticIsTheDefaultAndSavedManualSizesStillRestore() {
        assertNull(PassageTextSize.fromPreference(null))
        assertNull(PassageTextSize.fromPreference("unknown"))
        val sizes = mapOf("Small" to 19, "Standard" to 23, "Large" to 27,
            "ExtraLarge" to 32, "24" to 24)
        sizes.forEach { (stored, expected) ->
            assertEquals(expected, PassageTextSize.fromPreference(stored)?.fontSize)
        }
    }

    @Test fun passageSizeStepsByOneAndClampsAtBothEnds() {
        val standard = PassageTextSize.of(23)
        assertEquals(24, standard.adjustBy(1).fontSize)
        assertEquals(22, standard.adjustBy(-1).fontSize)
        assertEquals(12, PassageTextSize.of(12).adjustBy(-1).fontSize)
        assertEquals(40, PassageTextSize.of(40).adjustBy(1).fontSize)
    }

    @Test fun fitUsesTheLargestSizeThatFitsWithATwelvePointFloor() {
        assertEquals(29, fitPassageTextSize { it.fontSize <= 29 }.fontSize)
        assertEquals(12, fitPassageTextSize { false }.fontSize)
        assertEquals(40, fitPassageTextSize { true }.fontSize)
    }

    @Test fun dailyWisdomIsTheDefaultAndFirstCollection() {
        assertEquals(Source.Wisdom, Source.default)
        assertEquals(listOf(Source.Wisdom, Source.Buddhism, Source.Tomorrow), Source.entries.toList())
    }

    @Test fun followDefaultAndPinnedSourcesAreIndependent() {
        assertEquals(Source.Wisdom, widgetSource(null, Source.Wisdom))
        assertEquals(Source.Tomorrow, widgetSource(Source.Tomorrow, Source.Wisdom))
    }
}
