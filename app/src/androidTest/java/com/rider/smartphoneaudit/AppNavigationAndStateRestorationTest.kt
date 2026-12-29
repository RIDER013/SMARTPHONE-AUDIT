package com.rider.smartphoneaudit

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rider.smartphoneaudit.app.navigation.AppDestination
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


    @Test
    fun dashboardModuleButtonsOpenTheirRoutesAndBackReturnsHome() {
        val activity = composeRule.activity
        val routes = listOf(
            R.string.nav_engines to R.string.core_engines_title,
            R.string.nav_insights to R.string.intelligence_title,
            R.string.nav_compare to R.string.repair_intelligence_title
        )
        routes.forEach { (buttonLabel, screenTitle) ->
            composeRule.onNodeWithText(activity.getString(buttonLabel)).performClick()
            composeRule.waitForIdle()
            if (screenTitle == R.string.core_engines_title) {
                composeRule.onNodeWithTag("core_engines_screen_root", useUnmergedTree = true).assertIsDisplayed()
            } else {
                composeRule.onNodeWithText(activity.getString(screenTitle)).assertExists()
            }
            composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
            composeRule.onNodeWithText(activity.getString(R.string.run_full_audit)).assertExists()
        }
    }

    @Test
    fun repairShopCustomerInputSurvivesActivityRecreation() {
        val activity = composeRule.activity
        composeRule.onNodeWithText(activity.getString(R.string.nav_shop)).performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput("RIDER State Restore")
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("RIDER State Restore").assertExists()
        composeRule.onNodeWithText("Repair Shop Mode").assertIsDisplayed()
    }

    @Test
    fun repairShopDeleteConfirmationSurvivesActivityRecreation() {
        val activity = composeRule.activity
        composeRule.onNodeWithText(activity.getString(R.string.nav_shop)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("customer_name_input").performTextInput("RIDER Delete Restore")
        composeRule.onNodeWithTag("create_customer_button").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("customer_record", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("delete_customer_action").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("delete_customer_confirmation_dialog", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("delete_customer_confirmation_dialog", useUnmergedTree = true).assertIsDisplayed()
        composeRule.activityRule.scenario.recreate()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("delete_customer_confirmation_title", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("delete_customer_confirmation_title", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
    }

    @Test
    fun hardwareAndPassportBottomTabsOpenAndReturnWithBackNavigation() {
        val activity = composeRule.activity
        composeRule.onNodeWithText(activity.getString(R.string.nav_inspect)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(activity.getString(R.string.hardware_title)).assertIsDisplayed()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(activity.getString(R.string.nav_passport)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(activity.getString(R.string.passport_title)).assertIsDisplayed()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(activity.getString(R.string.run_full_audit)).assertIsDisplayed()
    }

}
