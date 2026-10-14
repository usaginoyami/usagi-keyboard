package com.usaginoyami.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipAndEmojiTest {

    private val t0 = 1_000_000L

    @Test
    fun emojiCategoriesAreCleanAndHaveNoDuplicates() {
        val cats = EmojiData.categories
        assertEquals(9, cats.size)
        cats.forEach { c ->
            assertTrue(c.name, c.emojis.isNotEmpty())
            assertEquals(c.name, c.emojis.size, c.emojis.toSet().size)
            assertTrue(c.emojis.none { it.isBlank() || it.contains(' ') })
        }
        assertTrue("🐰" in cats.first { it.name == "Animais e natureza" }.emojis)
    }

    @Test
    fun recentEmojisMoveToFrontWithoutRepeating() {
        var r = emptyList<String>()
        r = RecentLogic.push(r, "😀")
        r = RecentLogic.push(r, "🐰")
        r = RecentLogic.push(r, "😀")
        assertEquals(listOf("😀", "🐰"), r)
        var big = emptyList<String>()
        for (i in 0 until 50) big = RecentLogic.push(big, "e$i")
        assertEquals(RecentLogic.MAX, big.size)
        assertEquals("e49", big.first())
        assertEquals(r, RecentLogic.decode(RecentLogic.encode(r)))
    }

    @Test
    fun clipAddDedupesAndIgnoresJunk() {
        var items = ClipLogic.add(emptyList(), "a", t0)
        items = ClipLogic.add(items, "b", t0 + 10)
        items = ClipLogic.add(items, "a", t0 + 20)
        assertEquals(listOf("a", "b"), items.map { it.text })
        assertEquals(items, ClipLogic.add(items, "   ", t0 + 30))
        assertEquals(items, ClipLogic.add(items, "x".repeat(ClipLogic.MAX_LENGTH + 1), t0 + 30))
    }

    @Test
    fun unpinnedExpireAfterAnHourButPinnedStay() {
        var items = ClipLogic.add(emptyList(), "a", t0)
        items = ClipLogic.add(items, "b", t0 + 10)
        items = ClipLogic.togglePin(items, "b", t0 + 40)
        val later = t0 + ClipLogic.TTL_MS + 100
        assertEquals(listOf("b"), ClipLogic.prune(items, later).map { it.text })
        assertTrue(ClipLogic.add(items, "b", t0 + 50).first { it.text == "b" }.pinned)
    }

    @Test
    fun unpinningRestartsTheClock() {
        val pinned = listOf(ClipItem("b", t0, pinned = true))
        val later = t0 + ClipLogic.TTL_MS * 3
        val unpinned = ClipLogic.togglePin(pinned, "b", later)
        assertFalse(unpinned[0].pinned)
        assertEquals(1, ClipLogic.prune(unpinned, later + 1_000).size)
    }

    @Test
    fun displayShowsPinnedFirstAndLimitsAreRespected() {
        assertEquals(
            listOf("y", "x"),
            ClipLogic.display(listOf(ClipItem("x", 5), ClipItem("y", 1, pinned = true))).map { it.text },
        )
        var many = emptyList<ClipItem>()
        for (i in 0 until 50) many = ClipLogic.add(many, "t$i", t0 + i)
        assertEquals(ClipLogic.MAX_UNPINNED, many.size)
        assertEquals("t49", many.first().text)
    }

    @Test
    fun removeAndClearUnpinned() {
        val items = listOf(ClipItem("a", 1), ClipItem("b", 2, pinned = true))
        assertEquals(listOf("b"), ClipLogic.remove(items, "a").map { it.text })
        assertEquals(listOf("b"), ClipLogic.clearUnpinned(items).map { it.text })
    }

    @Test
    fun encodeDecodeSurvivesSpecialCharacters() {
        val items = listOf(ClipItem("linha1\nlinha2 | com barra 🐰 ção", 123, pinned = true), ClipItem("simples", 456))
        assertEquals(items, ClipLogic.decode(ClipLogic.encode(items)))
        assertTrue(ClipLogic.decode("lixo\n1|abc|zzz\n").isEmpty())
        assertTrue(ClipLogic.decode("").isEmpty())
    }
}
