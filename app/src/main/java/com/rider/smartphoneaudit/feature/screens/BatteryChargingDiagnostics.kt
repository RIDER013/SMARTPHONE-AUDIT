package com.rider.smartphoneaudit.feature.screens

import android.content.Context
import android.os.BatteryManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import android.app.Application
import com.rider.smartphoneaudit.R

@Composable
fun BatteryChargingDiagnostics(context: Context) {
    val diagnostics: DeviceDiagnosticsViewModel = viewModel(
        factory = viewModelFactory { initializer { DeviceDiagnosticsViewModel(context.applicationContext as Application) } }
    )
    val state by diagnostics.state.collectAsStateWithLifecycle()
    val percent = if (state.batteryLevel >= 0 && state.batteryScale > 0)
        "${state.batteryLevel * 100 / state.batteryScale}%" else stringResource(R.string.value_unavailable)
    val status = stringResource(when (state.batteryStatus) {
        BatteryManager.BATTERY_STATUS_CHARGING -> R.string.battery_charging
        BatteryManager.BATTERY_STATUS_FULL -> R.string.battery_full
        BatteryManager.BATTERY_STATUS_DISCHARGING -> R.string.battery_discharging
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> R.string.battery_not_charging
        else -> R.string.connectivity_unknown
    })
    val health = stringResource(when (state.batteryHealth) {
        BatteryManager.BATTERY_HEALTH_GOOD -> R.string.battery_health_good
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> R.string.battery_health_overheat
        BatteryManager.BATTERY_HEALTH_DEAD -> R.string.battery_health_dead
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> R.string.battery_health_over_voltage
        BatteryManager.BATTERY_HEALTH_COLD -> R.string.battery_health_cold
        else -> R.string.value_unavailable
    })
    val temperature = if (state.batteryTemperature >= 0) String.format("%.1f °C", state.batteryTemperature / 10f) else stringResource(R.string.value_unavailable)
    val voltage = if (state.batteryVoltage > 0) "${state.batteryVoltage} mV" else stringResource(R.string.value_unavailable)
    val source = stringResource(when {
        state.plugged and BatteryManager.BATTERY_PLUGGED_AC != 0 -> R.string.charge_source_ac
        state.plugged and BatteryManager.BATTERY_PLUGGED_USB != 0 -> R.string.charge_source_usb
        state.plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS != 0 -> R.string.charge_source_wireless
        else -> R.string.charge_source_battery
    })

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.battery), style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(stringResource(R.string.battery_short_instruction), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                DiagnosticInfo(stringResource(R.string.battery_charge_limitation))
            }
            Text(stringResource(R.string.battery_charge_status, percent, status))
            Text(stringResource(R.string.battery_health_status, health, temperature, voltage))
            Text(stringResource(R.string.charging_source_value, source))
            Button(onClick = diagnostics::refresh, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.connectivity_refresh, 0))
            }
        }
    }
}
