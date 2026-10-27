package com.usaginoyami.keyboard

import java.util.Base64

/** Atalho de texto: digitar [trigger] seguido de espaço vira [text]. */
data class Snippet(val trigger: String, val text: String)

/** Regras dos atalhos de texto (Kotlin puro, testável). */
object SnippetLogic {
    const val MAX_SNIPPETS = 60
    const val MAX_TEXT = 1000

    /** Atalho válido: 2 a 20 caracteres, sem espaços. Recomendado começar com "/" (ex.: /email). */
    fun cleanTrigger(raw: String): String = raw.trim().filter { !it.isWhitespace() }.take(20).lowercase()

    fun isValid(trigger: String, text: String): Boolean =
        trigger.length >= 2 && trigger.none { it.isWhitespace() } && text.isNotBlank() && text.length <= MAX_TEXT

    /** Adiciona ou troca (mesmo atalho = atualiza). */
    fun upsert(items: List<Snippet>, trigger: String, text: String): List<Snippet> {
        val t = cleanTrigger(trigger)
        if (!isValid(t, text)) return items
        val next = items.filter { it.trigger != t } + Snippet(t, text)
        return next.sortedBy { it.trigger }.take(MAX_SNIPPETS)
    }

    fun remove(items: List<Snippet>, trigger: String): List<Snippet> = items.filter { it.trigger != trigger }

    /** O trecho colado ao cursor, sem espaços: "oi /email" → "/email". */
    fun tokenBefore(before: String): String = before.takeLastWhile { !it.isWhitespace() }

    /** Se o trecho antes do cursor termina num atalho (palavra inteira), devolve ele. */
    fun match(items: List<Snippet>, before: String): Snippet? {
        val token = tokenBefore(before).lowercase()
        if (token.length < 2) return null
        return items.firstOrNull { it.trigger == token }
    }

    // Formato: uma linha por atalho -> "<atalho em base64>|<texto em base64>"
    fun encode(items: List<Snippet>): String {
        val enc = Base64.getEncoder()
        return items.joinToString("\n") {
            enc.encodeToString(it.trigger.toByteArray(Charsets.UTF_8)) + "|" + enc.encodeToString(it.text.toByteArray(Charsets.UTF_8))
        }
    }

    fun decode(s: String): List<Snippet> {
        val dec = Base64.getDecoder()
        return s.lineSequence().mapNotNull { line ->
            val parts = line.split('|')
            if (parts.size != 2) return@mapNotNull null
            val t = runCatching { String(dec.decode(parts[0]), Charsets.UTF_8) }.getOrNull() ?: return@mapNotNull null
            val x = runCatching { String(dec.decode(parts[1]), Charsets.UTF_8) }.getOrNull() ?: return@mapNotNull null
            if (isValid(t, x)) Snippet(t, x) else null
        }.toList()
    }
}

/** Ao tocar numa correção/atalho e apagar logo em seguida, volta ao que foi digitado. */
data class Replacement(val original: String, val replaced: String)

object UndoLogic {
    /** [before] = texto antes do cursor. Se termina em "<substituído><espaço>", dá para desfazer. */
    fun canUndo(r: Replacement?, before: String): Boolean =
        r != null && before.endsWith(r.replaced + " ")

    /** Quantos caracteres apagar para desfazer (a palavra trocada + o espaço). */
    fun deleteCount(r: Replacement): Int = r.replaced.length + 1
}

/** Escolher o acento arrastando o dedo: a faixa de acentos tem [count] teclas de acento + 1 de fechar, de largura igual. */
object AccentPick {
    /** Índice da tecla sob o dedo (0..count-1 = acento, count = fechar). */
    fun indexAt(xInRoot: Float, rootWidth: Float, count: Int): Int {
        if (count <= 0 || rootWidth <= 0f) return -1
        val step = rootWidth / (count + 1)
        return (xInRoot / step).toInt().coerceIn(0, count)
    }
}
