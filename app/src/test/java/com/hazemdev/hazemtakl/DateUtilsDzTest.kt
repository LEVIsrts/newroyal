package com.hazemdev.hazemtakl

import com.hazemdev.hazemtakl.core.utils.DateUtilsDz
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DateUtilsDzTest {

    @Test
    fun `generateRolling3DayWindow returns 3 consecutive days by default`() {
        val anchor = LocalDate.of(2026, 11, 26) // Thursday
        val window = DateUtilsDz.generateRolling3DayWindow(
            anchorDate = anchor,
            excludeSaturday = false
        )
        assertEquals(listOf("2026-11-26", "2026-11-27", "2026-11-28"), window)
    }

    @Test
    fun `generateRolling3DayWindow skips Saturday when excludeSaturday is true`() {
        val anchor = LocalDate.of(2026, 11, 26) // Thursday -> Fri 27 -> skip Sat 28 -> Sun 29
        val window = DateUtilsDz.generateRolling3DayWindow(
            anchorDate = anchor,
            excludeSaturday = true
        )
        assertEquals(listOf("2026-11-26", "2026-11-27", "2026-11-29"), window)
    }

    @Test
    fun `calculateNextScheduledRunDate returns final reserved day by default`() {
        val next = DateUtilsDz.calculateNextScheduledRunDate(
            lastReservedDate = "2026-11-28",
            runOnFinalDay = true
        )
        assertEquals("2026-11-28", next)
    }

    @Test
    fun `isDateEligible rejects past dates and respects excludeSaturday`() {
        val anchor = LocalDate.of(2026, 11, 26)
        assertFalse(DateUtilsDz.isDateEligible("2026-11-25", anchorDate = anchor))
        assertTrue(DateUtilsDz.isDateEligible("2026-11-28", anchorDate = anchor, excludeSaturday = false))
        assertFalse(DateUtilsDz.isDateEligible("2026-11-28", anchorDate = anchor, excludeSaturday = true))
    }
}
