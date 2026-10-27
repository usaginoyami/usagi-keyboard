package com.usaginoyami.keyboard

import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.usaginoyami.theme.LocalUsagiDark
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

    /** Botão 🎤: liga/desliga a digitação por voz. */
    fun onVoice()
    fun onSuggestion(word: String)

    /** Dedo deslizou pelas teclas: [letters] são as letras tocadas, em ordem. */
    fun onGlide(letters: String)

    /** Tecla "=" do teclado numérico: [replace] = false escreve "=resultado"; true troca a conta pelo resultado. */
    fun onEquals(replace: Boolean)
}

/** O que aparece no lugar das teclas: teclado normal, emojis, histórico de cópias ou teclado numérico. */
enum class Panel { KEYS, EMOJI, EMOJI_SEARCH, CLIPBOARD, QUICK, NUMPAD }

class KeyboardUiState {
    var panel by mutableStateOf(Panel.KEYS)
    var layer by mutableStateOf(Layer.LETTERS)
    var shift by mutableStateOf(Shift.OFF)
    var accents by mutableStateOf<List<String>>(emptyList())
    var suggestions by mutableStateOf<List<String>>(emptyList())

    /** True = o usuário abriu a barra de ferramentas (😀 📋 🧮 ⚙) em vez das sugestões. Volta ao digitar. */
    var toolsOpen by mutableStateOf(false)
    var enterLabel by mutableStateOf("⏎")

    /** True enquanto o microfone está ouvindo. */
    var listening by mutableStateOf(false)

    /** Calor da digitação (0..1): faz os olhos do mascote acenderem. Ver [TypingHeat]. */
    var heat by mutableFloatStateOf(0f)
    private var lastKeyAt = 0L

    /** Chamado a cada tecla: [now] em ms (uptime). */
    fun pulse(now: Long) {
        heat = TypingHeat.bump(heat, if (lastKeyAt == 0L) Long.MAX_VALUE else now - lastKeyAt)
        lastKeyAt = now
    }

    /** Texto da busca de emoji (painel EMOJI_SEARCH). */
    var emojiQuery by mutableStateOf("")

    /** Acento sob o dedo ao arrastar depois do toque longo (-1 = nenhum; o último índice é o ✕). */
    var accentHover by mutableIntStateOf(-1)

    /** Trajeto do dedo no teclado deslizante (para desenhar a trilha) e a posição de cada tecla de letra na tela. */
    var glidePath by mutableStateOf<List<Offset>>(emptyList())
    val keyRects = HashMap<Char, Rect>()
}

private val LocalKbSettings = compositionLocalOf<KeyboardSettings> { error("KeyboardSettings não fornecido") }

private enum class KeyStyle { NORMAL, SPECIAL, ACCENT }

/** Posição dos olhos na imagem do mascote (fração da largura/altura). */
private val MASCOT_EYES = listOf(0.506f to 0.501f, 0.638f to 0.534f)

private const val LONG_PRESS_MS = 350L
private const val REPEAT_START_MS = 380L
private const val REPEAT_EVERY_MS = 45L

