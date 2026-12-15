package com.dayroutine.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Run ONLY on a disposable emulator with test data. This tests native navigation,
 * not the OS biometric prompt. Finance authentication success is simulated in
 * instrumentation code; no production bypass is introduced. */
@RunWith(AndroidJUnit4::class)
class SuiteNavigationSmokeTest {
    @get:Rule val rule = createEmptyComposeRule()

    @Test fun dockAndSubmenus() {
        if (Suite.legacy) return
        val inst = InstrumentationRegistry.getInstrumentation()
        val context = inst.targetContext
        check(SuiteConsent.accept(context))
        check(SuiteProfile.skip(context))
        check(SuiteHelp.markSeen(context))
        if (Suite.planner || Suite.journal || Suite.health) {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand("pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS")).use { it.readBytes() }
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            fun click(tag: String) { rule.onNodeWithTag(tag).assertIsDisplayed().performClick(); rule.waitForIdle() }
            fun visible(tag: String) { rule.onNodeWithTag(tag).assertIsDisplayed() }
            fun absent(tag: String) { rule.onNodeWithTag(tag).assertDoesNotExist() }
            when {
                Suite.finance -> {
                    visible("finance_unlock")
                    inst.runOnMainSync { Lock.unlocked.value = true }
                    rule.waitForIdle()
                    click("dock_Transactions"); click("finance_entries")
                    absent("finance_unlock")
                    click("dock_Reports"); click("finance_cashflow")
                    absent("finance_unlock")
                    click("dock_Tools"); absent("finance_tally"); click("route_help"); rule.onNodeWithText("Help & getting started").assertIsDisplayed()
                    click("dock_Tools"); click("route_preferences")
                    absent("finance_unlock")
                    click("dock_Home"); absent("finance_unlock")
                    click("dock_Tools"); click("finance_lock")
                    visible("finance_unlock")
                }
                Suite.health -> {
                    visible("dock_Home"); click("dock_Medicines"); click("route_medicineSchedule")
                    click("dock_Vitals"); click("route_hydration")
                    click("dock_Home")
                }
                Suite.journal -> {
                    visible("dock_Journal"); visible("day_${LocalDate.now()}")
                    click("dock_Calendar"); click("dock_Memories"); click("dock_More"); click("journal_tags")
                    click("dock_Journal")
                }
                Suite.planner -> {
                    visible("dock_Today"); visible("day_${LocalDate.now()}")
                    click("dock_Calendar"); click("dock_Tasks"); visible("task_add"); click("dock_Focus"); click("dock_More"); click("route_habits"); click("dock_Today")
                }
            }
        }
    }
    /** Exercise real minor controls rather than only opening screens. Disposable emulator data only. */
    @Test fun selectionsAndSaveRoundTrips() {
        if (Suite.legacy || Suite.finance) return // Finance form interactions have a separate browser suite.
        val inst = InstrumentationRegistry.getInstrumentation()
        val context = inst.targetContext
        check(SuiteConsent.accept(context))
        check(SuiteProfile.skip(context))
        check(SuiteHelp.markSeen(context))
        android.os.ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand("pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS")).use { it.readBytes() }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            fun click(tag: String) { rule.onNodeWithTag(tag).assertIsDisplayed().performClick(); rule.waitForIdle() }
            fun scrollClick(tag: String) { rule.onNodeWithTag(tag).performScrollTo().performClick(); rule.waitForIdle() }
            fun hideKeyboard() { scenario.onActivity { a -> a.getSystemService(android.view.inputmethod.InputMethodManager::class.java).hideSoftInputFromWindow(a.window.decorView.windowToken, 0) }; rule.waitForIdle() }
            fun type(tag: String, value: String) { rule.onNodeWithTag(tag).performScrollTo().performTextInput(value); rule.waitForIdle(); hideKeyboard() }
            when {
                Suite.health -> {
                    click("dock_Medicines"); click("route_medicine")
                    type("medicine_name","UI test medicine"); type("medicine_dose","test dose")
                    scrollClick("medicine_status_Missed"); rule.onNodeWithTag("medicine_status_Missed").assertIsSelected()
                    scrollClick("medicine_save")
                    inst.runOnMainSync {
                        val raw=context.getSharedPreferences("medicine_log_v1",android.content.Context.MODE_PRIVATE).getString("records","[]") ?: "[]"
                        check(org.json.JSONArray(raw).objs().any { it.str("name")=="UI test medicine" && it.str("status")=="Missed" })
                    }
                    click("dock_Vitals"); click("route_vitals"); click("vital_picker"); click("vital_type_Weight (kg)")
                    rule.onNodeWithTag("vital_picker").assertTextContains("Weight (kg)")
                    type("vital_reading","71.2"); scrollClick("vital_save")
                    rule.onNodeWithText("Weight (kg) · 71.2").performScrollTo().assertIsDisplayed()
                    click("dock_Home"); click("dock_Vitals"); click("route_vitals")
                    rule.onNodeWithText("Weight (kg) · 71.2").performScrollTo().assertIsDisplayed()
                }
                Suite.planner -> {
                    rule.onNodeWithText("Free tracking").performClick().assertIsSelected()
                    rule.onNodeWithText("Planned routine").performClick().assertIsSelected()
                    val d=LocalDate.now().minusDays(1)
                    click("day_$d"); rule.onNodeWithTag("day_$d").assertIsSelected()
                    click("dock_Calendar"); click("dock_Today"); rule.onNodeWithTag("day_$d").assertIsSelected()
                    click("dock_Tasks"); click("task_add")
                    val taskTitle="UI task ${System.nanoTime()}"
                    rule.onNodeWithTag("task_title").performTextInput(taskTitle)
                    rule.onNodeWithTag("task_save").performClick(); rule.waitForIdle()
                    rule.onNodeWithText(taskTitle).assertIsDisplayed()
                    inst.runOnMainSync { check(PlannerTasks.read(context).any{it.title==taskTitle && !it.done}) }
                    val taskId=PlannerTasks.read(context).first{it.title==taskTitle}.id
                    click("task_check_$taskId"); rule.onNodeWithText("Completed").performClick(); rule.waitForIdle()
                    rule.onNodeWithText(taskTitle).assertIsDisplayed()
                    inst.runOnMainSync {check(PlannerTasks.read(context).first{it.id==taskId}.done)}
                }
                Suite.journal -> {
                    val d=LocalDate.now().minusDays(1)
                    click("day_$d"); rule.onNodeWithTag("day_$d").assertIsSelected()
                    rule.onNodeWithText("Write for selected day").performScrollTo().performClick(); rule.waitForIdle()
                    rule.onNodeWithText("Blank page").performClick(); rule.waitForIdle()
                    type("journal_title","UI regression journal")
                    scrollClick("journal_mood_4"); rule.onNodeWithTag("journal_mood_4").assertIsSelected()
                    rule.onNodeWithContentDescription("Back").performClick(); rule.waitForIdle()
                    rule.onNodeWithTag("day_$d").assertIsSelected()
                    inst.runOnMainSync { check(Journal.onDate(d).any { it.str("title")=="UI regression journal" && it.optInt("mood")==4 }) }
                    click("dock_Calendar"); click("dock_Journal"); rule.onNodeWithTag("day_$d").assertIsSelected()
                }
            }
        }
    }
}
