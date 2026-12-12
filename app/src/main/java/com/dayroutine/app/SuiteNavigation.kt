package com.dayroutine.app

/** Single source for native finance menu. IDs match the shipped HTML panel IDs. */
object SuiteNavigation {
    val financeGroups = listOf(
        "Home" to listOf("dashboard" to "Overview"),
        "Transactions" to listOf("entries" to "Transactions", "income" to "Income", "accounts" to "Accounts", "people" to "People & loans", "recurring" to "Recurring entries"),
        "Wealth" to listOf("networth" to "Net worth", "investments" to "Investments", "goals" to "Goals"),
        "Reports" to listOf("monthly" to "Monthly analysis", "cashflow" to "Cash flow", "tax" to "Tax reports", "returns" to "Returns analysis"),
        "Tools" to listOf("rules" to "Rules", "data" to "Data & exports", "tally" to "Tally tools")
    )
    private val sections = financeGroups.flatMap { it.second }.toMap()
    fun financeGroup(id: String) = financeGroups.firstOrNull { group -> group.second.any { it.first==id } }?.first ?: "Home"
    fun financeValid(id: String) = id in sections
    fun financeLabel(id: String) = sections[id] ?: "Overview"
    fun dayWindow(today: java.time.LocalDate, selected: java.time.LocalDate?, futureDays: Int): List<java.time.LocalDate> {
        val base = (0..5).map { today.minusDays(it.toLong()) } + (1..futureDays.coerceIn(0, 2)).map { today.plusDays(it.toLong()) }
        return if (selected!=null && selected !in base) listOf(selected)+base else base
    }
    fun relock(backgroundAt: Long?, foregroundAt: Long): Boolean = backgroundAt != null && foregroundAt-backgroundAt >= 120_000L
}
