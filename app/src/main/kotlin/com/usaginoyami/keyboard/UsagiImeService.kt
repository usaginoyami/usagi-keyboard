package com.usaginoyami.keyboard

import android.Manifest
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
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
    private var isTextField = true
    private var allowSnippets = true
    private var glideWord: String? = null
    private var glideAlts: List<String> = emptyList()
    private var lastReplacement: Replacement? = null
    private val rejected = HashSet<String>()
    private var lastShiftTap = 0L

    // Digitação por voz
    private var recognizer: SpeechRecognizer? = null
    private var voiceAllowed = true
    private var voicePrefix = ""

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
            ui.emojiQuery = ""
        }
        lastReplacement = null
        stopVoice(cancel = true)
        afterEdit()
    }

    override fun onFinishInput() {
        stopVoice(cancel = true)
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
        stopVoice(cancel = true)
        saveWords()
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).removePrimaryClipChangedListener(clipListener)
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        store.clear()
        super.onDestroy()
    }

    // ---------- ações do teclado ----------

    private val actions = object : KeyActions {
        override fun onText(text: String) {
            ui.pulse(SystemClock.uptimeMillis())
            ui.accents = emptyList()
            ui.accentHover = -1
            // Busca de emoji aberta: as teclas escrevem na caixa de busca, não no campo.
            if (ui.panel == Panel.EMOJI_SEARCH) {
                ui.emojiQuery = EmojiSearch.typed(ui.emojiQuery, text)
                return
            }
            commit(text)
        }

        private fun commit(text: String) {
            ui.accents = emptyList()
            val ic = currentInputConnection ?: return
            lastReplacement = null
            glideWord = null
            // Espaço ou pontuação terminam a palavra: expande atalho ou corrige antes de aprender.
            val boundary = text.length == 1 && (text == " " || text[0] in ".,!?;:") && ui.panel == Panel.KEYS && isTextField
            if (boundary) {
                if (text != " " || !tryExpandSnippet(ic)) tryAutoCorrect(ic, text == " ")
            }
            // Espaço, pontuação ou emoji terminam a palavra: é a hora de aprendê-la.
            if (text.isNotEmpty() && !text[0].isLetter()) learnTyped(ic)
            // "olá ␣" + "." vira "olá." (o espaço antes da pontuação some), só no teclado de letras e campos de texto.
            val glue = ui.panel == Panel.KEYS && isTextField &&
                PunctLogic.swallowsSpace(ic.getTextBeforeCursor(2, 0)?.toString().orEmpty(), text)
            if (glue) {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(1, 0)
                ic.commitText(text, 1)
                ic.endBatchEdit()
            } else {
                ic.commitText(text, 1)
            }
            ui.toolsOpen = false
            afterEdit()
        }

        override fun onGlide(letters: String) {
            ui.pulse(SystemClock.uptimeMillis())
            ui.accents = emptyList()
            val e = engine ?: return
            val ic = currentInputConnection ?: return
            if (!suggestionsAllowed || !settings.glide || ui.panel != Panel.KEYS) return
            val found = e.glide(letters, 3)
            if (found.isEmpty()) return
            val alts = found.map { styleForShift(it) }
            val word = alts[0]
            val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
            val needSpace = before.isNotEmpty() && !before.last().isWhitespace() && before.last() !in "([{\"'¿¡-/"
            lastReplacement = null
            ic.commitText((if (needSpace) " " else "") + word + " ", 1)
            learnWord(word)
            ui.toolsOpen = false
            afterEdit()
            glideWord = word
            glideAlts = alts
            ui.suggestions = alts
        }

        override fun onSuggestion(word: String) {
            ui.accents = emptyList()
            val ic = currentInputConnection ?: return
            val before = ic.getTextBeforeCursor(WordEngine.MAX_WORD * 2 + 8, 0)?.toString().orEmpty()
            // Logo depois de deslizar: tocar numa opção troca a palavra escrita.
            val gw = glideWord
            if (gw != null && before.endsWith("$gw ")) {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(gw.length + 1, 0)
                ic.commitText("$word ", 1)
                ic.endBatchEdit()
                learnWord(word)
                afterEdit()
                glideWord = word
                ui.suggestions = glideAlts
                return
            }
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
            ui.pulse(SystemClock.uptimeMillis())
            ui.accents = emptyList()
            ui.accentHover = -1
            ui.toolsOpen = false
            if (ui.panel == Panel.EMOJI_SEARCH) {
                ui.emojiQuery = EmojiSearch.backspace(ui.emojiQuery)
                return
            }
            val ic = currentInputConnection ?: return
            // Logo depois de uma correção/atalho, apagar volta ao que você tinha digitado (e não corrige de novo).
            val undo = lastReplacement
            lastReplacement = null
            if (undo != null && ic.getSelectedText(0).isNullOrEmpty()) {
                val before = ic.getTextBeforeCursor(undo.replaced.length + 1, 0)?.toString().orEmpty()
                if (UndoLogic.canUndo(undo, before)) {
                    ic.beginBatchEdit()
                    ic.deleteSurroundingText(UndoLogic.deleteCount(undo), 0)
                    ic.commitText(undo.original, 1)
                    ic.endBatchEdit()
                    rejected += undo.original.lowercase()
                    afterEdit()
                    return
                }
            }
            if (!ic.getSelectedText(0).isNullOrEmpty()) {
                ic.commitText("", 1)
            } else if (!ic.deleteSurroundingText(lastGraphemeLength(ic), 0)) {
                sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            }
            afterEdit()
        }

        override fun onEmoji(emoji: String) {
            commit(emoji)
            settings.pushRecentEmoji(emoji)
        }

        override fun onVoice() {
            ui.accents = emptyList()
            if (ui.listening) stopVoice(cancel = false) else startVoice()
        }

        override fun onOpenSettings() {
            ui.accents = emptyList()
            startActivity(Intent(this@UsagiImeService, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        override fun onEnter() {
            ui.accents = emptyList()
            if (ui.panel == Panel.EMOJI_SEARCH) {
                ui.panel = Panel.EMOJI
                return
            }
            val ic = currentInputConnection ?: return
            lastReplacement = null
            if (isTextField) {
                if (!tryExpandSnippet(ic)) tryAutoCorrect(ic, true)
                lastReplacement = null
            }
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

    // ---------- digitação por voz ----------

    private fun startVoice() {
        val ic = currentInputConnection ?: return
        if (!voiceAllowed) {
            toast("Voz desligada neste campo")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("Reconhecimento de voz indisponível neste aparelho")
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            VoicePermissionActivity.onResult = { granted ->
                VoicePermissionActivity.onResult = null
                if (granted) startVoice() else toast("Sem permissão do microfone")
            }
            startActivity(Intent(this, VoicePermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        voicePrefix = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
        val r = recognizer ?: SpeechRecognizer.createSpeechRecognizer(this).also {
            it.setRecognitionListener(voiceListener)
            recognizer = it
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        ui.listening = true
        r.startListening(intent)
    }

    /** [cancel] = true descarta o que estava sendo reconhecido; false termina e escreve o que foi ouvido. */
    private fun stopVoice(cancel: Boolean) {
        val r = recognizer
        if (!ui.listening || r == null) {
            if (cancel && r != null) { r.destroy(); recognizer = null }
            ui.listening = false
            return
        }
        if (cancel) {
            ui.listening = false
            r.cancel()
            currentInputConnection?.setComposingText("", 1)
            currentInputConnection?.finishComposingText()
            r.destroy()
            recognizer = null
        } else {
            r.stopListening() // o texto final chega em onResults
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun spokenText(b: Bundle?): String =
        b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

    private val voiceListener = object : RecognitionListener {
        override fun onPartialResults(partialResults: Bundle?) {
            val ic = currentInputConnection ?: return
            val text = VoiceLogic.format(spokenText(partialResults), voicePrefix, ui.shift != Shift.OFF)
            if (text.isNotEmpty()) ic.setComposingText(text, 1)
        }

        override fun onResults(results: Bundle?) {
            ui.listening = false
            val ic = currentInputConnection ?: return
            val text = VoiceLogic.format(spokenText(results), voicePrefix, ui.shift != Shift.OFF)
            if (text.isEmpty()) {
                ic.setComposingText("", 1)
                ic.finishComposingText()
            } else {
                lastReplacement = null
                glideWord = null
                ic.commitText("$text ", 1)
            }
            afterEdit()
        }

        override fun onError(error: Int) {
            ui.listening = false
            currentInputConnection?.finishComposingText()
            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> toast("Sem permissão do microfone")
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    toast("Sem internet para reconhecer a voz")
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> toast("Não ouvi nada")
                SpeechRecognizer.ERROR_CLIENT -> Unit
                else -> toast("Erro no reconhecimento de voz")
            }
        }

        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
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

    private fun nextIsLetter(ic: InputConnection): Boolean =
        ic.getTextAfterCursor(1, 0)?.firstOrNull()?.isLetterOrDigit() == true

    /** Atalho de texto: "/email" + espaço vira o texto salvo. */
    private fun tryExpandSnippet(ic: InputConnection): Boolean {
        if (!allowSnippets || settings.snippets.isEmpty()) return false
        val before = ic.getTextBeforeCursor(24, 0)?.toString().orEmpty()
        val hit = SnippetLogic.match(settings.snippets, before) ?: return false
        if (nextIsLetter(ic)) return false
        val token = SnippetLogic.tokenBefore(before)
        ic.beginBatchEdit()
        ic.deleteSurroundingText(token.length, 0)
        ic.commitText(hit.text, 1)
        ic.endBatchEdit()
        lastReplacement = Replacement(token, hit.text)
        return true
    }

    /** Correção automática da palavra que acabou de ser digitada. [undoable]: só dá para desfazer se o terminador foi espaço. */
    private fun tryAutoCorrect(ic: InputConnection, undoable: Boolean) {
        val e = engine ?: return
        if (!settings.autoCorrect || !suggestionsAllowed) return
        val before = ic.getTextBeforeCursor(WordEngine.MAX_WORD + 8, 0)?.toString().orEmpty()
        val typed = before.takeLastWhile { it.isLetter() }
        if (typed.isEmpty() || nextIsLetter(ic)) return
        // Não mexe em e-mails, @menções, #tags, caminhos e números colados na palavra.
        val prevChar = before.getOrNull(before.length - typed.length - 1)
        if (prevChar != null && (prevChar.isDigit() || prevChar in "@#/_\\.:")) return
        if (typed.lowercase() in rejected) return
        val fix = e.autoCorrection(typed) ?: return
        if (fix == typed) return
        ic.beginBatchEdit()
        ic.deleteSurroundingText(typed.length, 0)
        ic.commitText(fix, 1)
        ic.endBatchEdit()
        if (undoable) lastReplacement = Replacement(typed, fix)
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

    /** Aplica o shift ao jeito de escrever a palavra: ON = Primeira maiúscula, CAPS = TUDO. */
    private fun styleForShift(w: String): String = when (ui.shift) {
        Shift.CAPS -> w.uppercase()
        Shift.ON -> w.replaceFirstChar { it.uppercase() }
        Shift.OFF -> w
    }

    private fun refreshSuggestions() {
        val e = engine
        val ic = currentInputConnection
        if (e == null || ic == null || !suggestionsAllowed || !settings.suggestions) {
            if (ui.suggestions.isNotEmpty()) ui.suggestions = emptyList()
            return
        }
        val before = ic.getTextBeforeCursor(WordEngine.MAX_WORD + 8, 0)?.toString().orEmpty()
        // Depois de deslizar, as opções da palavra ficam na barra enquanto ela é a última escrita.
        val gw = glideWord
        if (gw != null && before.endsWith("$gw ")) {
            ui.suggestions = glideAlts
            return
        }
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
        isTextField = isText
        voiceAllowed = variation != InputType.TYPE_TEXT_VARIATION_PASSWORD &&
            variation != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD &&
            variation != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD &&
            type and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_NUMBER
        allowSnippets = isText && variation != InputType.TYPE_TEXT_VARIATION_PASSWORD &&
            variation != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD && variation != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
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
