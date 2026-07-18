package net.primal.android.notes.translation

internal object NoteTranslationTextProtector {

    fun protect(text: String): ProtectedNoteText {
        val matches = protectedEntityRegex.findAll(text).toList()
        if (matches.isEmpty()) {
            return ProtectedNoteText(
                text = text,
                languageDetectionText = text,
                replacements = emptyMap(),
            )
        }

        val protectedText = StringBuilder(text.length)
        val languageDetectionText = StringBuilder(text.length)
        val replacements = linkedMapOf<String, String>()
        val placeholders = availablePrivateUsePlaceholders(text).iterator()
        var cursor = 0

        matches.forEach { match ->
            protectedText.append(text, cursor, match.range.first)
            languageDetectionText.append(text, cursor, match.range.first)

            val entity = match.value.trimEnd { it in TRAILING_PUNCTUATION }
            val suffix = match.value.drop(entity.length)
            check(placeholders.hasNext()) { "Note contains too many protected entities." }
            val placeholder = placeholders.next()

            replacements[placeholder] = entity
            protectedText.append(placeholder).append(suffix)
            languageDetectionText.append(' ').append(suffix)
            cursor = match.range.last + 1
        }

        protectedText.append(text, cursor, text.length)
        languageDetectionText.append(text, cursor, text.length)

        return ProtectedNoteText(
            text = protectedText.toString(),
            languageDetectionText = languageDetectionText.toString(),
            replacements = replacements,
        )
    }

    private fun availablePrivateUsePlaceholders(text: String): Sequence<String> {
        val occupiedCodePoints = mutableSetOf<Int>()
        text.codePoints().forEach { occupiedCodePoints += it }

        return sequence {
            PRIVATE_USE_RANGES.forEach { range ->
                range.forEach { codePoint ->
                    if (codePoint !in occupiedCodePoints) {
                        yield(String(Character.toChars(codePoint)))
                    }
                }
            }
        }
    }

    private val PRIVATE_USE_RANGES = listOf(
        0xE000..0xF8FF,
        0xF0000..0xFFFFD,
        0x100000..0x10FFFD,
    )

    private val TRAILING_PUNCTUATION = charArrayOf('.', ',', ';', ':', '!', '?', ')', ']', '}')

    private val protectedEntityRegex = Regex(
        pattern = """(?i)(?:https?|wss?)://\S+|nostr:\S+|""" +
            """\b(?:lnbc|lntb|lnurl|bitcoin:|bc1|tb1|npub1|nprofile1|note1|nevent1|naddr1)""" +
            """[a-zA-Z0-9:?&=._/%+-]*|(?<![\p{L}\p{N}_])[#@][\p{L}\p{N}_.-]+""",
    )
}

internal data class ProtectedNoteText(
    val text: String,
    val languageDetectionText: String,
    private val replacements: Map<String, String>,
) {
    fun restore(translatedText: String): String? {
        var restored = translatedText
        replacements.forEach { (placeholder, original) ->
            if (placeholder !in restored) return null
            restored = restored.replace(placeholder, original)
        }
        return restored
    }
}
