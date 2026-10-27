package com.usaginoyami.keyboard

/** Busca de emoji por nome em português (palavras-chave dos emojis mais usados + nome da categoria). Kotlin puro. */
object EmojiSearch {

    // "emoji palavras-chave..." — sem acento, minúsculas.
    private val raw = """
😀 sorriso feliz alegre carinha
😃 feliz sorriso alegre
😄 rindo feliz sorriso
😁 sorrindo dentes feliz
😆 rindo gargalhada
😅 suor alivio rindo nervoso
😂 chorando rindo gargalhada kkk risada lol
🤣 rolando rindo kkk risada
🙂 sorriso leve simples
🙃 invertido ironia
😉 piscando piscadinha
😊 corado feliz fofo
😇 anjo santo inocente
🥰 apaixonado amor coracoes fofo
😍 apaixonado olhos coracao amei
😘 beijo beijando
😗 beijo
😋 delicia gostoso saboroso
😛 lingua
😜 lingua piscando maluco
🤪 maluco doido louco
😎 oculos legal estiloso cool
🤓 nerd oculos
🤩 estrelas deslumbrado uau
🥳 festa comemorando aniversario parabens
😏 safado malandro
😒 desprezo tedio sem graca
😞 triste desapontado
😔 pensativo triste
😟 preocupado
😕 confuso
😢 chorando triste lagrima
😭 chorando muito triste
😤 bravo nervoso bufando
😠 bravo raiva
😡 raiva furioso bravo
🤬 xingando raiva palavrao
🤯 explodindo mente chocado
😳 envergonhado corado
🥵 calor quente
🥶 frio congelando
😱 grito medo susto
😨 medo assustado
😰 ansioso suor
😥 aliviado triste
🤗 abraco
🤔 pensando duvida hmm
🤭 risadinha segredo
🤫 silencio segredo shh
🙄 revirando olhos tedio
😬 constrangido sem graca
😴 dormindo sono
🤤 babando fome
😷 mascara doente
🤒 febre doente termometro
🤕 machucado curativo
🤢 enjoado nojo
🤮 vomitando nojo
🥴 tonto bebado
😵 tontura
🤠 vaqueiro cowboy
😈 diabinho demonio
👿 demonio bravo
💀 caveira morto morri
☠️ caveira perigo pirata
👻 fantasma
👽 alien extraterrestre
🤖 robo
💩 coco cocô
🙈 macaco nao ver vergonha
🙉 macaco nao ouvir
🙊 macaco nao falar
👋 oi tchau acenando ola
✋ mao pare alto
👌 ok perfeito
✌️ paz vitoria
🤞 dedos cruzados sorte
🤟 amo rock
🤘 rock
🤙 liga me hang loose
👈 esquerda apontando
👉 direita apontando
👆 cima apontando
👇 baixo apontando
☝️ cima um
👍 joinha legal curtir positivo ok
👎 negativo nao curti
✊ punho forca
👊 soco punho
👏 palmas aplauso parabens
🙌 maos celebrando uhul
🙏 por favor obrigado rezando oracao
🤝 aperto de mao acordo
💪 forte musculo braco
🧠 cerebro inteligencia
👀 olhos olhando
👁️ olho
👅 lingua
👄 boca
💋 beijo marca
👶 bebe
👦 menino
👧 menina
👨 homem
👩 mulher
🎅 papai noel natal
🧙 mago bruxo
🧛 vampiro
🧟 zumbi
🐶 cachorro cao
🐱 gato
🐭 rato
🐹 hamster
🐰 coelho coelhinho usagi
🦊 raposa
🐻 urso
🐼 panda
🐨 coala
🐯 tigre
🦁 leao
🐮 vaca
🐷 porco
🐸 sapo
🐵 macaco
🐔 galinha
🐧 pinguim
🐦 passaro
🦅 aguia
🦉 coruja
🦇 morcego
🐺 lobo
🐴 cavalo
🦄 unicornio
🐝 abelha
🦋 borboleta
🐌 caracol
🐞 joaninha
🐢 tartaruga
🐍 cobra
🐙 polvo
🐬 golfinho
🐳 baleia
🦈 tubarao
🐘 elefante
🦒 girafa
🐉 dragao
🔥 fogo quente
🌈 arco iris
☀️ sol
🌙 lua
⭐ estrela
🌟 estrela brilhando
✨ brilho brilhante magia
⚡ raio energia
❄️ neve gelo frio
☁️ nuvem
🌧️ chuva
🌊 onda mar
🌹 rosa flor
🌸 flor cerejeira
🌻 girassol
🍀 trevo sorte
🌵 cacto
🌲 arvore pinheiro
🍎 maca
🍌 banana
🍉 melancia
🍇 uva
🍓 morango
🍑 pessego
🍍 abacaxi
🥑 abacate
🍅 tomate
🥕 cenoura
🌽 milho
🍞 pao
🧀 queijo
🍳 ovo frito
🥓 bacon
🍔 hamburguer lanche
🍟 batata frita
🍕 pizza
🌭 cachorro quente
🌮 taco
🍝 macarrao espaguete
🍣 sushi
🍦 sorvete
🍩 rosquinha donut
🍪 biscoito bolacha
🎂 bolo aniversario
🍰 bolo fatia
🍫 chocolate
🍬 doce bala
☕ cafe
🍵 cha
🍺 cerveja
🍻 brindar cerveja
🍷 vinho
🥂 brinde champanhe
🥤 refrigerante copo
💧 gota agua
⚽ futebol bola
🏀 basquete
🏈 futebol americano
⚾ beisebol
🎾 tenis
🏐 volei
🎱 sinuca bilhar
🏓 ping pong
🥊 boxe luva
🎮 videogame controle game jogo
🕹️ joystick game
🎲 dado jogo
🧩 quebra cabeca
🎯 alvo dardo
🎳 boliche
🎸 guitarra
🎹 piano teclado
🥁 bateria
🎤 microfone cantar
🎧 fone ouvido musica
🎵 musica nota
🎶 musica notas
🎬 cinema claquete filme
📷 camera foto
📹 camera video
🎥 filmadora
📺 tv televisao
📱 celular telefone
💻 notebook computador
🖥️ computador pc
⌨️ teclado
🖱️ mouse
💾 disquete salvar
📀 dvd cd
🔋 bateria carga
🔌 tomada plug
💡 lampada ideia
🔦 lanterna
📚 livros estudar
📖 livro aberto ler
📝 anotacao nota escrever
✏️ lapis
📎 clipe anexo
📌 alfinete fixar
📅 calendario data
📆 calendario
⏰ despertador alarme
⌛ ampulheta tempo
⏳ ampulheta tempo
🔒 cadeado trancado
🔓 cadeado aberto
🔑 chave
🔔 sino notificacao
🔍 lupa buscar
🔎 lupa buscar
💰 dinheiro saco
💵 dinheiro nota dolar
💳 cartao credito
💎 diamante joia
🛒 carrinho compras
🎁 presente
🎈 balao festa
🎉 festa confete parabens
🎊 confete festa
🏆 trofeu campeao
🥇 medalha ouro primeiro
🥈 medalha prata segundo
🥉 medalha bronze terceiro
👑 coroa rei rainha
💄 batom
👗 vestido
👕 camiseta
👟 tenis sapato
🎒 mochila
🕶️ oculos escuros
🚗 carro
🚕 taxi
🚌 onibus
🏍️ moto
🚲 bicicleta
✈️ aviao viagem
🚀 foguete
🚁 helicoptero
⛵ barco veleiro
🚢 navio
🏠 casa lar
🏢 predio escritorio
🏥 hospital
🏫 escola
🌍 mundo terra
🗺️ mapa
📍 local pino marcador
⛰️ montanha
🏖️ praia
🌅 nascer do sol
🌃 noite cidade
❤️ coracao amor vermelho
🧡 coracao laranja
💛 coracao amarelo
💚 coracao verde
💙 coracao azul
💜 coracao roxo
🖤 coracao preto
🤍 coracao branco
💔 coracao partido
💕 coracoes amor
💖 coracao brilhando
💗 coracao crescendo
💘 coracao flecha
💝 coracao presente
💯 cem perfeito
✅ certo ok feito
❌ errado x nao
⚠️ atencao aviso perigo
❓ pergunta duvida
❗ exclamacao atencao
💬 conversa balao mensagem
💭 pensamento balao
🔴 circulo vermelho
🟢 circulo verde
🔵 circulo azul
⚫ circulo preto
⚪ circulo branco
▶️ play tocar
⏸️ pausa
⏹️ parar
🔁 repetir
🔀 aleatorio
➕ mais soma
➖ menos
✖️ vezes multiplicar
➗ dividir
♻️ reciclar
🇧🇷 brasil bandeira
🇵🇹 portugal bandeira
🇺🇸 estados unidos eua bandeira
🏳️‍🌈 orgulho arco iris bandeira
🏴‍☠️ pirata bandeira
🚩 bandeira vermelha
🏁 chegada bandeira corrida
""".trimIndent()

