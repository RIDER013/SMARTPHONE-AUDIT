package com.rider.smartphoneaudit.feature.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.app.Application
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.rider.smartphoneaudit.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.os.SystemClock
import androidx.compose.runtime.mutableLongStateOf

@Composable
fun AdditionalHardwareDiagnostics(context: Context) {
    val scope = rememberCoroutineScope()
    val diagnostics: DeviceDiagnosticsViewModel = viewModel(
        factory = viewModelFactory { initializer { DeviceDiagnosticsViewModel(context.applicationContext as Application) } }
    )
    val diagnosticsState by diagnostics.state.collectAsStateWithLifecycle()
    val flashCameraId = diagnosticsState.flashCameraId
    var cameraGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { cameraGranted = it }
    var torchOn by remember { mutableStateOf(false) }
    var torchMessage by rememberSaveable { mutableStateOf(context.getString(R.string.torch_not_tested)) }

    DisposableEffect(torchOn, flashCameraId, cameraGranted) {
        if (flashCameraId != null && cameraGranted) {
            try {
                if (!diagnostics.setTorch(torchOn)) throw IllegalStateException("Torch unavailable")
                torchMessage = context.getString(if (torchOn) R.string.torch_on else R.string.torch_off)
            } catch (error: Exception) {
                torchOn = false
                torchMessage = context.getString(R.string.torch_unavailable)
            }
        }
        onDispose {
            if (torchOn && flashCameraId != null) {
                diagnostics.setTorch(false)
            }
        }
    }

    var audioMessage by rememberSaveable { mutableStateOf(context.getString(R.string.audio_test_not_run)) }
    fun playAudioTone(stream: Int, successText: String, routeToEarpiece: Boolean = false) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val previousMode = audioManager.mode
        val previousCommunicationDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) audioManager.communicationDevice else null
        @Suppress("DEPRECATION")
        val previousSpeakerphone = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) audioManager.isSpeakerphoneOn else false
        var tone: ToneGenerator? = null

        fun restoreAudioRoute() {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching {
                        if (previousCommunicationDevice != null) audioManager.setCommunicationDevice(previousCommunicationDevice)
                        else audioManager.clearCommunicationDevice()
                    }
                } else {
                    @Suppress("DEPRECATION")
                    runCatching { audioManager.isSpeakerphoneOn = previousSpeakerphone }
                }
            } finally {
                // A route restoration failure must never prevent restoring the previous mode.
                runCatching { audioManager.mode = previousMode }
            }
        }

        try {
            if (routeToEarpiece) {
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val earpiece = audioManager.availableCommunicationDevices.firstOrNull {
                        it.type == android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                    } ?: throw IllegalStateException("The earpiece is not available for communication routing.")
                    check(audioManager.setCommunicationDevice(earpiece)) { "Could not route audio to the earpiece." }
                } else {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = false
                }
            }
            tone = ToneGenerator(stream, 85)
            val started = tone.startTone(ToneGenerator.TONE_PROP_BEEP, 650)
            if (!started) {
                tone.release()
                audioMessage = context.getString(R.string.audio_test_unavailable)
                if (routeToEarpiece) restoreAudioRoute()
            } else {
                audioMessage = successText
                val activeTone = tone
                scope.launch {
                    try {
                        delay(750)
                        activeTone.stopTone()
                    } finally {
                        activeTone.release()
                        if (routeToEarpiece) restoreAudioRoute()
                    }
                }
            }
        } catch (_: Exception) {
            runCatching { tone?.release() }
            if (routeToEarpiece) runCatching { restoreAudioRoute() }
            audioMessage = context.getString(R.string.audio_test_unavailable)
        }
    }

    val vibrator = remember {
        if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }
    var vibrationMessage by rememberSaveable { mutableStateOf(context.getString(R.string.vibration_not_tested)) }

    val monitoredSensors = diagnosticsState.sensors
    var sensorTestRunning by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                cameraGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            }
            if (event == Lifecycle.Event.ON_STOP) {
                torchOn = false
                sensorTestRunning = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val sensorSamples by diagnostics.sensorReadings.collectAsStateWithLifecycle()
    DisposableEffect(sensorTestRunning) {
        if (sensorTestRunning) diagnostics.startSensorMonitoring() else diagnostics.stopSensorMonitoring()
        onDispose { diagnostics.stopSensorMonitoring() }
    }

    val focusRequester = remember { FocusRequester() }
    var volumeMessage by rememberSaveable { mutableStateOf(context.getString(R.string.volume_test_instructions)) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.additional_hardware_tests), style = MaterialTheme.typography.titleLarge)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(stringResource(R.string.flashlight_test), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); DiagnosticInfo(stringResource(R.string.flashlight_unavailable)) }
                Text(stringResource(R.string.flashlight_short_instruction), style = MaterialTheme.typography.bodySmall)

                if (flashCameraId == null) {
                    Text(stringResource(R.string.flashlight_unavailable))
                } else if (!cameraGranted) {
                    Button(onClick = { cameraPermission.launch(Manifest.permission.CAMERA) }) { Text(stringResource(R.string.allow_camera_for_flash)) }
                } else {
                    Button(onClick = { torchOn = !torchOn }) { Text(if (torchOn) stringResource(R.string.turn_flashlight_off) else stringResource(R.string.turn_flashlight_on)) }
                }
                Text(torchMessage, style = MaterialTheme.typography.bodySmall)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(stringResource(R.string.audio_output_tests), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); DiagnosticInfo(stringResource(R.string.audio_confirmation_note)) }
                Text(stringResource(R.string.audio_short_instruction), style = MaterialTheme.typography.bodySmall)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { playAudioTone(AudioManager.STREAM_MUSIC, context.getString(R.string.speaker_tone_played)) }) { Text(stringResource(R.string.test_speaker)) }
                    OutlinedButton(onClick = { playAudioTone(AudioManager.STREAM_VOICE_CALL, context.getString(R.string.earpiece_tone_played), routeToEarpiece = true) }) { Text(stringResource(R.string.test_earpiece)) }
                }
                Text(audioMessage, style = MaterialTheme.typography.bodySmall)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(stringResource(R.string.vibration_test), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); DiagnosticInfo(stringResource(R.string.vibration_triggered_confirm)) }
                Text(stringResource(R.string.vibration_short_instruction), style = MaterialTheme.typography.bodySmall)

                Button(onClick = {
                    if (!vibrator.hasVibrator()) {
                        vibrationMessage = context.getString(R.string.vibration_unavailable)
                    } else {
                        try {
                            triggerVibration(vibrator)
                            vibrationMessage = context.getString(R.string.vibration_triggered_confirm)
                        } catch (_: Exception) {
                            vibrationMessage = context.getString(R.string.vibration_unavailable)
                        }
                    }
                }) { Text(stringResource(R.string.play_vibration)) }
                Text(vibrationMessage, style = MaterialTheme.typography.bodySmall)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(stringResource(R.string.volume_buttons_test), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); DiagnosticInfo(stringResource(R.string.volume_test_limitation)) }
                Text(stringResource(R.string.volume_short_instruction), style = MaterialTheme.typography.bodySmall)

                OutlinedButton(
                    onClick = { focusRequester.requestFocus(); volumeMessage = context.getString(R.string.press_volume_buttons_now) },
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown) {
                            when (event.key) {
                                Key.VolumeUp -> { volumeMessage = context.getString(R.string.volume_up_detected); true }
                                Key.VolumeDown -> { volumeMessage = context.getString(R.string.volume_down_detected); true }
                                else -> false
                            }
                        } else false
                    }.focusable()
                ) { Text(stringResource(R.string.activate_volume_test)) }
                Text(volumeMessage, style = MaterialTheme.typography.bodySmall)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(stringResource(R.string.live_sensor_tests), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); DiagnosticInfo(stringResource(R.string.sensor_test_limitation)) }
                Text(stringResource(R.string.sensor_short_instruction), style = MaterialTheme.typography.bodySmall)

                Button(onClick = { sensorTestRunning = !sensorTestRunning }) {
                    Text(if (sensorTestRunning) stringResource(R.string.stop_sensor_test) else stringResource(R.string.start_sensor_test))
                }
                if (monitoredSensors.isEmpty()) {
                    Text(stringResource(R.string.no_supported_sensors))
                } else {
                    monitoredSensors.forEach { sensor ->
                        Text(sensor.name, style = MaterialTheme.typography.labelLarge)
                        Text(sensorSamples[sensor.type] ?: stringResource(R.string.waiting_for_sensor_data), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun triggerVibration(vibrator: Vibrator) {
    if (Build.VERSION.SDK_INT >= 26) {
        vibrator.vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE))
    } else {
        vibrator.vibrate(300L)
    }
}
