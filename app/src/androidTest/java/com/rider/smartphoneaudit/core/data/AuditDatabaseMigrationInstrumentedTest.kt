package com.rider.smartphoneaudit.core.data

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.UUID

class AuditDatabaseMigrationInstrumentedTest {
    @Test
    fun migratesVersionOneDatabaseThroughVersionFourWithoutLosingExistingRows() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "audit-migration-${UUID.randomUUID()}.db"
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(databaseName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    createVersionOneSchema(db)
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    error("Unexpected automatic upgrade from $oldVersion to $newVersion")
                }
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)

        try {
            val db = helper.writableDatabase
            db.execSQL("INSERT INTO customers (id, name, phone, createdAt) VALUES (1, 'Legacy customer', '12345', 1000)")
            db.execSQL("INSERT INTO devices (id, manufacturer, model, deviceName, androidVersion, sdkVersion, label, createdAt) VALUES (2, 'RIDER', 'Legacy phone', 'Legacy phone', '14', 34, '', 1100)")
            db.execSQL("INSERT INTO inspection_sessions (id, deviceId, title, mode, notes, isCompleted, createdAt, completedAt) VALUES (3, 2, 'Legacy inspection', 'GENERAL', '', 0, 1200, NULL)")
            db.execSQL("INSERT INTO repair_records (id, deviceId, inspectionId, title, notes, technician, createdAt) VALUES (4, 2, 3, 'Legacy repair', '', '', 1300)")

            AuditDatabase.MIGRATION_1_2.migrate(db)
            AuditDatabase.MIGRATION_2_3.migrate(db)
            AuditDatabase.MIGRATION_3_4.migrate(db)

            db.query("SELECT name, phone FROM customers WHERE id = 1").use { cursor ->
                assertEquals(true, cursor.moveToFirst())
                assertEquals("Legacy customer", cursor.getString(0))
                assertEquals("12345", cursor.getString(1))
            }
            db.query("SELECT customerId FROM devices WHERE id = 2").use { cursor ->
                assertEquals(true, cursor.moveToFirst())
                assertEquals(true, cursor.isNull(0))
            }
            db.query("SELECT status, customerReportedIssue, workSummary, updatedAt FROM repair_records WHERE id = 4").use { cursor ->
                assertEquals(true, cursor.moveToFirst())
                assertEquals("OPEN", cursor.getString(0))
                assertEquals("", cursor.getString(1))
                assertEquals("", cursor.getString(2))
                assertEquals(1300L, cursor.getLong(3))
            }
            db.query("SELECT assistantIndex, assistantPaused FROM inspection_sessions WHERE id = 3").use { cursor ->
                assertEquals(true, cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
                assertEquals(0, cursor.getInt(1))
            }
            listOf("report_records", "comparison_records", "retest_reminders").forEach { table ->
                db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(table)).use { cursor ->
                    assertEquals("Missing migrated table: $table", true, cursor.moveToFirst())
                }
            }
            db.query("SELECT id, deviceId, title FROM inspection_sessions WHERE id = 3").use { cursor ->
                assertEquals(true, cursor.moveToFirst())
                assertEquals(3L, cursor.getLong(0))
                assertEquals(2L, cursor.getLong(1))
                assertEquals("Legacy inspection", cursor.getString(2))
            }
            db.execSQL("PRAGMA user_version = 4")
            helper.close()
            val migratedRoomDatabase = Room.databaseBuilder(context, AuditDatabase::class.java, databaseName)
                .addMigrations(AuditDatabase.MIGRATION_1_2, AuditDatabase.MIGRATION_2_3, AuditDatabase.MIGRATION_3_4)
                .build()
            try {
                val validatedDatabase = migratedRoomDatabase.openHelper.writableDatabase
                validatedDatabase.query("SELECT name FROM customers WHERE id = 1").use { cursor ->
                    assertEquals(true, cursor.moveToFirst())
                    assertEquals("Legacy customer", cursor.getString(0))
                }
            } finally {
                migratedRoomDatabase.close()
            }
        } finally {
            helper.close()
            context.deleteDatabase(databaseName)
        }
    }

    private fun createVersionOneSchema(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE customers (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, phone TEXT NOT NULL, createdAt INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE devices (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, manufacturer TEXT NOT NULL, model TEXT NOT NULL, deviceName TEXT NOT NULL, androidVersion TEXT NOT NULL, sdkVersion INTEGER NOT NULL, label TEXT NOT NULL, createdAt INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE inspection_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, deviceId INTEGER NOT NULL, title TEXT NOT NULL, mode TEXT NOT NULL, notes TEXT NOT NULL, isCompleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, completedAt INTEGER)")
        db.execSQL("CREATE TABLE audit_test_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, inspectionId INTEGER NOT NULL, testId TEXT NOT NULL, testName TEXT NOT NULL, category TEXT NOT NULL, status TEXT NOT NULL, measuredValue REAL, unit TEXT, details TEXT NOT NULL, limitation TEXT NOT NULL, evidenceSource TEXT NOT NULL, confidence REAL NOT NULL, timestamp INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE repair_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, deviceId INTEGER NOT NULL, inspectionId INTEGER, title TEXT NOT NULL, notes TEXT NOT NULL, technician TEXT NOT NULL, createdAt INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE technician_notes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, customerId INTEGER, deviceId INTEGER, note TEXT NOT NULL, createdAt INTEGER NOT NULL)")
    }
}
