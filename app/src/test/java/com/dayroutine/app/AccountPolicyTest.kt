package com.dayroutine.app
import org.junit.Assert.*
import org.junit.Test
class AccountPolicyTest {
    @Test fun ownerIsolation() {
        assertTrue(AccountPolicy.mayOpen(null,null,false))
        assertTrue(AccountPolicy.mayOpen("A","A",true))
        assertFalse(AccountPolicy.mayOpen("A","B",true))
        assertFalse(AccountPolicy.mayOpen("A",null,false))
        assertFalse(AccountPolicy.mayOpen("A","A",false))
        assertFalse(AccountPolicy.mayBind("A","B",true))
        assertFalse(AccountPolicy.mayBind(null,"A",false))
        assertFalse(AccountPolicy.mayBind(null,"",true))
        assertTrue(AccountPolicy.mayBind(null,"A",true))
        assertTrue(AccountPolicy.mayBind("A","A",true))
        assertTrue(AccountPolicy.sameProject("test","test"))
        assertFalse(AccountPolicy.sameProject("test","prod"))
        assertFalse(AccountPolicy.sameProject(null,"test"))
    }
    @Test fun profileValidation() {
        assertTrue(AccountPolicy.validProfile("Keshav",""))
        assertTrue(AccountPolicy.validProfile("Keshav","18"))
        assertTrue(AccountPolicy.validProfile("Keshav","120"))
        assertFalse(AccountPolicy.validProfile("  ","30"))
        assertFalse(AccountPolicy.validProfile("x".repeat(81),"30"))
        assertFalse(AccountPolicy.validProfile("Keshav","17"))
        assertFalse(AccountPolicy.validProfile("Keshav","121"))
        assertFalse(AccountPolicy.validProfile("Keshav","018"))
    }
}
