package com.rider.smartphoneaudit.core.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionRequestRulesTest {
    @Test
    fun firstDenialDoesNotSuggestSettings() {
        assertFalse(shouldOpenAppSettingsAfterDenial(wasPreviouslyRequested = false, shouldShowRationale = false))
    }

    @Test
    fun repeatedDenialWithoutRationaleSuggestsSettings() {
        assertTrue(shouldOpenAppSettingsAfterDenial(wasPreviouslyRequested = true, shouldShowRationale = false))
    }

    @Test
    fun denialWithRationaleDoesNotSuggestSettingsYet() {
        assertFalse(shouldOpenAppSettingsAfterDenial(wasPreviouslyRequested = true, shouldShowRationale = true))
    }
}
