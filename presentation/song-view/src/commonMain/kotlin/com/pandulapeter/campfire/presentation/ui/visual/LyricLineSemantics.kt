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

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.chordpro.language.isStrongRtl
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_attachment_remove
import com.pandulapeter.campfire.presentation.resources.visual_add_chord
import com.pandulapeter.campfire.presentation.resources.visual_chord_change
import com.pandulapeter.campfire.presentation.resources.visual_chord_move_left
import com.pandulapeter.campfire.presentation.resources.visual_chord_move_right
import com.pandulapeter.campfire.presentation.resources.visual_edit_words

/**
 * What a screen reader is offered on a lyric line of the Visual pane, which a finger edits by where it lands: the line
 * read as one (its chords where they fall), its press typing into its words ([onEditWords], where they can be), Add
 * chord at its start, for each chord row's mark Change, and for each chord or annotation ([lyrics] as written, [shown] in
 * the reader's notation) Change, Remove, and Move left and right by a word (`ChordProLyricChords.wordStepOf`), left and right as the line is drawn: in the direction
 * of the run of words holding the chord ([isRunRightToLeftAt]), decided here from the text, since the drawing is not laid
 * out yet when a line is first composed.
 */
@Composable
internal fun Modifier.lyricLineSemantics(
    lyrics: ChordProLine.Lyrics,
    shown: ChordProLine.Lyrics,
    line: Int,
    isLineRightToLeft: Boolean,
    onEditWords: (() -> Unit)?,
    onChordClicked: (LyricChordPlace) -> Unit,
    onChordMoved: (bracket: Int, position: Int) -> Unit,
    onChordRemoved: (bracket: Int) -> Unit,
): Modifier {
    val editWords = stringResource(Res.string.visual_edit_words)
    val actions = buildList {
        add(CustomAccessibilityAction(stringResource(Res.string.visual_add_chord)) { onChordClicked(LyricChordPlace(line, null, 0, null)).let { true } })
        val brackets = ChordProLyricChords.bracketsOf(lyrics)
        lyrics.chords.forEachIndexed { index, chord ->
            val name = shown.chords[index].name
            val change = CustomAccessibilityAction(textResource(Res.string.visual_chord_change, name)) { onChordClicked(lyricChordPlaceOf(line, lyrics, index)).let { true } }
            if (chord.isMark) add(change)
            val bracket = brackets[index] ?: return@forEachIndexed
            add(change)
            add(CustomAccessibilityAction(textResource(Res.string.song_details_attachment_remove, name)) { onChordRemoved(bracket).let { true } })
            val isRightToLeft = isRunRightToLeftAt(lyrics.text, chord.position, isLineRightToLeft)
            for (isForward in listOf(false, true)) {
                val step = ChordProLyricChords.wordStepOf(lyrics, chord.position, isForward) ?: continue
                val label = if (isForward != isRightToLeft) Res.string.visual_chord_move_right else Res.string.visual_chord_move_left
                add(CustomAccessibilityAction(textResource(label, name)) { onChordMoved(bracket, step).let { true } })
            }
        }
    }
    return semantics(mergeDescendants = true) {
        if (onEditWords != null) onClick(label = editWords) { onEditWords().let { true } }
        customActions = actions
    }
}

/**
 * Whether the run of words holding [position] of [text] reads from the right, as the bidirectional algorithm lays it out:
 * a character there that is strong decides (a right-to-left letter, or any other letter), and a neutral one (a space, a
 * digit, a mark, the line's end) takes the line's own direction ([isLineRightToLeft]).
 */
internal fun isRunRightToLeftAt(text: String, position: Int, isLineRightToLeft: Boolean): Boolean {
    val char = text.getOrNull(position) ?: return isLineRightToLeft
    val low = text.getOrNull(position + 1)
    val codePoint = if (char.isHighSurrogate() && low != null && low.isLowSurrogate()) 0x10000 + (char.code - 0xD800 shl 10) + (low.code - 0xDC00) else char.code
    return when {
        isStrongRtl(codePoint) -> true
        char.isLetter() -> false
        else -> isLineRightToLeft
    }
}
