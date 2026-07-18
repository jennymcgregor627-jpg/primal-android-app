package net.primal.android.notes.translation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex

class NoteTranslationController(
    private val translator: NoteTranslator,
) {
    private val mutex = Mutex()
    private val mutableState = MutableStateFlow<NoteTranslationUiState>(NoteTranslationUiState.Idle)

    val state: StateFlow<NoteTranslationUiState> = mutableState.asStateFlow()

    suspend fun translate(text: String, targetLanguageTag: String) {
        if (!mutex.tryLock()) return

        try {
            mutableState.value = NoteTranslationUiState.Loading
            mutableState.value = when (val result = translator.translate(text, targetLanguageTag)) {
                is NoteTranslationResult.Success -> NoteTranslationUiState.Translated(result)
                NoteTranslationResult.AlreadyInTargetLanguage -> {
                    NoteTranslationUiState.Unavailable(NoteTranslationFailure.AlreadyInTargetLanguage)
                }

                NoteTranslationResult.LanguageNotRecognized -> {
                    NoteTranslationUiState.Unavailable(NoteTranslationFailure.LanguageNotRecognized)
                }

                NoteTranslationResult.UnsupportedLanguage -> {
                    NoteTranslationUiState.Unavailable(NoteTranslationFailure.UnsupportedLanguage)
                }

                NoteTranslationResult.ServiceUnavailable -> {
                    NoteTranslationUiState.Unavailable(NoteTranslationFailure.ServiceUnavailable)
                }

                NoteTranslationResult.Failed -> {
                    NoteTranslationUiState.Unavailable(NoteTranslationFailure.Failed)
                }
            }
        } finally {
            mutex.unlock()
        }
    }

    fun hideTranslation() {
        if (mutableState.value is NoteTranslationUiState.Translated) {
            mutableState.value = NoteTranslationUiState.Idle
        }
    }
}

sealed interface NoteTranslationUiState {
    data object Idle : NoteTranslationUiState
    data object Loading : NoteTranslationUiState
    data class Translated(val translation: NoteTranslationResult.Success) : NoteTranslationUiState
    data class Unavailable(val reason: NoteTranslationFailure) : NoteTranslationUiState
}

enum class NoteTranslationFailure(val retryable: Boolean) {
    AlreadyInTargetLanguage(retryable = false),
    LanguageNotRecognized(retryable = false),
    UnsupportedLanguage(retryable = false),
    ServiceUnavailable(retryable = true),
    Failed(retryable = true),
}