@Composable
fun KeyboardView(state: KeyboardUiState, settings: KeyboardSettings, clips: ClipStore, actions: KeyActions) {
    val palette = UsagiPalettes.all[settings.paletteIndex.coerceIn(0, UsagiPalettes.all.size - 1)]
    val rowHeight = listOf(44, 52, 60)[settings.heightLevel].dp
    // Os painéis ocupam a mesma altura das teclas, pro teclado não "pular" ao trocar.
    val panelHeight = rowHeight * (if (settings.numberRow) 4 else 3)

    val dark = when (settings.themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }

    UsagiTheme(palette = palette, dark = dark) {
        CompositionLocalProvider(LocalKbSettings provides settings) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(UsagiColors.Background)
                    .navigationBarsPadding(),
            ) {
                if (settings.mascot) {
                    // Esfria o calor da digitação quadro a quadro (só roda enquanto há calor).
                    LaunchedEffect(state.heat > 0f) {
                        var last = 0L
                        while (state.heat > 0f) {
                            withFrameNanos { n ->
                                if (last != 0L) state.heat = TypingHeat.cool(state.heat, (n - last) / 1_000_000f)
                                last = n
                            }
                        }
                    }
                    val baseAlpha = if (LocalUsagiDark.current) 0.14f else 0.07f
                    Image(
                        painter = painterResource(R.drawable.mascote_usaginoyami),
                        contentDescription = null,
                        modifier = Modifier.matchParentSize().alpha(baseAlpha + state.heat * 0.10f),
                        contentScale = ContentScale.Fit,
                    )
                    // Brilho vermelho sobre os olhos do mascote (a imagem é quadrada e centralizada: ContentScale.Fit).
                    Box(
                        Modifier.matchParentSize().drawBehind {
                            val h = state.heat
                            if (h <= 0f) return@drawBehind
                            val side = minOf(size.width, size.height)
                            val left = (size.width - side) / 2f
                            val top = (size.height - side) / 2f
                            for ((ex, ey) in MASCOT_EYES) {
                                val c = Offset(left + ex * side, top + ey * side)
                                val r = side * 0.07f
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        listOf(Color(0xFFFF2A2A).copy(alpha = 0.85f * h), Color.Transparent),
                                        center = c,
                                        radius = r,
                                    ),
                                    radius = r,
                                    center = c,
                                )
                            }
                        },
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
                                GlideArea(state, actions, settings.glide) { LettersRows(state, actions, rowHeight) }
                            } else {
                                SymbolRows(state, actions, rowHeight)
                            }
                            BottomRow(state, actions, rowHeight)
                        }
                        Panel.EMOJI -> {
                            EmojiPanel(state, settings, actions, panelHeight)
                            PanelBottomRow(state, actions, rowHeight)
                        }
                        Panel.EMOJI_SEARCH -> {
                            EmojiSearchBar(state, actions)
                            if (state.accents.isNotEmpty()) AccentStrip(state, actions, rowHeight)
                            LettersRows(state, actions, rowHeight)
                            BottomRow(state, actions, rowHeight, searchMode = true)
                        }
                        Panel.QUICK -> {
                            QuickPanel(settings, actions, panelHeight)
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
        state.accents.forEachIndexed { i, a ->
            Key(a, style = KeyStyle.ACCENT, forcePressed = state.accentHover == i, onClick = { actions.onText(a) })
        }
        Key("✕", style = KeyStyle.SPECIAL, forcePressed = state.accentHover == state.accents.size, onClick = { state.accents = emptyList() })
    }
}

@Composable
private fun LettersRows(state: KeyboardUiState, actions: KeyActions, rowHeight: Dp) {
    val upper = state.shift != Shift.OFF
    val rows = Layouts.letterRows

    KeyRow(rowHeight) { rows[0].forEach { LetterKey(it, upper, state, actions) } }
    KeyRow(rowHeight) {
        Spacer(Modifier.weight(0.5f))
        rows[1].forEach { LetterKey(it, upper, state, actions) }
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
        rows[2].forEach { LetterKey(it, upper, state, actions) }
        Key("⌫", weight = 1.5f, style = KeyStyle.SPECIAL, repeat = true, onClick = actions::onBackspace)
    }
}

@Composable
private fun RowScope.LetterKey(letter: String, upper: Boolean, state: KeyboardUiState, actions: KeyActions) {
    val shown = if (upper) letter.uppercase() else letter
    if (Layouts.hasAccents(letter)) {
        AccentLetterKey(letter, upper, state, actions)
    } else {
        Key(label = shown, onBounds = { state.keyRects[letter.first()] = it }, onClick = { actions.onText(shown) })
    }
}

/**
 * Letra com acentos. Toque = letra. Segurar abre a faixa de acentos; sem soltar, arraste o dedo para cima e para os lados
 * até o acento e solte para escolher. Se soltar sem escolher, a faixa continua aberta para tocar no acento.
 */
