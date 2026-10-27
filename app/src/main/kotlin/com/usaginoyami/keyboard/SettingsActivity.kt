package com.usaginoyami.keyboard

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.usaginoyami.theme.LocalUsagiPalette
import com.usaginoyami.theme.UsagiChip
import com.usaginoyami.theme.UsagiColors
import com.usaginoyami.theme.UsagiPalettes
import com.usaginoyami.theme.UsagiTheme

class SettingsActivity : ComponentActivity() {

    private lateinit var settings: KeyboardSettings
    private lateinit var clips: ClipStore
    private lateinit var words: WordStore
    private var enabled by mutableStateOf(false)
    private var selected by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        settings = KeyboardSettings(this)
        clips = ClipStore(this)
        words = WordStore(this)
        setContent {
            val dark = when (settings.themeMode) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }
            // Ícones das barras do sistema acompanham o tema escolhido.
            SideEffect {
                val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            UsagiTheme(palette = UsagiPalettes.all[settings.paletteIndex.coerceIn(0, UsagiPalettes.all.size - 1)], dark = dark) {
                SettingsScreen(
                    settings = settings,
                    enabled = enabled,
                    selected = selected,
                    onClearClips = { clips.clearAll() },
                    onClearWords = { words.clear() },
                    onClearEmojis = { settings.clearRecentEmojis() },
                    onEnable = { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
                    onSelect = {
                        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    // O seletor de teclado fecha sem avisar; ao voltar o foco para a tela, atualizamos o status.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) refreshStatus()
    }

    private fun refreshStatus() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
        selected = current.startsWith("$packageName/")
    }
}

@Composable
private fun SettingsScreen(
    settings: KeyboardSettings,
    enabled: Boolean,
    selected: Boolean,
    onClearClips: () -> Unit,
    onClearWords: () -> Unit,
    onClearEmojis: () -> Unit,
    onEnable: () -> Unit,
    onSelect: () -> Unit,
) {
    val palette = LocalUsagiPalette.current
    var testText by remember { mutableStateOf("") }
    var clearedClips by remember { mutableStateOf(false) }
    var clearedEmojis by remember { mutableStateOf(false) }
    var clearedWords by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(UsagiColors.Background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.mascote_usaginoyami),
            contentDescription = null,
            modifier = Modifier.fillMaxWidth().height(180.dp),
            contentScale = ContentScale.Fit,
        )
        Text("Usagi Keyboard", color = UsagiColors.Silver, fontSize = 26.sp, fontWeight = FontWeight.Bold)

        SectionCard("Ativar") {
            StepRow("1. Ativar o Usagi Keyboard", done = enabled, label = "ATIVAR", onClick = onEnable)
            StepRow("2. Usar como teclado atual", done = selected, label = "ESCOLHER", onClick = onSelect)
        }

        SectionCard("Testar") {
            OutlinedTextField(
                value = testText,
                onValueChange = { testText = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Toque aqui e digite…", color = UsagiColors.Silver.copy(alpha = 0.5f)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = UsagiColors.Silver,
                    unfocusedTextColor = UsagiColors.Silver,
                    focusedBorderColor = palette.glow,
                    unfocusedBorderColor = palette.accent.copy(alpha = 0.5f),
                    cursorColor = palette.glow,
                ),
            )
        }

        SectionCard("Aparência") {
            Text("Modo", color = UsagiColors.Silver.copy(alpha = 0.8f), fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Automático", "Claro", "Escuro").forEachIndexed { i, name ->
                    UsagiChip(if (i == settings.themeMode) "● $name" else name, { settings.updateThemeMode(i) })
                }
            }
            Text("Automático segue o tema do aparelho.", color = UsagiColors.Silver.copy(alpha = 0.6f), fontSize = 12.sp)
            Text("Cor", color = UsagiColors.Silver.copy(alpha = 0.8f), fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UsagiPalettes.all.forEachIndexed { i, p ->
                    UsagiChip(if (i == settings.paletteIndex) "● ${p.name}" else p.name, { settings.updatePalette(i) })
                }
            }
            Text("Altura das teclas", color = UsagiColors.Silver.copy(alpha = 0.8f), fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Baixa", "Média", "Alta").forEachIndexed { i, name ->
                    UsagiChip(if (i == settings.heightLevel) "● $name" else name, { settings.updateHeightLevel(i) })
                }
            }
            ToggleRow("Mascote de fundo", settings.mascot) { settings.updateMascot(it) }
            ToggleRow("Linha de números", settings.numberRow) { settings.updateNumberRow(it) }
        }

        SectionCard("Ao digitar") {
            ToggleRow("Vibração", settings.haptic) { settings.updateHaptic(it) }
            ToggleRow("Som das teclas", settings.sound) { settings.updateSound(it) }
        }

        SectionCard("Digitação por voz") {
            ToggleRow("Mostrar o botão de microfone", settings.voice) { settings.updateVoice(it) }
            Text(
                "Toque no 🎤 ao lado da barra de espaço e fale em português; o texto aparece enquanto você fala. " +
                    "Toque de novo para parar. Não funciona em campos de senha. " +
                    "O reconhecimento é feito pelo serviço de voz do aparelho (o do Google, na maioria deles).",
                color = UsagiColors.Silver.copy(alpha = 0.6f),
                fontSize = 12.sp,
            )
        }

