package net.primal.android.notes.translation

import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeTypeOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NoteTranslationControllerTest {

    @Test
    fun `controller exposes loading success and hide transitions`() = runTest {
        val releaseTranslation = CompletableDeferred<Unit>()
        val translator = FakeTranslator(releaseTranslation)
        val controller = NoteTranslationController(translator)

        val translationJob = launch {
            controller.translate(
                text = "Hola desde la comunidad Nostr",
                targetLanguageTag = "en",
            )
        }
        runCurrent()
        controller.state.value shouldBe NoteTranslationUiState.Loading

        releaseTranslation.complete(Unit)
        translationJob.join()
        controller.state.value.shouldBeTypeOf<NoteTranslationUiState.Translated>()

        controller.hideTranslation()
        controller.state.value shouldBe NoteTranslationUiState.Idle
    }

    @Test
    fun `controller maps unavailable result to retryable state`() = runTest {
        val controller = NoteTranslationController(
            translator = object : NoteTranslator {
                override val provider = NoteTranslationProvider.System

                override suspend fun translate(text: String, targetLanguageTag: String) =
                    NoteTranslationResult.ServiceUnavailable
            },
        )

        controller.translate(
            text = "Hola desde la comunidad Nostr",
            targetLanguageTag = "en",
        )

        val state = controller.state.value.shouldBeTypeOf<NoteTranslationUiState.Unavailable>()
        state.reason shouldBe NoteTranslationFailure.ServiceUnavailable
        state.reason.retryable shouldBe true
    }

    private class FakeTranslator(
        private val releaseTranslation: CompletableDeferred<Unit>,
    ) : NoteTranslator {
        override val provider = NoteTranslationProvider.System

        override suspend fun translate(text: String, targetLanguageTag: String): NoteTranslationResult {
            releaseTranslation.await()
            return NoteTranslationResult.Success(
                translatedText = "Hello from the Nostr community",
                sourceLanguageTag = "es",
                targetLanguageTag = "en",
            )
        }
    }
}
