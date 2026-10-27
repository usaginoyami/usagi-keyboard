package com.usaginoyami.keyboard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PunctLogicTest {
    @Test fun attachesAfterWordAndSpace() {
        for (p in listOf(".", ",", "!", "?", ";", ":")) assertTrue(PunctLogic.swallowsSpace("olá ", p))
        assertTrue(PunctLogic.swallowsSpace("tudo bem ", ","))
        assertTrue(PunctLogic.swallowsSpace("ano 2026 ", "."))
        assertTrue(PunctLogic.swallowsSpace("(sim) ", "."))
    }

    @Test fun leavesOtherCasesAlone() {
        assertFalse(PunctLogic.swallowsSpace("olá", "."))        // sem espaço
        assertFalse(PunctLogic.swallowsSpace("olá  ", "."))      // dois espaços: não mexe
        assertFalse(PunctLogic.swallowsSpace(" ", "."))          // só um espaço
        assertFalse(PunctLogic.swallowsSpace("oi.\n", "."))
        assertFalse(PunctLogic.swallowsSpace("oi. ", "."))       // "oi. ." não gruda
        assertFalse(PunctLogic.swallowsSpace("olá ", "-"))       // outros símbolos não
        assertFalse(PunctLogic.swallowsSpace("olá ", ".."))
    }
}
