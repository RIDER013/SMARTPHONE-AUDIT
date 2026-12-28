package com.rider.smartphoneaudit.feature.screens

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.app.Activity
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.Settings
import android.app.ActivityManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.room.withTransaction
import com.rider.smartphoneaudit.R
import com.rider.smartphoneaudit.core.data.*
import com.rider.smartphoneaudit.core.domain.shouldOpenAppSettingsAfterDenial
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.UUID
import kotlin.math.abs

internal fun classifyBluetoothAdapterState(adapterPresent: Boolean, enabled: Boolean?): String = when {
    !adapterPresent -> "UNAVAILABLE"
    enabled == true -> "PASS"
    else -> "INCONCLUSIVE"
}

private enum class AssistantKind { AUTO, BLUETOOTH, CONFIRM, FLASH, MICROPHONE, CAMERA, TOUCH, MULTITOUCH, VOLUME, SENSOR, CHARGER, DISPLAY, POWER }
private data class AssistantStep(val id: String, val title: String, val group: String, val kind: AssistantKind, val instruction: String)

internal fun shouldSkipAssistantStep(priorStatus: String?, retryRequested: Boolean): Boolean =
    priorStatus != null && priorStatus != "FAIL" && !retryRequested

private fun buildAssistantPlan(context: Context) = listOf(
    AssistantStep("device.info", context.getString(R.string.assistant_device_info_title), context.getString(R.string.assistant_group_a), AssistantKind.AUTO, context.getString(R.string.assistant_device_info_instruction)),
    AssistantStep("battery.readings", context.getString(R.string.assistant_battery_readings_title), context.getString(R.string.assistant_group_a), AssistantKind.AUTO, context.getString(R.string.assistant_battery_readings_instruction)),
    AssistantStep("storage.internal", context.getString(R.string.assistant_internal_storage_title), context.getString(R.string.assistant_group_a), AssistantKind.AUTO, context.getString(R.string.assistant_internal_storage_instruction)),
    AssistantStep("memory.ram", context.getString(R.string.assistant_ram_title), context.getString(R.string.assistant_group_a), AssistantKind.AUTO, context.getString(R.string.assistant_ram_instruction)),
    AssistantStep("sensors.presence", context.getString(R.string.assistant_sensor_presence_title), context.getString(R.string.assistant_group_a), AssistantKind.AUTO, context.getString(R.string.assistant_sensor_presence_instruction)),
    AssistantStep("connectivity.wifi", context.getString(R.string.assistant_wifi_state_title), context.getString(R.string.assistant_group_a), AssistantKind.AUTO, context.getString(R.string.assistant_wifi_state_instruction)),
    AssistantStep("connectivity.bluetooth", context.getString(R.string.assistant_bluetooth_state_title), context.getString(R.string.assistant_group_a), AssistantKind.BLUETOOTH, context.getString(R.string.assistant_bluetooth_state_instruction)),
    AssistantStep("connectivity.network", context.getString(R.string.assistant_network_state_title), context.getString(R.string.assistant_group_a), AssistantKind.AUTO, context.getString(R.string.assistant_network_state_instruction)),
    AssistantStep("flashlight", context.getString(R.string.assistant_flashlight_title), context.getString(R.string.assistant_group_b), AssistantKind.FLASH, context.getString(R.string.assistant_flashlight_instruction)),
    AssistantStep("vibration", context.getString(R.string.assistant_vibration_title), context.getString(R.string.assistant_group_b), AssistantKind.CONFIRM, context.getString(R.string.assistant_vibration_instruction)),
    AssistantStep("audio.speaker", context.getString(R.string.assistant_loudspeaker_title), context.getString(R.string.assistant_group_b), AssistantKind.CONFIRM, context.getString(R.string.assistant_loudspeaker_instruction)),
    AssistantStep("audio.earpiece", context.getString(R.string.assistant_earpiece_title), context.getString(R.string.assistant_group_b), AssistantKind.CONFIRM, context.getString(R.string.assistant_earpiece_instruction)),
    AssistantStep("microphone", context.getString(R.string.assistant_microphone_title), context.getString(R.string.assistant_group_b), AssistantKind.MICROPHONE, context.getString(R.string.assistant_microphone_instruction)),
    AssistantStep("camera.rear", context.getString(R.string.assistant_rear_camera_title), context.getString(R.string.assistant_group_b), AssistantKind.CAMERA, context.getString(R.string.assistant_rear_camera_instruction)),
    AssistantStep("camera.front", context.getString(R.string.assistant_front_camera_title), context.getString(R.string.assistant_group_b), AssistantKind.CAMERA, context.getString(R.string.assistant_front_camera_instruction)),
    AssistantStep("touch.grid", context.getString(R.string.assistant_touch_grid_title), context.getString(R.string.assistant_group_c), AssistantKind.TOUCH, context.getString(R.string.assistant_touch_grid_instruction)),
    AssistantStep("touch.multitouch", context.getString(R.string.assistant_multitouch_title), context.getString(R.string.assistant_group_c), AssistantKind.MULTITOUCH, context.getString(R.string.assistant_multitouch_instruction)),
    AssistantStep("buttons.volume", context.getString(R.string.assistant_volume_buttons_title), context.getString(R.string.assistant_group_c), AssistantKind.VOLUME, context.getString(R.string.assistant_volume_buttons_instruction)),
    AssistantStep("sensor.accelerometer", context.getString(R.string.assistant_accelerometer_title), context.getString(R.string.assistant_group_c), AssistantKind.SENSOR, context.getString(R.string.assistant_accelerometer_instruction)),
    AssistantStep("sensor.gyroscope", context.getString(R.string.assistant_gyroscope_title), context.getString(R.string.assistant_group_c), AssistantKind.SENSOR, context.getString(R.string.assistant_gyroscope_instruction)),
    AssistantStep("sensor.compass", context.getString(R.string.assistant_compass_title), context.getString(R.string.assistant_group_c), AssistantKind.SENSOR, context.getString(R.string.assistant_compass_instruction)),
    AssistantStep("sensor.proximity", context.getString(R.string.assistant_proximity_title), context.getString(R.string.assistant_group_c), AssistantKind.SENSOR, context.getString(R.string.assistant_proximity_instruction)),
    AssistantStep("sensor.light", context.getString(R.string.assistant_light_title), context.getString(R.string.assistant_group_c), AssistantKind.SENSOR, context.getString(R.string.assistant_light_instruction)),
    AssistantStep("charger.connect", context.getString(R.string.assistant_charger_title), context.getString(R.string.assistant_group_c), AssistantKind.CHARGER, context.getString(R.string.assistant_charger_instruction)),
    AssistantStep("display.colors", context.getString(R.string.assistant_screen_colours_title), context.getString(R.string.assistant_group_d), AssistantKind.DISPLAY, context.getString(R.string.assistant_screen_colours_instruction)),
    AssistantStep("power.lock", context.getString(R.string.assistant_power_lock_title), context.getString(R.string.assistant_group_d), AssistantKind.POWER, context.getString(R.string.assistant_power_lock_instruction))
)

