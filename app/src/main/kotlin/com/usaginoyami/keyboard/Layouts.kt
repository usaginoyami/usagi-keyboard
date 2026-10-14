package com.usaginoyami.keyboard

enum class Layer { LETTERS, SYM1, SYM2 }

enum class Shift { OFF, ON, CAPS }

/** Layouts e regras do teclado, em Kotlin puro (testável na JVM). */
object Layouts {

    val digits: List<String> = "1234567890".map { it.toString() }

    val letterRows: List<List<String>> =
        listOf("qwertyuiop", "asdfghjkl", "zxcvbnm").map { row -> row.map { it.toString() } }

    private val sym1: List<List<String>> = listOf(
        digits,
        listOf("@", "#", "R$", "_", "&", "-", "+", "(", ")", "/"),
        listOf("*", "\"", "'", ":", ";", "!", "?"),
    )

    private val sym2: List<List<String>> = listOf(
        listOf("~", "`", "|", "•", "°", "^", "÷", "×", "¶", "§"),
        listOf("€", "£", "¥", "¢", "%", "=", "{", "}", "[", "]"),
        listOf("<", ">", "\\", "©", "®", "™", "…"),
    )

    fun symbolRows(layer: Layer): List<List<String>> = when (layer) {
        Layer.SYM1 -> sym1
        Layer.SYM2 -> sym2
        Layer.LETTERS -> emptyList()
    }

    private val accents: Map<String, List<String>> = mapOf(
        "a" to listOf("á", "à", "â", "ã", "ä"),
        "e" to listOf("é", "è", "ê", "ë"),
        "i" to listOf("í", "ì", "î", "ï"),
        "o" to listOf("ó", "ò", "ô", "õ", "ö"),
        "u" to listOf("ú", "ù", "û", "ü"),
        "c" to listOf("ç"),
        "n" to listOf("ñ"),
    )

    fun hasAccents(letter: String) = letter.lowercase() in accents

    fun accentsFor(letter: String, upper: Boolean): List<String> =
        accents[letter.lowercase()].orEmpty().map { if (upper) it.uppercase() else it }
}

object ShiftLogic {
    /** Toque na tecla shift: OFF→ON; ON→CAPS se foi toque duplo rápido, senão OFF; CAPS→OFF. */
    fun onTap(current: Shift, msSinceLastTap: Long): Shift = when {
        current == Shift.CAPS -> Shift.OFF
        current == Shift.ON && msSinceLastTap < DOUBLE_TAP_MS -> Shift.CAPS
        current == Shift.ON -> Shift.OFF
        else -> Shift.ON
    }

    /** Depois de digitar: CAPS continua; senão liga se o campo pede maiúscula (início de frase), desliga se não. */
    fun afterCommit(current: Shift, fieldWantsCaps: Boolean): Shift = when {
        current == Shift.CAPS -> Shift.CAPS
        fieldWantsCaps -> Shift.ON
        else -> Shift.OFF
    }

    const val DOUBLE_TAP_MS = 350L
}
