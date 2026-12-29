package com.rider.smartphoneaudit.feature.screens

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.view.HapticFeedbackConstants
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.app.Application
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.rider.smartphoneaudit.R
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.rider.smartphoneaudit.core.data.*
import com.rider.smartphoneaudit.core.domain.*
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
private fun InspectionSection(title: String, expanded: Boolean, onToggle: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(if (expanded) "−" else "+", style = MaterialTheme.typography.titleLarge)
        }
        if (expanded) content()
        HorizontalDivider()
    }
}

@Composable
private fun AuditPage(title: String, subtitle: String, navigate: (String) -> Unit, testTag: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp).then(if (testTag != null) Modifier.testTag("${testTag}_root") else Modifier), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(auditText(title), modifier = Modifier.semantics { heading() }.then(if (testTag != null) Modifier.testTag(testTag) else Modifier), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(auditText(subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
        Spacer(Modifier.height(68.dp))
    }
}

@Composable
private fun AuditCard(title: String, body: String, trailing: (@Composable () -> Unit)? = null) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(auditText(title), modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(auditText(body), style = MaterialTheme.typography.bodyMedium)
            trailing?.invoke()
        }
    }
}

@Composable
fun CoreEnginesScreen(db: AuditDatabase, navigate: (String) -> Unit) {
    AuditPage(stringResource(R.string.core_engines_title), stringResource(R.string.core_engines_subtitle), navigate, testTag = "core_engines_screen") {
        DeviceIntelligencePanel(LocalContext.current)
    }
}

