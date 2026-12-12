package com.dayroutine.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class SuiteFlavorTest {
    @Test fun flavorCannotEnableUnrelatedModules() {
        if (BuildConfig.FLAVOR == "legacy") return
        val expected = when (BuildConfig.FLAVOR) {
            "health" -> setOf("workout")
            "journal" -> setOf("journal")
            "planner" -> setOf("routine", "calendar")
            "finance" -> setOf("finance")
            else -> error("Unexpected flavor")
        }
        val all = setOf("routine", "calendar", "workout", "journal", "finance")
        val forced = JSONObject().put("settings", JSONObject().put("modules",
            JSONObject().apply { all.forEach { put(it, true) } }))
        assertEquals(expected, all.filter { Scheduler.mod(forced, it) }.toSet())
    }
}
