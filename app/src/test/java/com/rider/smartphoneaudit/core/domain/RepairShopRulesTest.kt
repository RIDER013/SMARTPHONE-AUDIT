package com.rider.smartphoneaudit.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RepairShopRulesTest {
    @Test
    fun followsExpectedRepairJobLifecycle() {
        assertEquals("IN_PROGRESS", nextRepairStatus("OPEN"))
        assertEquals("READY", nextRepairStatus("IN_PROGRESS"))
        assertEquals("CLOSED", nextRepairStatus("READY"))
        assertEquals("CLOSED", nextRepairStatus("CLOSED"))
    }

    @Test
    fun validatesOnlySupportedRepairStatuses() {
        listOf("OPEN", "IN_PROGRESS", "READY", "CLOSED").forEach {
            assertTrue(isValidRepairStatus(it))
        }
        assertFalse(isValidRepairStatus("WAITING_FOR_PARTS"))
        assertFalse(isValidRepairStatus(""))
        assertEquals("CLOSED", nextRepairStatus("UNKNOWN"))
    }

    @Test
    fun repairLinkRequiresDeviceToBelongToSelectedCustomer() {
        assertTrue(isValidRepairLink(10L, 10L, 20L, null))
        assertFalse(isValidRepairLink(10L, 11L, 20L, null))
        assertFalse(isValidRepairLink(10L, null, 20L, null))
    }

    @Test
    fun linkedInspectionMustBelongToSelectedDevice() {
        assertTrue(isValidRepairLink(10L, 10L, 20L, 20L))
        assertFalse(isValidRepairLink(10L, 10L, 20L, 21L))
    }

}
