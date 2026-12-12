package com.dayroutine.app

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/*
 * Double-entry accounting engine for the Finance app.
 *
 * Pure Kotlin + org.json (no Android types) so it is fully unit-tested on the JVM.
 * Every amount is held in paise (Long) to avoid floating-point drift.
 *
 * Rules enforced:
 *  - every voucher balances (total debits == total credits, both > 0);
 *  - only INCOME / EXPENSE ledgers affect profit and loss, so transfers, loan given /
 *    recovered, borrowings / repayments, investment purchases / sales at cost and
 *    card-bill payments can never appear as income or expenditure;
 *  - interest and capital gains are posted to separate income / expense ledgers.
 */

enum class LGroup(val label: String, val debitNature: Boolean) {
    ASSET("Assets", true), LIABILITY("Liabilities", false), EQUITY("Capital", false),
    INCOME("Income", false), EXPENSE("Expenses", true);
}

/** Sub-type refines behaviour (which ledgers a quick-entry voucher may use) and Tally parent group. */
enum class LKind(val group: LGroup, val label: String, val tallyParent: String) {
    CASH(LGroup.ASSET, "Cash", "Cash-in-Hand"),
    BANK(LGroup.ASSET, "Bank / wallet", "Bank Accounts"),
    RECEIVABLE(LGroup.ASSET, "Loan given / receivable", "Loans & Advances (Asset)"),
    INVESTMENT(LGroup.ASSET, "Investment", "Investments"),
    FIXED_ASSET(LGroup.ASSET, "Property / fixed asset", "Fixed Assets"),
    OTHER_ASSET(LGroup.ASSET, "Other asset", "Current Assets"),
    CREDIT_CARD(LGroup.LIABILITY, "Credit card", "Current Liabilities"),
    BORROWING(LGroup.LIABILITY, "Loan taken / borrowing", "Loans (Liability)"),
    OTHER_LIABILITY(LGroup.LIABILITY, "Other liability", "Current Liabilities"),
    CAPITAL(LGroup.EQUITY, "Capital / opening equity", "Capital Account"),
    INCOME(LGroup.INCOME, "Income", "Indirect Incomes"),
    EXPENSE(LGroup.EXPENSE, "Expense", "Indirect Expenses");

    val isMoney get() = this == CASH || this == BANK
}

data class LAccount(
    val id: String,
    val name: String,
    val kind: LKind,
    /** Opening balance in paise, positive in the account's natural direction (debit for assets/expenses). */
    val opening: Long = 0,
    val archived: Boolean = false,
) {
    val group get() = kind.group
}

data class Posting(val account: String, val debit: Long = 0, val credit: Long = 0) {
    init { require(debit >= 0 && credit >= 0) { "Negative posting" } }
    val net get() = debit - credit
}

enum class VType(val label: String, val tally: String) {
    EXPENSE("Expense", "Payment"),
    INCOME("Income", "Receipt"),
    TRANSFER("Transfer between own accounts", "Contra"),
    LOAN_GIVEN("Loan given", "Payment"),
    LOAN_RECOVERED("Loan recovered", "Receipt"),
    BORROWED("Money borrowed", "Receipt"),
    REPAID("Borrowing repaid", "Payment"),
    INVEST_BUY("Investment purchase", "Payment"),
    INVEST_SELL("Investment sale", "Receipt"),
    CARD_SPEND("Credit-card spend", "Journal"),
    CARD_PAYMENT("Credit-card bill payment", "Payment"),
    JOURNAL("Journal entry", "Journal");
}

data class Voucher(
    val id: String,
    val date: LocalDate,
    val type: VType,
    val postings: List<Posting>,
    val narration: String = "",
    val reference: String = "",
) {
    val totalDebit get() = postings.sumOf { it.debit }
    val totalCredit get() = postings.sumOf { it.credit }
    /** Headline amount shown in lists: the balanced total. */
    val amount get() = totalDebit
}

class LedgerError(msg: String) : IllegalArgumentException(msg)

object Paise {
    fun of(rupees: Double): Long = Math.round(rupees * 100)
    fun parse(s: String): Long? = parseAmount(s)?.let { of(it) }
    fun fmt(p: Long): String = inr(p / 100.0, decimals = p % 100 != 0L)
}

