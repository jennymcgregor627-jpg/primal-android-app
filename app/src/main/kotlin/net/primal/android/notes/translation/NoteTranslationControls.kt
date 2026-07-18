package net.primal.android.notes.translation

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlinx.coroutines.launch
import net.primal.android.R
import net.primal.android.core.activity.LocalContentDisplaySettings
import net.primal.android.theme.AppTheme

@Composable
fun NoteTranslationControls(
    sourceText: String,
    modifier: Modifier = Modifier,
    contentColor: Color = AppTheme.colorScheme.onSurface,
    actionColor: Color = AppTheme.colorScheme.secondary,
) {
    val translator = LocalNoteTranslator.current
    if (!translator.isSupported || !sourceText.isEligibleForTranslation()) return
    val configuration = LocalConfiguration.current
    val targetLanguageTag = remember(configuration) { Locale.getDefault().toLanguageTag() }
    val controller = remember(sourceText, targetLanguageTag, translator) {
        NoteTranslationController(translator)
    }
    val state by controller.state.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    val actionText = state.actionText(provider = translator.provider)
    val actionEnabled = state.isActionEnabled()

    val displaySettings = LocalContentDisplaySettings.current

    Column(modifier = modifier.padding(top = 2.dp, bottom = 4.dp)) {
        Text(
            modifier = Modifier.clickable(enabled = actionEnabled) {
                when (state) {
                    is NoteTranslationUiState.Translated -> controller.hideTranslation()
                    else -> coroutineScope.launch {
                        controller.translate(
                            text = sourceText,
                            targetLanguageTag = targetLanguageTag,
                        )
                    }
                }
            },
            text = actionText,
            style = AppTheme.typography.bodySmall,
            color = if (actionEnabled) actionColor else AppTheme.extraColorScheme.onSurfaceVariantAlt2,
        )

        val translatedState = state as? NoteTranslationUiState.Translated
        if (translatedState != null) {
            Text(
                modifier = Modifier.padding(top = 4.dp),
                text = translatedState.translation.translatedText,
                style = AppTheme.typography.bodyMedium.copy(
                    color = contentColor,
                    fontSize = displaySettings.contentAppearance.noteBodyFontSize,
                    lineHeight = displaySettings.contentAppearance.noteBodyLineHeight,
                ),
            )
            if (translator.provider == NoteTranslationProvider.Google) {
                GoogleTranslationAttribution(modifier = Modifier.padding(top = 2.dp))
            } else {
                Text(
                    modifier = Modifier.padding(top = 2.dp),
                    text = stringResource(id = R.string.feed_note_translated_on_device),
                    style = AppTheme.typography.bodySmall,
                    color = AppTheme.extraColorScheme.onSurfaceVariantAlt2,
                )
            }
        }
    }
}

@Composable
private fun NoteTranslationUiState.actionText(provider: NoteTranslationProvider): String {
    return when (this) {
        NoteTranslationUiState.Idle -> {
            if (provider == NoteTranslationProvider.Google) {
                stringResource(id = R.string.feed_note_translate_with_google)
            } else {
                stringResource(id = R.string.feed_note_translate)
            }
        }

        NoteTranslationUiState.Loading -> stringResource(id = R.string.feed_note_translation_loading)
        is NoteTranslationUiState.Translated -> stringResource(id = R.string.feed_note_translation_hide)
        is NoteTranslationUiState.Unavailable -> reason.asString()
    }
}

private fun NoteTranslationUiState.isActionEnabled(): Boolean {
    return when (this) {
        NoteTranslationUiState.Loading -> false
        is NoteTranslationUiState.Unavailable -> reason.retryable
        else -> true
    }
}

@Composable
private fun GoogleTranslationAttribution(modifier: Modifier = Modifier) {
    val attributionDescription = stringResource(id = R.string.feed_note_powered_by_google_translate)
    var showDisclaimer by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    Box(
        modifier = modifier
            .size(width = 176.dp, height = 16.dp)
            .clickable { showDisclaimer = true }
            .semantics {
                contentDescription = attributionDescription
            },
    ) {
        Image(
            modifier = Modifier.fillMaxSize(),
            painter = painterResource(id = R.drawable.google_translate_attribution),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
        )
        Text(
            modifier = Modifier.align(Alignment.CenterStart),
            text = stringResource(id = R.string.feed_note_powered_by),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = AppTheme.colorScheme.onSurface.copy(alpha = 0.54f),
        )
    }

    if (showDisclaimer) {
        AlertDialog(
            onDismissRequest = { showDisclaimer = false },
            title = {
                Text(text = stringResource(id = R.string.feed_note_google_translate))
            },
            text = {
                Text(text = stringResource(id = R.string.feed_note_google_translation_disclaimer))
            },
            confirmButton = {
                TextButton(onClick = { showDisclaimer = false }) {
                    Text(text = stringResource(id = R.string.feed_note_translation_close))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        uriHandler.openUri(GOOGLE_TRANSLATE_URL)
                    },
                ) {
                    Text(text = stringResource(id = R.string.feed_note_open_google_translate))
                }
            },
        )
    }
}

@Composable
private fun NoteTranslationFailure.asString(): String {
    return when (this) {
        NoteTranslationFailure.AlreadyInTargetLanguage -> {
            stringResource(id = R.string.feed_note_translation_already_preferred)
        }

        NoteTranslationFailure.LanguageNotRecognized -> {
            stringResource(id = R.string.feed_note_translation_language_unknown)
        }

        NoteTranslationFailure.UnsupportedLanguage -> {
            stringResource(id = R.string.feed_note_translation_language_unsupported)
        }

        NoteTranslationFailure.ServiceUnavailable -> {
            stringResource(id = R.string.feed_note_translation_service_unavailable)
        }

        NoteTranslationFailure.Failed -> stringResource(id = R.string.feed_note_translation_failed)
    }
}

private fun String.isEligibleForTranslation() = length >= MIN_TRANSLATABLE_LENGTH && any { it.isLetter() }

private const val MIN_TRANSLATABLE_LENGTH = 12
private const val GOOGLE_TRANSLATE_URL = "https://translate.google.com"
