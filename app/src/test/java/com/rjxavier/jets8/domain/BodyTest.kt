package com.rjxavier.jets8.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BodyTest {
    @Test fun trendMovesTenPercentTowardsEachReading() {
        val t = trendWeight(listOf(1L to 80.0, 2L to 90.0, 3L to 90.0))
        assertEquals(80.0, t[0].second, 1e-9)
        assertEquals(81.0, t[1].second, 1e-9)
        assertEquals(81.9, t[2].second, 1e-9)
    }

    @Test fun goalDateOnlyWhenHeadingTowardsIt() {
        assertEquals(70L, daysToGoal(80.0, 76.0, -0.4))
        assertNull(daysToGoal(80.0, 76.0, 0.3)) // moving away
        assertNull(daysToGoal(80.0, 76.0, 0.0))
        assertEquals(0L, daysToGoal(76.02, 76.0, -0.4))
    }

    @Test fun bmiIsHeightCorrected() {
        assertEquals(24.97, classicBmi(80.0, 179.0)!!, 0.01)
        assertEquals(24.26, bmi(80.0, 179.0)!!, 0.01) // tall: below classic
        assertEquals(27.30, bmi(68.0, 160.0)!!, 0.01) // short: above classic (26.56)
        assertEquals(classicBmi(70.0, 170.0)!!, bmi(70.0, 170.0)!!, 0.1) // the two agree near 1.70 m
        assertNull(bmi(80.0, 0.0)) // no height set
        assertEquals("HEALTHY", bmiCategory(24.99))
        assertEquals("OVERWEIGHT", bmiCategory(25.0))
    }

    @Test fun healthyRangeGivesBmi18point5To25() {
        val (lo, hi) = healthyRange(179.0)
        assertEquals(18.5, bmi(lo, 179.0)!!, 1e-9)
        assertEquals(25.0, bmi(hi, 179.0)!!, 1e-9)
    }
}