/** Builds correctly balanced vouchers from a simple "what happened" form. */
object Entry {
    /**
     * @param from the ledger money leaves (credit side), @param to where it goes (debit side).
     * @param extra interest / gain (positive) or loss (negative) component, with [extraAccount].
     */
    fun build(
        id: String, date: LocalDate, type: VType, from: String, to: String, amount: Long,
        narration: String = "", reference: String = "", extra: Long = 0, extraAccount: String? = null,
    ): Voucher {
        if (amount <= 0) throw LedgerError("Amount must be greater than zero")
        if (from == to) throw LedgerError("Choose two different accounts")
        val p = mutableListOf<Posting>()
        when (type) {
            // Recovery / sale: money received = principal (or cost) +/- interest or gain.
            VType.LOAN_RECOVERED, VType.INVEST_SELL -> {
                // from = receivable/investment (credited at principal/cost), to = bank (debited with cash received)
                p += Posting(from, credit = amount)
                if (extra != 0L) {
                    val acc = extraAccount ?: throw LedgerError("Choose the interest / gain ledger")
                    if (extra > 0) p += Posting(acc, credit = extra) else p += Posting(acc, debit = -extra)
                }
                val cash = amount + extra
                if (cash <= 0) throw LedgerError("Amount received must be positive")
                p += Posting(to, debit = cash)
            }
            // Repayment of a borrowing: principal reduces liability, interest is an expense.
            VType.REPAID -> {
                p += Posting(to, debit = amount)
                if (extra != 0L) {
                    if (extra < 0) throw LedgerError("Interest cannot be negative")
                    p += Posting(extraAccount ?: throw LedgerError("Choose the interest expense ledger"), debit = extra)
                }
                p += Posting(from, credit = amount + extra)
            }
            else -> {
                if (extra != 0L) throw LedgerError("${type.label} has no interest component")
                p += Posting(to, debit = amount); p += Posting(from, credit = amount)
            }
        }
        return Voucher(id, date, type, p, narration.trim(), reference.trim())
    }

    /** Which account kinds are allowed on the credit ("from") and debit ("to") side of each quick voucher. */
    fun sides(type: VType): Pair<Set<LKind>, Set<LKind>> {
        val money = setOf(LKind.CASH, LKind.BANK)
        return when (type) {
            VType.EXPENSE -> money + LKind.CREDIT_CARD to setOf(LKind.EXPENSE)
            VType.INCOME -> setOf(LKind.INCOME) to money
            VType.TRANSFER -> money to money
            VType.LOAN_GIVEN -> money to setOf(LKind.RECEIVABLE)
            VType.LOAN_RECOVERED -> setOf(LKind.RECEIVABLE) to money
            VType.BORROWED -> setOf(LKind.BORROWING) to money
            VType.REPAID -> money to setOf(LKind.BORROWING)
            VType.INVEST_BUY -> money to setOf(LKind.INVESTMENT, LKind.FIXED_ASSET)
            VType.INVEST_SELL -> setOf(LKind.INVESTMENT, LKind.FIXED_ASSET) to money
            VType.CARD_SPEND -> setOf(LKind.CREDIT_CARD) to setOf(LKind.EXPENSE)
            VType.CARD_PAYMENT -> money to setOf(LKind.CREDIT_CARD)
            VType.JOURNAL -> LKind.values().toSet() to LKind.values().toSet()
        }
    }

    fun extraKinds(type: VType): Set<LKind> = when (type) {
        VType.LOAN_RECOVERED, VType.INVEST_SELL -> setOf(LKind.INCOME, LKind.EXPENSE)
        VType.REPAID -> setOf(LKind.EXPENSE)
        else -> emptySet()
    }
}

data class TrialRow(val account: LAccount, val debit: Long, val credit: Long)
data class Statement(val lines: List<Pair<LAccount, Long>>) { val total get() = lines.sumOf { it.second } }
data class IncomeStatement(val income: Statement, val expense: Statement) { val surplus get() = income.total - expense.total }
data class BalanceSheet(val assets: Statement, val liabilities: Statement, val capital: Statement, val retained: Long) {
    val equity get() = capital.total + retained
    val balanced get() = assets.total == liabilities.total + equity
    val netWorth get() = assets.total - liabilities.total
}
data class CashFlow(val operating: Long, val investing: Long, val financing: Long, val internal: Long) {
    val net get() = operating + investing + financing
}
data class Duplicate(val a: Voucher, val b: Voucher)

