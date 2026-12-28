package com.rider.smartphoneaudit.core.data

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class RepairShopWorkflowInstrumentedTest {
    @Test
    fun customerDeviceInspectionAndRepairRecordsPersistAndCanBeRemovedTogether() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AuditDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val customerId = database.customerDao().insert(CustomerEntity(name = "RIDER Workshop", phone = "0000000000"))
            val deviceId = database.deviceDao().insert(
                DeviceEntity(
                    manufacturer = "RIDER",
                    model = "Workshop Device",
                    deviceName = "Workshop Device",
                    androidVersion = "16",
                    sdkVersion = 36,
                    customerId = customerId
                )
            )
            val sessionId = database.inspectionDao().insert(
                InspectionSessionEntity(deviceId = deviceId, title = "Workshop intake")
            )
            val jobId = database.repairRecordDao().insert(
                RepairRecordEntity(
                    deviceId = deviceId,
                    inspectionId = sessionId,
                    customerId = customerId,
                    title = "Diagnostic service",
                    customerReportedIssue = "Intermittent charging",
                    status = "OPEN"
                )
            )
            val original = database.repairRecordDao().getById(jobId)
            assertNotNull(original)
            database.repairRecordDao().update(
                original!!.copy(status = "IN_PROGRESS", technician = "Technician A", workSummary = "Inspection started")
            )
            val updated = database.repairRecordDao().getById(jobId)
            assertEquals("IN_PROGRESS", updated?.status)
            assertEquals(customerId, updated?.customerId)
            assertEquals(deviceId, updated?.deviceId)
            assertEquals(sessionId, updated?.inspectionId)

            database.technicianNoteDao().insert(
                TechnicianNoteEntity(customerId = customerId, deviceId = deviceId, note = "Customer approved diagnostics")
            )
            database.withTransaction {
                database.auditTestRecordDao().deleteForInspection(sessionId)
                database.reportRecordDao().deleteForInspection(sessionId)
                database.retestReminderDao().deleteForInspection(sessionId)
                database.comparisonRecordDao().deleteForDevice(deviceId)
                database.retestReminderDao().deleteForDevice(deviceId)
                database.repairRecordDao().deleteForDevice(deviceId)
                database.technicianNoteDao().deleteForDevice(deviceId)
                database.inspectionDao().deleteForDevice(deviceId)
                database.deviceDao().deleteById(deviceId)
                database.repairRecordDao().deleteForCustomer(customerId)
                database.technicianNoteDao().deleteForCustomer(customerId)
                database.customerDao().deleteById(customerId)
            }
            assertEquals(0, database.customerDao().getAll().size)
            assertEquals(0, database.deviceDao().getAll().size)
            assertEquals(0, database.inspectionDao().getAll().size)
            assertEquals(0, database.repairRecordDao().getAll().size)
            assertEquals(0, database.technicianNoteDao().getAll().size)
        } finally {
            database.close()
        }
    }
}
