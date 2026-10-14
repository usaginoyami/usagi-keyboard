package com.usaginoyami.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutsTest {

    @Test
    fun letterRowsAreQwerty() {
        assertEquals(listOf(10, 9, 7), Layouts.letterRows.map { it.size })
        assertEquals("qwertyuiopasdfghjklzxcvbnm", Layouts.letterRows.flatten().joinToString(""))
    }

    @Test
    fun symbolLayersHaveThreeRowsAndBrazilianReal() {
        assertEquals(3, Layouts.symbolRows(Layer.SYM1).size)
        assertEquals(3, Layouts.symbolRows(Layer.SYM2).size)
        assertTrue("R$" in Layouts.symbolRows(Layer.SYM1).flatten())
        assertTrue(Layouts.symbolRows(Layer.LETTERS).isEmpty())
    }

    @Test
    fun accentsForPortuguese() {
        assertEquals(listOf("á", "à", "â", "ã", "ä"), Layouts.accentsFor("a", upper = false))
        assertEquals(listOf("Ç"), Layouts.accentsFor("c", upper = true))
        assertEquals(listOf("Õ"), Layouts.accentsFor("o", upper = true).filter { it == "Õ" })
        assertTrue(Layouts.accentsFor("z", upper = false).isEmpty())
        assertTrue(Layouts.hasAccents("E"))
        assertFalse(Layouts.hasAccents("k"))
    }

    @Test
    fun shiftTapCycle() {
        assertEquals(Shift.ON, ShiftLogic.onTap(Shift.OFF, 10_000))
        assertEquals(Shift.CAPS, ShiftLogic.onTap(Shift.ON, 100))
        assertEquals(Shift.OFF, ShiftLogic.onTap(Shift.ON, 1_000))
        assertEquals(Shift.OFF, ShiftLogic.onTap(Shift.CAPS, 100))
    }

    @Test
    fun shiftAfterTyping() {
        assertEquals(Shift.OFF, ShiftLogic.afterCommit(Shift.ON, fieldWantsCaps = false))
        assertEquals(Shift.ON, ShiftLogic.afterCommit(Shift.OFF, fieldWantsCaps = true))
        assertEquals(Shift.CAPS, ShiftLogic.afterCommit(Shift.CAPS, fieldWantsCaps = false))
    }
}