@Composable
fun HardwareInspectionScreen(db: AuditDatabase, context: Context, navigate: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val diagnostics: DeviceDiagnosticsViewModel = viewModel(factory = viewModelFactory { initializer { DeviceDiagnosticsViewModel(context.applicationContext as Application) } })
    val diagnosticsState by diagnostics.state.collectAsStateWithLifecycle()
    val settingsFlow = remember(context) { SettingsRepository(context).settings }
    val settings by settingsFlow.collectAsState(initial = AppSettings())
    val feedbackView = LocalView.current
    var message by rememberSaveable { mutableStateOf(context.getString(R.string.inspection_not_started)) }
    var running by remember { mutableStateOf(false) }
    val availableDevicesFlow = remember(db) { db.deviceDao().observeAll() }
    val availableDevices by availableDevicesFlow.collectAsState(initial = emptyList())
    var selectedRepairDeviceId by rememberSaveable { mutableStateOf<Long?>(null) }
    var devicePickerExpanded by rememberSaveable { mutableStateOf(false) }
    var expandedSection by rememberSaveable { mutableStateOf<String?>( "battery" ) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "hardware_page_header") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.hardware_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.hardware_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item(key = "battery_diagnostics") {
            InspectionSection(stringResource(R.string.inspection_section_battery), expandedSection == "battery", {
                expandedSection = if (expandedSection == "battery") null else "battery"
            }) { BatteryChargingDiagnostics(context) }
        }
        item(key = "additional_hardware_diagnostics") {
            InspectionSection(stringResource(R.string.inspection_section_hardware), expandedSection == "hardware", {
                expandedSection = if (expandedSection == "hardware") null else "hardware"
            }) { AdditionalHardwareDiagnostics(context) }
        }
        item(key = "connectivity_diagnostics") {
            InspectionSection(stringResource(R.string.inspection_section_connectivity), expandedSection == "connectivity", {
                expandedSection = if (expandedSection == "connectivity") null else "connectivity"
            }) { ConnectivityDiagnostics(context) }
        }
        item(key = "automated_checks") { AuditCard(stringResource(R.string.automated_checks), stringResource(R.string.automated_checks_body)) }
        item(key = "guided_checks") { AuditCard(stringResource(R.string.guided_checks), stringResource(R.string.guided_checks_body)) }
        item(key = "camera_microphone_diagnostics") {
            InspectionSection(stringResource(R.string.inspection_section_camera_mic), expandedSection == "camera_mic", {
                expandedSection = if (expandedSection == "camera_mic") null else "camera_mic"
            }) { CameraMicrophoneDiagnostics(context) }
        }
        item(key = "touch_diagnostics") {
            InspectionSection(stringResource(R.string.inspection_section_touch), expandedSection == "touch", {
                expandedSection = if (expandedSection == "touch") null else "touch"
            }) { AdvancedTouchDiagnostics() }
        }
        item(key = "inspection_device_picker") {
        OutlinedButton(onClick = { devicePickerExpanded = true }, modifier = Modifier.fillMaxWidth()) {
            val selectedDevice = availableDevices.firstOrNull { it.id == selectedRepairDeviceId }
            Text(selectedDevice?.let { stringResource(R.string.repair_shop_device, it.label.ifBlank { it.manufacturer + " " + it.model }) } ?: stringResource(R.string.this_phone_automatic))
        }
        DropdownMenu(expanded = devicePickerExpanded, onDismissRequest = { devicePickerExpanded = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.this_phone_automatic)) }, onClick = {
                selectedRepairDeviceId = null
                devicePickerExpanded = false
            })
            availableDevices.forEach { device ->
                DropdownMenuItem(
                    text = { Text(if (device.customerId != null) stringResource(R.string.repair_shop_device, device.label.ifBlank { device.manufacturer + " " + device.model }) else device.label.ifBlank { device.manufacturer + " " + device.model }) },
                    onClick = { selectedRepairDeviceId = device.id; devicePickerExpanded = false }
                )
            }
        }
        }
        item(key = "run_available_checks") {
        Button(
            enabled = !running && diagnosticsState.refreshedAt > 0L,
            onClick = {
                scope.launch {
                    running = true
                    try {
                        val selectedDevice = selectedRepairDeviceId?.let { db.deviceDao().getById(it) }
                        val deviceId = selectedDevice?.id ?: db.withTransaction {
                            val matchingDevices = db.deviceDao().getAll().filter {
                                it.customerId == null &&
                                    it.manufacturer.equals(Build.MANUFACTURER.orEmpty(), true) &&
                                    it.model.equals(Build.MODEL.orEmpty(), true) &&
                                    it.deviceName.equals(Build.DEVICE.orEmpty(), true)
                            }
                            val canonical = matchingDevices.minByOrNull { it.createdAt } ?: DeviceEntity(
                                manufacturer = Build.MANUFACTURER.orEmpty(),
                                model = Build.MODEL.orEmpty(),
                                deviceName = Build.DEVICE.orEmpty(),
                                androidVersion = Build.VERSION.RELEASE.orEmpty(),
                                sdkVersion = Build.VERSION.SDK_INT
                            ).let { entity -> entity.copy(id = db.deviceDao().insert(entity)) }
                            matchingDevices.filter { it.id != canonical.id }.forEach { duplicate ->
                                db.inspectionDao().reassignDevice(duplicate.id, canonical.id)
                                db.repairRecordDao().reassignDevice(duplicate.id, canonical.id)
                                db.technicianNoteDao().reassignDevice(duplicate.id, canonical.id)
                                db.comparisonRecordDao().reassignDevice(duplicate.id, canonical.id)
                                db.retestReminderDao().reassignDevice(duplicate.id, canonical.id)
                                db.deviceDao().deleteById(duplicate.id)
                            }
                            canonical.id
                        }
                        val inspectionId = db.inspectionDao().insert(
                            InspectionSessionEntity(deviceId = deviceId, title = context.getString(R.string.device_inspection_title, DateFormat.getDateTimeInstance().format(Date())))
                        )
                        val level = diagnosticsState.batteryLevel
                        val scale = diagnosticsState.batteryScale
                        val percent = if (level >= 0 && scale > 0) level * 100.0 / scale else null
                        db.auditTestRecordDao().insert(AuditTestRecordEntity(
                            inspectionId = inspectionId, testId = "battery.charge", testName = context.getString(R.string.test_battery_charge),
                            category = "BATTERY", status = if (percent != null) "MEASURED" else "UNAVAILABLE",
                            measuredValue = percent, unit = if (percent != null) "%" else null,
                            details = context.getString(R.string.battery_charge_details),
                            limitation = context.getString(R.string.battery_charge_limitation), evidenceSource = "ACTION_BATTERY_CHANGED"
                        ))
                        val stat = StatFs(Environment.getDataDirectory().path)
                        val free = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
                        val total = stat.totalBytes / (1024.0 * 1024.0 * 1024.0)
                        db.auditTestRecordDao().insert(AuditTestRecordEntity(
                            inspectionId = inspectionId, testId = "storage.internal", testName = context.getString(R.string.test_internal_storage),
                            category = "STORAGE", status = "MEASURED", measuredValue = free, unit = "GB free",
                            details = context.getString(R.string.storage_available_of, "%.2f".format(total)), evidenceSource = "StatFs"
                        ))
                        val sensorTypes = listOf(Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE, Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_PROXIMITY, Sensor.TYPE_LIGHT)
                        val availableSensorTypes = diagnosticsState.sensors.map { it.type }.toSet()
                        sensorTypes.forEach { type ->
                            val sensorPresent = type in availableSensorTypes
                            val name = when (type) {
                                Sensor.TYPE_ACCELEROMETER -> context.getString(R.string.sensor_accelerometer)
                                Sensor.TYPE_GYROSCOPE -> context.getString(R.string.sensor_gyroscope)
                                Sensor.TYPE_MAGNETIC_FIELD -> context.getString(R.string.sensor_magnetometer)
                                Sensor.TYPE_PROXIMITY -> context.getString(R.string.sensor_proximity)
                                else -> context.getString(R.string.sensor_ambient_light)
                            }
                            db.auditTestRecordDao().insert(AuditTestRecordEntity(
                                inspectionId = inspectionId, testId = "sensor.$type", testName = name,
                                category = "SENSORS", status = if (sensorPresent) "MEASURED" else "UNAVAILABLE",
                                details = context.getString(if (sensorPresent) R.string.sensor_present_not_functionally_tested else R.string.sensor_not_exposed),
                                limitation = context.getString(R.string.sensor_presence_limitation),
                                evidenceSource = "SensorManager"
                            ))
                        }
                        val completedSession = db.inspectionDao().getById(inspectionId)
                            ?: throw IllegalStateException("Inspection session was removed before completion.")
                        db.inspectionDao().update(completedSession.copy(isCompleted = true, completedAt = System.currentTimeMillis()))
                        if (settings.hapticsEnabled) {
                            val feedback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.KEYBOARD_TAP
                            feedbackView.performHapticFeedback(feedback)
                        }
                        if (settings.soundEnabled) {
                            runCatching {
                                (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).playSoundEffect(AudioManager.FX_KEY_CLICK)
                            }
                        }
                        message = context.getString(R.string.inspection_saved_summary, inspectionId, percent?.let { "%.0f%%".format(it) } ?: context.getString(R.string.value_unavailable), "%.2f".format(free))
                    } catch (error: Exception) {
                        message = context.getString(R.string.inspection_failed, error.localizedMessage ?: context.getString(R.string.unknown_error))
                    } finally { running = false }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (running || diagnosticsState.refreshedAt == 0L) stringResource(R.string.running_checks) else stringResource(R.string.run_available_checks)) }
        }
        item(key = "latest_result") { AuditCard(stringResource(R.string.latest_result), message) }
        item(key = "smart_intelligence_link") { Button(onClick = { navigate("smart_intelligence") }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.view_smart_intelligence)) } }
    }
}

