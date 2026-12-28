package com.rider.smartphoneaudit.feature.screens

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceDiagnosticsInstrumentedTest {
    @Test
    fun refreshAndSensorMonitoringHandleAvailableAndMissingHardware() = runBlocking {
        val application = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
        val store = ViewModelStore()
        try {
            val viewModel = ViewModelProvider(
                store,
                ViewModelProvider.AndroidViewModelFactory.getInstance(application)
            )[DeviceDiagnosticsViewModel::class.java]

            val initial = withTimeout(15_000) {
                viewModel.state.first { it.refreshedAt > 0L }
            }
            assertTrue(initial.batteryLevel == -1 || initial.batteryLevel in 0..100)
            assertTrue(initial.cameraIds.distinct().size == initial.cameraIds.size)

            viewModel.startSensorMonitoring()
            delay(300)
            viewModel.stopSensorMonitoring()
            delay(20)
            viewModel.refresh()

            val refreshed = withTimeout(15_000) {
                viewModel.state.first { it.refreshedAt > initial.refreshedAt }
            }
            assertTrue(refreshed.refreshedAt >= initial.refreshedAt)
        } finally {
            store.clear()
        }
    }
}