        SectionCard("Sugestões de palavras") {
            ToggleRow("Sugerir palavras", settings.suggestions) { settings.updateSuggestions(it) }
            ToggleRow("Sugerir a próxima palavra", settings.nextWord) { settings.updateNextWord(it) }
            ToggleRow("Aprender o que eu digito", settings.learnWords) { settings.updateLearnWords(it) }
            ToggleRow("Digitar deslizando", settings.glide) { settings.updateGlide(it) }
            Text(
                "Passe o dedo pelas letras da palavra sem soltar e solte no fim: o teclado escreve a palavra e deixa as outras opções na barra de cima.",
                color = UsagiColors.Silver.copy(alpha = 0.6f),
                fontSize = 12.sp,
            )
            ToggleRow("Corrigir ao dar espaço", settings.autoCorrect) { settings.updateAutoCorrect(it) }
            Text(
                "Corrige acento esquecido (nao → não, voce → você) e erro de 1 letra (obrigdo → obrigado). " +
                    "Não mexe em nomes com maiúscula, siglas, números nem palavras que você já usa. " +
                    "Se corrigir errado, toque em apagar logo em seguida para voltar ao que digitou; ela não é corrigida de novo.",
                color = UsagiColors.Silver.copy(alpha = 0.6f),
                fontSize = 12.sp,
            )
            Text(
                "Dicionário em português já incluso, funciona sem internet. Quando você digita uma palavra nova duas vezes " +
                    "(um nome, uma gíria), ela passa a ser sugerida; o mesmo vale para as palavras que você costuma escrever em sequência. Fica só neste aparelho. " +
                    "Não sugere nem aprende em campos de senha, e-mail e endereço, nem no modo anônimo dos apps.",
                color = UsagiColors.Silver.copy(alpha = 0.6f),
                fontSize = 12.sp,
            )
            UsagiChip(
                if (clearedWords) "✓ PALAVRAS APAGADAS" else "APAGAR PALAVRAS APRENDIDAS",
                { onClearWords(); clearedWords = true },
            )
        }

        SectionCard("Atalhos de texto") {
            Text(
                "Digite o atalho e dê espaço para virar o texto salvo. Exemplo: atalho /email → meuemail@exemplo.com. " +
                    "Dica: comece o atalho com / para não confundir com palavras. Não funciona em campos de senha.",
                color = UsagiColors.Silver.copy(alpha = 0.6f),
                fontSize = 12.sp,
            )
            settings.snippets.forEach { sn ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(sn.trigger, color = palette.glow, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(sn.text, color = UsagiColors.Silver, fontSize = 13.sp, maxLines = 2)
                    }
                    UsagiChip("✕", { settings.removeSnippet(sn.trigger) })
                }
            }
            var newTrigger by remember { mutableStateOf("") }
            var newText by remember { mutableStateOf("") }
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = UsagiColors.Silver,
                unfocusedTextColor = UsagiColors.Silver,
                focusedBorderColor = palette.glow,
                unfocusedBorderColor = palette.accent.copy(alpha = 0.5f),
                cursorColor = palette.glow,
            )
            OutlinedTextField(
                value = newTrigger,
                onValueChange = { newTrigger = it.filter { c -> !c.isWhitespace() }.take(20) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Atalho (ex.: /email)", color = UsagiColors.Silver.copy(alpha = 0.5f)) },
                colors = fieldColors,
            )
            OutlinedTextField(
                value = newText,
                onValueChange = { newText = it.take(SnippetLogic.MAX_TEXT) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Texto que vai aparecer", color = UsagiColors.Silver.copy(alpha = 0.5f)) },
                colors = fieldColors,
            )
            val ready = SnippetLogic.isValid(SnippetLogic.cleanTrigger(newTrigger), newText)
            UsagiChip(
                if (ready) "ADICIONAR ATALHO" else "PREENCHA O ATALHO (2+ LETRAS) E O TEXTO",
                { if (ready) { settings.upsertSnippet(newTrigger, newText); newTrigger = ""; newText = "" } },
            )
        }

        SectionCard("Histórico e emojis") {
            ToggleRow("Guardar histórico de cópias", settings.clipboardHistory) { settings.updateClipboardHistory(it) }
            Text(
                "Fica só neste aparelho. Textos copiados somem em 1 hora, a não ser que você fixe com 📌. " +
                    "Senhas copiadas de gerenciadores de senha não são guardadas.",
                color = UsagiColors.Silver.copy(alpha = 0.6f),
                fontSize = 12.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UsagiChip(if (clearedClips) "✓ HISTÓRICO LIMPO" else "LIMPAR HISTÓRICO", { onClearClips(); clearedClips = true })
                UsagiChip(if (clearedEmojis) "✓ RECENTES LIMPOS" else "LIMPAR EMOJIS RECENTES", { onClearEmojis(); clearedEmojis = true })
            }
        }

        Text(
            "Dicas: segure uma vogal, o C ou o N para ver os acentos; sem soltar, arraste para cima até o acento e solte. " +
                "No painel de emojis, toque na 🔍 para buscar por nome (coração, fogo, gato…). Segure a barra de espaço para trocar de teclado. " +
                "Na barra de cima do teclado ficam os emojis (😀), o histórico (📋), o teclado numérico (🧮) e estes ajustes (⚙). " +
                "No teclado numérico, o = resolve a conta antes do cursor; segure o = para trocar a conta pelo resultado.",
            color = UsagiColors.Silver.copy(alpha = 0.6f),
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(240.dp)) // espaço pro teclado não cobrir o fim da tela
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(UsagiColors.Surface)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, color = LocalUsagiPalette.current.glow, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun StepRow(text: String, done: Boolean, label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text((if (done) "✓ " else "") + text, color = UsagiColors.Silver, fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (!done) UsagiChip(label, onClick)
    }
}

@Composable
private fun ToggleRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text, color = UsagiColors.Silver, fontSize = 15.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
