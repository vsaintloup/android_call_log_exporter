package com.example.calllogexporter.data

import android.content.ContentResolver
import android.database.Cursor
import android.provider.CallLog
import com.example.calllogexporter.model.CallRecord
import com.example.calllogexporter.model.DateRange

class CallLogReader(
    private val contentResolver: ContentResolver,
) {
    fun readCalls(dateRange: DateRange): List<CallRecord> {
        val selection = "${CallLog.Calls.DATE} >= ? AND ${CallLog.Calls.DATE} <= ?"
        val selectionArgs = arrayOf(
            dateRange.startMillisInclusive.toString(),
            dateRange.endMillisInclusive.toString(),
        )
        val sortOrder = "${CallLog.Calls.DATE} DESC"

        return contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            null,
            selection,
            selectionArgs,
            sortOrder,
        )?.use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(cursor.toCallRecord())
                }
            }
        }.orEmpty()
    }
}

private fun Cursor.toCallRecord(): CallRecord {
    val type = getRequiredInt(CallLog.Calls.TYPE)
    return CallRecord(
        id = getRequiredLong(CallLog.Calls._ID),
        number = getOptionalString(CallLog.Calls.NUMBER),
        normalizedNumber = getOptionalString(CallLog.Calls.CACHED_NORMALIZED_NUMBER),
        cachedName = getOptionalString(CallLog.Calls.CACHED_NAME),
        type = type,
        typeLabel = callTypeLabel(type),
        dateMillis = getRequiredLong(CallLog.Calls.DATE),
        durationSeconds = getRequiredLong(CallLog.Calls.DURATION),
        countryIso = getOptionalString(CallLog.Calls.COUNTRY_ISO),
        geocodedLocation = getOptionalString(CallLog.Calls.GEOCODED_LOCATION),
        phoneAccountId = getOptionalString(CallLog.Calls.PHONE_ACCOUNT_ID),
        phoneAccountComponentName = getOptionalString(CallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME),
        presentation = getOptionalInt(CallLog.Calls.NUMBER_PRESENTATION),
        features = getOptionalInt(CallLog.Calls.FEATURES),
        dataUsage = getOptionalLong(CallLog.Calls.DATA_USAGE),
        transcription = getOptionalString(CallLog.Calls.TRANSCRIPTION),
        isRead = getOptionalBoolean(CallLog.Calls.IS_READ),
        isNew = getOptionalBoolean(CallLog.Calls.NEW),
        blockReason = getOptionalInt(CallLog.Calls.BLOCK_REASON),
    )
}

private fun Cursor.getRequiredInt(columnName: String): Int =
    getInt(getColumnIndexOrThrow(columnName))

private fun Cursor.getRequiredLong(columnName: String): Long =
    getLong(getColumnIndexOrThrow(columnName))

private fun Cursor.getOptionalString(columnName: String): String? {
    val index = getColumnIndex(columnName)
    return if (index >= 0 && !isNull(index)) getString(index) else null
}

private fun Cursor.getOptionalInt(columnName: String): Int? {
    val index = getColumnIndex(columnName)
    return if (index >= 0 && !isNull(index)) getInt(index) else null
}

private fun Cursor.getOptionalLong(columnName: String): Long? {
    val index = getColumnIndex(columnName)
    return if (index >= 0 && !isNull(index)) getLong(index) else null
}

private fun Cursor.getOptionalBoolean(columnName: String): Boolean? =
    getOptionalInt(columnName)?.let { it != 0 }
