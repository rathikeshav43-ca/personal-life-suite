package com.dayroutine.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class SuiteNavigationTest {
    @Test fun everyFinanceSectionHasOneGroup() {
        val ids = SuiteNavigation.financeGroups.flatMap { it.second }.map { it.first }
        assertEquals(15, ids.size)
        assertEquals(ids.size, ids.distinct().size)
        assertTrue(ids.all(SuiteNavigation::financeValid))
        assertFalse(SuiteNavigation.financeValid("unknown"))
        assertFalse(SuiteNavigation.financeValid("tally"))
        assertEquals("Reports", SuiteNavigation.financeGroup("cashflow"))
    }
    @Test fun dateCirclesKeepSelectedDay() {
        val today = LocalDate.of(2026,12,12)
        assertEquals(6, SuiteNavigation.dayWindow(today,null,0).size)
        assertEquals(8, SuiteNavigation.dayWindow(today,null,2).size)
        val selected = today.minusDays(40)
        assertEquals(selected,SuiteNavigation.dayWindow(today,selected,0).first())
    }
    @Test fun shortBackgroundVisitsDoNotRelock() {
        assertFalse(SuiteNavigation.relock(null,999999))
        assertFalse(SuiteNavigation.relock(1000,120999))
        assertTrue(SuiteNavigation.relock(1000,121000))
    }
}