private fun assistantSensorType(id: String): Int = when (id) {
    "sensor.accelerometer" -> Sensor.TYPE_ACCELEROMETER
    "sensor.gyroscope" -> Sensor.TYPE_GYROSCOPE
    "sensor.compass" -> Sensor.TYPE_MAGNETIC_FIELD
    "sensor.proximity" -> Sensor.TYPE_PROXIMITY
    else -> Sensor.TYPE_LIGHT
}

@Composable
fun RiderTestAssistantScreen(db: AuditDatabase, context: Context, navigate: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val assistantPlan = remember(context) { buildAssistantPlan(context) }
    val settingsFlow = remember(context) { SettingsRepository(context).settings }
    val settings by settingsFlow.collectAsState(initial = AppSettings())
    val feedbackView = LocalView.current
    DisposableEffect(Unit) {
        onDispose { AssistantKeyEvents.volumeCaptureEnabled = false }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    var appInForeground by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    DisposableEffect(lifecycleOwner) {
        val appObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) appInForeground = true
            if (event == Lifecycle.Event.ON_STOP) appInForeground = false
        }
        lifecycleOwner.lifecycle.addObserver(appObserver)
        onDispose { lifecycleOwner.lifecycle.removeObserver(appObserver) }
    }
    var session by remember { mutableStateOf<InspectionSessionEntity?>(null) }
    var resumable by remember { mutableStateOf<InspectionSessionEntity?>(null) }
    var loading by remember { mutableStateOf(true) }
    val availableDevicesFlow = remember(db) { db.deviceDao().observeAll() }
    val availableDevices by availableDevicesFlow.collectAsState(initial = emptyList())
    var selectedDeviceId by rememberSaveable { mutableStateOf<Long?>(null) }
    var devicePickerExpanded by rememberSaveable { mutableStateOf(false) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var permissionPermanent by rememberSaveable { mutableStateOf(false) }
    var cameraPermissionPreviouslyRequested by rememberSaveable { mutableStateOf(false) }
    var microphonePermissionPreviouslyRequested by rememberSaveable { mutableStateOf(false) }
    var bluetoothPermissionPreviouslyRequested by rememberSaveable { mutableStateOf(false) }
    var showPermissionSettingsDialog by rememberSaveable { mutableStateOf(false) }
    var hardwareReady by rememberSaveable { mutableStateOf(false) }
    var sensorDetected by rememberSaveable { mutableStateOf(false) }
    var sensorReading by rememberSaveable { mutableStateOf("") }
    var volumeUp by rememberSaveable { mutableStateOf(false) }
    var volumeDown by rememberSaveable { mutableStateOf(false) }
    var cameraResult by rememberSaveable { mutableStateOf(false) }
    var touchCells by rememberSaveable(stateSaver = listSaver<Set<Int>, Int>(save = { it.toList() }, restore = { it.toSet() })) { mutableStateOf(setOf<Int>()) }
    var multiTouchDetected by rememberSaveable { mutableStateOf(false) }
    var showDisplayTest by rememberSaveable { mutableStateOf(false) }
    var showTouchTest by rememberSaveable { mutableStateOf(false) }
    var showMultiTouchTest by rememberSaveable { mutableStateOf(false) }
    var showPowerPrompt by rememberSaveable { mutableStateOf(false) }
    var leftForPowerCycle by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf(context.getString(R.string.assistant_ready)) }
    var awaitingUserConfirmation by rememberSaveable { mutableStateOf(false) }
    var retrySignal by rememberSaveable { mutableIntStateOf(0) }
    var retryRequestedStepId by remember { mutableStateOf<String?>(null) }
    val currentSessionId = session?.id ?: -1L
    val recordsFlow = remember(db, currentSessionId) { db.auditTestRecordDao().observeForInspection(currentSessionId) }
    val records by recordsFlow.collectAsState(initial = emptyList())
    val index = session?.assistantIndex ?: 0
    val paused = session?.assistantPaused ?: false
    val step = assistantPlan.getOrNull(index)
    val cameraPermissionGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    val micPermissionGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val bluetoothPermissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    suspend fun advance(status: String, details: String, value: Double? = null, unit: String? = null) {
        val active = session ?: return
        val current = assistantPlan.getOrNull(active.assistantIndex) ?: return
        db.withTransaction {
            db.auditTestRecordDao().deleteForTest(active.id, current.id)
            db.auditTestRecordDao().insert(
                AuditTestRecordEntity(
                    inspectionId = active.id,
                    testId = current.id,
                    testName = current.title,
                    category = current.id.substringBefore(".").uppercase(),
                    status = status,
                    measuredValue = value,
                    unit = unit,
                    details = details,
                    limitation = context.getString(R.string.diagnostic_limitations),
                    evidenceSource = "RIDER_TEST_ASSISTANT",
                    confidence = if (status == "PASS" || status == "FAIL") 0.85f else 0.35f
                )
            )
            val next = active.assistantIndex + 1
            val finished = next >= assistantPlan.size
            val updated = active.copy(
                assistantIndex = next,
                assistantPaused = false,
                isCompleted = finished,
                completedAt = if (finished) System.currentTimeMillis() else null
            )
            db.inspectionDao().update(updated)
            session = updated
        }
        if (settings.hapticsEnabled) {
            val feedback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.KEYBOARD_TAP
            feedbackView.performHapticFeedback(feedback)
        }
        if (settings.soundEnabled) {
            runCatching { (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).playSoundEffect(AudioManager.FX_KEY_CLICK) }
        }
        retryRequestedStepId = null
        hardwareReady = false
        if (status != "SKIPPED") {
            permissionDenied = false
            permissionPermanent = false
        }
        sensorDetected = false
        sensorReading = ""
        volumeUp = false
        volumeDown = false
        cameraResult = false
        touchCells = emptySet()
        multiTouchDetected = false
        showDisplayTest = false
        showTouchTest = false
        showMultiTouchTest = false
        awaitingUserConfirmation = false
        message = if (status == "SKIPPED") context.getString(R.string.assistant_skip_next) else context.getString(R.string.assistant_saved_next, status)
    }

    fun startSession(existing: InspectionSessionEntity? = null) {
        scope.launch {
            loading = true
            try {
                if (existing != null) {
                    session = existing.copy(assistantPaused = false)
                    db.inspectionDao().update(existing.copy(assistantPaused = false))
                } else {
                    val selectedDevice = selectedDeviceId?.let { db.deviceDao().getById(it) }
                    val deviceId = selectedDevice?.id ?: db.withTransaction {
                        val matching = db.deviceDao().getAll().filter {
                            it.customerId == null &&
                                it.manufacturer.equals(Build.MANUFACTURER.orEmpty(), true) &&
                                it.model.equals(Build.MODEL.orEmpty(), true) &&
                                it.deviceName.equals(Build.DEVICE.orEmpty(), true)
                        }
                        val canonical = matching.minByOrNull { it.createdAt } ?: DeviceEntity(
                            manufacturer = Build.MANUFACTURER.orEmpty(),
                            model = Build.MODEL.orEmpty(),
                            deviceName = Build.DEVICE.orEmpty(),
                            androidVersion = Build.VERSION.RELEASE.orEmpty(),
                            sdkVersion = Build.VERSION.SDK_INT
                        ).let { it.copy(id = db.deviceDao().insert(it)) }
                        matching.filter { it.id != canonical.id }.forEach { duplicate ->
                            db.inspectionDao().reassignDevice(duplicate.id, canonical.id)
                            db.repairRecordDao().reassignDevice(duplicate.id, canonical.id)
                            db.technicianNoteDao().reassignDevice(duplicate.id, canonical.id)
                            db.comparisonRecordDao().reassignDevice(duplicate.id, canonical.id)
                            db.retestReminderDao().reassignDevice(duplicate.id, canonical.id)
                            db.deviceDao().deleteById(duplicate.id)
                        }
                        canonical.id
                    }
                    val id = db.inspectionDao().insert(
                        InspectionSessionEntity(
                            deviceId = deviceId,
                            title = context.getString(R.string.assistant_full_audit_title, DateFormat.getDateTimeInstance().format(Date())),
                            mode = "FULL_AUDIT_ASSISTANT",
                            assistantIndex = 0,
                            assistantPaused = false
                        )
                    )
                    session = db.inspectionDao().getById(id)
                }
            } catch (error: Exception) {
                message = context.getString(R.string.assistant_start_failed, error.localizedMessage ?: context.getString(R.string.unknown_error))
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        val existing = db.inspectionDao().getAll()
            .filter { it.mode == "FULL_AUDIT_ASSISTANT" && !it.isCompleted }
            .maxByOrNull { it.createdAt }
        resumable = existing
        loading = false
    }

    LaunchedEffect(session?.id, index, paused, step?.id, retrySignal, retryRequestedStepId, showPermissionSettingsDialog) {
        val active = session ?: return@LaunchedEffect
        val current = step ?: run {
            if (!active.isCompleted && active.assistantIndex >= assistantPlan.size) {
                val done = active.copy(isCompleted = true, assistantPaused = false, completedAt = System.currentTimeMillis())
                db.inspectionDao().update(done)
                session = done
            }
            return@LaunchedEffect
        }
        if (paused || active.isCompleted || showPermissionSettingsDialog) return@LaunchedEffect
        val prior = records.firstOrNull { it.testId == current.id }
        if (shouldSkipAssistantStep(prior?.status, retryRequestedStepId == current.id)) {
            db.inspectionDao().update(active.copy(assistantIndex = active.assistantIndex + 1))
            session = active.copy(assistantIndex = active.assistantIndex + 1)
            return@LaunchedEffect
        }
        if (current.kind == AssistantKind.AUTO) {
            val result = runCatching {
                when (current.id) {
                    "device.info" -> "PASS" to "${Build.MANUFACTURER} ${Build.MODEL}; Android ${Build.VERSION.RELEASE}; API ${Build.VERSION.SDK_INT}"
                    "battery.readings" -> {
                        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
                        val pct = if (level >= 0 && scale > 0) level * 100.0 / scale else null
                        if (pct == null) "UNAVAILABLE" to context.getString(R.string.assistant_battery_readings_unavailable)
                        else {
                            val temp = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
                            val voltage = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
                            val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
                            val batteryState = when (intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
                                BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
                                BatteryManager.BATTERY_STATUS_FULL -> "Full"
                                BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
                                BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
                                else -> "Unknown"
                            }
                            val health = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
                                BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
                                BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating reported"
                                BatteryManager.BATTERY_HEALTH_DEAD -> "Dead reported"
                                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over-voltage reported"
                                BatteryManager.BATTERY_HEALTH_COLD -> "Cold reported"
                                else -> "Unknown"
                            }
                            val source = when (plugged) {
                                BatteryManager.BATTERY_PLUGGED_AC -> "AC"
                                BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
                                else -> "Battery / unplugged"
                            }
                            "PASS" to "Level ${pct.toInt()}%; state $batteryState; health $health; temperature ${if (temp >= 0) temp / 10.0 else "n/a"} °C; voltage ${if (voltage >= 0) voltage else "n/a"} mV; source $source."
                        }
                    }
                    "storage.internal" -> {
                        val stat = StatFs(Environment.getDataDirectory().path)
                        val free = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
                        val total = stat.totalBytes / (1024.0 * 1024.0 * 1024.0)
                        "PASS" to "Available ${"%.2f".format(free)} GB of ${"%.2f".format(total)} GB."
                    }
                    "memory.ram" -> {
                        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                        val info = ActivityManager.MemoryInfo()
                        manager.getMemoryInfo(info)
                        "PASS" to "Available RAM ${info.availMem / (1024.0 * 1024.0)} MB; low-memory state ${info.lowMemory}."
                    }
                    "sensors.presence" -> {
                        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
                        val checks = listOf(
                            Sensor.TYPE_ACCELEROMETER to "Accelerometer",
                            Sensor.TYPE_GYROSCOPE to "Gyroscope",
                            Sensor.TYPE_MAGNETIC_FIELD to "Compass",
                            Sensor.TYPE_PROXIMITY to "Proximity",
                            Sensor.TYPE_LIGHT to "Ambient light"
                        )
                        val found = checks.filter { manager.getDefaultSensor(it.first) != null }.map { it.second }
                        if (found.isEmpty()) "UNAVAILABLE" to context.getString(R.string.assistant_no_supported_sensors)
                        else "PASS" to context.getString(R.string.assistant_available_sensors, found.joinToString())
                    }
                    "connectivity.wifi" -> {
                        val supported = context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI)
                        val enabled = runCatching { (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager).isWifiEnabled }.getOrDefault(false)
                        if (!supported) "UNAVAILABLE" to context.getString(R.string.assistant_wifi_hardware_unavailable)
                        else "PASS" to context.getString(R.string.assistant_wifi_radio_state, if (enabled) "enabled" else "disabled")
                    }
                    "connectivity.network" -> {
                        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                        val caps = manager.getNetworkCapabilities(manager.activeNetwork)
                        val transports = listOf(
                            NetworkCapabilities.TRANSPORT_WIFI to "Wi-Fi",
                            NetworkCapabilities.TRANSPORT_CELLULAR to "Cellular",
                            NetworkCapabilities.TRANSPORT_ETHERNET to "Ethernet",
                            NetworkCapabilities.TRANSPORT_BLUETOOTH to "Bluetooth"
                        ).filter { caps?.hasTransport(it.first) == true }.map { it.second }
                        "PASS" to if (transports.isEmpty()) context.getString(R.string.assistant_no_active_network) else "Active transport: ${transports.joinToString()}."
                    }
                    else -> "UNAVAILABLE" to context.getString(R.string.assistant_auto_check_unavailable)
                }
            }.getOrElse { "INCONCLUSIVE" to (it.localizedMessage ?: context.getString(R.string.assistant_android_unreliable_reading)) }
            advance(result.first, result.second)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val wasPreviouslyRequested = cameraPermissionPreviouslyRequested
        cameraPermissionPreviouslyRequested = true
        if (granted) { permissionDenied = false; permissionPermanent = false; hardwareReady = true }
        else {
            permissionDenied = true
            permissionPermanent = shouldOpenAppSettingsAfterDenial(wasPreviouslyRequested, shouldShowRequestPermissionRationale(context, Manifest.permission.CAMERA))
            scope.launch {
                advance("SKIPPED", context.getString(R.string.assistant_camera_permission_denied))
                if (permissionPermanent) showPermissionSettingsDialog = true
            }
        }
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val wasPreviouslyRequested = microphonePermissionPreviouslyRequested
        microphonePermissionPreviouslyRequested = true
        if (granted) { permissionDenied = false; permissionPermanent = false; hardwareReady = true }
        else {
            permissionDenied = true
            permissionPermanent = shouldOpenAppSettingsAfterDenial(wasPreviouslyRequested, shouldShowRequestPermissionRationale(context, Manifest.permission.RECORD_AUDIO))
            scope.launch {
                advance("SKIPPED", context.getString(R.string.assistant_microphone_permission_denied))
                if (permissionPermanent) showPermissionSettingsDialog = true
            }
        }
    }
    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val wasPreviouslyRequested = bluetoothPermissionPreviouslyRequested
        bluetoothPermissionPreviouslyRequested = true
        if (granted) { permissionDenied = false; permissionPermanent = false; hardwareReady = true }
        else {
            permissionDenied = true
            permissionPermanent = shouldOpenAppSettingsAfterDenial(wasPreviouslyRequested, shouldShowRequestPermissionRationale(context, Manifest.permission.BLUETOOTH_CONNECT))
            scope.launch {
                advance("SKIPPED", context.getString(R.string.assistant_bluetooth_permission_denied))
                if (permissionPermanent) showPermissionSettingsDialog = true
            }
        }
    }

    LaunchedEffect(step?.id, hardwareReady, paused, retrySignal, appInForeground, showPermissionSettingsDialog) {
        val current = step ?: return@LaunchedEffect
        if (paused || !appInForeground || showPermissionSettingsDialog) return@LaunchedEffect
        if (current.kind == AssistantKind.BLUETOOTH && bluetoothPermissionGranted && !hardwareReady) {
            hardwareReady = true
            return@LaunchedEffect
        }
        if (!hardwareReady) return@LaunchedEffect
        when (current.kind) {
            AssistantKind.BLUETOOTH -> {
                val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                val adapter = runCatching { manager?.adapter }.getOrNull()
                val enabled = runCatching { adapter?.isEnabled }.getOrNull()
                val status = classifyBluetoothAdapterState(adapter != null, enabled)
                val details = when (status) {
                    "UNAVAILABLE" -> context.getString(R.string.assistant_bluetooth_adapter_unavailable)
                    "PASS" -> "Bluetooth adapter is present and enabled; pairing and connection were not tested."
                    else -> if (adapter != null && enabled == false) {
                        "Bluetooth adapter is present but disabled; radio functionality was not verified."
                    } else {
                        "Bluetooth adapter state could not be read; functionality was not verified."
                    }
                }
                advance(status, details)
            }
            AssistantKind.FLASH -> {
                val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                val flashId = runCatching { cameraManager.cameraIdList.firstOrNull { cameraManager.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true } }.getOrNull()
                if (flashId == null) advance("UNAVAILABLE", context.getString(R.string.assistant_no_flash))
                else if (!cameraPermissionGranted) cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                else {
                    val torchStarted = runCatching { cameraManager.setTorchMode(flashId, true) }
                    if (torchStarted.isSuccess) {
                        try {
                            delay(1200)
                        } finally {
                            runCatching { cameraManager.setTorchMode(flashId, false) }
                        }
                        hardwareReady = false
                        awaitingUserConfirmation = true
                        message = context.getString(R.string.assistant_flash_prompt)
                    } else {
                        advance("INCONCLUSIVE", "Android could not activate the flash: ${torchStarted.exceptionOrNull()?.localizedMessage ?: "unknown error"}")
                    }
                }
            }
            AssistantKind.MICROPHONE -> {
                if (!micPermissionGranted) micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                else {
                    val file = File(context.cacheDir, "rider-assistant-${System.currentTimeMillis()}.m4a")
                    var recorder: MediaRecorder? = null
                    var player: MediaPlayer? = null
                    try {
                        recorder = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
                        recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
                        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                        recorder.setOutputFile(file.absolutePath)
                        recorder.prepare()
                        recorder.start()
                        delay(1300)
                        recorder.stop()
                        recorder.release()
                        recorder = null
                        player = MediaPlayer().apply { setDataSource(file.absolutePath); prepare(); start() }
                        delay(1600)
                        player.release()
                        player = null
                        file.delete()
                        hardwareReady = false
                        awaitingUserConfirmation = true
                        message = context.getString(R.string.assistant_microphone_prompt)
                    } catch (error: Exception) {
                        runCatching { recorder?.stop() }
                        runCatching { recorder?.release() }
                        runCatching { player?.release() }
                        file.delete()
                        if (error is CancellationException) throw error
                        advance("INCONCLUSIVE", "Microphone recording/playback did not complete: ${error.localizedMessage ?: "unknown error"}")
                    }
                }
            }
            AssistantKind.CAMERA -> {
                if (!cameraPermissionGranted) cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                else {
                    val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                    val desiredFacing = if (current.id == "camera.front") android.hardware.camera2.CameraCharacteristics.LENS_FACING_FRONT else android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK
                    val cameraId = runCatching {
                        cameraManager.cameraIdList.firstOrNull {
                            cameraManager.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) == desiredFacing
                        }
                    }.getOrNull()
                    if (cameraId == null) advance("UNAVAILABLE", context.getString(R.string.assistant_camera_not_exposed))
                    else {
                        try {
                            val opened = withTimeoutOrNull(10_000L) {
                                suspendCancellableCoroutine { continuation ->
                                    try {
                                        cameraManager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                                            override fun onOpened(camera: CameraDevice) {
                                                camera.close()
                                                if (continuation.isActive) continuation.resumeWith(Result.success(Unit))
                                            }
                                            override fun onDisconnected(camera: CameraDevice) {
                                                camera.close()
                                                if (continuation.isActive) continuation.resumeWith(Result.failure(IllegalStateException(context.getString(R.string.assistant_camera_disconnected))))
                                            }
                                            override fun onError(camera: CameraDevice, error: Int) {
                                                camera.close()
                                                if (continuation.isActive) continuation.resumeWith(Result.failure(IllegalStateException(context.getString(R.string.assistant_camera_initialization_error, error))))
                                            }
                                        }, Handler(Looper.getMainLooper()))
                                    } catch (error: Exception) {
                                        if (continuation.isActive) continuation.resumeWith(Result.failure(error))
                                    }
                                }
                            }
                            if (opened == null) {
                                advance("INCONCLUSIVE", context.getString(R.string.assistant_camera_open_timeout))
                            } else {
                                hardwareReady = false
                                awaitingUserConfirmation = true
                                message = context.getString(R.string.assistant_camera_prompt, context.getString(if (current.id == "camera.front") R.string.camera_front else R.string.camera_rear))
                            }
                        } catch (error: Exception) {
                            if (error is CancellationException) throw error
                            advance("INCONCLUSIVE", "Camera could not be opened: ${error.localizedMessage ?: "unknown error"}")
                        }
                    }
                }
            }
            else -> Unit
        }
    }

    LaunchedEffect(step?.id, paused, retrySignal, appInForeground, showMultiTouchTest, showPermissionSettingsDialog) {
        if (step?.kind == AssistantKind.MULTITOUCH && showMultiTouchTest && !paused && appInForeground) {
            delay(20000)
            if (!multiTouchDetected && session?.assistantIndex == index) {
                showMultiTouchTest = false
                advance("INCONCLUSIVE", "Two simultaneous touch pointers were not detected during the observation window.")
            }
        }
    }

    LaunchedEffect(step?.id, paused, retrySignal, appInForeground, showPermissionSettingsDialog) {
        val current = step ?: return@LaunchedEffect
        if (paused || !appInForeground || showPermissionSettingsDialog) return@LaunchedEffect
        if (current.kind == AssistantKind.SENSOR) {
            val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val sensor = manager.getDefaultSensor(assistantSensorType(current.id))
            if (sensor == null) {
                advance("UNAVAILABLE", "This sensor is not present or not exposed by Android.")
            } else {
                sensorDetected = false
                sensorReading = "Waiting for sensor movement…"
                delay(15000)
                if (!sensorDetected && session?.assistantIndex == index) {
                    advance("INCONCLUSIVE", "No significant sensor value change was detected during the observation window.")
                }
            }
        }
    }

    DisposableEffect(step?.id, paused, retrySignal, appInForeground, showPermissionSettingsDialog) {
        val current = step
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = if (current?.kind == AssistantKind.SENSOR) manager.getDefaultSensor(assistantSensorType(current.id)) else null
        var baseline: FloatArray? = null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val values = event.values.copyOf()
                sensorReading = values.take(3).joinToString { "%.2f".format(it) }
                val first = baseline
                if (first == null) baseline = values
                else {
                    val changed = values.indices.any { abs(values[it] - first.getOrElse(it) { values[it] }) > when (current?.id) {
                        "sensor.proximity" -> 0.5f
                        "sensor.light" -> 15f
                        else -> 0.25f
                    } }
                    if (changed && !sensorDetected) {
                        sensorDetected = true
                        scope.launch { advance("PASS", "Sensor reading changed after user movement; latest values: $sensorReading.") }
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (!paused && appInForeground && !showPermissionSettingsDialog && sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager.unregisterListener(listener) }
    }

    LaunchedEffect(step?.id, paused, appInForeground, showPermissionSettingsDialog) {
        if (step?.kind == AssistantKind.VOLUME && !paused && appInForeground && !showPermissionSettingsDialog) {
            volumeUp = false
            volumeDown = false
            AssistantKeyEvents.volumeCaptureEnabled = true
            val timeout = launch {
                delay(20000)
                if (session?.assistantIndex == index && !(volumeUp && volumeDown)) {
                    AssistantKeyEvents.volumeCaptureEnabled = false
                    advance("INCONCLUSIVE", "Both volume keys were not detected during the observation window.")
                }
            }
            AssistantKeyEvents.events.collectLatest { key ->
                if (key == "VOLUME_UP") volumeUp = true
                if (key == "VOLUME_DOWN") volumeDown = true
                if (volumeUp && volumeDown) {
                    timeout.cancel()
                    AssistantKeyEvents.volumeCaptureEnabled = false
                    advance("PASS", "Both physical volume keys were detected by the activity.")
                }
            }
        } else AssistantKeyEvents.volumeCaptureEnabled = false
    }

    DisposableEffect(step?.id, paused, appInForeground, showPermissionSettingsDialog) {
        var receiver: BroadcastReceiver? = null
        if (step?.kind == AssistantKind.CHARGER && !paused && appInForeground && !showPermissionSettingsDialog) {
            receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    if (intent?.action == Intent.ACTION_POWER_CONNECTED) {
                        scope.launch { advance("PASS", "Android reported a charger connection event.") }
                    }
                }
            }
            val filter = IntentFilter(Intent.ACTION_POWER_CONNECTED)
            if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            else @Suppress("DEPRECATION") context.registerReceiver(receiver, filter)
        }
        onDispose { if (receiver != null) runCatching { context.unregisterReceiver(receiver) } }
    }

    DisposableEffect(lifecycleOwner, step?.id, paused, retrySignal) {
        val current = step
        val observer = LifecycleEventObserver { _, event ->
            if (current?.kind == AssistantKind.POWER && !paused) {
                if (event == Lifecycle.Event.ON_STOP) leftForPowerCycle = true
                if (event == Lifecycle.Event.ON_RESUME && leftForPowerCycle) {
                    showPowerPrompt = true
                    leftForPowerCycle = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun requestPermissionForCurrent() {
        val current = step ?: return
        when (current.kind) {
            AssistantKind.BLUETOOTH -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) else hardwareReady = true
            AssistantKind.FLASH -> {
                val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                val flashId = runCatching { manager.cameraIdList.firstOrNull { manager.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true } }.getOrNull()
                if (flashId == null) scope.launch { advance("UNAVAILABLE", "No flashlight is exposed on this device.") }
                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
            AssistantKind.CAMERA -> {
                val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                val facing = if (current.id == "camera.front") android.hardware.camera2.CameraCharacteristics.LENS_FACING_FRONT else android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK
                val exists = runCatching { manager.cameraIdList.any { manager.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) == facing } }.getOrDefault(false)
                if (!exists) scope.launch { advance("UNAVAILABLE", "The requested camera is not exposed on this device.") }
                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
            AssistantKind.MICROPHONE -> {
                if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)) scope.launch { advance("UNAVAILABLE", "No microphone is exposed on this device.") }
                else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
            else -> Unit
        }
    }

    fun triggerConfirmTest() {
        val current = step ?: return
        scope.launch {
            when (current.id) {
                "vibration" -> {
                    val vibrator = if (Build.VERSION.SDK_INT >= 31) context.getSystemService(android.os.VibratorManager::class.java).defaultVibrator
                    else @Suppress("DEPRECATION") context.getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
                    if (!vibrator.hasVibrator()) advance("UNAVAILABLE", "No vibrator is exposed on this device.")
                    else {
                        if (Build.VERSION.SDK_INT >= 26) vibrator.vibrate(android.os.VibrationEffect.createOneShot(350, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                        else @Suppress("DEPRECATION") vibrator.vibrate(350L)
                        hardwareReady = false
                        awaitingUserConfirmation = true
                        message = context.getString(R.string.assistant_vibration_prompt)
                    }
                }
                "audio.speaker", "audio.earpiece" -> {
                    val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    val requiredOutput = if (current.id == "audio.earpiece") android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE else android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    val outputExists = runCatching { audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type == requiredOutput } }.getOrDefault(false)
                    if (!outputExists) {
                        advance("UNAVAILABLE", "The requested built-in audio output is not exposed on this device.")
                        return@launch
                    }
                    val oldMode = audio.mode
                    val oldCommunicationDevice = if (Build.VERSION.SDK_INT >= 31) audio.communicationDevice else null
                    @Suppress("DEPRECATION")
                    val oldSpeaker = if (Build.VERSION.SDK_INT < 31) audio.isSpeakerphoneOn else false
                    try {
                        if (current.id == "audio.earpiece") {
                            audio.mode = AudioManager.MODE_IN_COMMUNICATION
                            if (Build.VERSION.SDK_INT >= 31) {
                                val receiver = audio.availableCommunicationDevices.firstOrNull {
                                    it.type == android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                                } ?: throw IllegalStateException("The earpiece is not available for communication routing.")
                                check(audio.setCommunicationDevice(receiver)) { "Could not route audio to the earpiece." }
                            } else {
                                @Suppress("DEPRECATION")
                                audio.isSpeakerphoneOn = false
                            }
                        }
                        val tone = ToneGenerator(if (current.id == "audio.earpiece") AudioManager.STREAM_VOICE_CALL else AudioManager.STREAM_MUSIC, 85)
                        try {
                            check(tone.startTone(ToneGenerator.TONE_PROP_BEEP, 900)) { "The audio tone could not be started." }
                            delay(1000)
                            tone.stopTone()
                        } finally {
                            tone.release()
                        }
                    } finally {
                        if (current.id == "audio.earpiece") {
                            try {
                                if (Build.VERSION.SDK_INT >= 31) {
                                    runCatching {
                                        if (oldCommunicationDevice != null) audio.setCommunicationDevice(oldCommunicationDevice)
                                        else audio.clearCommunicationDevice()
                                    }
                                } else {
                                    @Suppress("DEPRECATION")
                                    runCatching { audio.isSpeakerphoneOn = oldSpeaker }
                                }
                            } finally {
                                // Always attempt mode restoration even if route restoration is rejected.
                                runCatching { audio.mode = oldMode }
                            }
                        }
                    }
                    hardwareReady = false
                    awaitingUserConfirmation = true
                    message = context.getString(if (current.id == "audio.earpiece") R.string.assistant_earpiece_prompt else R.string.assistant_speaker_prompt)
                }
                else -> Unit
            }
        }
    }

    fun retryFailed() {
        val active = session ?: return
        val failedRecord = records.firstOrNull { it.status == "FAIL" } ?: return
        val failedIndex = assistantPlan.indexOfFirst { it.id == failedRecord.testId }
        if (failedIndex < 0) return
        scope.launch {
            val updated = active.copy(assistantIndex = failedIndex, assistantPaused = false, isCompleted = false, completedAt = null)
            db.inspectionDao().update(updated)
            session = updated
            retrySignal++
            message = context.getString(R.string.assistant_retry_prompt)
        }
    }

    val currentIndex = index.coerceIn(0, assistantPlan.lastIndex)
    val passed = records.count { it.status == "PASS" }
    val failed = records.count { it.status == "FAIL" }
    val skipped = records.count { it.status == "SKIPPED" }
    val unavailable = records.count { it.status == "UNAVAILABLE" }
    val inconclusive = records.count { it.status == "INCONCLUSIVE" }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.assistant_title), style = MaterialTheme.typography.headlineSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        Text(stringResource(R.string.assistant_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.assistant_disclaimer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else if (session == null) {
            val available = resumable
            if (available != null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.assistant_unfinished), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.assistant_step_counter, available.title, available.assistantIndex + 1, assistantPlan.size))
                        TapHint(stringResource(R.string.tap_hint_start))
                        Button(onClick = { startSession(available) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.assistant_resume_session)) }
                    }
                }
            }
            OutlinedButton(onClick = { devicePickerExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                val selected = availableDevices.firstOrNull { it.id == selectedDeviceId }
                Text(selected?.let { stringResource(R.string.assistant_selected_device, it.label.ifBlank { it.manufacturer + " " + it.model }) } ?: stringResource(R.string.assistant_this_phone))
            }
            DropdownMenu(expanded = devicePickerExpanded, onDismissRequest = { devicePickerExpanded = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.assistant_this_phone)) }, onClick = { selectedDeviceId = null; devicePickerExpanded = false })
                availableDevices.forEach { device ->
                    DropdownMenuItem(
                        text = { Text(device.label.ifBlank { device.manufacturer + " " + device.model }) },
                        onClick = { selectedDeviceId = device.id; devicePickerExpanded = false }
                    )
                }
            }
            TapHint(stringResource(R.string.tap_hint_start))
            Button(onClick = { startSession() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.assistant_start_full)) }
            Text(message, style = MaterialTheme.typography.bodySmall)
        } else if (session?.isCompleted == true || index >= assistantPlan.size) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.assistant_complete), style = MaterialTheme.typography.titleLarge)
                    Text(session?.title.orEmpty())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.assistant_passed_count, passed))
                        Text(stringResource(R.string.assistant_failed_count, failed))
                        Text(stringResource(R.string.assistant_skipped_count, skipped))
                    }
                    Text(stringResource(R.string.assistant_unavailable_count, unavailable, inconclusive), style = MaterialTheme.typography.bodySmall)
                }
            }
            Button(onClick = { retryFailed() }, enabled = failed > 0, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.assistant_retry_failed)) }
            Button(onClick = { scope.launch { val active = session ?: return@launch; createAssistantPdf(context, db, active, db.auditTestRecordDao().getForInspection(active.id)) } }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.assistant_create_pdf)) }
            OutlinedButton(onClick = { navigate("dashboard") }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.assistant_back_audit)) }
        } else {
            val current = step ?: assistantPlan.last()
            LinearProgressIndicator(progress = { (index + if (records.any { it.testId == current.id }) 1f else 0f) / assistantPlan.size.toFloat() }, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.assistant_progress_count, index + 1, assistantPlan.size), style = MaterialTheme.typography.labelLarge)
                Text(current.group, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(34.dp).background(MaterialTheme.colorScheme.onSurface, RoundedCornerShape(2.dp)), contentAlignment = Alignment.Center) {
                        Text("R", color = MaterialTheme.colorScheme.background, style = MaterialTheme.typography.titleMedium)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.assistant_title), style = MaterialTheme.typography.labelLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Text(current.instruction, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(current.title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                        DiagnosticInfo(stringResource(R.string.assistant_info_body))
                    }
                    if (current.kind == AssistantKind.AUTO) {
                        Text(stringResource(R.string.assistant_reading), style = MaterialTheme.typography.bodySmall)
                    } else if (current.kind == AssistantKind.BLUETOOTH) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !bluetoothPermissionGranted) {
                            TapHint(stringResource(R.string.tap_hint_action))
                            Button(onClick = { requestPermissionForCurrent() }) { Text(stringResource(R.string.assistant_allow_bluetooth)) }
                        } else if (!hardwareReady) {
                            TapHint(stringResource(R.string.tap_hint_action))
                            Button(onClick = { hardwareReady = true }) { Text(stringResource(R.string.assistant_check_bluetooth)) }
                        }
                    } else if (current.kind == AssistantKind.FLASH || current.kind == AssistantKind.CAMERA || current.kind == AssistantKind.MICROPHONE) {
                        val granted = when (current.kind) {
                            AssistantKind.MICROPHONE -> micPermissionGranted
                            else -> cameraPermissionGranted
                        }
                        if (!granted) {
                            TapHint(stringResource(R.string.tap_hint_action))
                            Button(onClick = { requestPermissionForCurrent() }) {
                                Text(if (current.kind == AssistantKind.MICROPHONE) stringResource(R.string.assistant_allow_mic) else stringResource(R.string.assistant_allow_camera))
                            }
                        } else if (current.kind == AssistantKind.FLASH || current.kind == AssistantKind.CAMERA || current.kind == AssistantKind.MICROPHONE) {
                            TapHint(stringResource(R.string.tap_hint_action))
                            Button(onClick = {
                                if (current.kind == AssistantKind.FLASH || current.kind == AssistantKind.CAMERA || current.kind == AssistantKind.MICROPHONE) hardwareReady = true
                            }) { Text(stringResource(R.string.assistant_run_test)) }
                        }
                    } else if (current.kind == AssistantKind.CONFIRM) {
                        TapHint(stringResource(R.string.tap_hint_action))
                        Button(onClick = { triggerConfirmTest() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.assistant_run_test)) }
                    } else if (current.kind == AssistantKind.TOUCH) {
                        TapHint(stringResource(R.string.tap_hint_action))
                        Button(onClick = { showTouchTest = true; touchCells = emptySet() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.assistant_touch_grid)) }
                    } else if (current.kind == AssistantKind.MULTITOUCH) {
                        TapHint(stringResource(R.string.tap_hint_action))
                        Button(onClick = { showMultiTouchTest = true; multiTouchDetected = false }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.assistant_multitouch)) }
                    } else if (current.kind == AssistantKind.VOLUME) {
                        Text(stringResource(R.string.assistant_volume_values, stringResource(if (volumeUp) R.string.assistant_volume_detected else R.string.assistant_volume_waiting), stringResource(if (volumeDown) R.string.assistant_volume_detected else R.string.assistant_volume_waiting)))
                        Text(stringResource(R.string.assistant_both_keys))
                    } else if (current.kind == AssistantKind.SENSOR) {
                        Text(sensorReading.ifBlank { stringResource(R.string.assistant_sensor_wait) }, style = MaterialTheme.typography.bodySmall)
                        Text(stringResource(R.string.assistant_sensor_move), style = MaterialTheme.typography.bodySmall)
                    } else if (current.kind == AssistantKind.CHARGER) {
                        Text(stringResource(R.string.assistant_charger_wait))
                    } else if (current.kind == AssistantKind.DISPLAY) {
                        TapHint(stringResource(R.string.tap_hint_action))
                        Button(onClick = { showDisplayTest = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.assistant_display_test)) }
                    } else if (current.kind == AssistantKind.POWER) {
                        TapHint(stringResource(R.string.tap_hint_action))
                        Button(onClick = { leftForPowerCycle = false; showPowerPrompt = false; message = context.getString(R.string.assistant_power_prompt_message) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.assistant_power_check)) }
                    }
                    if (current.kind == AssistantKind.CONFIRM || current.kind == AssistantKind.FLASH || current.kind == AssistantKind.CAMERA || current.kind == AssistantKind.MICROPHONE) {
                        if (awaitingUserConfirmation) {
                            Text(message, style = MaterialTheme.typography.bodyMedium)
                            TapHint(stringResource(R.string.tap_hint_answer))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { scope.launch { advance("PASS", "User confirmed the triggered hardware check worked.") } }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.assistant_yes_pass)) }
                                OutlinedButton(onClick = { scope.launch { advance("FAIL", "User reported that the triggered hardware check did not work.") } }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.assistant_no_fail)) }
                            }
                        }
                    }
                    if (permissionDenied && permissionPermanent) {
                        TapHint(stringResource(R.string.tap_hint_action))
                        OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) { Text(stringResource(R.string.assistant_open_settings)) }
                    }
                    Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (paused) TapHint(stringResource(R.string.tap_hint_action))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { scope.launch { val active = session ?: return@launch; db.inspectionDao().update(active.copy(assistantPaused = !paused)); session = active.copy(assistantPaused = !paused) } }, modifier = Modifier.weight(1f)) { Text(if (paused) stringResource(R.string.assistant_resume_button) else stringResource(R.string.assistant_pause)) }
                OutlinedButton(onClick = { scope.launch { advance("SKIPPED", "User skipped this test.") } }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.assistant_skip)) }
                OutlinedButton(onClick = { scope.launch { val active = session ?: return@launch; retryRequestedStepId = current.id; db.auditTestRecordDao().deleteForTest(active.id, current.id); message = context.getString(R.string.assistant_current_test_reset); hardwareReady = false; retrySignal++ } }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.assistant_retry)) }
            }
            OutlinedButton(onClick = { scope.launch { val active = session ?: return@launch; val pausedSession = active.copy(assistantPaused = true); db.inspectionDao().update(pausedSession); session = pausedSession; navigate("dashboard") } }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.assistant_stop_save)) }
        }
    }

    if (showTouchTest) Dialog(onDismissRequest = { showTouchTest = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ImmersiveDialogSystemUi()
        Column(Modifier.fillMaxSize().background(Color.Black).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.assistant_touch_grid_count, touchCells.size), color = Color.White)
                TextButton(onClick = { showTouchTest = false }) { Text(stringResource(R.string.assistant_exit), color = Color.White) }
            }
            TouchGridSurface(modifier = Modifier.weight(1f).fillMaxWidth(), touchedCells = touchCells, onCellTouched = { touchCells = touchCells + it }, activeColor = Color(0xFF279B69), inactiveColor = Color(0xFF333333), gridColor = Color.White)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.assistant_marked_count, touchCells.size), color = Color.White)
                TextButton(onClick = { touchCells = emptySet() }) { Text(stringResource(R.string.assistant_reset), color = Color.White) }
                Button(enabled = touchCells.size == 30, onClick = { showTouchTest = false; scope.launch { advance("PASS", "All 30 touch-grid cells were touched.") } }) { Text(stringResource(R.string.assistant_complete_button)) }
            }
        }
    }

    if (showMultiTouchTest) Dialog(onDismissRequest = { showMultiTouchTest = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ImmersiveDialogSystemUi()
        Box(Modifier.fillMaxSize().background(Color(0xFF161616)).pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown()
                do {
                    val event = awaitPointerEvent()
                    if (event.changes.count { it.pressed } >= 2) {
                        multiTouchDetected = true
                        showMultiTouchTest = false
                        scope.launch { advance("PASS", "Two or more simultaneous touch pointers were detected.") }
                    }
                } while (event.changes.any { it.pressed } && !multiTouchDetected)
            }
        }, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (multiTouchDetected) stringResource(R.string.assistant_multitouch_detected) else stringResource(R.string.assistant_place_fingers), color = Color.White)
                TextButton(onClick = { showMultiTouchTest = false }) { Text(stringResource(R.string.assistant_exit), color = Color.White) }
            }
        }
    }

    if (showDisplayTest) Dialog(onDismissRequest = { showDisplayTest = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ImmersiveDialogSystemUi()
        val colours = listOf(Color.Black, Color.White, Color.Red, Color.Green, Color.Blue)
        val labels = listOf("BLACK", "WHITE", "RED", "GREEN", "BLUE")
        var colourIndex by rememberSaveable { mutableIntStateOf(0) }
        var askDefect by rememberSaveable { mutableStateOf(false) }
        Box(Modifier.fillMaxSize().background(colours[colourIndex]).clickable {
            if (colourIndex < colours.lastIndex) colourIndex++ else askDefect = true
        }) {
            if (!askDefect) Text(stringResource(R.string.assistant_tap_change, labels[colourIndex]), Modifier.align(Alignment.TopCenter).padding(20.dp), color = if (colourIndex == 1) Color.Black else Color.White)
            else Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.85f)).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.assistant_any_defect), color = Color.White)
                TapHint(stringResource(R.string.tap_hint_answer))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { showDisplayTest = false; scope.launch { advance("FAIL", "User reported a visible dead pixel, line or spot.") } }) { Text(stringResource(R.string.assistant_yes)) }
                    OutlinedButton(onClick = { showDisplayTest = false; scope.launch { advance("PASS", "User reported no visible dead pixel, line or spot.") } }) { Text(stringResource(R.string.assistant_no)) }
                }
            }
        }
    }

    if (showPermissionSettingsDialog) AlertDialog(
        onDismissRequest = { showPermissionSettingsDialog = false },
        title = { Text(stringResource(R.string.assistant_permission_blocked)) },
        text = { Text(stringResource(R.string.assistant_permission_body)) },
        confirmButton = {
            TextButton(onClick = {
                showPermissionSettingsDialog = false
                permissionDenied = false
                permissionPermanent = false
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text(stringResource(R.string.assistant_open_settings)) }
        },
        dismissButton = { TextButton(onClick = { showPermissionSettingsDialog = false; permissionDenied = false; permissionPermanent = false }) { Text(stringResource(R.string.assistant_continue)) } }
    )

    if (showPowerPrompt) AlertDialog(
        onDismissRequest = { showPowerPrompt = false },
        title = { Text(stringResource(R.string.assistant_power_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.assistant_power_body))
                TapHint(stringResource(R.string.tap_hint_answer))
            }
        },
        confirmButton = { TextButton(onClick = { showPowerPrompt = false; scope.launch { advance("PASS", "User confirmed successful lock and unlock using the power button.") } }) { Text(stringResource(R.string.assistant_yes_pass)) } },
        dismissButton = { TextButton(onClick = { showPowerPrompt = false; scope.launch { advance("FAIL", "User reported that lock/unlock did not work as expected.") } }) { Text(stringResource(R.string.assistant_no_fail)) } }
    )
}

