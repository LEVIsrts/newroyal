package com.hazemdev.hazemtakl.core.utils

import com.hazemdev.hazemtakl.core.constants.ApiConstants
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Timezone-aware date utilities anchored to Africa/Algiers (UTC+1).
 */
object DateUtilsDz {
    val algiersZone: ZoneId = ZoneId.of(ApiConstants.ALGERIA_TIMEZONE)
    private val isoDateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val isoOffsetFormatter: DateTimeFormatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME

    fun nowInAlgiers(): ZonedDateTime = ZonedDateTime.now(algiersZone)

    fun nowInAlgiersIso(): String = isoOffsetFormatter.format(nowInAlgiers())

    fun todayInAlgiers(): LocalDate = nowInAlgiers().toLocalDate()

    fun formatIsoDate(date: LocalDate): String = date.format(isoDateFormatter)

    fun parseIsoDate(isoDate: String): LocalDate =
        LocalDate.parse(isoDate.trim(), isoDateFormatter)

    /**
     * Generates the rolling 3-day reservation window starting from [anchorDate]:
     * [today, today + 1, today + 2]. If [excludeSaturday] is true, Saturday
     * is skipped and shifted forward to keep 3 eligible days (within a 7-day lookahead).
     */
    fun generateRolling3DayWindow(
        anchorDate: LocalDate = todayInAlgiers(),
        excludeSaturday: Boolean = false
    ): List<String> {
        val dates = mutableListOf<String>()
        var offset = 0L
        while (dates.size < 3 && offset < 7L) {
            val candidate = anchorDate.plusDays(offset)
            offset++
            if (excludeSaturday && candidate.dayOfWeek == DayOfWeek.SATURDAY) {
                continue
            }
            dates.add(formatIsoDate(candidate))
        }
        return dates
    }

    /**
     * Calculates the next scheduled automatic run date from the latest
     * confirmed reservation date. Returns ISO date string YYYY-MM-DD.
     */
    fun calculateNextScheduledRunDate(
        lastReservedDate: String?,
        fallbackAnchor: LocalDate = todayInAlgiers(),
        runOnFinalDay: Boolean = true
    ): String {
        if (lastReservedDate.isNullOrBlank()) {
            return formatIsoDate(fallbackAnchor)
        }
        val parsed = runCatching { parseIsoDate(lastReservedDate) }.getOrNull()
            ?: return formatIsoDate(fallbackAnchor)
        return if (runOnFinalDay) {
            formatIsoDate(parsed)
        } else {
            formatIsoDate(parsed.minusDays(1))
        }
    }

    /**
     * Checks if a date string is eligible (not in the past relative to Algiers today,
     * and not Saturday if [excludeSaturday] is true).
     */
    fun isDateEligible(
        isoDate: String,
        anchorDate: LocalDate = todayInAlgiers(),
        excludeSaturday: Boolean = false
    ): Boolean {
        val target = runCatching { parseIsoDate(isoDate) }.getOrNull() ?: return false
        if (target.isBefore(anchorDate)) return false
        if (excludeSaturday && target.dayOfWeek == DayOfWeek.SATURDAY) return false
        return true
    }
}