class Ledger(accounts: List<LAccount>, vouchers: List<Voucher>) {
    val accounts: List<LAccount> = accounts
    val vouchers: List<Voucher> = vouchers.sortedWith(compareBy({ it.date }, { it.id }))
    private val byId = accounts.associateBy { it.id }

    fun account(id: String) = byId[id]

    fun validate(v: Voucher) {
        if (v.postings.size < 2) throw LedgerError("A voucher needs at least two lines")
        v.postings.forEach {
            val a = byId[it.account] ?: throw LedgerError("Unknown account ${it.account}")
            if (a.archived) throw LedgerError("${a.name} is archived")
            if (it.debit > 0 && it.credit > 0) throw LedgerError("A line cannot be both debit and credit")
            if (it.debit == 0L && it.credit == 0L) throw LedgerError("Empty line for ${a.name}")
        }
        if (v.totalDebit <= 0) throw LedgerError("Voucher amount must be greater than zero")
        if (v.totalDebit != v.totalCredit) throw LedgerError("Debits ${Paise.fmt(v.totalDebit)} and credits ${Paise.fmt(v.totalCredit)} do not match")
        if (v.type != VType.JOURNAL) {
            val (from, to) = Entry.sides(v.type)
            val extra = Entry.extraKinds(v.type)
            v.postings.forEach { p ->
                val k = byId.getValue(p.account).kind
                val ok = when {
                    p.credit > 0 && k in from -> true
                    p.debit > 0 && k in to -> true
                    k in extra -> true
                    else -> false
                }
                if (!ok) throw LedgerError("${byId.getValue(p.account).name} (${k.label}) cannot be used on this side of a ${v.type.label}")
            }
        }
    }

    fun post(v: Voucher): Ledger { validate(v); return Ledger(accounts, vouchers.filter { it.id != v.id } + v) }
    fun delete(id: String) = Ledger(accounts, vouchers.filter { it.id != id })
    fun upsertAccount(a: LAccount): Ledger {
        if (a.name.isBlank()) throw LedgerError("Account name is required")
        if (accounts.any { it.id != a.id && it.name.equals(a.name.trim(), true) }) throw LedgerError("An account named ${a.name} already exists")
        val old = byId[a.id]
        if (old != null && old.group != a.group && vouchers.any { v -> v.postings.any { it.account == a.id } })
            throw LedgerError("Cannot move ${old.name} to another group after it has been used")
        return Ledger(accounts.filter { it.id != a.id } + a.copy(name = a.name.trim()), vouchers)
    }
    fun removeAccount(id: String): Ledger {
        if (vouchers.any { v -> v.postings.any { it.account == id } }) throw LedgerError("This account has entries; archive it instead")
        return Ledger(accounts.filter { it.id != id }, vouchers)
    }

    private fun inRange(v: Voucher, from: LocalDate?, to: LocalDate?) = (from == null || !v.date.isBefore(from)) && (to == null || !v.date.isAfter(to))

    /** Net movement (debit − credit) for the account in the period. */
    fun movement(id: String, from: LocalDate? = null, to: LocalDate? = null): Long =
        vouchers.filter { inRange(it, from, to) }.sumOf { v -> v.postings.filter { it.account == id }.sumOf { it.net } }

    /** Closing balance in the account's natural direction (positive = normal). */
    fun balance(id: String, asOf: LocalDate? = null): Long {
        val a = byId[id] ?: return 0
        val m = movement(id, null, asOf)
        return a.opening + if (a.group.debitNature) m else -m
    }

    /** Opening balances are balanced against Capital automatically. */
    fun openingEquity(): Long = accounts.sumOf { a ->
        when (a.group) { LGroup.ASSET -> a.opening; LGroup.LIABILITY -> -a.opening; else -> 0 }
    }

