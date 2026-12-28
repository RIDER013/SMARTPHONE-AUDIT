package com.rider.smartphoneaudit.core.data

import android.util.Base64
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject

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
            assertEquals(1, result.reports)
            assertEquals(1, result.comparisons)
            assertEquals(1, result.reminders)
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
    @Test
    fun backupRoundTripRestoresActualPdfFilesWithSafeNewNames() = runBlocking {
        val source = newDatabase()
        val restored = newDatabase()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sourceReports = File(context.cacheDir, "backup-source-${System.nanoTime()}").apply { mkdirs() }
        val restoredReports = File(context.cacheDir, "backup-restored-${System.nanoTime()}").apply { mkdirs() }
        val pdfBytes = "%PDF-1.4\\nRIDER report fixture\\n%%EOF".toByteArray(Charsets.US_ASCII)
        try {
            seedDatabase(source)
            File(sourceReports, "rider-test-report.pdf").writeBytes(pdfBytes)

            val json = LocalBackupManager.exportJson(source, sourceReports)
            val result = LocalBackupManager.restoreJson(restored, json, BackupRestoreMode.REPLACE, restoredReports)

            assertEquals(1, result.reports)
            val report = restored.reportRecordDao().getAll().single()
            assertTrue(LocalBackupManager.isSafeReportFileName(report.fileName))
            assertTrue(report.fileName != "rider-test-report.pdf")
            assertTrue(File(restoredReports, report.fileName).isFile)
            assertTrue(File(restoredReports, report.fileName).readBytes().contentEquals(pdfBytes))

            val firstRestoredName = report.fileName
            LocalBackupManager.restoreJson(restored, json, BackupRestoreMode.REPLACE, restoredReports)
            val replacedReport = restored.reportRecordDao().getAll().single()
            assertTrue(!File(restoredReports, firstRestoredName).exists())
            assertTrue(File(restoredReports, replacedReport.fileName).readBytes().contentEquals(pdfBytes))

            LocalBackupManager.restoreJson(restored, json, BackupRestoreMode.MERGE, restoredReports)
            val mergedReports = restored.reportRecordDao().getAll()
            assertEquals(2, mergedReports.size)
            assertEquals(2, mergedReports.map { it.fileName }.distinct().size)
            assertTrue(mergedReports.all { File(restoredReports, it.fileName).isFile })
        } finally {
            source.close()
            restored.close()
            sourceReports.deleteRecursively()
            restoredReports.deleteRecursively()
        }
    }

    @Test
    fun invalidPdfPayloadIsRejectedBeforeReplaceChangesDatabase() = runBlocking {
        val source = newDatabase()
        val target = newDatabase()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sourceReports = File(context.cacheDir, "backup-invalid-${System.nanoTime()}").apply { mkdirs() }
        val restoredReports = File(context.cacheDir, "backup-invalid-restore-${System.nanoTime()}").apply { mkdirs() }
        try {
            seedDatabase(source)
            File(sourceReports, "rider-test-report.pdf").writeBytes("%PDF-1.4\\nvalid fixture".toByteArray(Charsets.US_ASCII))
            val root = JSONObject(LocalBackupManager.exportJson(source, sourceReports))
            root.getJSONArray("reportFiles").getJSONObject(0).put(
                "contentBase64",
                Base64.encodeToString("not a PDF".toByteArray(Charsets.US_ASCII), Base64.NO_WRAP)
            )
            target.customerDao().insert(CustomerEntity(name = "Keep existing data"))
            val error = runCatching {
                LocalBackupManager.restoreJson(target, root.toString(), BackupRestoreMode.REPLACE, restoredReports)
            }.exceptionOrNull()

            assertTrue(error is IllegalArgumentException)
            assertEquals("Keep existing data", target.customerDao().getAll().single().name)
            assertTrue(restoredReports.listFiles().isNullOrEmpty())
        } finally {
            source.close()
            target.close()
            sourceReports.deleteRecursively()
            restoredReports.deleteRecursively()
        }
    }
    @Test
    fun unknownRepairStatusIsRejectedBeforeReplaceChangesDatabase() = runBlocking {
        val source = newDatabase()
        val target = newDatabase()
        try {
            seedDatabase(source)
            val root = JSONObject(LocalBackupManager.exportJson(source))
            root.getJSONArray("repairs").getJSONObject(0).put("status", "WAITING_FOR_UNKNOWN_STATE")
            target.customerDao().insert(CustomerEntity(name = "Keep existing data"))

            val error = runCatching {
                LocalBackupManager.restoreJson(target, root.toString(), BackupRestoreMode.REPLACE)
            }.exceptionOrNull()

            assertTrue(error is IllegalArgumentException)
            assertEquals("Keep existing data", target.customerDao().getAll().single().name)
            assertEquals(0, target.deviceDao().getAll().size)
        } finally {
            source.close()
            target.close()
        }
    }

    @Test
    fun legacyVersionOneBackupRestoresWithDefaultAssistantProgress() = runBlocking {
        val source = newDatabase()
        val restored = newDatabase()
        try {
            seedDatabase(source)
            val root = JSONObject(LocalBackupManager.exportJson(source))
            root.put("schemaVersion", 1)
            root.getJSONArray("sessions").getJSONObject(0).apply {
                remove("assistantIndex")
                remove("assistantPaused")
            }
            root.remove("reports")
            root.remove("comparisons")
            root.remove("reminders")
            root.remove("reportFiles")

            LocalBackupManager.restoreJson(restored, root.toString(), BackupRestoreMode.REPLACE)

            assertEquals(1, restored.inspectionDao().getAll().size)
            assertEquals(0, restored.inspectionDao().getAll().single().assistantIndex)
            assertEquals(false, restored.inspectionDao().getAll().single().assistantPaused)
            assertEquals(0, restored.reportRecordDao().getAll().size)
        } finally {
            source.close()
            restored.close()
        }
    }

    @Test
    fun negativeAssistantProgressIsRejectedBeforeReplaceChangesDatabase() = runBlocking {
        val source = newDatabase()
        val target = newDatabase()
        try {
            seedDatabase(source)
            val root = JSONObject(LocalBackupManager.exportJson(source))
            root.getJSONArray("sessions").getJSONObject(0).put("assistantIndex", -1)
            target.customerDao().insert(CustomerEntity(name = "Keep existing data"))

            val error = runCatching {
                LocalBackupManager.restoreJson(target, root.toString(), BackupRestoreMode.REPLACE)
            }.exceptionOrNull()

            assertTrue(error is IllegalArgumentException)
            assertEquals("Keep existing data", target.customerDao().getAll().single().name)
            assertEquals(0, target.deviceDao().getAll().size)
        } finally {
            source.close()
            target.close()
        }
    }

    @Test
    fun pdfBackupWithoutRestoreDirectoryIsRejectedBeforeDatabaseChanges() = runBlocking {
        val source = newDatabase()
        val target = newDatabase()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sourceReports = File(context.cacheDir, "backup-no-destination-${System.nanoTime()}").apply { mkdirs() }
        try {
            seedDatabase(source)
            File(sourceReports, "rider-test-report.pdf").writeBytes("%PDF-1.4\\nvalid fixture".toByteArray(Charsets.US_ASCII))
            val json = LocalBackupManager.exportJson(source, sourceReports)
            target.customerDao().insert(CustomerEntity(name = "Keep existing data"))

            val error = runCatching {
                LocalBackupManager.restoreJson(target, json, BackupRestoreMode.REPLACE)
            }.exceptionOrNull()

            assertTrue(error is IllegalArgumentException)
            assertEquals("Keep existing data", target.customerDao().getAll().single().name)
            assertEquals(0, target.deviceDao().getAll().size)
        } finally {
            source.close()
            target.close()
            sourceReports.deleteRecursively()
        }
    }



    @Test
    fun mergeWithoutPdfBytesUsesMissingPlaceholderInsteadOfExistingLocalPdf() = runBlocking {
        val source = newDatabase()
        val target = newDatabase()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val targetReports = File(context.cacheDir, "backup-merge-missing-${System.nanoTime()}").apply { mkdirs() }
        try {
            seedDatabase(source)
            seedDatabase(target)
            val existing = target.reportRecordDao().getAll().single()
            val existingPdf = File(targetReports, existing.fileName).apply {
                writeBytes("%PDF-1.4\\nTARGET PDF".toByteArray(Charsets.US_ASCII))
            }

            // No reportsDirectory means this legacy-style backup contains metadata but no PDF bytes.
            val json = LocalBackupManager.exportJson(source)
            LocalBackupManager.restoreJson(target, json, BackupRestoreMode.MERGE, targetReports)

            val reports = target.reportRecordDao().getAll()
            assertEquals(2, reports.size)
            assertEquals(2, reports.map { it.fileName }.distinct().size)
            val imported = reports.single { it.id != existing.id }
            assertTrue(imported.fileName.startsWith("missing-"))
            assertTrue(!File(targetReports, imported.fileName).exists())
            assertTrue(existingPdf.readBytes().contentEquals("%PDF-1.4\\nTARGET PDF".toByteArray(Charsets.US_ASCII)))
        } finally {
            source.close()
            target.close()
            targetReports.deleteRecursively()
        }
    }

    @Test
    fun repairCustomerMustMatchLinkedDeviceCustomerOnExportAndRestore() = runBlocking {
        val source = newDatabase()
        val target = newDatabase()
        try {
            seedDatabase(source)
            val validJson = LocalBackupManager.exportJson(source)
            val secondCustomerId = source.customerDao().insert(CustomerEntity(name = "Different customer"))
            val repair = source.repairRecordDao().getAll().single()
            source.repairRecordDao().update(repair.copy(customerId = secondCustomerId))

            val exportError = runCatching { LocalBackupManager.exportJson(source) }.exceptionOrNull()
            assertTrue(exportError is IllegalArgumentException)

            val invalidRoot = JSONObject(validJson)
            invalidRoot.getJSONArray("customers").put(
                JSONObject().put("id", secondCustomerId).put("name", "Different customer").put("phone", "").put("createdAt", 2000L)
            )
            invalidRoot.getJSONArray("repairs").getJSONObject(0).put("customerId", secondCustomerId)
            target.customerDao().insert(CustomerEntity(name = "Keep existing data"))

            val restoreError = runCatching {
                LocalBackupManager.restoreJson(target, invalidRoot.toString(), BackupRestoreMode.REPLACE)
            }.exceptionOrNull()

            assertTrue(restoreError is IllegalArgumentException)
            assertEquals("Keep existing data", target.customerDao().getAll().single().name)
            assertEquals(0, target.deviceDao().getAll().size)
        } finally {
            source.close()
            target.close()
        }
    }



    @Test
    fun exportRejectsOrphanedRecordsInsteadOfSilentlyDroppingThem() = runBlocking {
        val database = newDatabase()
        try {
            database.customerDao().insert(CustomerEntity(name = "Valid customer"))
            database.inspectionDao().insert(
                InspectionSessionEntity(deviceId = 9999L, title = "Orphan inspection")
            )

            val error = runCatching { LocalBackupManager.exportJson(database) }.exceptionOrNull()

            assertTrue(error is IllegalArgumentException)
            assertTrue(error?.message.orEmpty().contains("missing device"))
        } finally {
            database.close()
        }
    }


}
