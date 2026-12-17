/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.presentation.resources.visual_type_the_words
import com.pandulapeter.campfire.presentation.ui.songView.SongLineWithChords
import org.jetbrains.compose.resources.painterResource

/**
 * The row of a part of the Visual pane with no line yet (a new song's verse, a section added, one emptied): "Type the
 * words", drawn where its first line will stand and as tall, in the muted colour of a hint rather than as words of the
 * song, a press starting a pending line there ([onStart]), and Add beside it ([AddMenu], [onAdded]), so that a note, a
 * picture (after [pictureAfter], its start line), a tab, a tune, or bars can open a part as well as words.
 */
@Composable
internal fun EmptyPartLine(
    styles: VisualLineStyles,
    metadata: ChordProMetadata,
    pictureAfter: () -> Int,
    onStart: () -> Unit,
    onAdded: (PartAddition) -> Unit,
) = Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    val text = stringResource(Res.string.visual_type_the_words)
    val line = remember(text) { ChordProLine.Lyrics(text = text, chords = emptyList()) }
    Box(modifier = Modifier.weight(1f).clickable(role = Role.Button, onClick = onStart)) {
        // The song view draws words in the theme's onSurface; a hint is drawn by the same layout, so the pending line that
        // takes its place stands exactly where it stood, only in the hint's colour.
        val colorScheme = MaterialTheme.colorScheme
        MaterialTheme(colorScheme = colorScheme.copy(onSurface = colorScheme.onSurfaceVariant)) {
            SongLineWithChords(
                line = line,
                lyricsStyle = styles.lyrics,
                textMeasurements = styles.measurements,
                emptyChordRowHeight = styles.chordRowHeight,
            )
        }
    }
    AddMenu(metadata = metadata, pictureAfter = pictureAfter, onAdded = onAdded) { open ->
        TextButton(onClick = open) {
            Icon(modifier = Modifier.size(18.dp), painter = painterResource(Res.drawable.ic_add), contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(Res.string.visual_add))
        }
    }
}
