package app.dailyencouragement

/** Values needed by the native app and widget as well as Android. */
object CatalogRules {
    val defaultSourceId: String get() = Source.default.id
    val sourceIds: List<String> = Source.entries.map { it.id }
    val minimumTextSize: Int get() = PassageTextSize.MIN
    val maximumTextSize: Int get() = PassageTextSize.MAX

    val printSources = listOf(
        "Daily Wisdom: From the Writings of Nichiren Daishonin\n(ISBN 978-0-915678-92-1)",
        "Buddhism Day by Day: Wisdom for Modern Life by Daisaku Ikeda\n(ISBN 978-0-9723267-5-9)",
        "For Today & Tomorrow: Daily Encouragement by Daisaku Ikeda\n(ISBN 978-0-915678-63-1)",
    )

    fun sourceLabel(id: String): String = Source.fromId(id)?.label.orEmpty()

    fun preferredPalette(active: String?, light: String?, dark: String?, systemDark: Boolean): String =
        ThemeSelection.fromPreferences(active, light, dark).palette(systemDark).name

    fun excerptYear(month: Int, day: Int, preferredYear: Int): Int {
        if (month != 2 || day != 29) return preferredYear
        return generateSequence(preferredYear) { it + 1 }.first {
            it % 4 == 0 && (it % 100 != 0 || it % 400 == 0)
        }
    }
}

fun citationLabel(page: Int): String = "WND p. $page"

fun citationUrl(writingId: Int, page: Int): String? =
    if (writingId > 0 && page > 0) "https://www.nichirenlibrary.org/en/wnd-1/Content/$writingId#p$page"
    else null

data class SnippetPart(val text: String, val highlighted: Boolean)

fun snippetParts(text: String): List<SnippetPart> = buildList {
    var highlighted = false
    var start = 0
    text.forEachIndexed { index, character ->
        if (character == '\u0001' || character == '\u0002') {
            if (index > start) add(SnippetPart(text.substring(start, index), highlighted))
            highlighted = character == '\u0001'
            start = index + 1
        }
    }
    if (start < text.length) add(SnippetPart(text.substring(start), highlighted))
}

data class CatalogEntry(
    val id: Long,
    val source: String,
    val month: Int,
    val day: Int,
    val body: String,
    val page: Int,
    val events: String?,
    val writingId: Int,
    val writingTitle: String?,
    val writingContext: String?,
) {
    val citationLabel: String? get() = if (page > 0) citationLabel(page) else null
    val citationUrl: String? get() = citationUrl(writingId, page)
}

data class CatalogSearchHit(val id: Long, val source: String, val month: Int, val day: Int, val excerpt: String)
