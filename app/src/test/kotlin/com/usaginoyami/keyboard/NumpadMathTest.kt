package com.usaginoyami.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumpadMathTest {

    @Test
    fun basicOperationsAndPrecedence() {
        assertEquals("5", NumpadMath.evaluate("2+3"))
        assertEquals("14", NumpadMath.evaluate("2+3×4"))
        assertEquals("20", NumpadMath.evaluate("(2+3)×4"))
        assertEquals("2,5", NumpadMath.evaluate("5÷2"))
        assertEquals("-3", NumpadMath.evaluate("2-5"))
        assertEquals("7", NumpadMath.evaluate("2−(-5)"))
    }

    @Test
    fun decimalsAcceptCommaAndDot() {
        assertEquals("0,3", NumpadMath.evaluate("0,1+0,2"))
        assertEquals("0,3", NumpadMath.evaluate("0.1+0.2"))
        assertEquals("1,5", NumpadMath.evaluate(".5+1"))
    }

    @Test
    fun percentWorksLikeAPocketCalculator() {
        assertEquals("220", NumpadMath.evaluate("200+10%"))
        assertEquals("180", NumpadMath.evaluate("200-10%"))
        assertEquals("20", NumpadMath.evaluate("200×10%"))
        assertEquals("0,5", NumpadMath.evaluate("50%"))
    }

    @Test
    fun invalidThingsAreRejected() {
        assertNull(NumpadMath.evaluate("5÷0"))
        assertNull(NumpadMath.evaluate("5+"))
        assertNull(NumpadMath.evaluate("(1+2"))
        assertNull(NumpadMath.evaluate("1..2+3"))
    }

    @Test
    fun findsTheExpressionAtTheEndOfTheText() {
        val m = NumpadMath.findAndEvaluate("total: 12+3×4")!!
        assertEquals("24", m.result)
        assertEquals("12+3×4".length, m.consumed)
    }

    @Test
    fun dropsLeadingGarbageUntilItCloses() {
        val m = NumpadMath.findAndEvaluate("tel 12 34+5")!!
        assertEquals("39", m.result)
    }

    @Test
    fun needsAtLeastOneOperation() {
        assertNull(NumpadMath.findAndEvaluate("abc 123"))
        assertNull(NumpadMath.findAndEvaluate("-5"))
        assertNull(NumpadMath.findAndEvaluate("5+"))
        assertNull(NumpadMath.findAndEvaluate(""))
    }

    @Test
    fun bigAndRoundedResults() {
        assertEquals("33,3333333333", NumpadMath.evaluate("100÷3"))
        assertNull(NumpadMath.evaluate("999999999999×999999999999"))
    }
}
