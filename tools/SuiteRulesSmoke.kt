import com.dayroutine.app.SuiteRules
import com.dayroutine.app.SuiteNavigation
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.time.LocalTime

fun main() {
    val zone = ZoneId.of("Asia/Kolkata")
    val now = Instant.parse("2026-12-12T02:00:00Z") // 07:30 IST
    check(SuiteRules.time("08:00") == LocalTime.of(8,0))
    check(SuiteRules.time("24:00") == null)
    check(SuiteRules.time("8:00") == null)
    check(SuiteRules.time("08:60") == null)
    check(SuiteRules.nextDaily(LocalTime.of(8,0),now,zone)==Instant.parse("2026-12-12T02:30:00Z"))
    check(SuiteRules.nextDaily(LocalTime.of(7,30),now,zone)==Instant.parse("2026-12-13T02:00:00Z"))
    check(SuiteRules.activeMillis(5000,0,20000)==5000L)
    check(SuiteRules.activeMillis(5000,10000,20000)==15000L)
    check(SuiteRules.activeMillis(5000,10000,9000)==5000L)
    check(SuiteRules.adherence(listOf(60,60),listOf(90,30))==75)
    check(SuiteRules.adherence(listOf(0),listOf(30))==null)
    check(SuiteRules.adherence(listOf(60),listOf(-20))==0)
    check(SuiteRules.csvCell("a,\"b\"")=="\"a,\"\"b\"\"\"")
    check(SuiteRules.csvCell("=1+1")=="\"'=1+1\"")
    check(SuiteRules.csvCell("  @SUM(1)")=="\"'  @SUM(1)\"")
    val day=LocalDate.of(2026,12,12)
    val sections=SuiteNavigation.financeGroups.flatMap{it.second}.map{it.first}
    check(sections.size==16 && sections.distinct().size==16)
    check(sections.all(SuiteNavigation::financeValid))
    check(!SuiteNavigation.financeValid("missing"))
    check(SuiteNavigation.financeGroup("cashflow")=="Reports")
    check(SuiteNavigation.financeLabel("entries")=="Transactions")
    check(SuiteNavigation.dayWindow(day,null,0).size==6)
    check(SuiteNavigation.dayWindow(day,null,2).size==8)
    check(SuiteNavigation.dayWindow(day,day.minusDays(40),0).first()==day.minusDays(40))
    check(!SuiteNavigation.relock(null,1_000_000))
    check(!SuiteNavigation.relock(1000,120999))
    check(SuiteNavigation.relock(1000,121000))
    check(SuiteNavigation.relock(0,200000))
    check(SuiteRules.partialMinutes(1)==0)
    check(SuiteRules.partialMinutes(5)==2)
    check(SuiteRules.partialMinutes(15)==7)
    check(SuiteRules.partialMinutes(60)==30)
    check(SuiteRules.taskMatches("Today",false,day,day))
    check(SuiteRules.taskMatches("Today",false,day.minusDays(2),day))
    check(!SuiteRules.taskMatches("Today",false,day.plusDays(1),day))
    check(!SuiteRules.taskMatches("Today",false,null,day))
    check(!SuiteRules.taskMatches("Today",true,day,day))
    check(SuiteRules.taskMatches("Open",false,null,day))
    check(SuiteRules.taskMatches("Completed",true,null,day))
    check(!SuiteRules.taskMatches("Open",true,day,day))
    check(SuiteRules.taskMatches("All",true,day,day))
    println("40 SuiteRules and navigation smoke checks passed")
}