    /** Digitar na caixa de busca: só letras, números e espaço (sem espaço duplo nem no começo); máximo 30. */
    fun typed(query: String, text: String): String {
        var q = query
        for (c in text) {
            if (c.isLetterOrDigit()) q += c.lowercaseChar()
            else if (c == ' ' && q.isNotEmpty() && !q.endsWith(" ")) q += ' '
        }
        return q.take(30)
    }

    fun backspace(query: String): String = query.dropLast(1)

    private class Entry(val emoji: String, val words: List<String>)

    private val entries: List<Entry> = raw.lineSequence().mapNotNull { line ->
        val parts = line.trim().split(' ').filter { it.isNotEmpty() }
        if (parts.size < 2) null else Entry(parts[0], parts.drop(1))
    }.toList()

    /** Emojis cujas palavras-chave começam com cada palavra da busca; mais exatos primeiro. Vazio se a busca é vazia. */
    fun search(query: String, categories: List<EmojiCategory> = EmojiData.categories, max: Int = 60): List<String> {
        val terms = WordEngine.normalize(query).split(' ').filter { it.isNotEmpty() }
        if (terms.isEmpty()) return emptyList()
        val scored = ArrayList<Pair<String, Int>>()
        for (e in entries) {
            var score = 0
            var ok = true
            for (t in terms) {
                val s = when {
                    e.words.any { it == t } -> 3
                    e.words.any { it.startsWith(t) } -> 2
                    t.length >= 3 && e.words.any { it.contains(t) } -> 1
                    else -> 0
                }
                if (s == 0) { ok = false; break }
                score += s
            }
            if (ok) scored += e.emoji to score
        }
        val out = LinkedHashSet<String>()
        scored.sortedByDescending { it.second }.forEach { out += it.first }
        // Nome da categoria também vale ("animais", "comida", "bandeiras").
        for (c in categories) {
            val name = WordEngine.normalize(c.name)
            if (terms.all { t -> name.split(' ', ',').any { it.startsWith(t) } }) out.addAll(c.emojis)
        }
        return out.take(max)
    }
}
