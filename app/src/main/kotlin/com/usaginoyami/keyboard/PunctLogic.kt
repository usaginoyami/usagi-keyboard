package com.usaginoyami.keyboard

/** Pontuação "grudada": ao digitar . , ! ? ; : depois de "palavra␣", o espaço sobrando some (Kotlin puro). */
object PunctLogic {

    private const val ATTACH = ".,!?;:"
    private const val CLOSERS = ")]}%\"'»"

    /** [before] = texto logo antes do cursor (basta o final), [typed] = o que a tecla vai escrever. */
    fun swallowsSpace(before: String, typed: String): Boolean {
        if (typed.length != 1 || typed[0] !in ATTACH) return false
        if (before.length < 2 || before.last() != ' ') return false
        val c = before[before.length - 2]
        return c.isLetterOrDigit() || c in CLOSERS
    }
}
