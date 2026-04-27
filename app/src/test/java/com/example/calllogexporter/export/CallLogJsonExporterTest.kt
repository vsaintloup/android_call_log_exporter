package com.example.calllogexporter.export

import com.example.calllogexporter.model.CallRecord
import com.example.calllogexporter.model.DateRange
import com.example.calllogexporter.model.ExportGrouping
import java.time.Instant
import java.time.ZoneId
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CallLogJsonExporterTest {
    private val exporter = CallLogJsonExporter(
        clock = { Instant.parse("2026-04-26T20:00:00Z") },
        zoneId = ZoneId.of("UTC"),
    )

    @Test
    fun byDateGroupsCallsUnderLocalDateKeys() {
        val json = exporter.export(
            calls = listOf(
                record(id = 1, dateMillis = Instant.parse("2026-04-25T23:00:00Z").toEpochMilli()),
                record(id = 2, dateMillis = Instant.parse("2026-04-26T10:00:00Z").toEpochMilli()),
            ),
            dateRange = range(),
            grouping = ExportGrouping.ByDate,
        )

        val root = JSONObject(json)
        val dates = root.getJSONObject("dates")

        assertEquals("by_date", root.getString("grouping"))
        assertEquals(2, root.getInt("callCount"))
        assertEquals(1, dates.getJSONArray("2026-04-25").length())
        assertEquals(1, dates.getJSONArray("2026-04-26").length())
        assertFalse(root.has("calls"))
    }

    @Test
    fun emptyExportIsValidJson() {
        val root = JSONObject(
            exporter.export(
                calls = emptyList(),
                dateRange = range(),
                grouping = ExportGrouping.ByDate,
            ),
        )

        assertEquals(0, root.getInt("callCount"))
        assertEquals(0, root.getJSONObject("dates").length())
    }

    @Test
    fun byContactGroupsByNormalizedNumberAndSortsNewestFirst() {
        val older = record(
            id = 1,
            number = "(555) 0100",
            normalizedNumber = "+15550100",
            cachedName = "Sam",
            dateMillis = Instant.parse("2026-04-25T11:00:00Z").toEpochMilli(),
            durationSeconds = 20,
        )
        val newer = older.copy(
            id = 2,
            dateMillis = Instant.parse("2026-04-26T11:00:00Z").toEpochMilli(),
            durationSeconds = 40,
        )

        val root = JSONObject(
            exporter.export(
                calls = listOf(older, newer),
                dateRange = range(),
                grouping = ExportGrouping.ByContact,
            ),
        )
        val contact = root.getJSONArray("contacts").getJSONObject(0)
        val calls = contact.getJSONArray("calls")

        assertEquals("by_contact", root.getString("grouping"))
        assertEquals("+15550100", contact.getString("key"))
        assertEquals("Sam", contact.getString("displayName"))
        assertEquals(2, contact.getInt("callCount"))
        assertEquals(60, contact.getLong("totalDurationSeconds"))
        assertEquals(2, calls.getJSONObject(0).getLong("id"))
        assertEquals(1, calls.getJSONObject(1).getLong("id"))
    }

    @Test
    fun byContactUsesUnknownBucketWhenNoNumberExists() {
        val root = JSONObject(
            exporter.export(
                calls = listOf(record(id = 7, number = null, normalizedNumber = null)),
                dateRange = range(),
                grouping = ExportGrouping.ByContact,
            ),
        )
        val contact = root.getJSONArray("contacts").getJSONObject(0)

        assertEquals("unknown", contact.getString("key"))
        assertEquals(1, contact.getInt("callCount"))
        assertEquals(true, contact.isNull("number"))
        assertEquals(true, contact.isNull("displayName"))
    }

    @Test
    fun optionalNullFieldsAreOmittedFromCalls() {
        val root = JSONObject(
            exporter.export(
                calls = listOf(record(id = 10, number = null, cachedName = null)),
                dateRange = range(),
                grouping = ExportGrouping.ByDate,
            ),
        )
        val call = root
            .getJSONObject("dates")
            .getJSONArray("2026-04-26")
            .getJSONObject(0)

        assertFalse(call.has("number"))
        assertFalse(call.has("cachedName"))
        assertEquals("incoming", call.getString("typeLabel"))
    }

    private fun range(): DateRange =
        DateRange(
            startMillisInclusive = Instant.parse("2026-04-01T00:00:00Z").toEpochMilli(),
            endMillisInclusive = Instant.parse("2026-04-30T23:59:59Z").toEpochMilli(),
        )

    private fun record(
        id: Long,
        number: String? = "+15550100",
        normalizedNumber: String? = number,
        cachedName: String? = "Sam",
        type: Int = 1,
        typeLabel: String = "incoming",
        dateMillis: Long = Instant.parse("2026-04-26T12:00:00Z").toEpochMilli(),
        durationSeconds: Long = 30,
    ): CallRecord =
        CallRecord(
            id = id,
            number = number,
            normalizedNumber = normalizedNumber,
            cachedName = cachedName,
            type = type,
            typeLabel = typeLabel,
            dateMillis = dateMillis,
            durationSeconds = durationSeconds,
            countryIso = null,
            geocodedLocation = null,
            phoneAccountId = null,
            phoneAccountComponentName = null,
            presentation = null,
            features = null,
            dataUsage = null,
            transcription = null,
            isRead = null,
            isNew = null,
            blockReason = null,
        )
}
