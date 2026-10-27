package com.usaginoyami.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceLogicTest {
    @Test fun addsSpaceAfterWord() = assertEquals(" olá", VoiceLogic.format("olá", "oi", false))
    @Test fun noSpaceAtStart() = assertEquals("olá", VoiceLogic.format("olá", "", false))
    @Test fun noSpaceAfterSpace() = assertEquals("olá", VoiceLogic.format("olá", "oi ", false))
    @Test fun noSpaceAfterOpeningQuote() = assertEquals("olá", VoiceLogic.format("olá", "disse \"", false))
    @Test fun capitalizes() = assertEquals("Olá tudo bem", VoiceLogic.format("  olá tudo bem ", "", true))
    @Test fun capitalizesAfterSentence() = assertEquals(" Tudo bem", VoiceLogic.format("tudo bem", "Oi.", true))
    @Test fun emptyStaysEmpty() = assertEquals("", VoiceLogic.format("   ", "oi", true))
}
