package com.rider.smartphoneaudit.feature.screens

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.hardware.usb.UsbManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

data class DeviceDiagnosticsState(
    val wifiSupported: Boolean = false,
    val wifiEnabled: Boolean? = null,
    val bluetoothSupported: Boolean = false,
    val bluetoothEnabled: Boolean? = null,
    val bluetoothPermissionNeeded: Boolean = false,
    val cellularConnected: Boolean = false,
    val gpsSupported: Boolean = false,
    val gpsEnabled: Boolean = false,
    val usbCount: Int = 0,
    val batteryLevel: Int = -1,
    val batteryScale: Int = -1,
    val batteryStatus: Int = -1,
    val batteryHealth: Int = -1,
    val batteryTemperature: Int = -1,
    val batteryVoltage: Int = -1,
    val plugged: Int = 0,
    val sensors: List<Sensor> = emptyList(),
    val cameraIds: List<String> = emptyList(),
    val flashCameraId: String? = null,
    val refreshedAt: Long = 0L
)

class DeviceDiagnosticsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application.applicationContext
    private val sensorManager = app.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val cameraManager = app.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val _state = MutableStateFlow(DeviceDiagnosticsState())
    val state: StateFlow<DeviceDiagnosticsState> = _state.asStateFlow()
    private val _sensorReadings = MutableStateFlow<Map<Int, String>>(emptyMap())
    val sensorReadings: StateFlow<Map<Int, String>> = _sensorReadings.asStateFlow()
    private var sensorListener: SensorEventListener? = null
    private val lastSensorUpdate = mutableMapOf<Int, Long>()
    private val refreshGeneration = AtomicInteger()

    init { refresh() }

    fun setTorch(enabled: Boolean): Boolean = runCatching {
        val id = _state.value.flashCameraId ?: return false
        cameraManager.setTorchMode(id, enabled)
        true
    }.getOrDefault(false)

    fun startSensorMonitoring() {
        val listener = sensorListener ?: object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val now = SystemClock.elapsedRealtime()
                if (now - (lastSensorUpdate[event.sensor.type] ?: 0L) >= 250L) {
                    lastSensorUpdate[event.sensor.type] = now
                    val reading = event.values.take(3).joinToString { String.format("%.2f", it) }
                    _sensorReadings.value = _sensorReadings.value + (event.sensor.type to reading)
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }.also { sensorListener = it }
        // A refresh may discover sensors after the user has already started the test.
        // Register the existing listener again so newly discovered sensors are not missed.
        _state.value.sensors.forEach { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
    }

    fun stopSensorMonitoring() {
        sensorListener?.let { sensorManager.unregisterListener(it) }
        sensorListener = null
    }

    override fun onCleared() {
        stopSensorMonitoring()
        super.onCleared()
    }

    fun refresh() {
        val requestGeneration = refreshGeneration.incrementAndGet()
        viewModelScope.launch(Dispatchers.IO) {
            val pm = app.packageManager
            val bluetoothPermissionNeeded = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                app.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            val battery = runCatching { app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
            val sensors = runCatching {
                sensorManager.getSensorList(Sensor.TYPE_ALL).filter {
                    it.type == Sensor.TYPE_ACCELEROMETER || it.type == Sensor.TYPE_GYROSCOPE ||
                        it.type == Sensor.TYPE_MAGNETIC_FIELD || it.type == Sensor.TYPE_PROXIMITY || it.type == Sensor.TYPE_LIGHT
                }
            }.getOrDefault(emptyList())
            val cameras = runCatching { cameraManager.cameraIdList.toList() }.getOrDefault(emptyList())
            val flashId = cameras.firstOrNull { id ->
                runCatching { cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }.getOrDefault(false)
            }
            val wifiEnabled = runCatching {
                (app.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled
            }.getOrNull()
            val bluetoothEnabled = if (bluetoothPermissionNeeded) null else runCatching {
                (app.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter?.isEnabled
            }.getOrNull()
            val capabilities = runCatching {
                val manager = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                manager.getNetworkCapabilities(manager.activeNetwork)
            }.getOrNull()
            val gpsEnabled = runCatching {
                (app.getSystemService(Context.LOCATION_SERVICE) as LocationManager).isProviderEnabled(LocationManager.GPS_PROVIDER)
            }.getOrDefault(false)
            val usbCount = runCatching { (app.getSystemService(Context.USB_SERVICE) as UsbManager).deviceList.size }.getOrDefault(0)
            if (refreshGeneration.get() != requestGeneration) return@launch
            _state.value = DeviceDiagnosticsState(
                wifiSupported = pm.hasSystemFeature(PackageManager.FEATURE_WIFI),
                wifiEnabled = wifiEnabled,
                bluetoothSupported = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH),
                bluetoothEnabled = bluetoothEnabled,
                bluetoothPermissionNeeded = bluetoothPermissionNeeded,
                cellularConnected = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true,
                gpsSupported = pm.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS),
                gpsEnabled = gpsEnabled,
                usbCount = usbCount,
                batteryLevel = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1,
                batteryScale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1,
                batteryStatus = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1,
                batteryHealth = battery?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1,
                batteryTemperature = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1,
                batteryVoltage = battery?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1,
                plugged = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0,
                sensors = sensors,
                cameraIds = cameras,
                flashCameraId = flashId,
                refreshedAt = System.currentTimeMillis()
            )
            withContext(Dispatchers.Main) {
                if (refreshGeneration.get() == requestGeneration && sensorListener != null) startSensorMonitoring()
            }
        }
    }
}
