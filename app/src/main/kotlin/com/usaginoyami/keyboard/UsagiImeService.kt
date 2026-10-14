package com.usaginoyami.keyboard

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import java.text.BreakIterator
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Serviço do teclado. O Compose precisa de "donos" de ciclo de vida na janela do teclado,
 * então o próprio serviço faz esse papel (padrão usado em teclados feitos com Compose).
 */
class UsagiImeService :
    InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private lateinit var settings: KeyboardSettings
    private lateinit var clips: ClipStore
    private lateinit var wordStore: WordStore
    private val ui = KeyboardUiState()

    // Sugestões de palavras: o dicionário carrega em segundo plano na criação do serviço.
    @Volatile private var engine: WordEngine? = null
    private var knownWordsVersion = 0
    private var unsavedLearns = 0
    private var suggestionsAllowed = true
    private var learningAllowed = true
    private var lastShiftTap = 0L

    // Guarda o que você copia (só se o histórico estiver ligado). O teclado ativo pode ler a área de transferência.
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener { captureClip() }

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        settings = KeyboardSettings(this)
        clips = ClipStore(this)
        wordStore = WordStore(this)
        knownWordsVersion = wordStore.version()
        Thread {
            runCatching {
                val words = assets.open("pt_words.txt").bufferedReader().useLines { it.toList() }
                val e = WordEngine(words)
                e.loadUser(wordStore.load())
                e.loadUserPairs(wordStore.loadPairs())
                // Pares "palavra → próxima palavra"; se o arquivo faltar, só não há sugestão de próxima palavra.
                runCatching { e.loadNext(assets.open("pt_next.txt").bufferedReader().useLines { it.toList() }) }
                engine = e
            }
        }.start()
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).addPrimaryClipChangedListener(clipListener)
    }

    override fun onCreateInputView(): View {
        val decor = window.window!!.decorView
        decor.setViewTreeLifecycleOwner(this)
        decor.setViewTreeViewModelStoreOwner(this)
        decor.setViewTreeSavedStateRegistryOwner(this)
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED

        return ComposeView(this).apply {
            setContent { KeyboardView(ui, settings, clips, actions) }
        }
    }

    // Sem tela cheia no modo paisagem: o app continua visível acima do teclado.
    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        settings.reload()
        reloadWordsIfCleared()
        updateFieldFlags(info)
        ui.accents = emptyList()
        ui.enterLabel = enterLabelFor(info)
        if (!restarting) {
            // Campos de número e telefone abrem direto no teclado numérico.
            ui.panel = when (info.inputType and android.text.InputType.TYPE_MASK_CLASS) {
                android.text.InputType.TYPE_CLASS_NUMBER,
                android.text.InputType.TYPE_CLASS_PHONE -> Panel.NUMPAD
                else -> Panel.KEYS
            }
            ui.layer = when (info.inputType and android.text.InputType.TYPE_MASK_CLASS) {
                android.text.InputType.TYPE_CLASS_NUMBER,
                android.text.InputType.TYPE_CLASS_PHONE,
                android.text.InputType.TYPE_CLASS_DATETIME -> Layer.SYM1
                else -> Layer.LETTERS
            }
            ui.shift = Shift.OFF
        }
        afterEdit()
    }

    override fun onFinishInput() {
        super.onFinishInput()
        saveWords()
        ui.suggestions = emptyList()
    }

    // O cursor mudou (ou o texto foi alterado por fora): as sugestões precisam acompanhar a palavra sob o cursor.
    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        refreshSuggestions()
    }

    override fun onDestroy() {
        saveWords()
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).removePrimaryClipChangedListener(clipListener)
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        store.clear()
        super.onDestroy()
    }

    // ---------- ações do teclado ----------

    private val actions = object : KeyActions {
        override fun onText(text: String) {
            ui.accents = emptyList()
            val ic = currentInputConnection ?: return
            // Espaço, pontuação ou emoji terminam a palavra: é a hora de aprendê-la.
            if (text.isNotEmpty() && !text[0].isLetter()) learnTyped(ic)
            ic.commitText(text, 1)
            ui.toolsOpen = false
            afterEdit()
        }

        override fun onSuggestion(word: String) {
            ui.accents = emptyList()
            val ic = currentInputConnection ?: return
            val before = ic.getTextBeforeCursor(WordEngine.MAX_WORD * 2 + 8, 0)?.toString().orEmpty()
            val typed = before.takeLastWhile { it.isLetter() }
            val prev = WordEngine.wordBeforeSpace(before.dropLast(typed.length))
            ic.beginBatchEdit()
            ic.deleteSurroundingText(typed.length, 0)
            ic.commitText("$word ", 1)
            ic.endBatchEdit()
            ui.toolsOpen = false
            learnWord(word)
            if (prev != null) learnPair(prev, word)
            afterEdit()
        }

        override fun onEquals(replace: Boolean) {
            ui.accents = emptyList()
            val ic = currentInputConnection ?: return
            val before = ic.getTextBeforeCursor(80, 0)?.toString().orEmpty()
            val match = NumpadMath.findAndEvaluate(before)
            if (match == null) {
                // Não tem conta pra resolver: "=" vira um sinal de igual comum (a não ser que seja o toque longo).
                if (!replace) onText("=")
                return
            }
            ic.beginBatchEdit()
            if (replace) {
                ic.deleteSurroundingText(match.consumed, 0)
                ic.commitText(match.result, 1)
            } else {
                ic.commitText("=" + match.result, 1)
            }
            ic.endBatchEdit()
            afterEdit()
        }

        override fun onBackspace() {
            ui.accents = emptyList()
            ui.toolsOpen = false
            val ic = currentInputConnection ?: return
            if (!ic.getSelectedText(0).isNullOrEmpty()) {
                ic.commitText("", 1)
            } else if (!ic.deleteSurroundingText(lastGraphemeLength(ic), 0)) {
                sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            }
            afterEdit()
        }

        override fun onEmoji(emoji: String) {
            onText(emoji)
            settings.pushRecentEmoji(emoji)
        }

        override fun onOpenSettings() {
            ui.accents = emptyList()
            startActivity(Intent(this@UsagiImeService, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        override fun onEnter() {
            ui.accents = emptyList()
            val ic = currentInputConnection ?: return
            learnTyped(ic)
            val info = currentInputEditorInfo
            val action = info.imeOptions and EditorInfo.IME_MASK_ACTION
            val plainEnter = info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0 ||
                action == EditorInfo.IME_ACTION_NONE ||
                action == EditorInfo.IME_ACTION_UNSPECIFIED
            if (plainEnter) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER) else ic.performEditorAction(action)
            afterEdit()
        }

        override fun onShift() {
            ui.accents = emptyList()
            val now = SystemClock.uptimeMillis()
            ui.shift = ShiftLogic.onTap(ui.shift, now - lastShiftTap)
            lastShiftTap = now
        }

        override fun onLayer(layer: Layer) {
            ui.accents = emptyList()
            ui.layer = layer
        }

        override fun onLongPressLetter(letter: String) {
            ui.accents = Layouts.accentsFor(letter, upper = ui.shift != Shift.OFF)
        }

        override fun onPickInputMethod() {
            ui.accents = emptyList()
            (getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        }
    }

    /** Tamanho (em chars) do último "caractere" antes do cursor: um emoji com variação ou sequência conta como 1. */
    private fun lastGraphemeLength(ic: InputConnection): Int {
        val before = ic.getTextBeforeCursor(16, 0)?.toString().orEmpty()
        if (before.isEmpty()) return 1
        return try {
            val breaker = BreakIterator.getCharacterInstance()
            breaker.setText(before)
            val end = breaker.last()
            val start = breaker.previous()
            if (start == BreakIterator.DONE) before.length else (end - start).coerceAtLeast(1)
        } catch (e: Exception) {
            Character.charCount(before.codePointBefore(before.length))
        }
    }

    private fun captureClip() {
        settings.reload()
        if (!settings.clipboardHistory) return
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return
        if (clip.itemCount == 0) return
        // Gerenciadores de senha marcam o texto como sensível (Android 13+): nunca guardamos.
        if (clip.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true) return
        val text = clip.getItemAt(0).coerceToText(this)?.toString() ?: return
        clips.add(text)
    }

    /** Depois de qualquer edição: atualiza o shift automático e as sugestões. */
    private fun afterEdit() {
        refreshShift()
        refreshSuggestions()
    }

    private fun refreshSuggestions() {
        val e = engine
        val ic = currentInputConnection
        if (e == null || ic == null || !suggestionsAllowed || !settings.suggestions) {
            if (ui.suggestions.isNotEmpty()) ui.suggestions = emptyList()
            return
        }
        val before = ic.getTextBeforeCursor(WordEngine.MAX_WORD + 8, 0)?.toString().orEmpty()
        val word = before.takeLastWhile { it.isLetter() }
        // Se o cursor está no meio de uma palavra, não sugerimos.
        val nextIsLetter = ic.getTextAfterCursor(1, 0)?.firstOrNull()?.isLetter() == true
        ui.suggestions = when {
            nextIsLetter -> emptyList()
            word.isNotEmpty() -> e.suggest(word, 3)
            // Logo depois de "palavra ": sugere a palavra que costuma vir em seguida.
            settings.nextWord -> WordEngine.wordBeforeSpace(before)?.let { e.suggestNext(it, 3) }.orEmpty()
            else -> emptyList()
        }
    }

    /** A palavra que acabou de ser digitada vira aprendizado (a palavra e o par "anterior → esta"). */
    private fun learnTyped(ic: InputConnection) {
        val before = ic.getTextBeforeCursor(WordEngine.MAX_WORD * 2 + 8, 0)?.toString().orEmpty()
        val typed = before.takeLastWhile { it.isLetter() }
        if (typed.isEmpty()) return
        learnWord(typed)
        val prev = WordEngine.wordBeforeSpace(before.dropLast(typed.length))
        if (prev != null) learnPair(prev, typed)
    }

    private fun learnPair(prev: String, word: String) {
        val e = engine ?: return
        if (!learningAllowed || !settings.learnWords) return
        e.learnPair(prev, word)
        if (++unsavedLearns >= 20) saveWords()
    }

    private fun learnWord(word: String) {
        val e = engine ?: return
        if (!learningAllowed || !settings.learnWords || word.length < 2) return
        e.learn(word)
        if (++unsavedLearns >= 20) saveWords()
    }

    private fun saveWords() {
        val e = engine ?: return
        if (unsavedLearns == 0) return
        wordStore.save(e.userSnapshot())
        wordStore.savePairs(e.userPairsSnapshot())
        unsavedLearns = 0
    }

    /** Se as palavras aprendidas foram apagadas nos ajustes, recarrega (sem salvar de volta o que estava na memória). */
    private fun reloadWordsIfCleared() {
        val version = wordStore.version()
        if (version == knownWordsVersion) return
        knownWordsVersion = version
        unsavedLearns = 0
        engine?.loadUser(wordStore.load())
        engine?.loadUserPairs(wordStore.loadPairs())
    }

    /**
     * Sem sugestões nem aprendizado em senha, e-mail e endereço web; também respeitamos
     * "sem sugestões" e o modo anônimo (IME_FLAG_NO_PERSONALIZED_LEARNING) dos apps.
     */
    private fun updateFieldFlags(info: EditorInfo) {
        val type = info.inputType
        val isText = type and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_TEXT
        val variation = type and InputType.TYPE_MASK_VARIATION
        val sensitive = variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS ||
            variation == InputType.TYPE_TEXT_VARIATION_URI
        val noSuggestions = type and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0
        suggestionsAllowed = isText && !sensitive && !noSuggestions
        learningAllowed = suggestionsAllowed && info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0
    }

    /** Liga o shift sozinho no começo de frases (se o campo pedir) e desliga depois de uma letra. */
    private fun refreshShift() {
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val wantsCaps = info != null && info.inputType != 0 && ic.getCursorCapsMode(info.inputType) != 0
        ui.shift = ShiftLogic.afterCommit(ui.shift, wantsCaps)
    }

    private fun enterLabelFor(info: EditorInfo): String {
        if (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) return "⏎"
        return when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_GO -> "IR"
            EditorInfo.IME_ACTION_SEARCH -> "🔍"
            EditorInfo.IME_ACTION_SEND -> "➤"
            EditorInfo.IME_ACTION_NEXT -> "→"
            EditorInfo.IME_ACTION_DONE -> "✓"
            else -> "⏎"
        }
    }
}