    fun trialBalance(asOf: LocalDate? = null): List<TrialRow> {
        val rows = accounts.map { a ->
            val signed = if (a.group.debitNature) balance(a.id, asOf) else -balance(a.id, asOf)
            TrialRow(a, if (signed > 0) signed else 0, if (signed < 0) -signed else 0)
        }.filter { it.debit != 0L || it.credit != 0L }
        val oe = openingEquity()
        return if (oe == 0L) rows else rows + TrialRow(LAccount("_opening", "Opening balance equity", LKind.CAPITAL), if (oe < 0) -oe else 0, if (oe > 0) oe else 0)
    }

    fun incomeStatement(from: LocalDate?, to: LocalDate?): IncomeStatement {
        fun st(g: LGroup) = Statement(accounts.filter { it.group == g }.map { a ->
            val m = movement(a.id, from, to); a to (if (g.debitNature) m else -m)
        }.filter { it.second != 0L }.sortedByDescending { it.second })
        return IncomeStatement(st(LGroup.INCOME), st(LGroup.EXPENSE))
    }

    fun balanceSheet(asOf: LocalDate? = null): BalanceSheet {
        fun st(g: LGroup) = Statement(accounts.filter { it.group == g }.map { it to balance(it.id, asOf) }.filter { it.second != 0L })
        val capital = st(LGroup.EQUITY).let { s ->
            val oe = openingEquity()
            if (oe == 0L) s else Statement(s.lines + (LAccount("_opening", "Opening balance equity", LKind.CAPITAL) to oe))
        }
        val retained = incomeStatement(null, asOf).surplus
        return BalanceSheet(st(LGroup.ASSET), st(LGroup.LIABILITY), capital, retained)
    }

    /**
     * Cash-flow by activity for money accounts (cash + bank).
     * Operating = income/expense/card settlement; investing = investments, loans given, fixed assets;
     * financing = borrowings and capital; internal = transfers between own money accounts (excluded from net).
     */
    fun cashFlow(from: LocalDate?, to: LocalDate?): CashFlow {
        var op = 0L; var inv = 0L; var fin = 0L; var internal = 0L
        vouchers.filter { inRange(it, from, to) }.forEach { v ->
            val cash = v.postings.filter { byId[it.account]?.kind?.isMoney == true }.sumOf { it.net }
            val others = v.postings.filter { byId[it.account]?.kind?.isMoney != true }
            if (others.isEmpty()) { internal += v.postings.filter { it.debit > 0 }.sumOf { it.debit }; return@forEach }
            if (cash == 0L) return@forEach
            // allocate by the dominant non-money counter-account
            val main = others.maxByOrNull { abs(it.net) }!!
            when (byId.getValue(main.account).kind) {
                LKind.INVESTMENT, LKind.FIXED_ASSET, LKind.RECEIVABLE -> inv += cash
                LKind.BORROWING, LKind.CAPITAL -> fin += cash
                else -> op += cash
            }
        }
        return CashFlow(op, inv, fin, internal)
    }

    fun moneyAccountsTotal(asOf: LocalDate? = null) = accounts.filter { it.kind.isMoney }.sumOf { balance(it.id, asOf) }

    /** Expense ledgers' spending per month for budgeting. */
    fun spent(accountId: String, from: LocalDate, to: LocalDate) = movement(accountId, from, to)

    /** Possible duplicates: same headline amount, overlapping accounts, within [days] days. */
    fun duplicates(days: Long = 2): List<Duplicate> {
        val out = mutableListOf<Duplicate>()
        val vs = vouchers
        for (i in vs.indices) for (j in i + 1 until vs.size) {
            val a = vs[i]; val b = vs[j]
            if (ChronoUnit.DAYS.between(a.date, b.date) > days) break
            if (a.amount == b.amount && a.postings.map { it.account }.toSet() == b.postings.map { it.account }.toSet()) out += Duplicate(a, b)
        }
        return out
    }

    /** Statement lines (date, amount signed for money account) not matched by any voucher on that account. */
    fun unmatched(accountId: String, lines: List<Pair<LocalDate, Long>>, days: Long = 3): List<Pair<LocalDate, Long>> {
        val pool = vouchers.mapNotNull { v -> v.postings.filter { it.account == accountId }.sumOf { it.net }.takeIf { it != 0L }?.let { v.date to it } }.toMutableList()
        return lines.filter { (d, amt) ->
            val i = pool.indexOfFirst { it.second == amt && abs(ChronoUnit.DAYS.between(it.first, d)) <= days }
            if (i >= 0) { pool.removeAt(i); false } else true
        }
    }

