package com.rider.smartphoneaudit.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeRulesTest {
    @Test
    fun explicitLightAndDarkModesOverrideSystemTheme() {
        assertFalse(resolveDarkTheme("LIGHT", true))
        assertFalse(resolveDarkTheme("LIGHT", false))
        assertTrue(resolveDarkTheme("DARK", true))
        assertTrue(resolveDarkTheme("DARK", false))
    }

    @Test
    fun systemModeFollowsCurrentSystemTheme() {
        assertTrue(resolveDarkTheme("SYSTEM", true))
        assertFalse(resolveDarkTheme("SYSTEM", false))
    }
}
