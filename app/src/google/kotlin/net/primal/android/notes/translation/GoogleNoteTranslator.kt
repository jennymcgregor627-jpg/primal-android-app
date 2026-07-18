package net.primal.android.notes.translation

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.tasks.await

@Singleton
internal class GoogleNoteTranslator @Inject constructor() :
    BaseNoteTranslator(provider = NoteTranslationProvider.Google) {

    override suspend fun detectSourceLanguage(text: String): String? {
        val identifier = LanguageIdentification.getClient()
        return try {
            identifier.identifyLanguage(text).await().takeUnless { it == UNDETERMINED_LANGUAGE }
        } finally {
            identifier.close()
        }
    }

    override suspend fun performTranslation(
        text: String,
        sourceLanguageTag: String,
        targetLanguageTag: String,
    ): PlatformTranslationResult {
        val sourceLanguage = TranslateLanguage.fromLanguageTag(sourceLanguageTag)
            ?: return PlatformTranslationResult.UnsupportedLanguage
        val targetLanguage = TranslateLanguage.fromLanguageTag(targetLanguageTag)
            ?: return PlatformTranslationResult.UnsupportedLanguage
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(sourceLanguage)
            .setTargetLanguage(targetLanguage)
            .build()
        val translator = Translation.getClient(options)

        return try {
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            PlatformTranslationResult.Success(translator.translate(text).await())
        } finally {
            translator.close()
        }
    }

    companion object {
        private const val UNDETERMINED_LANGUAGE = "und"
    }
}