    // ------------------------------------------------------------ storage
    fun toJson(): JSONObject = JSONObject().put("schema", 1)
        .put("accounts", JSONArray(accounts.map { a ->
            JSONObject().put("id", a.id).put("name", a.name).put("kind", a.kind.name).put("opening", a.opening).put("archived", a.archived)
        }))
        .put("vouchers", JSONArray(vouchers.map { v ->
            JSONObject().put("id", v.id).put("date", v.date.toString()).put("type", v.type.name).put("narration", v.narration).put("ref", v.reference)
                .put("lines", JSONArray(v.postings.map { JSONObject().put("a", it.account).put("dr", it.debit).put("cr", it.credit) }))
        }))

    companion object {
        fun fromJson(o: JSONObject): Ledger {
            val acc = (o.optJSONArray("accounts") ?: JSONArray()).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.map {
                LAccount(it.getString("id"), it.getString("name"), LKind.valueOf(it.getString("kind")), it.optLong("opening"), it.optBoolean("archived"))
            }
            val vs = (o.optJSONArray("vouchers") ?: JSONArray()).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.map { v ->
                val l = v.getJSONArray("lines")
                Voucher(v.getString("id"), LocalDate.parse(v.getString("date")), VType.valueOf(v.getString("type")),
                    (0 until l.length()).map { l.getJSONObject(it) }.map { Posting(it.getString("a"), it.optLong("dr"), it.optLong("cr")) },
                    v.optString("narration"), v.optString("ref"))
            }
            return Ledger(acc, vs)
        }

        fun starter(): Ledger = Ledger(listOf(
            LAccount("cash", "Cash in hand", LKind.CASH),
            LAccount("bank", "Savings bank", LKind.BANK),
            LAccount("capital", "Capital", LKind.CAPITAL),
            LAccount("salary", "Salary", LKind.INCOME),
            LAccount("interest_in", "Interest received", LKind.INCOME),
            LAccount("gains", "Capital gains", LKind.INCOME),
            LAccount("dividend", "Dividends", LKind.INCOME),
            LAccount("other_in", "Other income", LKind.INCOME),
            LAccount("food", "Food & groceries", LKind.EXPENSE),
            LAccount("housing", "Rent & housing", LKind.EXPENSE),
            LAccount("utilities", "Bills & utilities", LKind.EXPENSE),
            LAccount("transport", "Transport & fuel", LKind.EXPENSE),
            LAccount("health_exp", "Health & medicines", LKind.EXPENSE),
            LAccount("shopping", "Shopping", LKind.EXPENSE),
            LAccount("interest_out", "Interest paid", LKind.EXPENSE),
            LAccount("losses", "Capital losses", LKind.EXPENSE),
            LAccount("other_exp", "Other expenses", LKind.EXPENSE),
        ), emptyList())

        /** Indian financial year (1 April – 31 March) containing [d]. */
        fun financialYear(d: LocalDate): Pair<LocalDate, LocalDate> {
            val start = if (d.monthValue >= 4) LocalDate.of(d.year, 4, 1) else LocalDate.of(d.year - 1, 4, 1)
            return start to start.plusYears(1).minusDays(1)
        }
        fun fyLabel(d: LocalDate): String { val s = financialYear(d).first.year; return "FY $s-${(s + 1) % 100}".let { if ((s + 1) % 100 < 10) "FY $s-0${(s + 1) % 100}" else it } }
    }
}

