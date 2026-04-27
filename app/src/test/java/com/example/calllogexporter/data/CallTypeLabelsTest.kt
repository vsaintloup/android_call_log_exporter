package com.example.calllogexporter.data

import android.provider.CallLog
import org.junit.Assert.assertEquals
import org.junit.Test

class CallTypeLabelsTest {
    @Test
    fun mapsKnownCallTypes() {
        assertEquals("incoming", callTypeLabel(CallLog.Calls.INCOMING_TYPE))
        assertEquals("outgoing", callTypeLabel(CallLog.Calls.OUTGOING_TYPE))
        assertEquals("missed", callTypeLabel(CallLog.Calls.MISSED_TYPE))
        assertEquals("voicemail", callTypeLabel(CallLog.Calls.VOICEMAIL_TYPE))
        assertEquals("rejected", callTypeLabel(CallLog.Calls.REJECTED_TYPE))
        assertEquals("blocked", callTypeLabel(CallLog.Calls.BLOCKED_TYPE))
        assertEquals("answered_externally", callTypeLabel(CallLog.Calls.ANSWERED_EXTERNALLY_TYPE))
    }

    @Test
    fun mapsUnknownCallTypes() {
        assertEquals("unknown", callTypeLabel(-1))
    }
}

