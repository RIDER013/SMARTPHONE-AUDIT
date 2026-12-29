package com.rider.smartphoneaudit

import android.content.Context
import android.view.inputmethod.InputMethodManager

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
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
            val buttonText = activity.getString(buttonLabel)
            composeRule.onNodeWithText(buttonText).performScrollTo().performClick()
            composeRule.waitForIdle()

            val routeName = activity.getString(screenTitle)
            try {
                if (screenTitle == R.string.core_engines_title) {
                    composeRule.onNodeWithTag("core_engines_screen_root", useUnmergedTree = true).assertIsDisplayed()
                } else {
                    composeRule.onNodeWithText(routeName).assertIsDisplayed()
                }
            } catch (failure: AssertionError) {
                throw AssertionError(
                    "Dashboard route diagnostic: tapped '$buttonText', expected '$routeName'. " +
                        "Current semantics tree:\\n" + composeRule.onRoot(useUnmergedTree = true).printToString(),
                    failure
                )
            }

            composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
            try {
                composeRule.onNodeWithText(activity.getString(R.string.run_full_audit))
                    .performScrollTo()
                    .assertIsDisplayed()
            } catch (failure: AssertionError) {
                throw AssertionError(
                    "Dashboard back-navigation diagnostic after '$buttonText'. Current semantics tree:\\n" +
                        composeRule.onRoot(useUnmergedTree = true).printToString(),
                    failure
                )
            }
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
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.nav_shop)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("customer_name_input").performTextInput("RIDER Delete Restore")
        composeRule.onNodeWithTag("create_customer_button").performClick()
        waitForTag("customer_record", "customer insert")

        composeRule.activityRule.scenario.onActivity { activity ->
            activity.window.decorView.clearFocus()
            val inputMethodManager = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            inputMethodManager.hideSoftInputFromWindow(activity.window.decorView.windowToken, 0)
        }
        composeRule.waitForIdle()
        try {
            // Scroll the outer screen, then reveal the action inside the nested customer list.
            composeRule.onNodeWithTag("repair_shop_content")
                .performScrollToNode(hasTestTag("delete_customer_action"))
            composeRule.onNodeWithTag("delete_customer_action")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
        } catch (failure: AssertionError) {
            throw AssertionError(
                "Repair Shop state diagnostic failed at 'opening delete action'; delete action is not displayed after dismissing the keyboard. " +
                    "Current semantics tree:\\n" + composeRule.onRoot(useUnmergedTree = true).printToString(),
                failure
            )
        }
        waitForTag("delete_customer_confirmation_dialog", "opening delete confirmation dialog")
        composeRule.onNodeWithTag("delete_customer_confirmation_dialog", useUnmergedTree = true).assertExists()
        assertDisplayedAt("delete_customer_confirmation_title", "before Activity recreation")

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        waitForTag("repair_shop_content", "restoring Repair Shop screen after Activity recreation")
        waitForTag("delete_customer_confirmation_dialog", "restoring delete dialog after Activity recreation")
        waitForTag("delete_customer_confirmation_title", "restoring delete confirmation after Activity recreation")
        assertDisplayedAt("delete_customer_confirmation_title", "after Activity recreation")
        composeRule.onNodeWithText("Cancel").performClick()
    }

    private fun waitForTag(tag: String, stage: String) {
        try {
            composeRule.waitUntil(30_000) {
                composeRule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError(
                "Repair Shop state diagnostic failed at '$stage'; missing semantics tag '$tag'. " +
                    "Current semantics tree:\\n" + composeRule.onRoot(useUnmergedTree = true).printToString(),
                failure
            )
        }
    }

    private fun assertDisplayedAt(tag: String, stage: String) {
        try {
            composeRule.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed()
        } catch (failure: AssertionError) {
            throw AssertionError(
                "Repair Shop state diagnostic failed at '$stage'; tag '$tag' exists but is not displayed. " +
                    "Current semantics tree:\\n" + composeRule.onRoot(useUnmergedTree = true).printToString(),
                failure
            )
        }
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
