package com.rider.smartphoneaudit.core.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalBackupManagerInstrumentedTest {

    private fun newDatabase(): AuditDatabase {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return Room.inMemoryDatabaseBuilder(context, AuditDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    private suspend fun seedDatabase(database: AuditDatabase) {
        val customerId = database.customerDao().insert(CustomerEntity(name = "RIDER Test Customer"))
        val deviceId = database.deviceDao().insert(
            DeviceEntity(
                manufacturer = "RIDER",
                model = "Audit Test Device",
                deviceName = "Audit Test Device",
                androidVersion = "16",
                sdkVersion = 36,
                customerId = customerId
            )
        )
        val sessionId = database.inspectionDao().insert(
            InspectionSessionEntity(deviceId = deviceId, title = "Backup round-trip")
        )
        database.auditTestRecordDao().insert(
            AuditTestRecordEntity(
                inspectionId = sessionId,
                testId = "battery.level",
                testName = "Battery level",
                category = "BATTERY",
                status = "MEASURED",
                measuredValue = 87.0,
                unit = "%"
            )
        )
        database.repairRecordDao().insert(
            RepairRecordEntity(
                deviceId = deviceId,
                inspectionId = sessionId,
                title = "Battery inspection",
                customerId = customerId,
                customerReportedIssue = "Battery drains quickly"
            )
        )
        database.technicianNoteDao().insert(
            TechnicianNoteEntity(customerId = customerId, deviceId = deviceId, note = "Customer-approved test note")
        )
        database.reportRecordDao().insert(
            ReportRecordEntity(
                inspectionId = sessionId,
                reportReference = "RIDER-TEST-001",
                fileName = "rider-test-report.pdf",
                appVersion = "1.0.0",
                includeIdentifiers = false,
                includeNotes = false,
                includeMeasurements = true,
                qrPayload = "SMARTPHONE AUDIT"
            )
        )
        database.comparisonRecordDao().insert(
            ComparisonRecordEntity(
                deviceId = deviceId,
                beforeInspectionId = sessionId,
                afterInspectionId = sessionId,
                summary = "Baseline"
            )
        )
        database.retestReminderDao().insert(
            RetestReminderEntity(deviceId = deviceId, inspectionId = sessionId, dueAt = 2_000_000_000_000L)
        )
    }

    @Test
    fun backupRoundTripRestoresEveryRecordTypeAndRelationships() = runBlocking {
        val source = newDatabase()
        val restored = newDatabase()
        try {
            seedDatabase(source)
            val json = LocalBackupManager.exportJson(source)
            val result = LocalBackupManager.restoreJson(restored, json, BackupRestoreMode.REPLACE)

            assertEquals(1, result.customers)
            assertEquals(1, result.devices)
            assertEquals(1, result.sessions)
            assertEquals(1, result.tests)
            assertEquals(1, result.repairs)
            assertEquals(1, result.notes)
            assertEquals(1, restored.reportRecordDao().getAll().size)
            assertEquals(1, restored.comparisonRecordDao().getAll().size)
            assertEquals(1, restored.retestReminderDao().getAll().size)

            val device = restored.deviceDao().getAll().single()
            val session = restored.inspectionDao().getAll().single()
            assertEquals(restored.customerDao().getAll().single().id, device.customerId)
            assertEquals(device.id, session.deviceId)
            assertEquals(session.id, restored.auditTestRecordDao().getAll().single().inspectionId)
            assertEquals(device.id, restored.repairRecordDao().getAll().single().deviceId)
            assertEquals(session.id, restored.reportRecordDao().getAll().single().inspectionId)
            assertEquals(device.id, restored.comparisonRecordDao().getAll().single().deviceId)
            assertEquals(session.id, restored.retestReminderDao().getAll().single().inspectionId)
        } finally {
            source.close()
            restored.close()
        }
    }

    @Test
    fun mergeRestoreRemapsIdsInsteadOfOverwritingExistingRows() = runBlocking {
        val source = newDatabase()
        val target = newDatabase()
        try {
            seedDatabase(source)
            val existingCustomerId = target.customerDao().insert(CustomerEntity(name = "Existing customer"))
            target.deviceDao().insert(
                DeviceEntity(
                    manufacturer = "Existing",
                    model = "Existing device",
                    deviceName = "Existing device",
                    androidVersion = "16",
                    sdkVersion = 36,
                    customerId = existingCustomerId
                )
            )

            val json = LocalBackupManager.exportJson(source)
            LocalBackupManager.restoreJson(target, json, BackupRestoreMode.MERGE)

            assertEquals(2, target.customerDao().getAll().size)
            assertEquals(2, target.deviceDao().getAll().size)
            assertNotEquals(
                existingCustomerId,
                target.deviceDao().getAll().single { it.manufacturer == "RIDER" }.customerId
            )
            assertEquals(1, target.inspectionDao().getAll().size)
            assertEquals(1, target.auditTestRecordDao().getAll().size)
        } finally {
            source.close()
            target.close()
        }
    }

    @Test
    fun invalidBackupDoesNotChangeExistingDatabase() = runBlocking {
        val database = newDatabase()
        try {
            database.customerDao().insert(CustomerEntity(name = "Keep this customer"))
            val beforeCount = database.customerDao().getAll().size
            val error = runCatching {
                LocalBackupManager.restoreJson(database, """{"format":"wrong","schemaVersion":2}""", BackupRestoreMode.REPLACE)
            }.exceptionOrNull()

            assertTrue(error is IllegalArgumentException)
            assertEquals(beforeCount, database.customerDao().getAll().size)
            assertEquals("Keep this customer", database.customerDao().getAll().single().name)
        } finally {
            database.close()
        }
    }
}
