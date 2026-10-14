package com.usaginoyami.keyboard

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Histórico de cópias guardado só neste aparelho (SharedPreferences). As regras ficam em [ClipLogic]. */
class ClipStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("usagi_clips", Context.MODE_PRIVATE)

    var items by mutableStateOf<List<ClipItem>>(emptyList()); private set

    init {
        reload()
    }

    /** Relê do disco e já descarta o que expirou. */
    fun reload() {
        items = ClipLogic.prune(ClipLogic.decode(prefs.getString(KEY, "").orEmpty()), now())
        save()
    }

    fun add(text: String) {
        // Relê antes: a tela de ajustes pode ter limpado o histórico em outro lugar.
        items = ClipLogic.decode(prefs.getString(KEY, "").orEmpty())
        items = ClipLogic.add(items, text, now())
        save()
    }

    fun togglePin(item: ClipItem) {
        items = ClipLogic.togglePin(items, item.text, now())
        save()
    }

    fun remove(item: ClipItem) {
        items = ClipLogic.remove(items, item.text)
        save()
    }

    fun clearUnpinned() {
        items = ClipLogic.clearUnpinned(items)
        save()
    }

    fun clearAll() {
        items = emptyList()
        save()
    }

    private fun save() {
        prefs.edit().putString(KEY, ClipLogic.encode(items)).apply()
    }

    private fun now() = System.currentTimeMillis()

    private companion object {
        const val KEY = "items"
    }
}
