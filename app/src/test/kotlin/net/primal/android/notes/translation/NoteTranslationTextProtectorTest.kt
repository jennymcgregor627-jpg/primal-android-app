package net.primal.android.notes.translation

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.Test

class NoteTranslationTextProtectorTest {

    @Test
    fun `protect and restore preserves nostr entities and punctuation`() {
        val original = "Read https://primal.net/p/note1abc, then follow nostr:npub1xyz and #Bitcoin."

        val protected = NoteTranslationTextProtector.protect(original)

        protected.text shouldNotContain "https://primal.net/p/note1abc"
        protected.text shouldNotContain "nostr:npub1xyz"
        protected.text shouldNotContain "#Bitcoin"
        protected.restore(protected.text) shouldBe original
    }

    @Test
    fun `language detection text excludes protected entities`() {
        val protected = NoteTranslationTextProtector.protect(
            "Hola https://example.com @satoshi #bitcoin nostr:note1abc",
        )

        protected.languageDetectionText shouldContain "Hola"
        protected.languageDetectionText shouldNotContain "example.com"
        protected.languageDetectionText shouldNotContain "@satoshi"
        protected.languageDetectionText shouldNotContain "#bitcoin"
        protected.languageDetectionText shouldNotContain "note1abc"
    }

    @Test
    fun `restore fails closed when translator drops a placeholder`() {
        val protected = NoteTranslationTextProtector.protect("Hello https://example.com from Nostr")

        protected.restore("Hola desde Nostr").shouldBeNull()
    }

    @Test
    fun `protect avoids placeholders already present in note text`() {
        val original = "Private-use glyph \uE000 and https://example.com stay intact"

        val protected = NoteTranslationTextProtector.protect(original)

        protected.restore(protected.text) shouldBe original
    }
}
