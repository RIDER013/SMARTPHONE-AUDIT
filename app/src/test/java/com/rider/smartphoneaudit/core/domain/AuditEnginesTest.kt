package com.rider.smartphoneaudit.core.domain

import com.rider.smartphoneaudit.core.data.AuditTestRecordEntity
import com.rider.smartphoneaudit.core.data.LocalBackupManager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditEnginesTest {
    @Test fun reportFileNameValidationAcceptsOnlySafePdfBasenames() {
        assertTrue(LocalBackupManager.isSafeReportFileName("smartphone-audit-12-1730000000000.pdf"))
        assertFalse(LocalBackupManager.isSafeReportFileName("../shared_prefs/settings.xml"))
        assertFalse(LocalBackupManager.isSafeReportFileName("reports/other.pdf"))
        assertFalse(LocalBackupManager.isSafeReportFileName("report.pdf/../../data"))
        assertFalse(LocalBackupManager.isSafeReportFileName("report.txt"))
    }
    @Test fun unavailableHardwareIsNotADeviceFailure() {
        assertEquals(TestStatus.UNAVAILABLE, CapabilityDetectionEngine.classify(false))
    }

    @Test fun notTestedEvidenceIsNotAccepted() {
        assertFalse(TestReliabilityEngine.assess(TestStatus.NOT_TESTED, "none", 0f).accepted)
    }

    @Test fun guidedResultIsNotCriticalByDefault() {
        assertEquals(IssueSeverity.INFORMATIONAL, ResultClassificationEngine.severity(TestStatus.GUIDED))
    }
    @Test fun inconclusiveEvidenceIsNotAccepted() {
        assertFalse(TestReliabilityEngine.assess(TestStatus.INCONCLUSIVE, "sensor", 0.7f).accepted)
    }

    @Test fun missingEvidenceSourceIsRejected() {
        assertFalse(TestReliabilityEngine.assess(TestStatus.MEASURED, " ", 0.7f).accepted)
    }

    @Test fun outOfRangeConfidenceIsRejected() {
        assertFalse(TestReliabilityEngine.assess(TestStatus.MEASURED, "android", 1.1f).accepted)
    }

    @Test fun validEvidenceMetadataIsAcceptedWithoutCertifyingDevice() {
        val result = TestReliabilityEngine.assess(TestStatus.MEASURED, "BatteryManager", 0.8f)
        assertTrue(result.accepted)
        assertTrue(result.explanation.contains("not a device certification"))
    }

    @Test fun comparisonMarksNewAndNotRetestedChecks() {
        val before = listOf(AuditTestRecordEntity(inspectionId = 1, testId = "camera", testName = "Camera", category = "CAMERA", status = "GUIDED"))
        val after = listOf(AuditTestRecordEntity(inspectionId = 2, testId = "battery", testName = "Battery", category = "BATTERY", status = "MEASURED"))
        val result = InspectionComparisonEngine.compare(before, after).associateBy { it.testId }
        assertEquals("Not retested in the later inspection.", result.getValue("camera").summary)
        assertEquals("Newly recorded after the earlier inspection.", result.getValue("battery").summary)
    }

    @Test fun comparisonReportsStatusChangeWithoutCausalClaim() {
        val before = listOf(AuditTestRecordEntity(inspectionId = 1, testId = "display", testName = "Display", category = "DISPLAY", status = "INCONCLUSIVE"))
        val after = listOf(AuditTestRecordEntity(inspectionId = 2, testId = "display", testName = "Display", category = "DISPLAY", status = "GUIDED"))
        val result = InspectionComparisonEngine.compare(before, after).single()
        assertTrue(result.summary.contains("Recorded status changed"))
        assertFalse(result.summary.contains("repair caused"))
    }

    @Test fun selectedComparisonCanMarkKnownConditionImprovement() {
        val before = listOf(AuditTestRecordEntity(inspectionId = 1, testId = "screen", testName = "Screen", category = "DISPLAY", status = "ATTENTION"))
        val after = listOf(AuditTestRecordEntity(inspectionId = 2, testId = "screen", testName = "Screen", category = "DISPLAY", status = "PASS"))
        assertEquals(ComparisonOutcome.IMPROVED, InspectionComparisonEngine.compare(before, after).single().outcome)
    }

    @Test fun selectedComparisonCanMarkKnownConditionWorsening() {
        val before = listOf(AuditTestRecordEntity(inspectionId = 1, testId = "screen", testName = "Screen", category = "DISPLAY", status = "PASS"))
        val after = listOf(AuditTestRecordEntity(inspectionId = 2, testId = "screen", testName = "Screen", category = "DISPLAY", status = "CRITICAL"))
        assertEquals(ComparisonOutcome.WORSENED, InspectionComparisonEngine.compare(before, after).single().outcome)
    }

    @Test fun measuredValueChangeIsNotMislabelledAsImprovement() {
        val before = listOf(AuditTestRecordEntity(inspectionId = 1, testId = "battery.temp", testName = "Temperature", category = "BATTERY", status = "MEASURED", measuredValue = 30.0, unit = "C"))
        val after = listOf(AuditTestRecordEntity(inspectionId = 2, testId = "battery.temp", testName = "Temperature", category = "BATTERY", status = "MEASURED", measuredValue = 35.0, unit = "C"))
        assertEquals(ComparisonOutcome.MEASUREMENT_CHANGED, InspectionComparisonEngine.compare(before, after).single().outcome)
    }

    @Test fun unavailableSelectedCheckRemainsUnavailable() {
        val before = listOf(AuditTestRecordEntity(inspectionId = 1, testId = "gps", testName = "GPS", category = "CONNECTIVITY", status = "UNAVAILABLE"))
        val after = listOf(AuditTestRecordEntity(inspectionId = 2, testId = "gps", testName = "GPS", category = "CONNECTIVITY", status = "MEASURED"))
        assertEquals(ComparisonOutcome.UNAVAILABLE, InspectionComparisonEngine.compare(before, after).single().outcome)
    }

    @Test fun retestReminderUsesDueTimestampAndCompletionState() {
        assertTrue(RetestReminderEngine.isDue(100L, 100L))
        assertFalse(RetestReminderEngine.isDue(101L, 100L))
        assertTrue(RetestReminderEngine.isCompleted(200L))
        assertFalse(RetestReminderEngine.isCompleted(null))
    }

    @Test fun reportRedactionHidesDeviceIdentityAndNotes() {
        assertEquals("Device identity hidden", ReportRedactionPolicy.deviceLabel(false, "Acme", "Model X"))
        assertEquals("", ReportRedactionPolicy.notes(false, "private note"))
    }

    @Test fun reportOptionsPreserveExplicitlyIncludedIdentityAndNotes() {
        assertEquals("Acme Model X", ReportRedactionPolicy.deviceLabel(true, "Acme", "Model X"))
        assertEquals("technician note", ReportRedactionPolicy.notes(true, "technician note"))
    }

    @Test fun qrPayloadIsReadablePlainTextAndContainsOnlyReportSummary() {
        val payload = ReportIntegrityEngine.qrPayload("sample-reference", "27 Dec 2026", 12, 2)
        assertTrue(payload.startsWith("SMARTPHONE AUDIT"))
        assertTrue(payload.contains("Date: 27 Dec 2026"))
        assertTrue(payload.contains("Ref: sample-r"))
        assertTrue(payload.contains("Passed: 12"))
        assertTrue(payload.contains("Failed: 2"))
        assertFalse(payload.contains("rider-audit://"))
        assertFalse(payload.startsWith("https://"))
    }

    @Test fun explicitNotTestedLaterResultIsClassifiedAsNotRetested() {
        val before = listOf(AuditTestRecordEntity(inspectionId = 1, testId = "usb", testName = "USB", category = "CONNECTIVITY", status = "MEASURED"))
        val after = listOf(AuditTestRecordEntity(inspectionId = 2, testId = "usb", testName = "USB", category = "CONNECTIVITY", status = "NOT_TESTED"))
        assertEquals(ComparisonOutcome.NOT_RETESTED, InspectionComparisonEngine.compare(before, after).single().outcome)
    }

    @Test fun measurementDeltaIsReportedEvenWhenConditionCategoryIsSame() {
        val before = listOf(AuditTestRecordEntity(inspectionId = 1, testId = "temp", testName = "Temperature", category = "THERMAL", status = "PASS", measuredValue = 30.0, unit = "C"))
        val after = listOf(AuditTestRecordEntity(inspectionId = 2, testId = "temp", testName = "Temperature", category = "THERMAL", status = "PASS", measuredValue = 31.0, unit = "C"))
        assertEquals(ComparisonOutcome.MEASUREMENT_CHANGED, InspectionComparisonEngine.compare(before, after).single().outcome)
    }

    @Test fun smartIntelligenceFlagsCriticalRecordedCondition() {
        val record = AuditTestRecordEntity(inspectionId = 1, testId = "display", testName = "Display", category = "DISPLAY", status = "CRITICAL", confidence = 0.9f)
        val finding = SmartIntelligenceEngine.analyze(record)
        assertEquals(IssueSeverity.CRITICAL, finding.severity)
        assertEquals(SmartRecommendation.PROFESSIONAL_REVIEW, finding.recommendation)
    }

    @Test fun smartIntelligenceDoesNotCallUnavailableHardwareFailed() {
        val record = AuditTestRecordEntity(inspectionId = 1, testId = "nfc", testName = "NFC", category = "CONNECTIVITY", status = "UNAVAILABLE")
        val finding = SmartIntelligenceEngine.analyze(record)
        assertEquals(IssueSeverity.INFORMATIONAL, finding.severity)
        assertEquals(SmartRecommendation.CHECK_COMPATIBILITY, finding.recommendation)
        assertTrue(finding.explanation.contains("not a hardware failure"))
    }

    @Test fun smartIntelligenceKeepsNotTestedConfidenceAtZero() {
        val record = AuditTestRecordEntity(inspectionId = 1, testId = "camera", testName = "Camera", category = "CAMERA", status = "NOT_TESTED", confidence = 1f)
        val finding = SmartIntelligenceEngine.analyze(record)
        assertEquals(0f, finding.confidence)
        assertEquals(SmartRecommendation.COMPLETE_TEST, finding.recommendation)
    }

    @Test fun smartIntelligenceCapsGuidedConfidenceAndUsesUserConfirmation() {
        val record = AuditTestRecordEntity(inspectionId = 1, testId = "touch", testName = "Touch", category = "DISPLAY", status = "GUIDED", details = "User confirmed", confidence = 1f)
        val finding = SmartIntelligenceEngine.analyze(record)
        assertEquals(0.70f, finding.confidence)
        assertEquals(SmartRecommendation.CONFIRM_GUIDED, finding.recommendation)
    }

    @Test fun smartIntelligenceMarksMeasuredWithoutValueForAttention() {
        val record = AuditTestRecordEntity(inspectionId = 1, testId = "battery", testName = "Battery", category = "BATTERY", status = "MEASURED")
        assertEquals(IssueSeverity.ATTENTION, SmartIntelligenceEngine.analyze(record).severity)
    }


    @Test fun assistantPassFailAndSkippedStatusesAreClassifiedSeparately() {
        assertEquals(IssueSeverity.INFORMATIONAL, ResultClassificationEngine.severity(TestStatus.PASS))
        assertEquals(IssueSeverity.CRITICAL, ResultClassificationEngine.severity(TestStatus.FAIL))
        assertEquals(IssueSeverity.ATTENTION, ResultClassificationEngine.severity(TestStatus.SKIPPED))
        assertFalse(TestReliabilityEngine.assess(TestStatus.SKIPPED, "RIDER_TEST_ASSISTANT", 0f).accepted)
    }

    @Test fun comparisonDoesNotTreatSkippedAsHardwareFailure() {
        val before = listOf(AuditTestRecordEntity(inspectionId = 1, testId = "camera", testName = "Camera", category = "CAMERA", status = "PASS"))
        val after = listOf(AuditTestRecordEntity(inspectionId = 2, testId = "camera", testName = "Camera", category = "CAMERA", status = "SKIPPED"))
        val result = InspectionComparisonEngine.compare(before, after).single()
        assertEquals(ComparisonOutcome.STATUS_CHANGED, result.outcome)
        assertTrue(result.summary.contains("no hardware condition"))
        assertFalse(result.summary.contains("worsened"))
    }

    @Test fun smartIntelligenceExplainsSkippedWithoutCallingItFailed() {
        val record = AuditTestRecordEntity(inspectionId = 1, testId = "microphone", testName = "Microphone", category = "AUDIO", status = "SKIPPED")
        val finding = SmartIntelligenceEngine.analyze(record)
        assertEquals(IssueSeverity.ATTENTION, finding.severity)
        assertEquals(0f, finding.confidence)
        assertTrue(finding.explanation.contains("no hardware failure"))
    }

    @Test fun smartIntelligenceTreatsAssistantFailureAsCritical() {
        val record = AuditTestRecordEntity(inspectionId = 1, testId = "display", testName = "Display", category = "DISPLAY", status = "FAIL")
        val finding = SmartIntelligenceEngine.analyze(record)
        assertEquals(IssueSeverity.CRITICAL, finding.severity)
        assertEquals(SmartRecommendation.PROFESSIONAL_REVIEW, finding.recommendation)
    }


}
