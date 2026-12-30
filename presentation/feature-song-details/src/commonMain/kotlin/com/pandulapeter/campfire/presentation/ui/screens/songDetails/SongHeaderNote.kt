/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.presentation.localization.listSeparator
import com.pandulapeter.campfire.presentation.ui.components.controls.key.appBarKeyDensity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_dot
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor
import org.jetbrains.compose.resources.painterResource

/**
 * What the app bar says about how the song on screen is played, after the artist and separated from it by the dot a song
 * card uses: the key it sounds in, in the accent color that color is kept for. Crossfaded where it stands and the line closing up around it, since the key changes under the reader
 * — a transposition or a capo stepped in the dock under the song, a preference synced in from another device — and
 * since the chords switched off take it away altogether.
 *
 * A 16dp dot rather than the cards' 24dp one: the two lines of the title are exactly as tall as the cover beside them,
 * and a 24dp box on the lower one grows the bar and with it the room the lyrics are laid out in.
 *
 * @param text Null leaves the place empty, which is what a song that names no key gets.
 * @param description What it is read out as, since a key alone is two letters that say nothing: a text, as in `readAs`, since the
 *   title it is part of is one button.
 * @param leftOutName The artist where there was no room to draw it ([NameBeforeNote]), read out before the key instead.
 */
@Composable
internal fun SongHeaderNote(
    text: String?,
    description: String?,
    leftOutName: () -> String?,
) = AnimatedContent(
    targetState = text,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
) { currentText ->
    if (currentText != null) {
        val separator = listSeparator()
        CompositionLocalProvider(LocalDensity provides appBarKeyDensity()) {
            Text(
                modifier = if (description == null) Modifier else Modifier.semantics { this.text = AnnotatedString(listOfNotNull(leftOutName(), description).joinToString(separator)) },
                text = currentText,
                style = MaterialTheme.typography.labelMedium,
                color = LocalSecondAccentColor.current,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The dot that separates the key from the artist, coming and going with the [SongHeaderNote] after it. */
@Composable
internal fun SongHeaderNoteDot(isVisible: Boolean) = AnimatedContent(
    targetState = isVisible,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
) { isShown ->
    if (isShown) {
        Icon(
            modifier = Modifier.size(APP_BAR_NOTE_DOT_SIZE),
            painter = painterResource(Res.drawable.ic_dot),
            contentDescription = null,
        )
    }
}

private val APP_BAR_NOTE_DOT_SIZE = 16.dp
