package com.usaginoyami.keyboard

import android.content.Context

/**
 * Palavras que o teclado aprendeu com você (só neste aparelho). [version] muda quando o histórico é apagado,
 * assim o teclado em uso sabe que precisa recarregar e não "ressuscita" as palavras apagadas.
 */
class WordStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("usagi_words", Context.MODE_PRIVATE)

    fun load(): Map<String, Int> = WordEngine.decodeUser(prefs.getString(KEY, "").orEmpty())

    fun save(words: Map<String, Int>) {
        prefs.edit().putString(KEY, WordEngine.encodeUser(words)).apply()
    }

    fun loadPairs(): Map<String, Map<String, Int>> = WordEngine.decodePairs(prefs.getString(PAIRS, "").orEmpty())

    fun savePairs(pairs: Map<String, Map<String, Int>>) {
        prefs.edit().putString(PAIRS, WordEngine.encodePairs(pairs)).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY).remove(PAIRS).putInt(VERSION, version() + 1).apply()
    }

    fun version(): Int = prefs.getInt(VERSION, 0)

    private companion object {
        const val KEY = "words"
        const val PAIRS = "pairs"
        const val VERSION = "version"
    }
}