@Composable
fun SmartIntelligenceScreen(db: AuditDatabase, navigate: (String) -> Unit) {
    val sessionsFlow = remember(db) { db.inspectionDao().observeAll() }
    val sessions by sessionsFlow.collectAsState(initial = emptyList())
    var selected by rememberSaveable { mutableLongStateOf(0L) }
    val resultsFlow = remember(db, selected) { db.auditTestRecordDao().observeForInspection(selected) }
    val results by resultsFlow.collectAsState(initial = emptyList())
    AuditPage(stringResource(R.string.intelligence_title), stringResource(R.string.intelligence_subtitle), navigate) {
        if (sessions.isEmpty()) Text(stringResource(R.string.run_inspection_for_insights))
        sessions.forEach { session ->
            OutlinedButton(onClick = { selected = session.id }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.session_button, session.id, session.title)) }
        }
        if (results.isNotEmpty()) {
            val findings = results.map(SmartIntelligenceEngine::analyze)
            val attention = findings.count { it.severity == IssueSeverity.ATTENTION }
            val critical = findings.count { it.severity == IssueSeverity.CRITICAL }
            AuditCard(stringResource(R.string.intelligence_summary), stringResource(R.string.intelligence_summary_body, findings.size, attention, critical))
        }
        results.forEach { record ->
            val finding = SmartIntelligenceEngine.analyze(record)
            val severityLabel = when (finding.severity) {
                IssueSeverity.INFORMATIONAL -> stringResource(R.string.intelligence_severity_info)
                IssueSeverity.ATTENTION -> stringResource(R.string.intelligence_severity_attention)
                IssueSeverity.CRITICAL -> stringResource(R.string.intelligence_severity_critical)
            }
            val confidenceLabel = when {
                finding.confidence >= 0.75f -> stringResource(R.string.intelligence_confidence_high)
                finding.confidence >= 0.40f -> stringResource(R.string.intelligence_confidence_moderate)
                else -> stringResource(R.string.intelligence_confidence_low)
            }
            val recommendation = when (finding.recommendation) {
                SmartRecommendation.REVIEW_MEASUREMENT -> stringResource(R.string.intelligence_action_review)
                SmartRecommendation.CONFIRM_GUIDED -> stringResource(R.string.intelligence_action_confirm)
                SmartRecommendation.RETEST -> stringResource(R.string.intelligence_action_retest)
                SmartRecommendation.CHECK_COMPATIBILITY -> stringResource(R.string.intelligence_action_compatibility)
                SmartRecommendation.COMPLETE_TEST -> stringResource(R.string.intelligence_action_complete)
                SmartRecommendation.PROFESSIONAL_REVIEW -> stringResource(R.string.intelligence_action_professional)
            }
            AuditCard(
                record.testName + " · " + severityLabel,
                finding.explanation + "\n" +
                    stringResource(R.string.intelligence_finding_meta, finding.component, confidenceLabel, (finding.confidence * 100).toInt()) + "\n" +
                    stringResource(R.string.intelligence_evidence, finding.evidenceSummary) + "\n" +
                    stringResource(R.string.intelligence_recommendation, recommendation)
            )
        }
        AuditCard(stringResource(R.string.trust_rule), stringResource(R.string.trust_rule_body))
    }
}