private fun shouldShowRequestPermissionRationale(context: Context, permission: String): Boolean {
    var current: Context? = context
    while (current != null) {
        if (current is Activity) return current.shouldShowRequestPermissionRationale(permission)
        current = (current as? ContextWrapper)?.baseContext
    }
    return false
}

internal fun wrapAssistantPdfText(value: String, maxCharacters: Int = 90): List<String> {
    require(maxCharacters > 0) { "maxCharacters must be positive" }
    return value.split('\n').flatMap { paragraph ->
        if (paragraph.isBlank()) {
            listOf("")
        } else {
            val lines = mutableListOf<String>()
            var current = ""
            paragraph.trim().split(Regex("\\s+")).forEach { word ->
                if (word.length > maxCharacters) {
                    if (current.isNotEmpty()) {
                        lines += current
                        current = ""
                    }
                    val chunks = word.chunked(maxCharacters)
                    lines += chunks.dropLast(1)
                    current = chunks.last()
                } else {
                    val candidate = if (current.isEmpty()) word else "$current $word"
                    if (candidate.length > maxCharacters && current.isNotEmpty()) {
                        lines += current
                        current = word
                    } else {
                        current = candidate
                    }
                }
            }
            if (current.isNotEmpty()) lines += current
            lines
        }
    }
}

