package net.primal.android.notes.translation

import android.content.Context
import android.os.Build
import android.os.CancellationSignal
import android.view.textclassifier.TextClassificationManager
import android.view.textclassifier.TextLanguage
import android.view.translation.TranslationCapability
import android.view.translation.TranslationContext
import android.view.translation.TranslationManager
import android.view.translation.TranslationRequest
import android.view.translation.TranslationRequestValue
import android.view.translation.TranslationResponse
import android.view.translation.TranslationResponseValue
import android.view.translation.TranslationSpec
import android.view.translation.Translator
import androidx.annotation.RequiresApi
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

@Singleton
internal class AospNoteTranslator @Inject constructor(
    @ApplicationContext private val context: Context,
) : BaseNoteTranslator(provider = NoteTranslationProvider.System) {

    override val isSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            context.getSystemService(TranslationManager::class.java) != null

    override suspend fun detectSourceLanguage(text: String): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return detectLanguageOnDevice(text)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun detectLanguageOnDevice(text: String): String? = withContext(Dispatchers.Default) {
        val classifier = context.getSystemService(TextClassificationManager::class.java)?.textClassifier
            ?: return@withContext null
        val result = classifier.detectLanguage(TextLanguage.Request.Builder(text).build())
        if (result.localeHypothesisCount == 0) null else result.getLocale(0).toLanguageTag()
    }

    override suspend fun performTranslation(
        text: String,
        sourceLanguageTag: String,
        targetLanguageTag: String,
    ): PlatformTranslationResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return PlatformTranslationResult.Unavailable
        }
        return translateOnDevice(
            text = text,
            sourceLanguageTag = sourceLanguageTag,
            targetLanguageTag = targetLanguageTag,
        )
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private suspend fun translateOnDevice(
        text: String,
        sourceLanguageTag: String,
        targetLanguageTag: String,
    ): PlatformTranslationResult {
        val manager = context.getSystemService(TranslationManager::class.java)
            ?: return PlatformTranslationResult.Unavailable
        val capability = withContext(Dispatchers.Default) {
            manager.getOnDeviceTranslationCapabilities(
                TranslationSpec.DATA_FORMAT_TEXT,
                TranslationSpec.DATA_FORMAT_TEXT,
            ).firstOrNull { candidate ->
                candidate.state == TranslationCapability.STATE_ON_DEVICE &&
                    candidate.sourceSpec.locale.language == sourceLanguageTag &&
                    candidate.targetSpec.locale.language == targetLanguageTag
            }
        } ?: return PlatformTranslationResult.UnsupportedLanguage

        val translationContext = TranslationContext.Builder(
            capability.sourceSpec,
            capability.targetSpec,
        ).setTranslationFlags(TranslationContext.FLAG_LOW_LATENCY)
            .build()
        val translator = suspendCancellableCoroutine<Translator?> { continuation ->
            manager.createOnDeviceTranslator(
                translationContext,
                context.mainExecutor,
            ) { createdTranslator ->
                continuation.resume(createdTranslator) { _, rejectedTranslator, _ ->
                    rejectedTranslator?.destroy()
                }
            }
        } ?: return PlatformTranslationResult.Unavailable

        return try {
            val request = TranslationRequest.Builder()
                .setTranslationRequestValues(listOf(TranslationRequestValue.forText(text)))
                .build()
            val cancellationSignal = CancellationSignal()
            val response = suspendCancellableCoroutine<TranslationResponse> { continuation ->
                continuation.invokeOnCancellation { cancellationSignal.cancel() }
                translator.translate(
                    request,
                    cancellationSignal,
                    context.mainExecutor,
                ) { translated ->
                    continuation.resume(translated) { _, _, _ -> }
                }
            }
            val translatedValue = response.translationResponseValues[0]
                ?: return PlatformTranslationResult.Unavailable
            if (translatedValue.statusCode != TranslationResponseValue.STATUS_SUCCESS) {
                PlatformTranslationResult.Unavailable
            } else {
                translatedValue.text?.toString()
                    ?.let(PlatformTranslationResult::Success)
                    ?: PlatformTranslationResult.Unavailable
            }
        } finally {
            translator.destroy()
        }
    }
}
