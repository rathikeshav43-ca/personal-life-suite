package com.dayroutine.app

import androidx.compose.ui.test.assertIsDisplayed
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
                    click("dock_Calendar"); click("dock_Focus"); click("dock_More"); click("route_habits"); click("dock_Today")
                }
            }
        }
    }
}
