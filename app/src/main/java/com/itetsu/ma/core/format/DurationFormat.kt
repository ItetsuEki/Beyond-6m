package com.itetsu.ma.core.format

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import java.text.NumberFormat
import java.util.Locale

object DurationFormat {
    fun countdown(seconds: Int, locale: Locale): String {
        val remaining = seconds.coerceAtLeast(0)
        val digits = NumberFormat.getIntegerInstance(locale).apply {
            isGroupingUsed = false
            minimumIntegerDigits = 2
        }
        return digits.format(remaining / 60) + ":" + digits.format(remaining % 60)
    }

    fun localized(seconds: Int, locale: Locale): String {
        val duration = seconds.coerceAtLeast(0)
        val measures = buildList {
            if (duration >= 3600) add(Measure(duration / 3600, MeasureUnit.HOUR))
            if (duration % 3600 >= 60) add(Measure(duration % 3600 / 60, MeasureUnit.MINUTE))
            if (duration % 60 != 0 || isEmpty()) add(Measure(duration % 60, MeasureUnit.SECOND))
        }
        return MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.WIDE).formatMeasures(*measures.toTypedArray())
    }
}
