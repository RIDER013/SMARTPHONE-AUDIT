package com.rider.smartphoneaudit

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rider.smartphoneaudit.app.navigation.AppDestination
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationAndStateRestorationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun dashboardSearchSurvivesActivityRecreation() {
        composeRule.onNode(hasSetTextAction()).performTextInput("camera")
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).assertTextContains("camera")
    }

    @Test
    fun primaryRoutesOpenAndSystemBackReturnsToDashboard() {
        val activity = composeRule.activity
        composeRule.onNodeWithText(activity.getString(AppDestination.HARDWARE_INSPECTION.labelRes)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(activity.getString(R.string.hardware_title)).assertIsDisplayed()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).assertExists()

        composeRule.onNodeWithText(activity.getString(AppDestination.DEVICE_PASSPORT.labelRes)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(activity.getString(R.string.passport_title)).assertExists()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).assertExists()
    }

    @Test
    fun dashboardSettingsButtonNavigatesAndBackRestoresDashboard() {
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.nav_settings)).performClick()
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).assertExists()
    }
    @Test
    fun dashboardModuleButtonsOpenTheirScreensAndBackReturnsHome() {
        val activity = composeRule.activity
        val destinations = listOf(
            AppDestination.CORE_ENGINES to R.string.core_engines_title,
            AppDestination.SMART_INTELLIGENCE to R.string.intelligence_title,
            AppDestination.REPAIR_INTELLIGENCE to R.string.repair_intelligence_title
        )
        destinations.forEach { (destination, headingRes) ->
            composeRule.onNodeWithText(activity.getString(destination.labelRes)).performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText(activity.getString(headingRes)).assertExists()
            composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
            composeRule.onNode(hasSetTextAction()).assertExists()
        }
    }

    @Test
    fun dashboardFullAuditAndCameraShortcutRoutesCanBeExited() {
        val activity = composeRule.activity
        composeRule.onNodeWithText(activity.getString(R.string.run_full_audit)).performClick()
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).assertExists()

        composeRule.onNodeWithText(activity.getString(R.string.camera_diagnostics)).performClick()
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).assertExists()
    }

}
