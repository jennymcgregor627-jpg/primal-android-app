package net.primal.android.notes.translation

import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeTypeOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class BaseNoteTranslatorTest {

    @Test
    fun `translation restores protected entities and caches result`() = runTest {
        val translator = FakeBaseTranslator()
        val text = "Hello https://primal.net and #Nostr community"

        val first = translator.translate(text = text, targetLanguageTag = "es")
        val second = translator.translate(text = text, targetLanguageTag = "es")

        val success = first.shouldBeTypeOf<NoteTranslationResult.Success>()
        success.translatedText shouldBe "Hola https://primal.net and #Nostr community"
        second shouldBe first
        translator.translationCalls shouldBe 1
    }

    @Test
    fun `same source and target language skips translation`() = runTest {
        val translator = FakeBaseTranslator()

        val result = translator.translate(
            text = "Hello from the Nostr community",
            targetLanguageTag = "en-US",
        )

        result shouldBe NoteTranslationResult.AlreadyInTargetLanguage
        translator.translationCalls shouldBe 0
    }

    private class FakeBaseTranslator :
        BaseNoteTranslator(provider = NoteTranslationProvider.System) {

        var translationCalls = 0

        override suspend fun detectSourceLanguage(text: String) = "en"

        override suspend fun performTranslation(
            text: String,
            sourceLanguageTag: String,
            targetLanguageTag: String,
        ): PlatformTranslationResult {
            translationCalls += 1
            return PlatformTranslationResult.Success(text.replace("Hello", "Hola"))
        }
    }
}
