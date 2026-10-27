package com.usaginoyami.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextFeaturesTest {
    // Em ordem de frequência (como o pt_words.txt).
    private val words = listOf(
        "de", "que", "até", "não", "você", "muito", "também", "está", "esta", "casa", "obrigado", "olá", "problema", "tchau", "há", "renan",
    ) + List(40) { "palavra$it" } + listOf("ate", "ha")
    private fun engine() = WordEngine(words)

    @Test fun restoresMissingAccents() {
        val e = engine()
        assertEquals("não", e.autoCorrection("nao"))
        assertEquals("Não", e.autoCorrection("Nao"))
        assertEquals("você", e.autoCorrection("voce"))
        assertEquals("também", e.autoCorrection("tambem"))
        // "ate" existe sem acento mas "até" é muito mais comum: corrige. "esta" é comum nas duas formas: não mexe.
        assertEquals("até", e.autoCorrection("ate"))
        assertNull(e.autoCorrection("esta"))
    }

    @Test fun fixesClearTyposOnly() {
        val e = engine()
        assertEquals("obrigado", e.autoCorrection("obrigdo"))
        assertNull(e.autoCorrection("casa"))      // palavra certa
        assertNull(e.autoCorrection("Renan"))     // nome com maiúscula
        assertNull(e.autoCorrection("NASA"))      // sigla
        assertNull(e.autoCorrection("usagi"))     // desconhecida sem candidato
        assertNull(e.autoCorrection("a1b"))
    }

    @Test fun learnedWordsAreLeftAlone() {
        val e = engine()
        e.loadUser(mapOf("obrigdo" to 1))
        assertNull(e.autoCorrection("obrigdo"))
    }

    @Test fun emojiSearchFindsByName() {
        assertEquals("🐱", EmojiSearch.search("gato").first())
        assertTrue("🔥" in EmojiSearch.search("fogo"))
        assertTrue("😍" in EmojiSearch.search("coração olhos"))   // ignora acento, várias palavras
        assertTrue(EmojiSearch.search("animais").size > 20)         // nome da categoria
        assertTrue(EmojiSearch.search("").isEmpty())
        assertEquals("gato 1", EmojiSearch.typed("", "Gato 1"))
        assertEquals("a", EmojiSearch.typed("", "A!?"))
        assertEquals("ga", EmojiSearch.backspace("gat"))
    }

    @Test fun snippets() {
        var l = SnippetLogic.upsert(emptyList(), " /Email ", "meu@email.com")
        assertEquals(listOf(Snippet("/email", "meu@email.com")), l)
        l = SnippetLogic.upsert(l, "/email", "novo")
        assertEquals(1, l.size)
        assertEquals("novo", l[0].text)
        assertTrue(SnippetLogic.upsert(emptyList(), "a", "x").isEmpty())
        assertTrue(SnippetLogic.upsert(emptyList(), "/x", "  ").isEmpty())
        assertEquals(Snippet("/email", "novo"), SnippetLogic.match(l, "oi, meu /Email"))
        assertNull(SnippetLogic.match(l, "oi/emails"))
        val multi = SnippetLogic.upsert(l, "/pix", "linha1\nlinha2 | ç")
        assertEquals(multi, SnippetLogic.decode(SnippetLogic.encode(multi)))
    }

    @Test fun undoAndAccentPick() {
        val r = Replacement("nao", "não")
        assertTrue(UndoLogic.canUndo(r, "eu não "))
        assertFalse(UndoLogic.canUndo(r, "eu não"))
        assertFalse(UndoLogic.canUndo(null, "eu não "))
        assertEquals(4, UndoLogic.deleteCount(r))
        assertEquals(0, AccentPick.indexAt(10f, 600f, 5))
        assertEquals(2, AccentPick.indexAt(250f, 600f, 5))
        assertEquals(5, AccentPick.indexAt(599f, 600f, 5))
        assertEquals(-1, AccentPick.indexAt(10f, 0f, 5))
    }

    @Test fun glideTypingPicksWordsFromThePath() {
        val e = WordEngine(listOf("de", "que", "casa", "cama", "caso", "bola", "mais", "você"))
        assertEquals("casa", e.glide("cdsasa").first())           // c ... a s a (passou por d e s no caminho)
        assertEquals("bola", e.glide("bpolkla").first())
        assertEquals("você", e.glide("vhuiocswe").first())
        assertEquals(emptyList<String>(), e.glide("c"))             // uma letra só é toque
        assertEquals(emptyList<String>(), e.glide("zz"))            // nada começa e termina assim
        assertTrue("casa" in e.glide("casa") && "caso" !in e.glide("casa"))   // "caso" termina em o
    }
}
