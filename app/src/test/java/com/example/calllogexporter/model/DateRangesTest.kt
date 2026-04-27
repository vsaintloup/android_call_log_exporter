package com.example.calllogexporter.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DateRangesTest {
    @Test
    fun createsInclusiveStartAndEndOfSelectedDates() {
        val range = inclusiveDateRange(
            startDate = LocalDate.of(2026, 4, 1),
            endDate = LocalDate.of(2026, 4, 30),
            zoneId = ZoneId.of("UTC"),
        )

        assertEquals(
            Instant.parse("2026-04-01T00:00:00Z").toEpochMilli(),
            range.startMillisInclusive,
        )
        assertEquals(
            Instant.parse("2026-04-30T23:59:59.999999999Z").toEpochMilli(),
            range.endMillisInclusive,
        )
    }
}

