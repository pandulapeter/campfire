/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.convert.ChordSheetHtml
import kotlin.coroutines.cancellation.CancellationException
import org.jetbrains.compose.resources.StringResource

/** What the clipboard held when it was asked for text. */
sealed interface ClipboardText {

    /** The text, never blank. */
    data class Text(val value: String) : ClipboardText

    /** Nothing, or nothing that is text: an image, a file, or on Android a clip that is only an address of content. */
    data object None : ClipboardText

    /**
     * The platform held text and would not hand it over - iOS's Allow Paste answered no, a browser's permission or Paste
     * callout refused - and [message] says what the user can do about it there.
     */
    data class Refused(val message: StringResource) : ClipboardText
}

/** Reads the clipboard once, when asked: never on its own, since on iOS and the web reading it can ask the user first. */
fun interface ClipboardTextReader {
    suspend fun read(): ClipboardText
}

/**
 * The platform's clipboard as a [ClipboardTextReader]. Compose's own `Clipboard` hands over a `ClipEntry` that every
 * platform reads differently, and on the web swallows a refusal into an empty clipboard, so each platform reads it its own
 * way here.
 */
@Composable
expect fun rememberClipboardTextReader(): ClipboardTextReader

/** What any reader's answer is for the [text] and the [html] the platform handed over, either of which may be nothing. */
internal fun clipboardTextOf(text: String?, html: String? = null) =
    pastedText(text, html)?.takeIf { it.isNotBlank() }?.let(ClipboardText::Text) ?: ClipboardText.None

/**
 * The text a paste or a drop makes a song of: the chord sheet in the [html] beside the plain [text] where the HTML draws
 * chords the text lost (a page that draws its chord names with CSS, [ChordSheetHtml]), else the text, unchanged, as it is
 * where the HTML could not be read: any page's HTML may come here, and the text beside it is still the song.
 */
fun pastedText(text: String?, html: String?): String? = pastedText(text, html, ChordSheetHtml::chordSheetText)

/** [pastedText], the HTML read by [chordSheetOf]. */
internal fun pastedText(text: String?, html: String?, chordSheetOf: (html: String) -> String?): String? = try {
    html?.let(chordSheetOf)
} catch (exception: CancellationException) {
    throw exception
} catch (exception: Exception) {
    println("Pasted HTML could not be read: ${exception::class.simpleName}")
    null
} ?: text