/** Exports for spreadsheets and Tally Prime (offline XML import; no live connection). */
object LedgerExport {
    private fun csvCell(s: String) = if (s.any { it == ',' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
    private fun amt(p: Long) = "%d.%02d".format(p / 100, abs(p % 100)).let { if (p < 0 && p > -100) "-$it" else it }

    fun csv(l: Ledger): String = buildString {
        appendLine("Date,Voucher,Type,Account,Debit,Credit,Narration,Reference")
        l.vouchers.forEach { v -> v.postings.forEach { p ->
            appendLine(listOf(v.date.toString(), v.id, v.type.label, l.account(p.account)?.name ?: p.account,
                if (p.debit > 0) amt(p.debit) else "", if (p.credit > 0) amt(p.credit) else "", v.narration, v.reference).joinToString(",") { csvCell(it) })
        } }
    }

    private fun xml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")

    /** Tally Prime import XML: ledger masters followed by vouchers. Debit amounts are negative in Tally XML. */
    fun tallyXml(l: Ledger, company: String = ""): String = buildString {
        append("<ENVELOPE><HEADER><TALLYREQUEST>Import Data</TALLYREQUEST></HEADER><BODY><IMPORTDATA>")
        append("<REQUESTDESC><REPORTNAME>All Masters</REPORTNAME>")
        if (company.isNotBlank()) append("<STATICVARIABLES><SVCURRENTCOMPANY>${xml(company)}</SVCURRENTCOMPANY></STATICVARIABLES>")
        append("</REQUESTDESC><REQUESTDATA>")
        l.accounts.forEach { a ->
            append("<TALLYMESSAGE xmlns:UDF=\"TallyUDF\"><LEDGER NAME=\"${xml(a.name)}\" ACTION=\"Create\">")
            append("<NAME.LIST><NAME>${xml(a.name)}</NAME></NAME.LIST><PARENT>${xml(a.kind.tallyParent)}</PARENT>")
            if (a.opening != 0L) append("<OPENINGBALANCE>${amt(if (a.group.debitNature) -a.opening else a.opening)}</OPENINGBALANCE>")
            append("</LEDGER></TALLYMESSAGE>")
        }
        l.vouchers.forEach { v ->
            val d = v.date.toString().replace("-", "")
            append("<TALLYMESSAGE xmlns:UDF=\"TallyUDF\"><VOUCHER VCHTYPE=\"${v.type.tally}\" ACTION=\"Create\">")
            append("<DATE>$d</DATE><VOUCHERTYPENAME>${v.type.tally}</VOUCHERTYPENAME><VOUCHERNUMBER>${xml(v.id)}</VOUCHERNUMBER>")
            append("<NARRATION>${xml((v.narration + if (v.reference.isNotBlank()) " Ref: ${v.reference}" else "").trim())}</NARRATION>")
            v.postings.forEach { p ->
                val dr = p.debit > 0
                append("<ALLLEDGERENTRIES.LIST><LEDGERNAME>${xml(l.account(p.account)?.name ?: p.account)}</LEDGERNAME>")
                append("<ISDEEMEDPOSITIVE>${if (dr) "Yes" else "No"}</ISDEEMEDPOSITIVE><AMOUNT>${amt(if (dr) -p.debit else p.credit)}</AMOUNT></ALLLEDGERENTRIES.LIST>")
            }
            append("</VOUCHER></TALLYMESSAGE>")
        }
        append("</REQUESTDATA></IMPORTDATA></BODY></ENVELOPE>")
    }

    /** Parses the CSV produced by [csv] back into vouchers (for backup round-trips and spreadsheet edits). */
    fun parseCsv(text: String, l: Ledger): List<Voucher> {
        val rows = text.lines().drop(1).filter { it.isNotBlank() }.map { splitCsv(it) }
        val byName = l.accounts.associateBy { it.name.lowercase() }
        return rows.groupBy { it[1] }.map { (id, rs) ->
            val f = rs.first()
            Voucher(id, LocalDate.parse(f[0]), VType.values().firstOrNull { it.label == f[2] } ?: VType.JOURNAL,
                rs.map { r -> Posting(byName[r[3].lowercase()]?.id ?: throw LedgerError("Unknown account ${r[3]}"),
                    if (r[4].isBlank()) 0 else Paise.of(r[4].toDouble()), if (r[5].isBlank()) 0 else Paise.of(r[5].toDouble())) },
                f.getOrElse(6) { "" }, f.getOrElse(7) { "" })
        }
    }

    fun splitCsv(line: String): List<String> {
        val out = mutableListOf<String>(); val sb = StringBuilder(); var q = false; var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                q && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> { sb.append('"'); i++ }
                c == '"' -> q = !q
                c == ',' && !q -> { out += sb.toString(); sb.clear() }
                else -> sb.append(c)
            }
            i++
        }
        out += sb.toString(); return out
    }
}
