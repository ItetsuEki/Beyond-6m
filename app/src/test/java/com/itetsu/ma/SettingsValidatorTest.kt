package com.itetsu.ma

import com.itetsu.ma.core.model.*
import com.itetsu.ma.data.MaJson
import org.junit.Assert.*
import org.junit.Test

class SettingsValidatorTest {
    @Test fun durationBounds() {
        assertEquals(10, SettingsValidator.duration(9))
        assertEquals(3600, SettingsValidator.duration(3601))
    }
    @Test fun intervalBounds() {
        assertEquals(60, SettingsValidator.interval(59))
        assertEquals(18000, SettingsValidator.interval(18001))
    }
    @Test fun intervalMustLeaveTenSeconds() {
        val plan = Schedule(intervalSec = 300, durationSec = 301)
        assertFalse(SettingsValidator.isValid(plan))
        assertEquals(311, SettingsValidator.schedule(plan).intervalSec)
    }
    @Test fun oneMinuteIntervalSupportsShortBreaks() {
        for (seconds in listOf(10, 20, 50)) {
            val plan = Schedule(intervalSec = 60, durationSec = seconds)
            assertTrue(SettingsValidator.isValid(plan))
            assertEquals(plan, SettingsValidator.schedule(plan))
        }
        val tooLong = Schedule(intervalSec = 60, durationSec = 51)
        assertFalse(SettingsValidator.isValid(tooLong))
        assertEquals(61, SettingsValidator.schedule(tooLong).intervalSec)
    }
    @Test fun invalidValuesUseDefaults() {
        val settings = MaJson.decodeFromString<MaSettings>(
            """{"theme":"unknown","locale":"xx","startSound":"invalid","endSound":"invalid"}""",
        )
        assertEquals(MaSettings(), SettingsValidator.validate(settings))
    }
}
