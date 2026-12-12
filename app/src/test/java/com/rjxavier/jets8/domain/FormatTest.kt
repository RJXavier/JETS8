package com.rjxavier.jets8.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class FormatTest {
    @Test fun cleanRoundsAndStripsZeros() {
        assertEquals("100", 100.0.clean())
        assertEquals("2.5", 2.50.clean())
        assertEquals("1.23", 1.2345.clean(2))
        assertEquals("0", (-0.0001).clean(2))
        assertEquals("-", Double.NaN.clean())
    }

    @Test fun compactAndSigned() {
        assertEquals("9999", compact(9999.0))
        assertEquals("12.3k", compact(12_345.0))
        assertEquals("+2.5", signed(2.5))
        assertEquals("−2.5", signed(-2.5))
        assertEquals("±0", signed(0.0))
    }

    @Test fun durationsRoundTrip() {
        assertEquals("1:05", fmtDuration(65))
        assertEquals("1:01:01", fmtDuration(3661))
        assertEquals("00:01:05", fmtHms(65))
        assertEquals(3661, parseHms("01:01:01"))
        assertEquals(65, parseHms("1:05"))
        assertEquals(42, parseHms("42"))
        assertEquals(0, parseHms(""))
    }

    @Test fun unitsConvertBothWays() {
        val u = Units(imperial = true)
        assertEquals(220.462, u.w(100.0), 1e-3)
        assertEquals(100.0, u.toKg(u.w(100.0)), 1e-9)
        assertEquals(5.0, u.toKm(u.d(5.0)), 1e-9)
        assertEquals(100.0, Units(imperial = false).w(100.0), 1e-9)
    }

    @Test fun weekStartIsMonday() {
        val sunday = LocalDate.of(2026, 11, 29).toEpochDay()
        assertEquals(LocalDate.of(2026, 11, 23).toEpochDay(), weekStart(sunday))
        val monday = LocalDate.of(2026, 11, 23).toEpochDay()
        assertEquals(monday, weekStart(monday))
    }

    @Test fun unitsCanBeMixed() {
        val u = Units(lb = false, mi = true, inch = false)
        assertEquals(100.0, u.w(100.0), 1e-9)
        assertEquals("kg", u.wUnit)
        assertEquals(6.21371192, u.d(10.0), 1e-6)
        assertEquals("mph", u.sUnit)
        assertEquals("km/h", Units(true, false, true).sUnit)
    }

    @Test fun customStepClampsAndRounds() {
        assertEquals(0.75, customStep(0.75), 0.0)
        assertEquals(1.13, customStep(1.125), 0.0)
        assertEquals(STEP_MIN, customStep(0.0), 0.0)
        assertEquals(STEP_MAX, customStep(80.0), 0.0)
    }
}
