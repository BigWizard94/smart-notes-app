package com.smartnotes

enum class AiProvider(val defaultModel: String) {
    GOOGLE("gemini-3.5-flash-lite"),
    GROQ("llama-3.3-70b-versatile"),
    OPENAI("gpt-4o-mini"),
    UNKNOWN("")
}

/**
 * Provider is chosen from the API key prefix alone — never from the model
 * name — so a key can never be sent to a different provider than its own.
 */
fun providerForApiKey(apiKey: String): AiProvider {
    val key = apiKey.trim()
    return when {
        key.startsWith("AIza") -> AiProvider.GOOGLE
        key.startsWith("gsk_") -> AiProvider.GROQ
        key.startsWith("sk-") || key.startsWith("sk_") -> AiProvider.OPENAI
        else -> AiProvider.UNKNOWN
    }
}

/** Use the saved model only if it belongs to this provider; else its default. */
fun modelForProvider(provider: AiProvider, savedModel: String): String {
    val model = savedModel.trim()
    val belongs = when (provider) {
        AiProvider.GOOGLE -> model.startsWith("gemini")
        AiProvider.GROQ -> model.isNotBlank() && !model.startsWith("gemini") && !model.startsWith("gpt-")
        AiProvider.OPENAI -> model.startsWith("gpt-") || model.startsWith("o1") || model.startsWith("o3") || model.startsWith("o4")
        AiProvider.UNKNOWN -> false
    }
    return if (belongs) model else provider.defaultModel
}
