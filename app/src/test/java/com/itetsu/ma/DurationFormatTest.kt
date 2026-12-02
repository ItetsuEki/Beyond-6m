package com.itetsu.ma

import com.itetsu.ma.core.format.DurationFormat
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class DurationFormatTest {
    @Test fun sixLocalesFormatWholeSeconds() {
        for (language in listOf("en", "zh-Hans", "fr", "es", "ru", "ar")) {
            val locale = Locale.forLanguageTag(language)
            for ((seconds, expected) in listOf(10 to "00:10", 90 to "01:30", 3600 to "60:00")) {
                val formatted = DurationFormat.countdown(seconds, locale)
                assertEquals(expected, formatted.map { if (it.isDigit()) it.digitToInt().digitToChar() else it }.joinToString(""))
            }
        }
    }
}
