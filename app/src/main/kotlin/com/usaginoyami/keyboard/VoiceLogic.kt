package com.usaginoyami.keyboard

/** Regras puras de como o texto falado entra no campo (testáveis sem Android). */
object VoiceLogic {
    /** Espaço antes do texto falado quando o que vem antes do cursor não termina em espaço/abertura. */
    fun needsLeadingSpace(before: String): Boolean =
        before.isNotEmpty() && !before.last().isWhitespace() && before.last() !in "([{\"'¿¡-/"

    /** [capitalize]: primeira letra maiúscula (começo de frase / shift ligado). */
    fun format(spoken: String, before: String, capitalize: Boolean): String {
        val text = spoken.trim()
        if (text.isEmpty()) return ""
        val body = if (capitalize) text.replaceFirstChar { it.uppercase() } else text
        return (if (needsLeadingSpace(before)) " " else "") + body
    }
}
