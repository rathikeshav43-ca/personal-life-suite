package com.dayroutine.app
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

class SuiteRulesTest {
    @Test fun scheduleNextOccurrence() {
        val zone=ZoneId.of("Asia/Kolkata")
        val now=Instant.parse("2026-12-12T02:00:00Z")
        assertNull(SuiteRules.time("24:00"))
        assertNull(SuiteRules.time("8:00"))
        assertEquals(LocalTime.of(8,0),SuiteRules.time("08:00"))
        assertEquals(Instant.parse("2026-12-12T02:30:00Z"),SuiteRules.nextDaily(LocalTime.of(8,0),now,zone))
        assertEquals(Instant.parse("2026-12-13T02:00:00Z"),SuiteRules.nextDaily(LocalTime.of(7,30),now,zone))
    }
    @Test fun pausedTimeDoesNotAccumulate() {
        assertEquals(5000L,SuiteRules.activeMillis(5000,0,20000))
        assertEquals(15000L,SuiteRules.activeMillis(5000,10000,20000))
        assertEquals(5000L,SuiteRules.activeMillis(5000,10000,9000))
    }
    @Test fun overrunDoesNotOffsetShortfall() {
        assertEquals(75,SuiteRules.adherence(listOf(60,60),listOf(90,30)))
        assertNull(SuiteRules.adherence(listOf(0),listOf(30)))
        assertEquals(0,SuiteRules.adherence(listOf(60),listOf(-10)))
    }
    @Test fun partialPresetCannotExceedShortRoutine() {
        assertEquals(0,SuiteRules.partialMinutes(1))
        assertEquals(2,SuiteRules.partialMinutes(5))
        assertEquals(7,SuiteRules.partialMinutes(15))
        assertEquals(30,SuiteRules.partialMinutes(60))
    }
    @Test fun taskFilters() {
        val today=java.time.LocalDate.of(2026,12,14)
        assertTrue(SuiteRules.taskMatches("Today",false,today.minusDays(1),today))
        assertFalse(SuiteRules.taskMatches("Today",true,today,today))
        assertFalse(SuiteRules.taskMatches("Today",false,today.plusDays(1),today))
        assertTrue(SuiteRules.taskMatches("Open",false,null,today))
        assertTrue(SuiteRules.taskMatches("Completed",true,null,today))
    }
    @Test fun spreadsheetEscaping() {
        assertEquals("\"a,\"\"b\"\"\"",SuiteRules.csvCell("a,\"b\""))
        assertEquals("\"'=1+1\"",SuiteRules.csvCell("=1+1"))
    }
}