@Composable
fun DevicePassportScreen(db: AuditDatabase, context: Context, navigate: (String) -> Unit) = DevicePassportWorkflowScreen(db, context, navigate)

@Composable
fun RepairIntelligenceScreen(db: AuditDatabase, navigate: (String) -> Unit) = RepairIntelligenceWorkflowScreen(db, navigate)

@Composable
fun RepairShopScreen(db: AuditDatabase, context: Context, navigate: (String) -> Unit) {
    RepairShopWorkflowScreen(db, context, navigate)
}

@Composable
fun SettingsQualityScreen(db: AuditDatabase, repository: SettingsRepository, context: Context, navigate: (String) -> Unit) {
    val settingsFlow = remember(repository) { repository.settings }
    val settings by settingsFlow.collectAsState(initial = AppSettings())
    val scope = rememberCoroutineScope()
    AuditPage(stringResource(R.string.settings_title), stringResource(R.string.settings_subtitle), navigate) {
        Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("SYSTEM", "ENGLISH", "HINDI", "MARATHI").forEach { value ->
                val label = when (value) {
                    "SYSTEM" -> stringResource(R.string.language_system)
                    "ENGLISH" -> stringResource(R.string.language_english)
                    "HINDI" -> stringResource(R.string.language_hindi)
                    else -> stringResource(R.string.language_marathi)
                }
                FilterChip(selected = settings.language == value, onClick = { scope.launch { repository.setLanguage(value) } }, label = { Text(label) })
            }
        }
        Text(stringResource(R.string.appearance), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("LIGHT", "DARK", "SYSTEM").forEach { value ->
                val label = when (value) {
                    "LIGHT" -> stringResource(R.string.theme_light)
                    "DARK" -> stringResource(R.string.theme_dark)
                    else -> stringResource(R.string.theme_system)
                }
                FilterChip(selected = settings.theme == value, onClick = { scope.launch { repository.setTheme(value) } }, label = { Text(label) })
            }
        }
        SettingToggle(stringResource(R.string.sound_feedback), settings.soundEnabled) { scope.launch { repository.setSound(it) } }
        SettingToggle(stringResource(R.string.haptic_feedback), settings.hapticsEnabled) { scope.launch { repository.setHaptics(it) } }
        AuditCard(stringResource(R.string.privacy_title), stringResource(R.string.privacy_body))
        AuditCard(stringResource(R.string.data_management), stringResource(R.string.data_management_body))
        LocalBackupControls(db, context)

    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
