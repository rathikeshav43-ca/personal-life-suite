import com.dayroutine.app.AccountPolicy
fun main() {
    var n=0
    fun expect(value:Boolean) { check(value);n++ }
    expect(AccountPolicy.mayOpen(null,null,false))
    expect(AccountPolicy.mayOpen("A","A",true))
    expect(!AccountPolicy.mayOpen("A","B",true))
    expect(!AccountPolicy.mayOpen("A",null,false))
    expect(!AccountPolicy.mayOpen("A","A",false))
    expect(!AccountPolicy.mayBind("A","B",true))
    expect(!AccountPolicy.mayBind(null,"A",false))
    expect(!AccountPolicy.mayBind(null,"",true))
    expect(AccountPolicy.mayBind(null,"A",true))
    expect(AccountPolicy.mayBind("A","A",true))
    expect(AccountPolicy.sameProject("test","test"))
    expect(!AccountPolicy.sameProject("test","prod"))
    expect(!AccountPolicy.sameProject(null,"test"))
    expect(AccountPolicy.validProfile("Test adult",""))
    expect(AccountPolicy.validProfile("Test adult","18"))
    expect(AccountPolicy.validProfile("Test adult","120"))
    expect(!AccountPolicy.validProfile("  ","30"))
    expect(!AccountPolicy.validProfile("x".repeat(81),"30"))
    expect(!AccountPolicy.validProfile("Test adult","17"))
    expect(!AccountPolicy.validProfile("Test adult","121"))
    expect(!AccountPolicy.validProfile("Test adult","018"))
    expect(!AccountPolicy.validProfile("Test\nAdult","30"))
    println("$n account-policy assertions passed")
}
