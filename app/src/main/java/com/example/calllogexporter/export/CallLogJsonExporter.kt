package com.example.calllogexporter.export

import com.example.calllogexporter.model.CallRecord
import com.example.calllogexporter.model.DateRange
import com.example.calllogexporter.model.ExportGrouping
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.json.JSONArray
import org.json.JSONObject

class CallLogJsonExporter(
    private val clock: () -> Instant = Instant::now,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    fun export(
        calls: List<CallRecord>,
        dateRange: DateRange,
        grouping: ExportGrouping,
    ): String {
        val root = JSONObject()
            .put("exportedAt", DateTimeFormatter.ISO_INSTANT.format(clock()))
            .put("appName", "Call Log Exporter")
            .put("dateRange", dateRange.toJson())
            .put("grouping", grouping.jsonValue)
            .put("callCount", calls.size)

        when (grouping) {
            ExportGrouping.ByDate -> root.put("dates", calls.groupByDate())
            ExportGrouping.ByContact -> root.put("contacts", calls.groupByContact())
        }

        return root.toString(2)
    }

    private fun DateRange.toJson(): JSONObject =
        JSONObject()
            .put("startMillisInclusive", startMillisInclusive)
            .put("startIso", instantIso(startMillisInclusive))
            .put("endMillisInclusive", endMillisInclusive)
            .put("endIso", instantIso(endMillisInclusive))

    private fun List<CallRecord>.groupByDate(): JSONObject {
        val dates = JSONObject()
        groupBy { call -> localDateKey(call.dateMillis) }
            .toSortedMap(compareByDescending { it })
            .forEach { (date, callsForDate) ->
                dates.put(date, callsForDate.sortedNewestFirst().toJsonArray())
            }
        return dates
    }

    private fun List<CallRecord>.groupByContact(): JSONArray {
        val groups = groupBy { call -> call.contactNumber() ?: "unknown" }

        val contactGroups = groups.entries
            .map { (key, callsForContact) ->
                val sortedCalls = callsForContact.sortedNewestFirst()
                JSONObject()
                    .put("key", key)
                    .putNullable("displayName", sortedCalls.firstNotNullOfOrNull { it.cachedName?.takeIf(String::isNotBlank) })
                    .putNullable("number", sortedCalls.firstNotNullOfOrNull { it.contactNumber() })
                    .put("callCount", sortedCalls.size)
                    .put("totalDurationSeconds", sortedCalls.sumOf { it.durationSeconds })
                    .put("calls", sortedCalls.toJsonArray())
            }
            .sortedByDescending { group ->
                val calls = group.getJSONArray("calls")
                calls.optJSONObject(0)?.optLong("date", 0L) ?: 0L
            }

        return JSONArray(contactGroups)
    }

    private fun List<CallRecord>.toJsonArray(): JSONArray =
        JSONArray(map { it.toJson() })

    private fun CallRecord.toJson(): JSONObject =
        JSONObject()
            .put("id", id)
            .putIfPresent("number", number)
            .putIfPresent("normalizedNumber", normalizedNumber)
            .putIfPresent("cachedName", cachedName)
            .put("type", type)
            .put("typeLabel", typeLabel)
            .put("date", dateMillis)
            .put("dateIso", instantIso(dateMillis))
            .put("durationSeconds", durationSeconds)
            .putIfPresent("countryIso", countryIso)
            .putIfPresent("geocodedLocation", geocodedLocation)
            .putIfPresent("phoneAccountId", phoneAccountId)
            .putIfPresent("phoneAccountComponentName", phoneAccountComponentName)
            .putIfPresent("presentation", presentation)
            .putIfPresent("features", features)
            .putIfPresent("dataUsage", dataUsage)
            .putIfPresent("transcription", transcription)
            .putIfPresent("isRead", isRead)
            .putIfPresent("new", isNew)
            .putIfPresent("blockReason", blockReason)

    private fun List<CallRecord>.sortedNewestFirst(): List<CallRecord> =
        sortedByDescending { it.dateMillis }

    private fun CallRecord.contactNumber(): String? =
        normalizedNumber?.takeIf(String::isNotBlank)
            ?: number?.takeIf(String::isNotBlank)

    private fun localDateKey(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis)
            .atZone(zoneId)
            .toLocalDate()
            .toString()

    private fun instantIso(epochMillis: Long): String =
        DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(epochMillis))
}

private fun JSONObject.putIfPresent(key: String, value: Any?): JSONObject =
    if (value != null) put(key, value) else this

private fun JSONObject.putNullable(key: String, value: Any?): JSONObject =
    put(key, value ?: JSONObject.NULL)