@Composable
private fun RowScope.AccentLetterKey(letter: String, upper: Boolean, state: KeyboardUiState, actions: KeyActions) {
    val palette = LocalUsagiPalette.current
    val settings = LocalKbSettings.current
    val view = LocalView.current
    var pressed by remember { mutableStateOf(false) }
    var originX by remember { mutableStateOf(0f) }
    var rootWidth by remember { mutableStateOf(0f) }
    val feedback by rememberUpdatedState(settings)
    val upperNow by rememberUpdatedState(upper)
    val shape = RoundedCornerShape(10.dp)
    val shown = if (upper) letter.uppercase() else letter

    Box(
        modifier = Modifier
            .weight(1f)
            .padding(horizontal = 2.5.dp, vertical = 3.dp)
            .fillMaxHeight()
            .clip(shape)
            .background(if (pressed) palette.glow else UsagiColors.Surface)
            .border(1.dp, if (pressed) palette.glow else palette.accent.copy(alpha = 0.5f), shape)
            .onGloballyPositioned { c ->
                state.keyRects[letter.first()] = c.boundsInRoot()
                originX = c.positionInRoot().x
                rootWidth = c.findRootCoordinates().size.width.toFloat()
            }
            .pointerInput(letter) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    if (feedback.haptic) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    if (feedback.sound) view.playSoundEffect(SoundEffectConstants.CLICK)
                    val slop = viewConfiguration.touchSlop

                    // Até soltar (toque), mexer demais (ignora) ou passar o tempo do toque longo (null).
                    val early = withTimeoutOrNull(LONG_PRESS_MS) {
                        var out: String? = null
                        while (out == null) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id }
                            out = when {
                                ch == null -> "move"
                                !ch.pressed -> "up"
                                (ch.position - down.position).getDistance() > slop -> "move"
                                else -> null
                            }
                        }
                        out
                    }

                    when (early) {
                        "up" -> actions.onText(if (upperNow) letter.uppercase() else letter)
                        "move" -> {
                            do {
                                val ev = awaitPointerEvent()
                            } while (ev.changes.any { it.pressed })
                        }
                        else -> {
                            actions.onLongPressLetter(letter)
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            val accents = Layouts.accentsFor(letter, upperNow)
                            do {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id }
                                if (ch != null && ch.pressed) {
                                    val above = ch.position.y < -size.height * 0.3f
                                    state.accentHover = if (above) AccentPick.indexAt(originX + ch.position.x, rootWidth, accents.size) else -1
                                    ch.consume()
                                }
                            } while (ev.changes.any { it.pressed })
                            val pick = state.accentHover
                            state.accentHover = -1
                            if (pick in accents.indices) actions.onText(accents[pick]) else if (pick == accents.size) state.accents = emptyList()
                        }
                    }
                    pressed = false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = shown,
            color = if (pressed) UsagiColors.OnAccent else UsagiColors.Silver,
            fontSize = 22.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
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
private fun BottomRow(state: KeyboardUiState, actions: KeyActions, rowHeight: Dp, searchMode: Boolean = false) {
    val showMic = LocalKbSettings.current.voice && !searchMode
    KeyRow(rowHeight) {
        if (searchMode) {
            Key("😀", weight = 1.3f, style = KeyStyle.ACCENT, fontSize = 18, onClick = { state.panel = Panel.EMOJI })
        } else {
            Key(
                label = if (state.layer == Layer.LETTERS) "?123" else "ABC",
                weight = 1.3f,
                style = KeyStyle.SPECIAL,
                fontSize = 16,
                onClick = { actions.onLayer(if (state.layer == Layer.LETTERS) Layer.SYM1 else Layer.LETTERS) },
            )
        }
        Key("🌐", style = KeyStyle.SPECIAL, fontSize = 18, onClick = actions::onPickInputMethod)
        if (showMic) {
            Key(
                label = if (state.listening) "⏹" else "🎤",
                style = if (state.listening) KeyStyle.ACCENT else KeyStyle.SPECIAL,
                fontSize = 18,
                onClick = actions::onVoice,
            )
        }
        Key(",", onClick = { actions.onText(",") })
        Key(
            label = "🐰 usaginoyami",
            weight = if (showMic) 2.4f else 3.4f,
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
            style = if (state.panel == Panel.EMOJI || state.panel == Panel.EMOJI_SEARCH) KeyStyle.ACCENT else KeyStyle.SPECIAL,
            fontSize = 18,
            onClick = {
                state.accents = emptyList()
                state.panel = if (state.panel == Panel.EMOJI || state.panel == Panel.EMOJI_SEARCH) Panel.KEYS else Panel.EMOJI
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
        Key(
            label = "⚡",
            style = if (state.panel == Panel.QUICK) KeyStyle.ACCENT else KeyStyle.SPECIAL,
            fontSize = 18,
            onClick = {
                state.accents = emptyList()
                state.panel = if (state.panel == Panel.QUICK) Panel.KEYS else Panel.QUICK
            },
        )
        Key("⚙", style = KeyStyle.SPECIAL, fontSize = 18, onClick = actions::onOpenSettings)
        if (hasSuggestions) {
            // Barra de ferramentas aberta enquanto há sugestões: este botão volta para elas.
            Key("💬", style = KeyStyle.ACCENT, fontSize = 18, onClick = { state.toolsOpen = false })
            Spacer(Modifier.weight(1f))
        } else {
            Spacer(Modifier.weight(2f))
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
private fun EmojiPanel(state: KeyboardUiState, settings: KeyboardSettings, actions: KeyActions, height: Dp) {
    val palette = LocalUsagiPalette.current
    val view = LocalView.current
    val categories = EmojiData.categories
    // Aba 0 = recentes; 1..n = categorias. Começa nos recentes se já houver algum.
    var tab by remember { mutableIntStateOf(if (settings.recentEmojis.isEmpty()) 1 else 0) }

    Column(Modifier.fillMaxWidth().height(height)) {
        Row(Modifier.fillMaxWidth().height(40.dp).horizontalScroll(rememberScrollState())) {
            Box(
                Modifier
                    .width(48.dp)
                    .fillMaxHeight()
                    .clickable {
                        state.emojiQuery = ""
                        state.layer = Layer.LETTERS
                        state.panel = Panel.EMOJI_SEARCH
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("🔍", fontSize = 20.sp)
            }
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

/**
 * Teclado deslizante. Observa o dedo antes das teclas (passe Initial): se o dedo sai de uma letra e anda antes do tempo
 * do toque longo, vira um trajeto; as teclas desistem do toque. Parado até o toque longo, o gesto fica com as teclas (acentos).
 */
@Composable
private fun GlideArea(state: KeyboardUiState, actions: KeyActions, enabled: Boolean, content: @Composable () -> Unit) {
    val palette = LocalUsagiPalette.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val on by rememberUpdatedState(enabled)
    Column(
        Modifier
            .onGloballyPositioned { origin = it.positionInRoot() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val startKey = if (on) glideKeyAt(state.keyRects, origin + down.position) else null
                    val slop = viewConfiguration.touchSlop * 1.5f
                    val letters = StringBuilder()
                    val points = ArrayList<Offset>()
                    if (startKey != null) { letters.append(startKey); points += down.position }
                    var gliding = false
                    var lingered = startKey == null
                    var tracking = true
                    while (tracking) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id }
                        if (ch == null) break
                        if (!gliding && !lingered) {
                            // Só letras com acento têm toque longo; nas outras, dá para começar o gesto sem pressa.
                            val canWait = startKey != null && !Layouts.hasAccents(startKey.toString())
                            if (!canWait && ch.uptimeMillis - down.uptimeMillis >= LONG_PRESS_MS) {
                                lingered = true
                            } else if ((ch.position - down.position).getDistance() > slop ||
                                glideKeyAt(state.keyRects, origin + ch.position).let { it != null && it != startKey }
                            ) {
                                gliding = true
                            }
                        }
                        if (gliding) {
                            ch.consume()
                            if (ch.pressed) {
                                if (points.size < MAX_GLIDE_POINTS) points += ch.position
                                val k = glideKeyAt(state.keyRects, origin + ch.position)
                                if (k != null && letters.last() != k) letters.append(k)
                                state.glidePath = points.toList()
                            }
                        }
                        if (!ch.pressed) tracking = false
                    }
                    if (gliding) actions.onGlide(letters.toString())
                    state.glidePath = emptyList()
                }
            }
            .drawWithContent {
                drawContent()
                val pts = state.glidePath
                if (pts.size > 1) {
                    val path = Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                    }
                    drawPath(
                        path,
                        color = palette.glow.copy(alpha = 0.85f),
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            },
    ) { content() }
}

private const val MAX_GLIDE_POINTS = 400

/** Letra sob o dedo (em coordenadas da tela); nas frestas entre teclas, a mais próxima. */
private fun glideKeyAt(rects: Map<Char, Rect>, p: Offset): Char? {
    var best: Char? = null
    var bestDist = Float.MAX_VALUE
    for ((c, r) in rects) {
        val dx = maxOf(r.left - p.x, 0f, p.x - r.right)
        val dy = maxOf(r.top - p.y, 0f, p.y - r.bottom)
        val d = dx * dx + dy * dy
        if (d < bestDist) { bestDist = d; best = c }
    }
    return if (bestDist <= GLIDE_GAP_PX * GLIDE_GAP_PX) best else null
}

private const val GLIDE_GAP_PX = 28f

/** Texto rápido: seus atalhos de texto, um toque para escrever. Os atalhos são criados nos ajustes. */
@Composable
private fun QuickPanel(settings: KeyboardSettings, actions: KeyActions, height: Dp) {
    val palette = LocalUsagiPalette.current
    val shape = RoundedCornerShape(10.dp)
    Column(Modifier.fillMaxWidth().height(height).padding(horizontal = 2.dp)) {
        Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Toque para escrever o texto", color = UsagiColors.Silver.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(
                "＋ NOVO",
                color = palette.glow,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { actions.onOpenSettings() }.padding(8.dp),
            )
        }
        if (settings.snippets.isEmpty()) {
            ClipHint("Sem textos rápidos ainda. Toque em ＋ NOVO (ou ⚙ → Atalhos de texto) para criar, por exemplo /pix ou seu link de afiliado.")
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(settings.snippets, key = { it.trigger }) { sn ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(UsagiColors.Surface)
                            .border(1.dp, palette.accent.copy(alpha = 0.35f), shape)
                            .clickable { actions.onText(sn.text) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(sn.trigger, color = palette.glow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(sn.text, color = UsagiColors.Silver, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** Busca de emoji: a caixa mostra o que você digita nas teclas de baixo; os resultados aparecem numa fileira. */
@Composable
private fun EmojiSearchBar(state: KeyboardUiState, actions: KeyActions) {
    val palette = LocalUsagiPalette.current
    val query = state.emojiQuery
    val results = remember(query) { EmojiSearch.search(query) }
    val shape = RoundedCornerShape(10.dp)
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = 3.dp, vertical = 2.dp)
                .clip(shape)
                .background(UsagiColors.Surface)
                .border(1.dp, palette.glow, shape),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("🔍", fontSize = 16.sp, modifier = Modifier.padding(horizontal = 8.dp))
            Text(
                text = if (query.isEmpty()) "Digite: coração, fogo, gato, game…" else query,
                color = if (query.isEmpty()) UsagiColors.Silver.copy(alpha = 0.5f) else UsagiColors.Silver,
                fontSize = 15.sp,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Text(
                "✕",
                color = UsagiColors.Silver.copy(alpha = 0.7f),
                fontSize = 16.sp,
                modifier = Modifier.clickable { state.panel = Panel.EMOJI }.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
            if (results.isEmpty()) {
                Text(
                    if (query.isEmpty()) "Os resultados aparecem aqui." else "Nenhum emoji encontrado.",
                    color = UsagiColors.Silver.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                )
            } else {
                LazyRow(Modifier.fillMaxSize()) {
                    items(results) { emoji ->
                        Box(
                            Modifier.width(46.dp).fillMaxHeight().clickable { actions.onEmoji(emoji) },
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
    forcePressed: Boolean = false,
    onBounds: ((Rect) -> Unit)? = null,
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
        KeyStyle.SPECIAL -> UsagiColors.Special
        KeyStyle.ACCENT -> palette.accent
    }
    val lit = pressed || forcePressed
    val background = if (lit) palette.glow else base
    val borderColor = when {
        lit -> palette.glow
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
            .then(if (onBounds != null) Modifier.onGloballyPositioned { onBounds(it.boundsInRoot()) } else Modifier)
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
            color = if (lit || style == KeyStyle.ACCENT) UsagiColors.OnAccent else UsagiColors.Silver,
            fontSize = fontSize.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
