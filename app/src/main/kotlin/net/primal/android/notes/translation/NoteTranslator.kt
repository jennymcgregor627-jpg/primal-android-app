package net.primal.android.notes.translation

import androidx.compose.runtime.staticCompositionLocalOf

interface NoteTranslator {
    val provider: NoteTranslationProvider
    val isSupported: Boolean
        get() = true

    suspend fun translate(text: String, targetLanguageTag: String): NoteTranslationResult
}

enum class NoteTranslationProvider {
    Google,
    System,
}

sealed interface NoteTranslationResult {
    data class Success(
        val translatedText: String,
        val sourceLanguageTag: String,
        val targetLanguageTag: String,
    ) : NoteTranslationResult

    data object AlreadyInTargetLanguage : NoteTranslationResult
    data object LanguageNotRecognized : NoteTranslationResult
    data object UnsupportedLanguage : NoteTranslationResult
    data object ServiceUnavailable : NoteTranslationResult
    data object Failed : NoteTranslationResult
}

val LocalNoteTranslator = staticCompositionLocalOf<NoteTranslator> {
    object : NoteTranslator {
        override val provider = NoteTranslationProvider.System
        override val isSupported = false

        override suspend fun translate(text: String, targetLanguageTag: String) =
            NoteTranslationResult.ServiceUnavailable
    }
}
