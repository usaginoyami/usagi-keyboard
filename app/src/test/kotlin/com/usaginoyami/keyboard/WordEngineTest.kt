package com.usaginoyami.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordEngineTest {

    // Em ordem de frequência (como o pt_words.txt).
    private val words = listOf(
        "de", "a", "o", "que", "e", "não", "você", "muito", "também", "está", "então", "casa", "casal", "casas", "canal",
        "obrigado", "olá", "problema", "problemas", "bomba", "bom", "tchau", "video", "vídeo", "vídeos",
    )

    private fun engine() = WordEngine(words)

    @Test
    fun matchesPrefixIgnoringAccents() {
        val e = engine()
        assertEquals("não", e.suggest("nao").first())
        assertEquals("você", e.suggest("voce").first())
        assertEquals("então", e.suggest("entao").first())
        assertEquals("obrigado", e.suggest("obrig").first())
    }

    @Test
    fun doesNotRepeatWhatWasAlreadyTyped() {
        assertFalse("casa" in engine().suggest("casa"))
        assertEquals(listOf("casal", "casas"), engine().suggest("casa").take(2))
    }

    @Test
    fun keepsTheCaseOfWhatWasTyped() {
        val e = engine()
        assertEquals("Obrigado", e.suggest("Obrig").first())
        assertEquals("OBRIGADO", e.suggest("OBRIG").first())
        assertEquals("Olá", e.suggest("Ola").first())
    }

    @Test
    fun fixesSingleLetterTypos() {
        val e = engine()
        assertTrue("obrigado" in e.suggest("obrigdo"))
        assertTrue("obrigado" in e.suggest("obirgado"))
        assertTrue("problema" in e.suggest("probblema"))
        assertTrue("tchau" in e.suggest("tchua"))
    }

    @Test
    fun noSuggestionsForEmptyOrUnknown() {
        val e = engine()
        assertTrue(e.suggest("").isEmpty())
        assertTrue(e.suggest("zzzzqq").isEmpty())
    }

    @Test
    fun learnsWordsTypedTwiceAndSuggestsThem() {
        val e = engine()
        e.learn("usaginoyami")
        assertTrue(e.suggest("usagin").isEmpty())
        e.learn("usaginoyami")
        assertEquals(listOf("usaginoyami"), e.suggest("usagin"))
        assertEquals(listOf("Usaginoyami"), e.suggest("Usagin"))
    }

    @Test
    fun doesNotLearnCommonWordsOrJunk() {
        val e = engine()
        listOf("de", "123", "a-b", "x").forEach { e.learn(it) }
        assertTrue(e.userSnapshot().isEmpty())
    }

    @Test
    fun learnedWordsAreRankedFirst() {
        val e = engine()
        repeat(5) { e.learn("canalzinho") }
        assertEquals("canalzinho", e.suggest("canal").first())
    }

    @Test
    fun learnedWordsAreLimited() {
        val e = WordEngine(listOf("de", "a"))
        for (i in 0 until 2500) {
            val w = "palavra" + ('a' + i % 26) + ('a' + (i / 26) % 26) + ('a' + (i / 676) % 26)
            e.learn(w)
            e.learn(w)
        }
        assertTrue(e.userSnapshot().size <= WordEngine.MAX_USER_WORDS)
    }

    @Test
    fun clearUserForgetsEverything() {
        val e = engine()
        repeat(3) { e.learn("usaginoyami") }
        e.clearUser()
        assertTrue(e.userSnapshot().isEmpty())
        assertTrue(e.suggest("usagin").isEmpty())
    }

    @Test
    fun savesAndLoadsLearnedWords() {
        val map = mapOf("usaginoyami" to 3, "shopee" to 2)
        assertEquals(map, WordEngine.decodeUser(WordEngine.encodeUser(map)))
        assertEquals(mapOf("ok" to 2), WordEngine.decodeUser("a\nb\tc\n\nok\t2"))
    }

    @Test
    fun helpers() {
        assertEquals("acao voce cao", WordEngine.normalize("Ação Você çÃo"))
        assertTrue(WordEngine.withinOneEdit("casa", "caza"))
        assertTrue(WordEngine.withinOneEdit("casa", "csa"))
        assertTrue(WordEngine.withinOneEdit("casa", "casas"))
        assertTrue(WordEngine.withinOneEdit("casa", "caas"))
        assertFalse(WordEngine.withinOneEdit("casa", "cbzb"))
        assertFalse(WordEngine.withinOneEdit("casa", "ca"))
    }
}
