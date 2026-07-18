package net.primal.android.notes.translation

import java.util.Locale
import kotlinx.coroutines.CancellationException

internal abstract class BaseNoteTranslator(
    final override val provider: NoteTranslationProvider,
) : NoteTranslator {

    private val cache = object : LinkedHashMap<String, NoteTranslationResult.Success>(
        CACHE_SIZE,
        CACHE_LOAD_FACTOR,
        true,
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, NoteTranslationResult.Success>?,
        ) = size > CACHE_SIZE
    }

    final override suspend fun translate(
        text: String,
        targetLanguageTag: String,
    ): NoteTranslationResult = try {
        when {
            !text.isTranslatable() -> NoteTranslationResult.LanguageNotRecognized
            !isSupported -> NoteTranslationResult.ServiceUnavailable
            else -> translateSupportedText(text = text, targetLanguageTag = targetLanguageTag)
        }
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        NoteTranslationResult.Failed
    }

    private suspend fun translateSupportedText(
        text: String,
        targetLanguageTag: String,
    ): NoteTranslationResult {
        val protectedText = NoteTranslationTextProtector.protect(text)
        val sourceLanguageTag = detectSourceLanguage(protectedText.languageDetectionText)
            ?.normalizedLanguage()
        val targetLanguage = targetLanguageTag.normalizedLanguage()

        return when {
            sourceLanguageTag == null -> NoteTranslationResult.LanguageNotRecognized
            targetLanguage == null -> NoteTranslationResult.UnsupportedLanguage
            sourceLanguageTag == targetLanguage -> NoteTranslationResult.AlreadyInTargetLanguage
            else -> translateIntoTargetLanguage(
                originalText = text,
                protectedText = protectedText,
                sourceLanguageTag = sourceLanguageTag,
                targetLanguageTag = targetLanguage,
            )
        }
    }

    private suspend fun translateIntoTargetLanguage(
        originalText: String,
        protectedText: ProtectedNoteText,
        sourceLanguageTag: String,
        targetLanguageTag: String,
    ): NoteTranslationResult {
        val cacheKey = "$sourceLanguageTag\n$targetLanguageTag\n$originalText"
        val cachedResult = synchronized(cache) { cache[cacheKey] }

        return cachedResult ?: when (
            val platformResult = performTranslation(
                text = protectedText.text,
                sourceLanguageTag = sourceLanguageTag,
                targetLanguageTag = targetLanguageTag,
            )
        ) {
            is PlatformTranslationResult.Success -> {
                val restored = protectedText.restore(platformResult.text)
                if (restored == null) {
                    NoteTranslationResult.Failed
                } else {
                    NoteTranslationResult.Success(
                        translatedText = restored,
                        sourceLanguageTag = sourceLanguageTag,
                        targetLanguageTag = targetLanguageTag,
                    ).also { result ->
                        synchronized(cache) { cache[cacheKey] = result }
                    }
                }
            }

            PlatformTranslationResult.UnsupportedLanguage -> NoteTranslationResult.UnsupportedLanguage
            PlatformTranslationResult.Unavailable -> NoteTranslationResult.ServiceUnavailable
        }
    }

    protected abstract suspend fun detectSourceLanguage(text: String): String?

    protected abstract suspend fun performTranslation(
        text: String,
        sourceLanguageTag: String,
        targetLanguageTag: String,
    ): PlatformTranslationResult

    private fun String.normalizedLanguage(): String? {
        return Locale.forLanguageTag(this).language
            .lowercase(Locale.US)
            .takeIf { it.isNotBlank() && it != UNDETERMINED_LANGUAGE }
    }

    private fun String.isTranslatable() = length >= MIN_TRANSLATABLE_LENGTH && any { it.isLetter() }

    companion object {
        private const val CACHE_SIZE = 50
        private const val CACHE_LOAD_FACTOR = 0.75f
        private const val MIN_TRANSLATABLE_LENGTH = 12
        private const val UNDETERMINED_LANGUAGE = "und"
    }
}

internal sealed interface PlatformTranslationResult {
    data class Success(val text: String) : PlatformTranslationResult
    data object UnsupportedLanguage : PlatformTranslationResult
    data object Unavailable : PlatformTranslationResult
}
