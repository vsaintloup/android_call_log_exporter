package com.example.calllogexporter

import android.Manifest
import android.app.DatePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.calllogexporter.data.CallLogReader
import com.example.calllogexporter.export.CallLogJsonExporter
import com.example.calllogexporter.model.ExportGrouping
import com.example.calllogexporter.model.inclusiveDateRange
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CallLogExporterTheme {
                CallLogExporterApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallLogExporterApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val zoneId = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zoneId) }
    var startDate by remember { mutableStateOf(today.minusDays(30)) }
    var endDate by remember { mutableStateOf(today) }
    var grouping by remember { mutableStateOf(ExportGrouping.ByDate) }
    var status by remember { mutableStateOf("Ready") }
    var isExporting by remember { mutableStateOf(false) }
    var pendingJson by remember { mutableStateOf<String?>(null) }
    var exportAfterPermission by remember { mutableStateOf(false) }
    var hasPermission by remember {
        mutableStateOf(context.hasCallLogPermission())
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        status = if (granted) {
            "Permission granted"
        } else {
            exportAfterPermission = false
            "Permission denied"
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        val json = pendingJson
        if (uri == null || json == null) {
            pendingJson = null
            status = "Save canceled"
            return@rememberLauncherForActivityResult
        }

        scope.launch {
            isExporting = true
            status = "Writing file..."
            status = writeJson(context, uri, json)
            pendingJson = null
            isExporting = false
        }
    }

    LaunchedEffect(exportAfterPermission, hasPermission) {
        if (!exportAfterPermission || !hasPermission) return@LaunchedEffect

        if (startDate.isAfter(endDate)) {
            status = "Start date must be before end date"
            exportAfterPermission = false
            return@LaunchedEffect
        }

        isExporting = true
        status = "Reading call log..."
        val exportResult = createExportJson(
            context = context,
            startDate = startDate,
            endDate = endDate,
            grouping = grouping,
            zoneId = zoneId,
        )
        isExporting = false

        exportResult
            .onSuccess { json ->
                pendingJson = json
                status = "Choose where to save"
                saveLauncher.launch(suggestedFileName(grouping))
            }
            .onFailure { error ->
                status = error.message ?: "Export failed"
            }
        exportAfterPermission = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Call Log Exporter") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            PermissionCard(
                hasPermission = hasPermission,
                onRequestPermission = {
                    permissionLauncher.launch(Manifest.permission.READ_CALL_LOG)
                },
            )

            DateRangeSection(
                startDate = startDate,
                endDate = endDate,
                onStartDateChange = { startDate = it },
                onEndDateChange = { endDate = it },
            )

            GroupingSection(
                grouping = grouping,
                onGroupingChange = { grouping = it },
            )

            ExportSection(
                hasPermission = hasPermission,
                isDateRangeValid = !startDate.isAfter(endDate),
                isExporting = isExporting,
                status = status,
                onExport = {
                    if (!hasPermission) {
                        exportAfterPermission = true
                        permissionLauncher.launch(Manifest.permission.READ_CALL_LOG)
                        return@ExportSection
                    }
                    exportAfterPermission = true
                },
            )
        }
    }
}

@Composable
private fun PermissionCard(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (hasPermission) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (hasPermission) "Call log access granted" else "Call log access required",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = "Exports contain raw phone numbers and call details. Data stays on this device until you save the JSON file.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!hasPermission) {
                Button(onClick = onRequestPermission) {
                    Text("Grant access")
                }
            }
        }
    }
}

@Composable
private fun DateRangeSection(
    startDate: LocalDate,
    endDate: LocalDate,
    onStartDateChange: (LocalDate) -> Unit,
    onEndDateChange: (LocalDate) -> Unit,
) {
    Section(title = "Date range") {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DateButton(
                label = "From",
                date = startDate,
                modifier = Modifier.fillMaxWidth(),
                onDateSelected = onStartDateChange,
            )
            DateButton(
                label = "To",
                date = endDate,
                modifier = Modifier.fillMaxWidth(),
                onDateSelected = onEndDateChange,
            )
        }
        if (startDate.isAfter(endDate)) {
            Text(
                text = "Start date must be before end date",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun DateButton(
    label: String,
    date: LocalDate,
    modifier: Modifier = Modifier,
    onDateSelected: (LocalDate) -> Unit,
) {
    val context = LocalContext.current
    OutlinedButton(
        modifier = modifier.height(56.dp),
        onClick = {
            DatePickerDialog(
                context,
                { _, year, month, dayOfMonth ->
                    onDateSelected(LocalDate.of(year, month + 1, dayOfMonth))
                },
                date.year,
                date.monthValue - 1,
                date.dayOfMonth,
            ).show()
        },
    ) {
        Icon(
            imageVector = Icons.Filled.DateRange,
            contentDescription = null,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("$label ${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupingSection(
    grouping: ExportGrouping,
    onGroupingChange: (ExportGrouping) -> Unit,
) {
    Section(title = "Group by") {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = grouping == ExportGrouping.ByDate,
                onClick = { onGroupingChange(ExportGrouping.ByDate) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            ) {
                Text("Date")
            }
            SegmentedButton(
                selected = grouping == ExportGrouping.ByContact,
                onClick = { onGroupingChange(ExportGrouping.ByContact) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            ) {
                Text("Contact")
            }
        }
    }
}

@Composable
private fun ExportSection(
    hasPermission: Boolean,
    isDateRangeValid: Boolean,
    isExporting: Boolean,
    status: String,
    onExport: () -> Unit,
) {
    Section(title = "Export") {
        Button(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            enabled = !isExporting && isDateRangeValid,
            onClick = onExport,
        ) {
            Icon(
                imageVector = Icons.Filled.FileDownload,
                contentDescription = null,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (hasPermission) "Export JSON" else "Grant and export")
        }
        Text(
            text = status,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Section(
    title: String,
    content: @Composable Column.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
private fun CallLogExporterTheme(content: @Composable () -> Unit) {
    MaterialTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            content = content,
        )
    }
}

private suspend fun createExportJson(
    context: Context,
    startDate: LocalDate,
    endDate: LocalDate,
    grouping: ExportGrouping,
    zoneId: ZoneId,
): Result<String> =
    withContext(Dispatchers.IO) {
        runCatching {
            val range = inclusiveDateRange(startDate, endDate, zoneId)
            val calls = CallLogReader(context.contentResolver).readCalls(range)
            CallLogJsonExporter(zoneId = zoneId).export(
                calls = calls,
                dateRange = range,
                grouping = grouping,
            )
        }
    }

private suspend fun writeJson(
    context: Context,
    uri: Uri,
    json: String,
): String =
    withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(json.toByteArray(Charsets.UTF_8))
            } ?: return@withContext "Could not open selected file"
            "Export saved"
        } catch (error: IOException) {
            error.message ?: "Could not save export"
        } catch (error: SecurityException) {
            error.message ?: "No permission to save export"
        }
    }

private fun suggestedFileName(grouping: ExportGrouping): String {
    val stamp = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
    val suffix = when (grouping) {
        ExportGrouping.ByDate -> "by-date"
        ExportGrouping.ByContact -> "by-contact"
    }
    return "call-log-$suffix-$stamp.json"
}

private fun Context.hasCallLogPermission(): Boolean =
    ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.READ_CALL_LOG,
    ) == PackageManager.PERMISSION_GRANTED
