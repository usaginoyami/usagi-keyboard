package com.usaginoyami.keyboard

import java.util.Base64

data class ClipItem(val text: String, val time: Long, val pinned: Boolean = false)

/**
 * Regras do histórico de cópias (Kotlin puro, testável).
 * Privacidade: itens não fixados somem depois de 1 hora; textos enormes são ignorados.
 */
object ClipLogic {
    const val TTL_MS = 60L * 60 * 1000
    const val MAX_UNPINNED = 30
    const val MAX_PINNED = 30
    const val MAX_LENGTH = 5000

    /** Adiciona (ou traz pra frente) um texto copiado. Repetido não duplica e mantém o "fixado". */
    fun add(items: List<ClipItem>, text: String, now: Long): List<ClipItem> {
        if (text.isBlank() || text.length > MAX_LENGTH) return items
        val existing = items.firstOrNull { it.text == text }
        val updated = ClipItem(text, now, existing?.pinned ?: false)
        return prune(listOf(updated) + items.filter { it.text != text }, now)
    }

    /** Tira o que expirou e limita a quantidade; fixados não expiram. */
    fun prune(items: List<ClipItem>, now: Long): List<ClipItem> {
        val alive = items.filter { it.pinned || now - it.time < TTL_MS }
        val pinned = alive.filter { it.pinned }.take(MAX_PINNED)
        val rest = alive.filter { !it.pinned }.take(MAX_UNPINNED)
        return (pinned + rest).sortedByDescending { it.time }
    }

    /** Fixa ou desafixa. Ao desafixar o relógio de 1h recomeça, pra não sumir na hora. */
    fun togglePin(items: List<ClipItem>, text: String, now: Long): List<ClipItem> =
        items.map { if (it.text == text) it.copy(pinned = !it.pinned, time = if (it.pinned) now else it.time) else it }

    fun remove(items: List<ClipItem>, text: String): List<ClipItem> = items.filter { it.text != text }

    fun clearUnpinned(items: List<ClipItem>): List<ClipItem> = items.filter { it.pinned }

    /** Ordem de exibição: fixados primeiro, depois os mais recentes. */
    fun display(items: List<ClipItem>): List<ClipItem> =
        items.filter { it.pinned }.sortedByDescending { it.time } + items.filter { !it.pinned }.sortedByDescending { it.time }

    // Formato: uma linha por item -> "<0|1>|<tempo>|<texto em base64>"
    fun encode(items: List<ClipItem>): String {
        val enc = Base64.getEncoder()
        return items.joinToString("\n") { "${if (it.pinned) 1 else 0}|${it.time}|${enc.encodeToString(it.text.toByteArray(Charsets.UTF_8))}" }
    }

    fun decode(s: String): List<ClipItem> {
        val dec = Base64.getDecoder()
        return s.lineSequence().mapNotNull { line ->
            val parts = line.split('|')
            if (parts.size != 3) return@mapNotNull null
            val time = parts[1].toLongOrNull() ?: return@mapNotNull null
            val text = runCatching { String(dec.decode(parts[2]), Charsets.UTF_8) }.getOrNull() ?: return@mapNotNull null
            ClipItem(text, time, parts[0] == "1")
        }.toList()
    }
}
