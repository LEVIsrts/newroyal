package com.hazemdev.hazemtakl

import com.hazemdev.hazemtakl.data.model.AccommodationStatus
import com.hazemdev.hazemtakl.data.model.BookingLocation
import com.hazemdev.hazemtakl.data.model.DefaultResidencesCatalog
import com.hazemdev.hazemtakl.data.model.SchedulerStateModel
import com.hazemdev.hazemtakl.ui.viewmodel.ReservationDashboardUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultResidencesCatalogTest {

    @Test
    fun `catalog contains Fesdis 4 with depotId 51 and has unique valid depotIds`() {
        val residences = DefaultResidencesCatalog.RESIDENCES
        assertTrue(residences.isNotEmpty())

        val fesdis4 = residences.firstOrNull { it.depotId == 51 }
        assertTrue(fesdis4 != null)
        assertEquals("الاقامة الجامعية فسديس 04", fesdis4?.name)
        assertEquals("RU FESDIS 04", fesdis4?.nameFr)
        assertEquals("05", fesdis4?.wilayaCode)
        assertTrue(fesdis4?.isResidence == true)
        assertTrue(fesdis4?.bookingEligibility == true)

        val uniqueIds = residences.map { it.depotId }.toSet()
        assertEquals(residences.size, uniqueIds.size)
        assertTrue(residences.all { it.isValid && it.isResidence })
    }

    @Test
    fun `mergeWith prioritizes live API data and deduplicates by depotId`() {
        val liveFesdis4 = BookingLocation(
            depotId = 51,
            name = "إقامة فسديس 04 (مباشر)",
            nameFr = "RU FESDIS 04 Live",
            wilayaCode = "05",
            isResidence = true,
            isApproved = true,
            bookingEligibility = true,
            source = "onou_api"
        )

        val merged = DefaultResidencesCatalog.mergeWith(
            liveLocations = listOf(liveFesdis4),
            wilayaFilter = "05"
        )

        val matches51 = merged.filter { it.depotId == 51 }
        assertEquals(1, matches51.size)
        assertEquals("إقامة فسديس 04 (مباشر)", matches51.first().name)
        assertTrue(matches51.first().isApproved)
        assertTrue(merged.any { it.depotId == 48 })
        assertTrue(merged.any { it.depotId == 53 })
        assertFalse(merged.any { it.wilayaCode == "06" })
    }

    @Test
    fun `dropdownLocations includes catalog for unspecified or resident and excludes for non-resident`() {
        val unspecifiedState = ReservationDashboardUiState(
            isLoading = false,
            schedulerState = SchedulerStateModel(
                wilayaCode = "05",
                accommodationStatus = AccommodationStatus.UNSPECIFIED
            ),
            availableLocations = emptyList()
        )
        assertTrue(unspecifiedState.dropdownLocations.any { it.depotId == 51 })

        val nonResidentState = ReservationDashboardUiState(
            isLoading = false,
            schedulerState = SchedulerStateModel(
                wilayaCode = "05",
                accommodationStatus = AccommodationStatus.NON_RESIDENT
            ),
            availableLocations = emptyList()
        )
        assertTrue(nonResidentState.dropdownLocations.isEmpty())
    }
}
