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

    /** Para cada forma sem acento, a palavra acentuada mais comum ("nao" → índice de "não"). */
    private val accentOf: HashMap<String, Int> = HashMap<String, Int>().also { m ->
        for (i in dict.indices) if (dict[i] != norm[i]) m.putIfAbsent(norm[i], i)
    }

    /** Palavras só com a-z (sem acento), agrupadas por "primeira+última letra", para o teclado deslizante. */
    private val byEnds: HashMap<String, IntArray> = HashMap<String, MutableList<Int>>().also { m ->
        for (i in dict.indices) {
            val n = norm[i]
            if (n.length < 2 || !n.all { it in 'a'..'z' }) continue
            m.getOrPut("${n.first()}${n.last()}") { ArrayList() }.add(i)
        }
    }.mapValuesTo(HashMap()) { it.value.toIntArray() }

    private val user = HashMap<String, Int>()

    // Próxima palavra: pares do arquivo pt_next.txt + pares que o usuário digitou.
    private var staticNext: Map<String, List<String>> = emptyMap()
    private var staticNextFolded: Map<String, List<String>> = emptyMap()
    private val userNext = HashMap<String, HashMap<String, Int>>()
    private var pairCount = 0

    // ---------- palavras aprendidas ----------

    fun loadUser(words: Map<String, Int>) {
        user.clear()
        user.putAll(words)
    }

    fun userSnapshot(): Map<String, Int> = HashMap(user)

    fun clearUser() {
        user.clear()
        userNext.clear()
        pairCount = 0
    }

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


    // ---------- próxima palavra ----------

    /** Linhas "palavra<TAB>seguinte1 seguinte2 ..." (as mais comuns primeiro). */
    fun loadNext(lines: List<String>) {
        val exact = HashMap<String, List<String>>(lines.size * 2)
        val folded = HashMap<String, List<String>>(lines.size * 2)
        for (line in lines) {
            val tab = line.indexOf('\t')
            if (tab <= 0) continue
            val key = line.substring(0, tab)
            val list = line.substring(tab + 1).split(' ').filter { it.isNotEmpty() }
            if (list.isEmpty()) continue
            exact.putIfAbsent(key, list)
            folded.putIfAbsent(normalize(key), list)
        }
        staticNext = exact
        staticNextFolded = folded
    }

    /** Até [max] palavras prováveis depois de [prev]: primeiro as suas (2+ vezes), depois as do arquivo. */
    fun suggestNext(prev: String, max: Int = 3): List<String> {
        val key = prev.lowercase()
        val out = LinkedHashSet<String>()
        userNext[key]?.entries
            ?.filter { it.value >= MIN_LEARNED_COUNT }
            ?.sortedByDescending { it.value }
            ?.forEach { out += it.key }
        (staticNext[key] ?: staticNextFolded[normalize(key)])?.let { out.addAll(it) }
        out.remove(key)
        return out.take(max)
    }

    /** Conta que [word] veio logo depois de [prev]. Só letras; nada de números ou símbolos. */
    fun learnPair(prev: String, word: String) {
        val a = prev.lowercase()
        val b = word.lowercase()
        if (a.length !in 1..MAX_WORD || b.length !in 1..MAX_WORD) return
        if (!a.all { it.isLetter() } || !b.all { it.isLetter() }) return
        val map = userNext.getOrPut(a) { HashMap() }
        val old = map[b]
        map[b] = (old ?: 0) + 1
        if (old == null) pairCount++
        if (pairCount > MAX_USER_PAIRS) prunePairs()
    }

    private fun prunePairs() {
        val all = ArrayList<Triple<String, String, Int>>(pairCount)
        for ((a, m) in userNext) for ((b, c) in m) all += Triple(a, b, c)
        all.sortBy { it.third }
        for (t in all.take(all.size - MAX_USER_PAIRS)) {
            userNext[t.first]?.remove(t.second)
            if (userNext[t.first]?.isEmpty() == true) userNext.remove(t.first)
        }
        pairCount = userNext.values.sumOf { it.size }
    }

    fun loadUserPairs(pairs: Map<String, Map<String, Int>>) {
        userNext.clear()
        for ((a, m) in pairs) userNext[a] = HashMap(m)
        pairCount = userNext.values.sumOf { it.size }
    }

    fun userPairsSnapshot(): Map<String, Map<String, Int>> = userNext.mapValues { HashMap(it.value) }

    // ---------- teclado deslizante ----------

    /**
     * Palavras para o trajeto do dedo. [path] são as letras das teclas por onde o dedo passou, em ordem
     * (repetições seguidas já juntadas). A palavra começa e termina nas mesmas letras do trajeto e suas letras
     * aparecem em ordem dentro dele; trajetos mais "enxutos" e palavras mais comuns pontuam mais.
     */
    fun glide(path: String, max: Int = 3): List<String> {
        val s = path.lowercase().filter { it in 'a'..'z' }
        if (s.length < 2) return emptyList()
        val scored = ArrayList<Pair<String, Double>>()
        val seen = HashSet<String>()
        // Dedo de verdade erra a primeira/última tecla por uma vizinha: aceita com penalidade (fica atrás das exatas).
        fun consider(word: String, base: Double) {
            val w = normalize(word)
            if (w.length < 2 || !w.all { it in 'a'..'z' }) return
            val firstOk = w.first() == s.first()
            val lastOk = w.last() == s.last()
            if (!firstOk && !isNeighbor(w.first(), s.first())) return
            if (!lastOk && !isNeighbor(w.last(), s.last())) return
            val core = collapse(w)
            if (core.length < 2 && !(firstOk && lastOk)) return
            val inner = core.substring(if (firstOk) 0 else 1, core.length - if (lastOk) 0 else 1)
            if (!isSubsequence(inner, s)) return
            val fit = core.length.toDouble() / s.length
            var score = Math.pow(base, GLIDE_FREQ_POWER) * Math.pow(fit, GLIDE_FIT_POWER)
            if (!firstOk) score *= GLIDE_NEIGHBOR_PENALTY
            if (!lastOk) score *= GLIDE_NEIGHBOR_PENALTY
            if (seen.add(word)) scored += word to score
        }
        val firsts = glideLetters(s.first())
        val lasts = glideLetters(s.last())
        for (f in firsts) for (l in lasts) byEnds["$f$l"]?.forEach { consider(dict[it], baseScore(it)) }
        for ((w, count) in user) if (count >= MIN_LEARNED_COUNT) consider(w, baseScoreOf(w) + userBoost(w) + 1.0)
        return scored.sortedByDescending { it.second }.take(max).map { it.first }
    }

    private fun glideLetters(c: Char): List<Char> = listOf(c) + (NEIGHBORS[c]?.toList() ?: emptyList())

    private fun isNeighbor(a: Char, b: Char): Boolean = NEIGHBORS[b]?.contains(a) == true

    private fun collapse(w: String): String {
        val sb = StringBuilder()
        for (c in w) if (sb.isEmpty() || sb.last() != c) sb.append(c)
        return sb.toString()
    }

    private fun isSubsequence(needle: String, hay: String): Boolean {
        var i = 0
        for (c in hay) if (i < needle.length && needle[i] == c) i++
        return i == needle.length
    }

    // ---------- autocorreção ----------

    /** A palavra existe no dicionário ou você já a digitou antes (nomes, gírias). */
    fun isKnown(lower: String): Boolean = rank.containsKey(lower) || (user[lower] ?: 0) >= 1

    /**
     * Correção automática ao terminar a palavra (espaço ou pontuação). Devolve a palavra corrigida ou null (não mexe).
     * Conservadora: não mexe em siglas (CAPS), números, nomes (Maiúscula) nem em palavras que você já usa.
     * 1) Acento esquecido: "nao" → "não", "voce" → "você" (só se a forma acentuada for bem mais comum).
     * 2) Erro de digitação de 1 letra, só se houver um candidato claramente melhor: "obrigdo" → "obrigado".
     */
    fun autoCorrection(typed: String): String? {
        if (typed.length !in 2..MAX_WORD || !typed.all { it.isLetter() }) return null
        if (typed.length > 1 && typed.all { it.isUpperCase() }) return null
        val lower = typed.lowercase()
        val p = normalize(lower)

        // 1) acento
        val accented = accentOf[p]
        if (accented != null && dict[accented] != lower) {
            val typedRank = rank[lower]
            if (typedRank == null) {
                if ((user[lower] ?: 0) < 1) return matchCase(typed, dict[accented])
            } else if (accented * ACCENT_RATIO < typedRank && (user[lower] ?: 0) < 1) {
                return matchCase(typed, dict[accented])
            }
        }
        if (isKnown(lower)) return null

        // 2) erro de digitação (só minúsculas, palavras com 4+ letras)
        if (typed.any { it.isUpperCase() } || p.length < 4) return null
        var best = -1
        var bestScore = 0.0
        var second = 0.0
        for (len in (p.length - 1)..(p.length + 1)) {
            val bucket = byLength[len] ?: continue
            for (idx in bucket) {
                if (idx >= TYPO_MAX_RANK) continue
                if (!withinOneEdit(p, norm[idx])) continue
                val sc = baseScore(idx)
                if (sc > bestScore) { second = bestScore; bestScore = sc; best = idx } else if (sc > second) second = sc
            }
        }
        if (best < 0 || bestScore < second * TYPO_DOMINANCE) return null
        return matchCase(typed, dict[best])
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
        private const val GLIDE_NEIGHBOR_PENALTY = 0.25

        /** Teclas vizinhas no QWERTY (esquerda/direita e as duas de cima/baixo). */
        private val NEIGHBORS: Map<Char, String> = run {
            val rows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
            val m = HashMap<Char, String>()
            for ((r, row) in rows.withIndex()) {
                for ((i, c) in row.withIndex()) {
                    val n = StringBuilder()
                    if (i > 0) n.append(row[i - 1])
                    if (i < row.length - 1) n.append(row[i + 1])
                    if (r > 0) { val up = rows[r - 1]; for (j in i - 1..i) if (j in up.indices) n.append(up[j]) }
                    if (r < 2) { val dn = rows[r + 1]; for (j in i..i + 1) if (j in dn.indices) n.append(dn[j]) }
                    m[c] = n.toString()
                }
            }
            m
        }
        const val MAX_USER_WORDS = 2000
        const val MAX_USER_PAIRS = 3000
        const val MIN_LEARNED_COUNT = 2
        private const val SKIP_LEARN_RANK = 2000
        private const val PREFIX_POOL = 12
        private const val ACCENT_RATIO = 4
        // Ajustados em simulação de trajetos (acerto de ~86% na 1ª e ~97% entre as 3 sugestões).
        private const val GLIDE_FREQ_POWER = 0.5
        private const val GLIDE_FIT_POWER = 4.0
        private const val TYPO_MAX_RANK = 15000
        private const val TYPO_DOMINANCE = 2.0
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


        /** A palavra que vem logo antes do cursor quando o texto termina em "palavra " (um espaço só); senão null. */
        fun wordBeforeSpace(before: String): String? {
            if (!before.endsWith(" ")) return null
            val w = before.dropLast(1).takeLastWhile { it.isLetter() }
            return if (w.isEmpty() || w.length > MAX_WORD) null else w
        }

        // Pares aprendidos: uma linha por par -> "anterior<TAB>seguinte<TAB>contagem"
        fun encodePairs(pairs: Map<String, Map<String, Int>>): String =
            pairs.entries.flatMap { (a, m) -> m.entries.map { "$a\t${it.key}\t${it.value}" } }.joinToString("\n")

        fun decodePairs(s: String): Map<String, Map<String, Int>> {
            val out = HashMap<String, HashMap<String, Int>>()
            s.lineSequence().forEach { line ->
                val p = line.split('\t')
                if (p.size == 3 && p[0].isNotBlank() && p[1].isNotBlank()) {
                    p[2].toIntOrNull()?.let { out.getOrPut(p[0]) { HashMap() }[p[1]] = it }
                }
            }
            return out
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
