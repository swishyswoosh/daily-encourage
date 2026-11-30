package app.dailyencouragement

import java.time.LocalDate
import java.time.Year

enum class Source(val id: String, val label: String) {
    Wisdom("dailywisdom", "Daily Wisdom"),
    Buddhism("dailybuddhism", "Daily Buddhism"),
    Tomorrow("ftt", "For Today and Tomorrow");

    companion object {
        val default = Wisdom

        fun fromId(id: String?): Source? = entries.firstOrNull { it.id == id }
    }
}

enum class EncouragementTheme(val label: String, val isDark: Boolean = false) {
    System("Follow system"), Paper("Paper"), Sage("Sage"), Ink("Ink", true), Cobalt("Cobalt", true)
}

data class ThemeSelection(
    val active: EncouragementTheme,
    val light: EncouragementTheme,
    val dark: EncouragementTheme,
) {
    fun palette(systemDark: Boolean): EncouragementTheme = when {
        active != EncouragementTheme.System -> active
        systemDark -> dark
        else -> light
    }

    fun withTheme(theme: EncouragementTheme): ThemeSelection = when {
        theme == EncouragementTheme.System -> copy(active = theme)
        theme.isDark -> copy(active = theme, dark = theme)
        else -> copy(active = theme, light = theme)
    }

    companion object {
        fun fromPreferences(active: String?, light: String?, dark: String?): ThemeSelection {
            val selection = EncouragementTheme.entries.firstOrNull { it.name == active } ?: EncouragementTheme.System
            val lightPalette = EncouragementTheme.entries.firstOrNull {
                it.name == light && it != EncouragementTheme.System && !it.isDark
            } ?: EncouragementTheme.Paper
            val darkPalette = EncouragementTheme.entries.firstOrNull { it.name == dark && it.isDark }
                ?: EncouragementTheme.Ink
            return ThemeSelection(selection, lightPalette, darkPalette).withTheme(selection)
        }
    }
}

@JvmInline
value class PassageTextSize private constructor(val fontSize: Int) {
    fun adjustBy(step: Int): PassageTextSize =
        PassageTextSize(fontSize + step.coerceIn(MIN - fontSize, MAX - fontSize))

    companion object {
        const val MIN = 12
        const val MAX = 40

        fun of(size: Int): PassageTextSize = PassageTextSize(size.coerceIn(MIN, MAX))

        fun fromPreference(value: String?): PassageTextSize? {
            val size = when (value) {
                "Small" -> 19
                "Standard" -> 23
                "Large" -> 27
                "ExtraLarge" -> 32
                else -> value?.toIntOrNull() ?: return null
            }
            return of(size)
        }
    }
}

fun fitPassageTextSize(fits: (PassageTextSize) -> Boolean): PassageTextSize {
    var low = PassageTextSize.MIN
    var high = PassageTextSize.MAX
    while (low < high) {
        val middle = (low + high + 1) / 2
        if (fits(PassageTextSize.of(middle))) {
            low = middle
        } else {
            high = middle - 1
        }
    }
    return PassageTextSize.of(low)
}

fun widgetSource(pinned: Source?, default: Source): Source = pinned ?: default

fun dateForExcerpt(month: Int, day: Int, year: Int): LocalDate {
    val validYear = if (month == 2 && day == 29) {
        generateSequence(year) { it + 1 }.first { Year.isLeap(it.toLong()) }
    } else {
        year
    }
    return LocalDate.of(validYear, month, day)
}

private val keyword = Regex("[\\p{L}\\p{N}\\p{M}]+")

fun keywordQuery(input: String): String = keyword.findAll(input.take(512))
    .take(20)
    .joinToString(" ") { "\"" + it.value.lowercase() + "*\"" }
