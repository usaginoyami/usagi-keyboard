package com.usaginoyami.keyboard

import java.text.Normalizer
import kotlin.math.abs

/**
 * Motor de sugestões de palavras (Kotlin puro, testável na JVM).
 *
 * - Casa o começo da palavra sem ligar para acento ("nao" → "não", "voce" → "você")
 * - Se sobrar espaço, tenta corrigir erro de digitação de 1 letra ("obrigdo" → "obrigado")
 * - Aprende as palavras que o usuário digita (nomes, gírias) e dá preferência a elas
 *
 * [words] vem ordenada da mais para a menos frequente.
 */
class WordEngine(words: List<String>) {

    private val dict: Array<String> = words.toTypedArray()
    private val norm: Array<String> = Array(dict.size) { normalize(dict[it]) }
    private val rank: HashMap<String, Int> = HashMap<String, Int>(dict.size * 2).also { m ->
        dict.forEachIndexed { i, w -> m.putIfAbsent(w, i) }
    }

    /** Índices das palavras ordenados pela forma sem acento, para achar o intervalo de um prefixo. */
    private val byNorm: IntArray = dict.indices.sortedWith(compareBy<Int> { norm[it] }.thenBy { it }).toIntArray()

    private val byLength: Map<Int, IntArray> = dict.indices.groupBy { norm[it].length }.mapValues { it.value.toIntArray() }

    private val user = HashMap<String, Int>()

    // ---------- palavras aprendidas ----------

    fun loadUser(words: Map<String, Int>) {
        user.clear()
        user.putAll(words)
    }

    fun userSnapshot(): Map<String, Int> = HashMap(user)

    fun clearUser() = user.clear()

    /** Conta uma palavra digitada. Palavras muito comuns não precisam ser aprendidas. */
    fun learn(word: String) {
        val w = word.lowercase()
        if (w.length !in 2..MAX_WORD || !w.all { it.isLetter() }) return
        if ((rank[w] ?: Int.MAX_VALUE) < SKIP_LEARN_RANK) return
        user[w] = (user[w] ?: 0) + 1
        if (user.size > MAX_USER_WORDS) {
            val drop = user.entries.sortedBy { it.value }.take(user.size - MAX_USER_WORDS).map { it.key }
            drop.forEach { user.remove(it) }
        }
    }

    // ---------- sugestões ----------

    /** Até [max] sugestões para a palavra que está sendo digitada, já com a mesma caixa (Maiúscula/MAIÚSCULA). */
    fun suggest(typed: String, max: Int = 3): List<String> {
        if (typed.isEmpty()) return emptyList()
        val lower = typed.lowercase()
        val p = normalize(lower)

        // 1) Palavras que começam com o que foi digitado (dicionário + aprendidas).
        val candidates = LinkedHashMap<String, Double>()
        for (idx in topPrefixIndices(p, PREFIX_POOL)) candidates[dict[idx]] = baseScore(idx)
        for ((w, count) in user) {
            if (count >= MIN_LEARNED_COUNT && normalize(w).startsWith(p)) candidates.putIfAbsent(w, 0.0)
        }
        val scored = candidates.entries
            .map { (w, base) -> w to (if (base == 0.0) baseScoreOf(w) else base) + userBoost(w) }
            .filter { it.first != lower }
            .sortedByDescending { it.second }
            .map { it.first }
            .toMutableList()

        // 2) Poucos resultados: tenta corrigir erro de digitação (1 letra trocada, faltando, sobrando ou trocada de lugar).
        if (scored.size < max && p.length >= 3) {
            val taken = scored.toHashSet()
            val typos = ArrayList<Pair<String, Double>>()
            for (len in (p.length - 1)..(p.length + 1)) {
                val bucket = byLength[len] ?: continue
                for (idx in bucket) {
                    val w = dict[idx]
                    if (w != lower && w !in taken && withinOneEdit(p, norm[idx])) typos.add(w to baseScore(idx) * TYPO_PENALTY + userBoost(w))
                }
            }
            scored += typos.sortedByDescending { it.second }.map { it.first }.take(max - scored.size)
        }

        return scored.take(max).map { matchCase(typed, it) }
    }

    private fun baseScore(idx: Int) = 1000.0 / (idx + 50.0)

    private fun baseScoreOf(word: String): Double = rank[word]?.let { baseScore(it) } ?: 0.0

    private fun userBoost(word: String): Double {
        val count = user[word] ?: return 0.0
        return if (count >= MIN_LEARNED_COUNT) minOf(count, 20) * USER_WEIGHT else 0.0
    }

    /** As [limit] palavras mais frequentes (menor índice) cujo texto sem acento começa com [prefix]. */
    private fun topPrefixIndices(prefix: String, limit: Int): List<Int> {
        var lo = 0
        var hi = byNorm.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (norm[byNorm[mid]] < prefix) lo = mid + 1 else hi = mid
        }
        val best = ArrayList<Int>(limit + 1)
        var i = lo
        while (i < byNorm.size) {
            val idx = byNorm[i]
            if (!norm[idx].startsWith(prefix)) break
            if (best.size < limit || idx < best.last()) {
                var pos = best.size
                while (pos > 0 && best[pos - 1] > idx) pos--
                best.add(pos, idx)
                if (best.size > limit) best.removeAt(best.size - 1)
            }
            i++
        }
        return best
    }

    companion object {
        const val MAX_WORD = 24
        const val MAX_USER_WORDS = 2000
        const val MIN_LEARNED_COUNT = 2
        private const val SKIP_LEARN_RANK = 2000
        private const val PREFIX_POOL = 12
        private const val TYPO_PENALTY = 0.5
        private const val USER_WEIGHT = 3.0

        /** Minúsculas e sem acentos: "Ação" → "acao". */
        fun normalize(s: String): String =
            Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }

        /** Mantém a caixa do que foi digitado: "Ola" → "Olá", "OLA" → "OLÁ". */
        fun matchCase(typed: String, suggestion: String): String = when {
            typed.length > 1 && typed.all { it.isUpperCase() } -> suggestion.uppercase()
            typed.first().isUpperCase() -> suggestion.replaceFirstChar { it.uppercase() }
            else -> suggestion
        }

        /** True se [a] e [b] diferem em no máximo uma troca, inserção, remoção ou troca de duas letras vizinhas. */
        fun withinOneEdit(a: String, b: String): Boolean {
            if (a == b) return true
            val la = a.length
            val lb = b.length
            if (abs(la - lb) > 1) return false
            var i = 0
            while (i < la && i < lb && a[i] == b[i]) i++
            if (i == la || i == lb) return true
            return when {
                la == lb ->
                    a.substring(i + 1) == b.substring(i + 1) ||
                        (i + 1 < la && a[i] == b[i + 1] && a[i + 1] == b[i] && a.substring(i + 2) == b.substring(i + 2))
                la > lb -> a.substring(i + 1) == b.substring(i)
                else -> a.substring(i) == b.substring(i + 1)
            }
        }

        // Formato das palavras aprendidas: uma linha por palavra -> "palavra<TAB>contagem"
        fun encodeUser(words: Map<String, Int>): String =
            words.entries.joinToString("\n") { "${it.key}\t${it.value}" }

        fun decodeUser(s: String): Map<String, Int> {
            val out = HashMap<String, Int>()
            s.lineSequence().forEach { line ->
                val parts = line.split('\t')
                if (parts.size == 2) parts[1].toIntOrNull()?.let { if (parts[0].isNotBlank()) out[parts[0]] = it }
            }
            return out
        }
    }
}
