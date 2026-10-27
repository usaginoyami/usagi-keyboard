package com.usaginoyami.keyboard

/**
 * "Calor" da digitação (0..1): sobe quando você digita rápido e esfria sozinho.
 * Os olhos do mascote acendem de acordo com ele. Kotlin puro, testado.
 */
object TypingHeat {
    /** Quanto o calor esfria por milissegundo (1,5 s para ir de 1 a 0). */
    const val COOL_PER_MS = 1f / 1500f

    /** [gapMs]: tempo desde a tecla anterior. Toques espaçados não esquentam. */
    fun bump(heat: Float, gapMs: Long): Float {
        val add = when {
            gapMs < 0 -> 0f
            gapMs < 250 -> 0.25f
            gapMs < 450 -> 0.12f
            else -> 0f
        }
        return (heat + add).coerceIn(0f, 1f)
    }

    fun cool(heat: Float, dtMs: Float): Float = (heat - dtMs * COOL_PER_MS).coerceIn(0f, 1f)
}
