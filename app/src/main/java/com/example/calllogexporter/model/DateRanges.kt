package com.example.calllogexporter.model

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

fun inclusiveDateRange(
    startDate: LocalDate,
    endDate: LocalDate,
    zoneId: ZoneId,
): DateRange {
    val start = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
    val end = endDate.atTime(LocalTime.MAX).atZone(zoneId).toInstant().toEpochMilli()
    return DateRange(startMillisInclusive = start, endMillisInclusive = end)
}

