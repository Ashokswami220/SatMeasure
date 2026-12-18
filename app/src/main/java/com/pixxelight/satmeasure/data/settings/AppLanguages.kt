package com.pixxelight.satmeasure.data.settings

data class AppLanguageOption(
    val tag: String,
    val nativeName: String,
    val englishName: String
)

object AppLanguages {
    val supported: List<AppLanguageOption> = listOf(
        AppLanguageOption(tag = "en", nativeName = "English", englishName = "English"),
        AppLanguageOption(tag = "hi", nativeName = "हिन्दी", englishName = "Hindi"),
        AppLanguageOption(tag = "mr", nativeName = "मराठी", englishName = "Marathi"),
        AppLanguageOption(tag = "gu", nativeName = "ગુજરાતી", englishName = "Gujarati"),
        AppLanguageOption(tag = "pa", nativeName = "ਪੰਜਾਬੀ", englishName = "Punjabi"),
        AppLanguageOption(tag = "bn", nativeName = "বাংলা", englishName = "Bengali"),
        AppLanguageOption(tag = "ta", nativeName = "தமிழ்", englishName = "Tamil"),
        AppLanguageOption(tag = "te", nativeName = "తెలుగు", englishName = "Telugu"),
        AppLanguageOption(tag = "es", nativeName = "Español", englishName = "Spanish"),
        AppLanguageOption(tag = "pt", nativeName = "Português", englishName = "Portuguese"),
        AppLanguageOption(tag = "id", nativeName = "Bahasa Indonesia", englishName = "Indonesian"),
        AppLanguageOption(tag = "fr", nativeName = "Français", englishName = "French"),
        AppLanguageOption(tag = "de", nativeName = "Deutsch", englishName = "German")
    )

    private val supportedTags: Set<String> = supported.map { it.tag }.toSet()

    fun normalizeTag(raw: String?): String {
        val cleaned = raw.orEmpty()
            .trim()
            .lowercase()
            .substringBefore('-')
            .substringBefore('_')
        val mapped = if (cleaned == "in") "id" else cleaned
        return if (mapped in supportedTags) mapped else "en"
    }

    fun findByTag(raw: String?): AppLanguageOption {
        val normalized = normalizeTag(raw)
        return supported.firstOrNull { it.tag == normalized } ?: supported.first()
    }
}
