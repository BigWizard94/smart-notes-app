package com.smartnotes

import org.junit.Assert.assertEquals
import org.junit.Test

class AiProviderTest {
    @Test fun providerComesFromKeyAlone() {
        assertEquals(AiProvider.GOOGLE, providerForApiKey("AIzaSyExample"))
        assertEquals(AiProvider.GROQ, providerForApiKey("gsk_example"))
        assertEquals(AiProvider.OPENAI, providerForApiKey("sk-example"))
        assertEquals(AiProvider.UNKNOWN, providerForApiKey("whatever"))
        assertEquals(AiProvider.UNKNOWN, providerForApiKey(""))
    }

    @Test fun groqKeyNeverUsesGeminiModel() {
        // Regression: default saved model is a Gemini model; a Groq key must
        // fall back to a Groq model instead of routing the key to Google.
        assertEquals("llama-3.3-70b-versatile", modelForProvider(AiProvider.GROQ, "gemini-3.5-flash-lite"))
        assertEquals("gemini-3.5-flash-lite", modelForProvider(AiProvider.GOOGLE, "gemini-3.5-flash-lite"))
        assertEquals("gpt-4o-mini", modelForProvider(AiProvider.OPENAI, "gemini-3.5-flash-lite"))
        assertEquals("llama-3.1-8b-instant", modelForProvider(AiProvider.GROQ, "llama-3.1-8b-instant"))
    }
}
