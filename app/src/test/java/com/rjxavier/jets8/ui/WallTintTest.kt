package com.rjxavier.jets8.ui

import androidx.compose.ui.graphics.Color
import com.rjxavier.jets8.ui.components.Backdrop
import com.rjxavier.jets8.ui.components.Wall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallTintTest {
    private fun alphas(c: List<Color>) = c.map { Math.round(it.alpha * 100) }

    @Test fun everyBackgroundButStreetGetsAnInk() {
        for (b in Backdrop.entries) for (header in listOf(true, false)) for (night in listOf(true, false)) {
            val inks = Wall.tint(b, header, night)
            if (b == Backdrop.STREET) assertTrue(inks.isEmpty())
            else assertTrue("$b $header $night", inks.size in 1..2 && inks.all { it.alpha in 0.05f..0.6f })
        }
    }

    @Test fun headerIsStrongerThanPage() {
        for (b in Backdrop.entries.filter { it != Backdrop.STREET }) for (night in listOf(true, false)) {
            assertTrue("$b $night", Wall.tint(b, true, night)[0].alpha > Wall.tint(b, false, night)[0].alpha)
        }
    }

    @Test fun redBackgroundsStayLighterSoTodayReads() {
        assertEquals(listOf(55), alphas(Wall.tint(Backdrop.WASHI, header = true, night = false)))
        assertEquals(listOf(40), alphas(Wall.tint(Backdrop.KIKKO, header = true, night = false)))
    }

    @Test fun twoToneRisoPutsRedWideAndIndigoDeep() {
        val inks = Wall.tint(Backdrop.RISO, header = true, night = false)
        assertEquals(Color(0xFFE10600), inks[0].copy(alpha = 1f))
        assertEquals(Color(0xFF26305E), inks[1].copy(alpha = 1f))
    }

    @Test fun nightIsFainterThanDay() {
        assertEquals(listOf(9), alphas(Wall.tint(Backdrop.TONER, header = false, night = true)))
        assertEquals(listOf(20), alphas(Wall.tint(Backdrop.TONER, header = false, night = false)))
    }
}
