package com.example.calllogexporter.model

data class CallRecord(
    val id: Long,
    val number: String?,
    val normalizedNumber: String?,
    val cachedName: String?,
    val type: Int,
    val typeLabel: String,
    val dateMillis: Long,
    val durationSeconds: Long,
    val countryIso: String?,
    val geocodedLocation: String?,
    val phoneAccountId: String?,
    val phoneAccountComponentName: String?,
    val presentation: Int?,
    val features: Int?,
    val dataUsage: Long?,
    val transcription: String?,
    val isRead: Boolean?,
    val isNew: Boolean?,
    val blockReason: Int?,
)

