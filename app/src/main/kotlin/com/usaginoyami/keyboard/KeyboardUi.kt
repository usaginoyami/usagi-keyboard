package com.usaginoyami.keyboard

import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.usaginoyami.theme.LocalUsagiPalette
import com.usaginoyami.theme.UsagiColors
import com.usaginoyami.theme.UsagiPalettes
import com.usaginoyami.theme.UsagiTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Ações que o teclado dispara; o serviço implementa falando com o InputConnection. */
interface KeyActions {
    fun onText(text: String)
    fun onBackspace()
    fun onEnter()
    fun onShift()
    fun onLayer(layer: Layer)
    fun onLongPressLetter(letter: String)
    fun onPickInputMethod()
    fun onEmoji(emoji: String)
    fun onOpenSettings()
    fun onSuggestion(word: String)

    /** Tecla "=" do teclado numérico: [replace] = false escreve "=resultado"; true troca a conta pelo resultado. */
    fun onEquals(replace: Boolean)
}

/** O que aparece no lugar das teclas: teclado normal, emojis, histórico de cópias ou teclado numérico. */
enum class Panel { KEYS, EMOJI, CLIPBOARD, NUMPAD }

class KeyboardUiState {
    var panel by mutableStateOf(Panel.KEYS)
    var layer by mutableStateOf(Layer.LETTERS)
    var shift by mutableStateOf(Shift.OFF)
    var accents by mutableStateOf<List<String>>(emptyList())
    var suggestions by mutableStateOf<List<String>>(emptyList())

    /** True = o usuário abriu a barra de ferramentas (😀 📋 🧮 ⚙) em vez das sugestões. Volta ao digitar. */
    var toolsOpen by mutableStateOf(false)
    var enterLabel by mutableStateOf("⏎")
}

private val LocalKbSettings = compositionLocalOf<KeyboardSettings> { error("KeyboardSettings não fornecido") }

private enum class KeyStyle { NORMAL, SPECIAL, ACCENT }

private const val LONG_PRESS_MS = 350L
private const val REPEAT_START_MS = 380L
private const val REPEAT_EVERY_MS = 45L

