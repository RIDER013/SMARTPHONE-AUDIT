package com.rider.smartphoneaudit.feature.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class RiderTestAssistantRulesTest {
    @Test
    fun enabledBluetoothAdapterPassesStateCheck() {
        assertEquals("PASS", classifyBluetoothAdapterState(adapterPresent = true, enabled = true))
    }

    @Test
    fun disabledBluetoothAdapterIsInconclusiveNotPassed() {
        assertEquals("INCONCLUSIVE", classifyBluetoothAdapterState(adapterPresent = true, enabled = false))
    }

    @Test
    fun missingBluetoothAdapterIsUnavailable() {
        assertEquals("UNAVAILABLE", classifyBluetoothAdapterState(adapterPresent = false, enabled = null))
    }

    @Test
    fun unreadableBluetoothAdapterStateIsInconclusive() {
        assertEquals("INCONCLUSIVE", classifyBluetoothAdapterState(adapterPresent = true, enabled = null))
    }
}
