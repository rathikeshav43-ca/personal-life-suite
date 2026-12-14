package com.dayroutine.app

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Pure logic, independent of Android; exercised by the JVM smoke test and CI. */
object SuiteRules {
    fun time(text: String): LocalTime? = if (!Regex("[0-9]{2}:[0-9]{2}").matches(text)) null else runCatching { LocalTime.parse(text) }.getOrNull()
    fun nextDaily(time: LocalTime, now: Instant, zone: ZoneId): Instant {
        val day = now.atZone(zone).toLocalDate()
        val today = day.atTime(time).atZone(zone).toInstant()
        return if (today.isAfter(now)) today else day.plusDays(1).atTime(time).atZone(zone).toInstant()
    }
    fun activeMillis(saved: Long, resumedAt: Long, now: Long): Long = saved.coerceAtLeast(0) + if (resumedAt > 0) (now - resumedAt).coerceAtLeast(0) else 0L
    fun adherence(planned: List<Int>, actual: List<Int>): Int? {
        require(planned.size == actual.size)
        val denominator = planned.sumOf { it.coerceAtLeast(0).toLong() }
        if (denominator == 0L) return null
        val credit = planned.indices.sumOf { actual[it].coerceIn(0, planned[it].coerceAtLeast(0)).toLong() }
        return (100.0 * credit / denominator).toInt()
    }
    fun taskMatches(filter:String, done:Boolean, due:LocalDate?, today:LocalDate):Boolean = when(filter) {
        "Today" -> !done && due != null && !due.isAfter(today)
        "Completed" -> done
        "All" -> true
        else -> !done
    }
    fun partialMinutes(planned: Int): Int = if (planned <= 1) 0 else (planned / 2).coerceIn(1, planned - 1)
    fun csvCell(value: String): String {
        // Treat untrusted spreadsheet text as literal, not a formula.
        val safe = if (value.trimStart().firstOrNull() in listOf('=', '+', '-', '@') || value.startsWith('\t') || value.startsWith('\r') || value.startsWith('\n')) "'$value" else value
        return "\"${safe.replace("\"", "\"\"")}\""
    }
}
