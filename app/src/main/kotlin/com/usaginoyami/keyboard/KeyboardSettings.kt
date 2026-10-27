package com.usaginoyami.keyboard

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Ajustes do teclado, guardados em SharedPreferences. O serviço do teclado e a tela de ajustes
 * rodam no mesmo processo, mas cada um tem sua instância: o serviço chama [reload] a cada campo de texto.
 *
 * Cuidado com nomes: funções "setAlgo" colidem com o setter gerado pelo Kotlin, por isso usamos "update...".
 */
class KeyboardSettings(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("usagi_keyboard", Context.MODE_PRIVATE)

    var paletteIndex by mutableIntStateOf(0); private set
    var haptic by mutableStateOf(true); private set
    var sound by mutableStateOf(false); private set
    var mascot by mutableStateOf(true); private set
    var numberRow by mutableStateOf(true); private set
    var clipboardHistory by mutableStateOf(true); private set
    var suggestions by mutableStateOf(true); private set
    var learnWords by mutableStateOf(true); private set
    var nextWord by mutableStateOf(true); private set
    var recentEmojis by mutableStateOf<List<String>>(emptyList()); private set
    var autoCorrect by mutableStateOf(true); private set
    var glide by mutableStateOf(true); private set
    var voice by mutableStateOf(true); private set
    var snippets by mutableStateOf<List<Snippet>>(emptyList()); private set

    /** 0 = automático (segue o aparelho), 1 = claro, 2 = escuro */
    var themeMode by mutableIntStateOf(0); private set

    /** 0 = baixo, 1 = médio, 2 = alto */
    var heightLevel by mutableIntStateOf(1); private set

    init {
        reload()
    }

    fun reload() {
        paletteIndex = prefs.getInt("palette", 0)
        haptic = prefs.getBoolean("haptic", true)
        sound = prefs.getBoolean("sound", false)
        mascot = prefs.getBoolean("mascot", true)
        numberRow = prefs.getBoolean("number_row", true)
        clipboardHistory = prefs.getBoolean("clip_history", true)
        suggestions = prefs.getBoolean("suggestions", true)
        learnWords = prefs.getBoolean("learn_words", true)
        nextWord = prefs.getBoolean("next_word", true)
        recentEmojis = RecentLogic.decode(prefs.getString("recent_emojis", "").orEmpty())
        heightLevel = prefs.getInt("height", 1).coerceIn(0, 2)
        autoCorrect = prefs.getBoolean("auto_correct", true)
        glide = prefs.getBoolean("glide", true)
        voice = prefs.getBoolean("voice", true)
        themeMode = prefs.getInt("theme_mode", 0).coerceIn(0, 2)
        snippets = SnippetLogic.decode(prefs.getString("snippets", "").orEmpty())
    }

    fun updatePalette(value: Int) {
        paletteIndex = value
        prefs.edit().putInt("palette", value).apply()
    }

    fun updateHaptic(value: Boolean) {
        haptic = value
        prefs.edit().putBoolean("haptic", value).apply()
    }

    fun updateSound(value: Boolean) {
        sound = value
        prefs.edit().putBoolean("sound", value).apply()
    }

    fun updateMascot(value: Boolean) {
        mascot = value
        prefs.edit().putBoolean("mascot", value).apply()
    }

    fun updateNumberRow(value: Boolean) {
        numberRow = value
        prefs.edit().putBoolean("number_row", value).apply()
    }

    fun updateClipboardHistory(value: Boolean) {
        clipboardHistory = value
        prefs.edit().putBoolean("clip_history", value).apply()
    }

    fun updateSuggestions(value: Boolean) {
        suggestions = value
        prefs.edit().putBoolean("suggestions", value).apply()
    }

    fun updateLearnWords(value: Boolean) {
        learnWords = value
        prefs.edit().putBoolean("learn_words", value).apply()
    }

    fun updateNextWord(value: Boolean) {
        nextWord = value
        prefs.edit().putBoolean("next_word", value).apply()
    }

    fun updateAutoCorrect(value: Boolean) {
        autoCorrect = value
        prefs.edit().putBoolean("auto_correct", value).apply()
    }

    fun updateGlide(value: Boolean) {
        glide = value
        prefs.edit().putBoolean("glide", value).apply()
    }

    fun updateVoice(value: Boolean) {
        voice = value
        prefs.edit().putBoolean("voice", value).apply()
    }

    fun updateThemeMode(value: Int) {
        themeMode = value.coerceIn(0, 2)
        prefs.edit().putInt("theme_mode", themeMode).apply()
    }

    fun upsertSnippet(trigger: String, text: String) {
        snippets = SnippetLogic.upsert(snippets, trigger, text)
        prefs.edit().putString("snippets", SnippetLogic.encode(snippets)).apply()
    }

    fun removeSnippet(trigger: String) {
        snippets = SnippetLogic.remove(snippets, trigger)
        prefs.edit().putString("snippets", SnippetLogic.encode(snippets)).apply()
    }

    fun updateHeightLevel(value: Int) {
        heightLevel = value.coerceIn(0, 2)
        prefs.edit().putInt("height", heightLevel).apply()
    }

    fun pushRecentEmoji(emoji: String) {
        recentEmojis = RecentLogic.push(recentEmojis, emoji)
        prefs.edit().putString("recent_emojis", RecentLogic.encode(recentEmojis)).apply()
    }

    fun clearRecentEmojis() {
        recentEmojis = emptyList()
        prefs.edit().remove("recent_emojis").apply()
    }
}