private fun assistantPdfStatus(context: Context, status: String): String = when (status.uppercase()) {
    "PASS", "MEASURED", "GUIDED" -> context.getString(R.string.assistant_passed_recorded)
    "FAIL", "FAILED", "CRITICAL" -> context.getString(R.string.assistant_failed_label)
    "SKIPPED" -> context.getString(R.string.assistant_skipped_label)
    "UNAVAILABLE" -> context.getString(R.string.assistant_unavailable_label)
    "INCONCLUSIVE" -> context.getString(R.string.assistant_inconclusive_label)
    "NOT_TESTED" -> context.getString(R.string.assistant_not_tested_label)
    else -> context.getString(R.string.assistant_inconclusive_label)
}

private suspend fun createAssistantPdf(context: Context, db: AuditDatabase, session: InspectionSessionEntity, records: List<AuditTestRecordEntity>) {
    val result = withContext(Dispatchers.IO) {
        runCatching {
            val directory = File(context.filesDir, "reports").apply { mkdirs() }
            val reference = UUID.randomUUID().toString()
            val fileName = "smartphone-audit-assistant-${session.id}-${System.currentTimeMillis()}-${UUID.randomUUID()}.pdf"
            val file = File(directory, fileName)
            val pdf = PdfDocument()
            try {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 12f }
                var pageNumber = 1
                var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
                var y = 42f
                fun line(value: String) {
                    wrapAssistantPdfText(value).forEach { wrapped ->
                        if (y > 790f) {
                            pdf.finishPage(page)
                            pageNumber++
                            page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
                            y = 42f
                        }
                        page.canvas.drawText(wrapped, 36f, y, paint)
                        y += 19f
                    }
                }
                line("SMARTPHONE AUDIT · RIDER")
                line("RIDER Test Assistant — Offline audit report")
                line("Reference: ${reference.take(8)}")
                line("Date: ${DateFormat.getDateTimeInstance().format(Date(session.createdAt))}")
                line("Inspection: ${session.id} · ${session.title}")
                line("Passed: ${records.count { it.status == "PASS" }}  Failed: ${records.count { it.status == "FAIL" }}  Skipped: ${records.count { it.status == "SKIPPED" }}")
                line("Unavailable: ${records.count { it.status == "UNAVAILABLE" }}  Inconclusive: ${records.count { it.status == "INCONCLUSIVE" }}")
                line("")
                records.forEach { record ->
                    line("${record.testName} — ${assistantPdfStatus(context, record.status)}")
                    if (record.details.isNotBlank()) line(record.details)
                }
                line("")
                line("This report records checks performed at a specific time. It is not a manufacturer certificate.")
                pdf.finishPage(page)
                file.outputStream().use { pdf.writeTo(it) }
            } finally { pdf.close() }
            val qr = "SMARTPHONE AUDIT\nDate: ${DateFormat.getDateInstance().format(Date(session.createdAt))}\nRef: ${reference.take(8)}\nPass: ${records.count { it.status == "PASS" }}\nFail: ${records.count { it.status == "FAIL" }}"
            db.reportRecordDao().insert(ReportRecordEntity(
                inspectionId = session.id, reportReference = reference, fileName = fileName,
                appVersion = "1.0.0", includeIdentifiers = false, includeNotes = false,
                includeMeasurements = true, qrPayload = qr
            ))
            file
        }
    }
    withContext(Dispatchers.Main) {
        result.onSuccess { file ->
            val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share audit report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { Toast.makeText(context, "PDF report failed: ${it.localizedMessage}", Toast.LENGTH_LONG).show() }
    }
}
