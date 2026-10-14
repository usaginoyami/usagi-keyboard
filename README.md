# Usagi Keyboard 🐰

Teclado Android da suíte UsagiNoYami. Kotlin + Jetpack Compose, tema vermelho e preto.

## Versão 0.1 (básica)
- QWERTY português com linha de números (opcional)
- Acentos ao segurar a tecla: a e i o u (á à â ã ä...), ç, ñ
- Símbolos em 2 telas (inclui `R$`, `€`, `©`, `°`...)
- Shift: toque = próxima letra maiúscula, toque duplo = Caps Lock; maiúscula automática no começo de frases
- Backspace que repete ao segurar
- Tecla Enter muda conforme o campo (→ próximo, 🔍 buscar, ➤ enviar, ✓ ok)
- Campos de número/telefone abrem direto nos símbolos
- Tecla 🌐 (ou segurar a barra de espaço) para trocar de teclado
- **Barra de ferramentas** no topo: 😀 emojis, 📋 histórico de cópias, 🧮 teclado numérico, ⚙ ajustes
- **Emojis**: ~950 emojis em 9 categorias (carinhas, gestos, animais, comida, games, viagens, objetos, símbolos, bandeiras) e aba de **recentes**
- **Histórico de cópias**: guarda o que você copia, toque para colar, 📌 fixa, ✕ remove. Itens não fixados somem em 1 hora; senhas de gerenciadores de senha (marcadas como sensíveis) nunca são guardadas; dá para desligar e limpar nos ajustes
- **Sugestões de palavras** em português: dicionário de 40 mil palavras já incluso (funciona sem internet), 3 sugestões na barra de cima enquanto você digita
  - Ignora acento ao casar: `nao` → **não**, `voce` → **você**
  - Corrige erro de 1 letra: `obrigdo` → **obrigado**
  - Aprende o que você digita (nomes, gírias) depois de 2 vezes, só neste aparelho
  - Não sugere nem aprende em campos de senha, e-mail e endereço web, nem no modo anônimo dos apps
  - Dá para desligar e apagar o que foi aprendido nos ajustes
- **Teclado numérico (🧮)** no estilo calculadora: 0-9, `+ - × ÷ % ( ) , .`, apagar e Enter. Abre sozinho em campos de número e telefone
  - **=** calcula a conta que está antes do cursor e escreve o resultado (`12+3×4` → `12+3×4=24`); sem conta, escreve só `=`
  - **Segurar =** troca a conta pelo resultado (`12+3×4` → `24`)
  - Porcentagem de bolso: `200+10%` = 220, `200-10%` = 180; decimais com vírgula ou ponto; resultado em pt-BR (`2,5`)
- **Próxima palavra**: depois do espaço, a barra sugere a palavra que costuma vir em seguida ("bom" → **dia**, "obrigado" → **por**). Usa um arquivo de pares de palavras (`pt_next.txt`, funciona sem internet) e aprende as combinações que você escreve (2+ vezes), só neste aparelho. Dá para desligar nos ajustes
  - Toque no **⋮** da barra de sugestões para abrir 😀 📋 🧮 ⚙; o 💬 volta para as sugestões
- Backspace apaga um emoji inteiro (não deixa pedaço)
- Visual: tecla acende em vermelho ao tocar, mascote de fundo, 3 temas (vermelho, violeta, ciano), 3 alturas
- Vibração e som opcionais

## Como abrir e instalar
1. Android Studio → **Open** → pasta `usagi-keyboard` → rodar no celular
2. Abra o app **Usagi Keyboard**, toque em **ATIVAR** e ligue o teclado na lista
3. Toque em **ESCOLHER** e selecione Usagi Keyboard
4. Teste no campo da própria tela de ajustes

## Estrutura
- `NumpadMath.kt` — conta do teclado numérico (Kotlin puro, testado)
- `Layouts.kt` — layouts, acentos e regra do shift (Kotlin puro, testado)
- `EmojiData.kt` — emojis por categoria e lista de recentes (Kotlin puro, testado)
- `WordEngine.kt` / `WordStore.kt` — motor de sugestões (puro, testado) e armazenamento das palavras aprendidas
- `assets/pt_next.txt` — palavra → próximas palavras mais comuns (estatísticas do corpus Mac-Morpho + combinações do dia a dia; ver `NOTICE-pt_words.txt`)
- `assets/pt_words.txt` — dicionário (ver `assets/NOTICE-pt_words.txt`: dados do projeto wordfreq, licença CC BY-SA 4.0)
- `ClipLogic.kt` / `ClipStore.kt` — regras do histórico de cópias (puro, testado) e armazenamento
- `UsagiImeService.kt` — serviço do teclado (fala com o campo de texto)
- `KeyboardUi.kt` — teclado em Compose (teclas, brilho, toque longo)
- `KeyboardSettings.kt` e `SettingsActivity.kt` — ajustes e ativação
- `core-theme/` — mesmo tema da calculadora e do gerenciador de arquivos (cópia)

## Para ficar de olho no primeiro teste
- Se as teclas de baixo ficarem coladas na barra de navegação (ou com folga demais), é o ajuste de `navigationBarsPadding` em `KeyboardUi.kt`
- O Compose dentro de teclado depende do serviço fazer o papel de "dono do ciclo de vida" (já está feito em `UsagiImeService.kt`)

## Próximas versões
- [x] Painel de emojis com recentes
- [x] Histórico da área de transferência
- [ ] Busca de emoji por nome e escolha de tom de pele
- [x] Sugestões de palavras em português
- [x] Sugerir a próxima palavra (depois do espaço)
- [ ] Correção automática opcional
- [ ] Arrastar o dedo pra escolher o acento
- [ ] Olhos do mascote acendendo ao digitar rápido
- [ ] Layout para tablet e modo de uma mão
- [ ] Publicar em `usaginoyami/usagi-keyboard` (Releases com APK)

## Privacidade
O teclado não pede permissão de internet e não envia nada para lugar nenhum.
As palavras e combinações de palavras aprendidas ficam só no aparelho e podem ser apagadas nos ajustes.
O histórico de cópias fica só no aparelho, expira em 1 hora (exceto fixados) e pode ser desligado e apagado nos ajustes.
Só o teclado ativo consegue ler a área de transferência (regra do Android 10+).