@Composable
fun KeyboardView(state: KeyboardUiState, settings: KeyboardSettings, clips: ClipStore, actions: KeyActions) {
    val palette = UsagiPalettes.all[settings.paletteIndex.coerceIn(0, UsagiPalettes.all.size - 1)]
    val rowHeight = listOf(44, 52, 60)[settings.heightLevel].dp
    // Os painéis ocupam a mesma altura das teclas, pro teclado não "pular" ao trocar.
    val panelHeight = rowHeight * (if (settings.numberRow) 4 else 3)

    UsagiTheme(palette = palette) {
        CompositionLocalProvider(LocalKbSettings provides settings) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(UsagiColors.Background)
                    .navigationBarsPadding(),
            ) {
                if (settings.mascot) {
                    Image(
                        painter = painterResource(R.drawable.mascote_usaginoyami),
                        contentDescription = null,
                        modifier = Modifier.matchParentSize().alpha(0.14f),
                        contentScale = ContentScale.Fit,
                    )
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 4.dp)) {
                    Toolbar(state, clips, actions)
                    when (state.panel) {
                        Panel.KEYS -> {
                            if (state.accents.isNotEmpty()) AccentStrip(state, actions, rowHeight)
                            if (state.layer == Layer.LETTERS) {
                                if (settings.numberRow) {
                                    KeyRow(rowHeight) { Layouts.digits.forEach { d -> Key(d, onClick = { actions.onText(d) }) } }
                                }
                                LettersRows(state, actions, rowHeight)
                            } else {
                                SymbolRows(state, actions, rowHeight)
                            }
                            BottomRow(state, actions, rowHeight)
                        }
                        Panel.EMOJI -> {
                            EmojiPanel(settings, actions, panelHeight)
                            PanelBottomRow(state, actions, rowHeight)
                        }
                        Panel.CLIPBOARD -> {
                            ClipPanel(settings, clips, actions, panelHeight)
                            PanelBottomRow(state, actions, rowHeight)
                        }
                        Panel.NUMPAD -> NumpadPanel(state, actions, rowHeight)
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyRow(height: Dp, content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().height(height), content = content)
}

@Composable
private fun AccentStrip(state: KeyboardUiState, actions: KeyActions, rowHeight: Dp) {
    KeyRow(rowHeight) {
        state.accents.forEach { a -> Key(a, style = KeyStyle.ACCENT, onClick = { actions.onText(a) }) }
        Key("✕", style = KeyStyle.SPECIAL, onClick = { state.accents = emptyList() })
    }
}

@Composable
private fun LettersRows(state: KeyboardUiState, actions: KeyActions, rowHeight: Dp) {
    val upper = state.shift != Shift.OFF
    val rows = Layouts.letterRows

    KeyRow(rowHeight) { rows[0].forEach { LetterKey(it, upper, actions) } }
    KeyRow(rowHeight) {
        Spacer(Modifier.weight(0.5f))
        rows[1].forEach { LetterKey(it, upper, actions) }
        Spacer(Modifier.weight(0.5f))
    }
    KeyRow(rowHeight) {
        Key(
            label = when (state.shift) {
                Shift.OFF -> "⇧"
                Shift.ON -> "⬆"
                Shift.CAPS -> "⇪"
            },
            weight = 1.5f,
            style = if (state.shift == Shift.OFF) KeyStyle.SPECIAL else KeyStyle.ACCENT,
            onClick = actions::onShift,
        )
        rows[2].forEach { LetterKey(it, upper, actions) }
        Key("⌫", weight = 1.5f, style = KeyStyle.SPECIAL, repeat = true, onClick = actions::onBackspace)
    }
}

@Composable
private fun RowScope.LetterKey(letter: String, upper: Boolean, actions: KeyActions) {
    val shown = if (upper) letter.uppercase() else letter
    Key(
        label = shown,
        onLong = if (Layouts.hasAccents(letter)) ({ actions.onLongPressLetter(letter) }) else null,
        onClick = { actions.onText(shown) },
    )
}

@Composable
private fun SymbolRows(state: KeyboardUiState, actions: KeyActions, rowHeight: Dp) {
    val rows = Layouts.symbolRows(state.layer)
    KeyRow(rowHeight) { rows[0].forEach { s -> Key(s, onClick = { actions.onText(s) }) } }
    KeyRow(rowHeight) { rows[1].forEach { s -> Key(s, onClick = { actions.onText(s) }) } }
    KeyRow(rowHeight) {
        Key(
            label = if (state.layer == Layer.SYM1) "=\\<" else "?123",
            weight = 1.5f,
            style = KeyStyle.SPECIAL,
            fontSize = 16,
            onClick = { actions.onLayer(if (state.layer == Layer.SYM1) Layer.SYM2 else Layer.SYM1) },
        )
        rows[2].forEach { s -> Key(s, onClick = { actions.onText(s) }) }
        Key("⌫", weight = 1.5f, style = KeyStyle.SPECIAL, repeat = true, onClick = actions::onBackspace)
    }
}

@Composable
private fun BottomRow(state: KeyboardUiState, actions: KeyActions, rowHeight: Dp) {
    KeyRow(rowHeight) {
        Key(
            label = if (state.layer == Layer.LETTERS) "?123" else "ABC",
            weight = 1.3f,
            style = KeyStyle.SPECIAL,
            fontSize = 16,
            onClick = { actions.onLayer(if (state.layer == Layer.LETTERS) Layer.SYM1 else Layer.LETTERS) },
        )
        Key("🌐", style = KeyStyle.SPECIAL, fontSize = 18, onClick = actions::onPickInputMethod)
        Key(",", onClick = { actions.onText(",") })
        Key(
            label = "🐰 usaginoyami",
            weight = 3.4f,
            fontSize = 13,
            onLong = actions::onPickInputMethod,
            onClick = { actions.onText(" ") },
        )
        Key(".", onClick = { actions.onText(".") })
        Key(state.enterLabel, weight = 1.3f, style = KeyStyle.ACCENT, onClick = actions::onEnter)
    }
}

private val ToolbarHeight = 40.dp

@Composable
private fun Toolbar(state: KeyboardUiState, clips: ClipStore, actions: KeyActions) {
    // Com sugestões (palavra atual ou próxima palavra), a barra mostra elas; o ⋮ abre os botões.
    val hasSuggestions = state.suggestions.isNotEmpty() && state.panel == Panel.KEYS
    if (hasSuggestions && !state.toolsOpen) {
        SuggestionStrip(state, actions)
        return
    }
    KeyRow(ToolbarHeight) {
        Key(
            label = "😀",
            style = if (state.panel == Panel.EMOJI) KeyStyle.ACCENT else KeyStyle.SPECIAL,
            fontSize = 18,
            onClick = {
                state.accents = emptyList()
                state.panel = if (state.panel == Panel.EMOJI) Panel.KEYS else Panel.EMOJI
            },
        )
        Key(
            label = "📋",
            style = if (state.panel == Panel.CLIPBOARD) KeyStyle.ACCENT else KeyStyle.SPECIAL,
            fontSize = 18,
            onClick = {
                state.accents = emptyList()
                if (state.panel == Panel.CLIPBOARD) {
                    state.panel = Panel.KEYS
                } else {
                    clips.reload()
                    state.panel = Panel.CLIPBOARD
                }
            },
        )
        Key(
            label = "🧮",
            style = if (state.panel == Panel.NUMPAD) KeyStyle.ACCENT else KeyStyle.SPECIAL,
            fontSize = 18,
            onClick = {
                state.accents = emptyList()
                state.panel = if (state.panel == Panel.NUMPAD) Panel.KEYS else Panel.NUMPAD
            },
        )
        Key("⚙", style = KeyStyle.SPECIAL, fontSize = 18, onClick = actions::onOpenSettings)
        if (hasSuggestions) {
            // Barra de ferramentas aberta enquanto há sugestões: este botão volta para elas.
            Key("💬", style = KeyStyle.ACCENT, fontSize = 18, onClick = { state.toolsOpen = false })
            Spacer(Modifier.weight(2f))
        } else {
            Spacer(Modifier.weight(3f))
        }
    }
}

@Composable
private fun SuggestionStrip(state: KeyboardUiState, actions: KeyActions) {
    val words = state.suggestions
    KeyRow(ToolbarHeight) {
        // A melhor sugestão fica no meio, como nos teclados comuns.
        listOf(words.getOrNull(1), words.getOrNull(0), words.getOrNull(2)).forEachIndexed { i, word ->
            if (word == null) {
                Spacer(Modifier.weight(1f))
            } else {
                Key(
                    label = word,
                    style = if (i == 1) KeyStyle.NORMAL else KeyStyle.SPECIAL,
                    fontSize = 15,
                    onClick = { actions.onSuggestion(word) },
                )
            }
        }
        // ⋮ abre emojis, histórico de cópias, calculadora e ajustes.
        Key("⋮", weight = 0.55f, style = KeyStyle.SPECIAL, fontSize = 18, onClick = { state.toolsOpen = true })
    }
}

/** Teclado numérico no estilo calculadora. "=" calcula a conta antes do cursor; segurar "=" troca a conta pelo resultado. */
@Composable
private fun RowScope.Num(text: String, actions: KeyActions, style: KeyStyle = KeyStyle.NORMAL) {
    Key(text, style = style, fontSize = if (style == KeyStyle.NORMAL) 26 else 24, onClick = { actions.onText(text) })
}

@Composable
private fun NumpadPanel(state: KeyboardUiState, actions: KeyActions, rowHeight: Dp) {
    KeyRow(rowHeight) {
        Num("7", actions); Num("8", actions); Num("9", actions); Num("÷", actions, KeyStyle.SPECIAL)
        Key("⌫", style = KeyStyle.SPECIAL, repeat = true, onClick = actions::onBackspace)
    }
    KeyRow(rowHeight) {
        Num("4", actions); Num("5", actions); Num("6", actions); Num("×", actions, KeyStyle.SPECIAL); Num("%", actions, KeyStyle.SPECIAL)
    }
    KeyRow(rowHeight) {
        Num("1", actions); Num("2", actions); Num("3", actions); Num("-", actions, KeyStyle.SPECIAL); Num("(", actions, KeyStyle.SPECIAL)
    }
    KeyRow(rowHeight) {
        Num("0", actions); Num(",", actions); Num(".", actions); Num("+", actions, KeyStyle.SPECIAL); Num(")", actions, KeyStyle.SPECIAL)
    }
    KeyRow(rowHeight) {
        Key("ABC", weight = 1.3f, style = KeyStyle.SPECIAL, fontSize = 16, onClick = { state.panel = Panel.KEYS })
        Key("🐰 usaginoyami", weight = 2.7f, fontSize = 13, onClick = { actions.onText(" ") })
        Key("=", weight = 1.3f, style = KeyStyle.ACCENT, fontSize = 26, onLong = { actions.onEquals(true) }, onClick = { actions.onEquals(false) })
        Key(state.enterLabel, weight = 1.3f, style = KeyStyle.ACCENT, onClick = actions::onEnter)
    }
}

@Composable
private fun PanelBottomRow(state: KeyboardUiState, actions: KeyActions, rowHeight: Dp) {
    KeyRow(rowHeight) {
        Key("ABC", weight = 1.5f, style = KeyStyle.SPECIAL, fontSize = 16, onClick = { state.panel = Panel.KEYS })
        Key("🐰 usaginoyami", weight = 4f, fontSize = 13, onClick = { actions.onText(" ") })
        Key("⌫", weight = 1.5f, style = KeyStyle.SPECIAL, repeat = true, onClick = actions::onBackspace)
        Key(state.enterLabel, weight = 1.3f, style = KeyStyle.ACCENT, onClick = actions::onEnter)
    }
}

@Composable
private fun EmojiPanel(settings: KeyboardSettings, actions: KeyActions, height: Dp) {
    val palette = LocalUsagiPalette.current
    val view = LocalView.current
    val categories = EmojiData.categories
    // Aba 0 = recentes; 1..n = categorias. Começa nos recentes se já houver algum.
    var tab by remember { mutableIntStateOf(if (settings.recentEmojis.isEmpty()) 1 else 0) }

    Column(Modifier.fillMaxWidth().height(height)) {
        Row(Modifier.fillMaxWidth().height(40.dp).horizontalScroll(rememberScrollState())) {
            val icons = listOf("🕒") + categories.map { it.icon }
            icons.forEachIndexed { i, icon ->
                Box(
                    Modifier
                        .width(48.dp)
                        .fillMaxHeight()
                        .clickable { tab = i },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(icon, fontSize = 20.sp)
                    if (tab == i) {
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .width(26.dp)
                                .height(3.dp)
                                .background(palette.glow),
                        )
                    }
                }
            }
        }
        val list = if (tab == 0) settings.recentEmojis else categories[tab - 1].emojis
        if (list.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("Os emojis que você usar aparecem aqui.", color = UsagiColors.Silver.copy(alpha = 0.7f), fontSize = 14.sp)
            }
        } else {
            // key(tab): ao trocar de categoria a grade volta pro topo.
            key(tab) {
                LazyVerticalGrid(columns = GridCells.Adaptive(44.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                    items(list) { emoji ->
                        Box(
                            Modifier
                                .height(44.dp)
                                .clickable {
                                    if (settings.haptic) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    actions.onEmoji(emoji)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(emoji, fontSize = 26.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipPanel(settings: KeyboardSettings, clips: ClipStore, actions: KeyActions, height: Dp) {
    val palette = LocalUsagiPalette.current
    val shown = ClipLogic.display(clips.items)
    val shape = RoundedCornerShape(10.dp)

    Column(Modifier.fillMaxWidth().height(height).padding(horizontal = 2.dp)) {
        Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Copiados somem em 1h (exceto 📌)",
                color = UsagiColors.Silver.copy(alpha = 0.6f),
                fontSize = 12.sp,
                modifier = Modifier.weight(1f),
            )
            if (shown.any { !it.pinned }) {
                Text(
                    "LIMPAR",
                    color = palette.glow,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { clips.clearUnpinned() }.padding(8.dp),
                )
            }
        }
        when {
            !settings.clipboardHistory -> ClipHint("O histórico está desligado. Ligue nos ajustes do teclado (⚙).")
            shown.isEmpty() -> ClipHint("Nada copiado ainda. Copie um texto e ele aparece aqui.")
            else -> LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(shown, key = { it.text }) { item ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(UsagiColors.Surface)
                            .border(1.dp, if (item.pinned) palette.glow else palette.accent.copy(alpha = 0.35f), shape),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.text,
                            color = UsagiColors.Silver,
                            fontSize = 15.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { actions.onText(item.text) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                        Text(
                            text = if (item.pinned) "📌" else "☆",
                            fontSize = 18.sp,
                            color = UsagiColors.Silver,
                            modifier = Modifier.clickable { clips.togglePin(item) }.padding(horizontal = 10.dp, vertical = 10.dp),
                        )
                        Text(
                            text = "✕",
                            fontSize = 16.sp,
                            color = UsagiColors.Silver.copy(alpha = 0.7f),
                            modifier = Modifier.clickable { clips.remove(item) }.padding(horizontal = 10.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipHint(text: String) {
    Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
        Text(text, color = UsagiColors.Silver.copy(alpha = 0.7f), fontSize = 14.sp)
    }
}

/**
 * Tecla com brilho vermelho ao tocar. Normal: age ao soltar (assim o toque longo não digita a letra).
 * [repeat]: age ao tocar e repete enquanto segura (backspace).
 */
@Composable
private fun RowScope.Key(
    label: String,
    weight: Float = 1f,
    style: KeyStyle = KeyStyle.NORMAL,
    repeat: Boolean = false,
    fontSize: Int = 22,
    onLong: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val palette = LocalUsagiPalette.current
    val settings = LocalKbSettings.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    val click by rememberUpdatedState(onClick)
    val long by rememberUpdatedState(onLong)
    val feedback by rememberUpdatedState(settings)

    val shape = RoundedCornerShape(10.dp)
    val base = when (style) {
        KeyStyle.NORMAL -> UsagiColors.Surface
        KeyStyle.SPECIAL -> Color(0xFF111114)
        KeyStyle.ACCENT -> palette.accent
    }
    val background = if (pressed) palette.glow else base
    val borderColor = when {
        pressed -> palette.glow
        style == KeyStyle.ACCENT -> palette.glow
        else -> palette.accent.copy(alpha = 0.5f)
    }

    Box(
        modifier = Modifier
            .weight(weight)
            .padding(horizontal = 2.5.dp, vertical = 3.dp)
            .fillMaxHeight()
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        if (feedback.haptic) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (feedback.sound) view.playSoundEffect(SoundEffectConstants.CLICK)
                        if (repeat) {
                            click()
                            val job = scope.launch {
                                delay(REPEAT_START_MS)
                                while (true) {
                                    click()
                                    delay(REPEAT_EVERY_MS)
                                }
                            }
                            tryAwaitRelease()
                            job.cancel()
                        } else {
                            var longFired = false
                            val job = if (long != null) {
                                scope.launch {
                                    delay(LONG_PRESS_MS)
                                    longFired = true
                                    long?.invoke()
                                }
                            } else {
                                null
                            }
                            val released = tryAwaitRelease()
                            job?.cancel()
                            if (released && !longFired) click()
                        }
                        pressed = false
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = UsagiColors.Silver,
            fontSize = fontSize.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
