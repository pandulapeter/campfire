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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.syntax.ChordProMarkup
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_note_edit
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentLabel
import com.pandulapeter.campfire.presentation.ui.players.instrumentWrittenFor
import com.pandulapeter.campfire.presentation.ui.songView.SongComment
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection

/**
 * A comment among a part's lines on the Visual pane ([comment]), drawn where it stands as the song view draws its style
 * (plain, italic, or boxed), its markup as formatting; a press opens its sheet ([onClick]) to change its words or take
 * it out. One written for an instrument's players (`{comment-guitar: …}`) is named for it above its words, since the
 * pane shows every reader's comments; a negated or unknown selector names nothing. The words are laid out in the song's
 * direction ([isSongRightToLeft]), the instrument's name in the interface's.
 */
@Composable
internal fun VisualComment(
    modifier: Modifier = Modifier,
    comment: SongBlockContent.Comment,
    isSongRightToLeft: Boolean,
    notation: ChordNotation,
    onClick: () -> Unit,
) = Column(
    modifier = modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.visual_note_edit), onClick = onClick)
        .padding(vertical = 8.dp),
) {
    instrumentWrittenFor(comment.selector)?.let { instrument ->
        Text(
            text = instrumentLabel(instrument),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val shown = remember(comment.text, comment.style) {
        val stripped = ChordProMarkup.strip(comment.text)
        RenderSection.Comment(text = stripped.text, style = comment.style, formatting = stripped.formatting)
    }
    CompositionLocalProvider(LocalLayoutDirection provides if (isSongRightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Box(modifier = Modifier.fillMaxWidth()) {
            SongComment(comment = shown, notation = notation, fontScale = 1f)
        }
    }
}
