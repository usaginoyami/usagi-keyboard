# Usagi Keyboard 🐰

Teclado Android da suíte UsagiNoYami. Kotlin + Jetpack Compose, tema vermelho e preto.

## Novidades da 0.9.1
- **Olhos do mascote acendem ao digitar rápido**: com o mascote de fundo ligado, os olhos brilham em vermelho quando você digita em sequência e apagam sozinhos em ~1,5 s (regra em `TypingHeat.kt`)
- **Compilação automática** (GitHub Actions): a cada push compila, roda os testes e guarda o APK de debug; ao criar uma tag `v*` publica o APK nas Releases

## Novidades da 0.9
- **Digitação por voz (🎤)**: botão ao lado da barra de espaço. Toque, fale em português (pt-BR) e o texto aparece enquanto você fala; toque em ⏹ para parar. Na primeira vez pede a permissão do microfone. Liga/desliga nos ajustes (🎤 some do teclado). Não funciona em campo de senha nem de número

## Novidades da 0.8
- **Digitar deslizando**: passe o dedo pelas letras da palavra sem soltar e solte no fim; o teclado escreve a palavra (com espaço) e deixa as outras opções na barra de cima — toque numa delas para trocar. Aparece uma trilha na cor do tema. Em simulação acerta ~86% na 1ª opção e ~97% entre as 3. Se o dedo ficar parado até o toque longo, vale o gesto dos acentos. Liga/desliga nos ajustes. Não funciona em campo de senha
- **Texto rápido (⚡)** na barra de ferramentas: lista dos seus atalhos de texto, um toque escreve o texto (útil para links de afiliado, Pix, respostas prontas). Crie pelo ＋ NOVO ou em ⚙ → Atalhos de texto

## Novidades da 0.7
- **Corrigir ao dar espaço** (liga/desliga nos ajustes): acento esquecido (`nao` → não, `voce` → você, `tambem` → também) e erro de 1 letra quando só há um candidato claro (`obrigdo` → obrigado). Conservador: não mexe em nomes com maiúscula, siglas, números, @menções, palavras que você já usa, nem em campos de senha/e-mail/endereço. **Apagar logo depois desfaz** e aquela palavra não é corrigida de novo
- **Acento arrastando**: segure a letra (a e i o u c n), sem soltar arraste para cima e para o lado até o acento e solte. Se soltar sem escolher, a faixa continua aberta para tocar
- **Busca de emoji**: no painel 😀 toque na 🔍 e digite o nome nas teclas (`coração`, `fogo`, `gato`, `game`, `kkk`). Ignora acento, aceita várias palavras e nome de categoria (`animais`, `comida`)
- **Atalhos de texto** (ajustes → Atalhos de texto): `/email` + espaço vira o texto salvo, até 60 atalhos; apagar logo depois desfaz. Não funciona em campo de senha
- **Modo do tema**: Automático (segue o aparelho), Claro ou Escuro, nos ajustes

## Novidades da 0.6
- **Tema claro/escuro automático**: o teclado e os ajustes seguem o tema do aparelho (claro ou escuro) e trocam na hora. As 3 cores de destaque (vermelho, violeta, ciano) continuam; o mascote fica mais discreto no claro
- **Pontuação grudada**: ao tocar `. , ! ? ; :` depois de "palavra␣", o espaço sobrando some ("olá ." → "olá."). Vale no teclado de letras e em campos de texto (não mexe no teclado numérico, nem com dois espaços ou depois de outra pontuação)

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
- `TextShortcuts.kt` — atalhos de texto, desfazer correção, escolha de acento por arrasto (Kotlin puro, testado)
- `EmojiSearch.kt` — busca de emoji por nome (Kotlin puro, testado)
- `PunctLogic.kt` — regra da pontuação grudada (Kotlin puro, testado)
- `NumpadMath.kt` — conta do teclado numérico (Kotlin puro, testado)
- `Layouts.kt` — layouts, acentos e regra do shift (Kotlin puro, testado)
- `EmojiData.kt` — emojis por categoria e lista de recentes (Kotlin puro, testado)
- `WordEngine.kt` / `WordStore.kt` — motor de sugestões (puro, testado) e armazenamento das palavras aprendidas
- `assets/pt_next.txt` — palavra → próximas palavras mais comuns (estatísticas do corpus Mac-Morpho + combinações do dia a dia; ver `NOTICE-pt_words.txt`)
- `assets/pt_words.txt` — dicionário (ver `assets/NOTICE-pt_words.txt`: dados do projeto wordfreq, licença CC BY-SA 4.0)
- `ClipLogic.kt` / `ClipStore.kt` — regras do histórico de cópias (puro, testado) e armazenamento
- `VoiceLogic.kt` / `VoicePermissionActivity.kt` — regras do texto falado (puro, testado) e tela transparente que pede o microfone
- `TypingHeat.kt` — calor da digitação que acende os olhos do mascote (puro, testado)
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
- [x] Olhos do mascote acendendo ao digitar rápido
- [ ] Layout para tablet e modo de uma mão
- [ ] Publicar em `usaginoyami/usagi-keyboard` (Releases com APK)

## Privacidade
O teclado não pede permissão de internet e não envia nada para lugar nenhum.
A digitação por voz usa o serviço de reconhecimento do aparelho (normalmente o do Google, que pode enviar o áudio para os servidores dele) e só pede o microfone quando você toca no 🎤; o áudio não é gravado nem guardado pelo teclado.
As palavras e combinações de palavras aprendidas ficam só no aparelho e podem ser apagadas nos ajustes.
O histórico de cópias fica só no aparelho, expira em 1 hora (exceto fixados) e pode ser desligado e apagado nos ajustes.
Só o teclado ativo consegue ler a área de transferência (regra do Android 10+).
