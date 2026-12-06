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

import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_capo
import com.pandulapeter.campfire.presentation.resources.song_details_capo_short
import com.pandulapeter.campfire.presentation.resources.song_details_dock_key
import com.pandulapeter.campfire.presentation.resources.song_details_dock_key_short
import com.pandulapeter.campfire.presentation.resources.song_details_dock_open_playing
import com.pandulapeter.campfire.presentation.resources.song_details_dock_shapes_short
import com.pandulapeter.campfire.presentation.resources.song_details_dock_transposition
import com.pandulapeter.campfire.presentation.resources.song_details_key_change
import com.pandulapeter.campfire.presentation.resources.song_details_shapes_of
import com.pandulapeter.campfire.presentation.ui.components.controls.STEPPER_HEIGHT
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.ControlPillFrame
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockControlPill
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor

/**
 * The app bar's key chip: one outlined control with no fill ([DockControlPill], [ControlPillFrame.OUTLINED]: a fill made
 * it read as one of the song's section headers, which are filled pills), a rounded rectangle rather than a pill so that
 * its two lines are not cut by round ends. Small muted words name the key, before or after it as the language orders
 * them ("Key of G", "Hn. G"; [keyLabelOf]), so that a key alone still reads as the control it is (shortened where a
 * language's words are long, read in full). The key the page's chords are in is in the colour chords are written in, a
 * moved song's semitones muted and smaller after the words in parentheses ("Key of G# (+1)", which bare would read as a step
 * up from G#), and the capo wherever it is not zero on a second, smaller line ("Capo 2", shortened where a language's word
 * for it is long), so that a capo is never out of sight: over the shapes' line where the key names them, under the key's
 * otherwise. Two short lines rather than one long one, so that the chip takes as little of the title's room as it can: a
 * phone's bar holds the title, the chip, the star, and the overflow button side by side. As tall as a stepper ([STEPPER_HEIGHT]), more at a large system text size. The whole of
 * it opens the Playing sheet ([onClick]), none in read only mode, whose chip only reads and so drops its outline too,
 * fading it. A song with neither a key nor a capo that the chip still opens the sheet for reads "Key" alone, muted. Where the key names
 * the shapes fingered above a capo ([KeyChipText.namesShapes]) the words name the shapes instead ("Em shapes"), since the title's
 * subtitle then names the key that sounds and two keys for one song would leave the reader to guess which is which. A
 * new key or label crossfades, and the capo's line grows in and shrinks away. Where no key is named the chip is one line,
 * "Key" or else the capo in the key's size, crossfading with the two lines as the outline resizes between them.
 */
@Composable
internal fun KeyChip(
    modifier: Modifier = Modifier,
    text: KeyChipText,
    onClick: (() -> Unit)?,
) {
    val keyLabel = stringResource(Res.string.song_details_dock_key)
    // Kept while it shrinks away, so that it leaves naming the capo it had.
    val lastCapo = remember { LastCapo() }
    text.capo?.let { lastCapo.value = it }
    DockControlPill(
        modifier = modifier.heightIn(min = STEPPER_HEIGHT),
        shape = RoundedCornerShape(KEY_CHIP_CORNER),
        frame = if (onClick != null) ControlPillFrame.OUTLINED else ControlPillFrame.NONE,
        onClickLabel = stringResource(Res.string.song_details_dock_open_playing),
        onClick = onClick,
    ) {
        // One description for the whole pill: the clickable merges its children, and a description of the key alone
        // would hide the transposition and the capo from a screen reader, which is read in full rather than shortened.
        val capoDescription = stringResource(Res.string.song_details_capo, lastCapo.value).takeIf { text.capo != null }
        val description = listOfNotNull(
            capoDescription.takeIf { text.namesShapes },
            text.key?.let { textResource(if (text.namesShapes) Res.string.song_details_shapes_of else Res.string.song_details_key_change, it) } ?: keyLabel.takeIf { text.keyLine == KeyChipLine.LABEL_ALONE },
            text.transpositionOnChip?.let { stringResource(Res.string.song_details_dock_transposition, it) },
            capoDescription.takeUnless { text.namesShapes },
        ).joinToString(", ")
        // The box takes the pill's least height and centres the lines in it: given that height themselves, they were
        // laid out from its top.
        Box(
            modifier = Modifier
                .clearAndSetSemantics { contentDescription = description }
                .padding(horizontal = KEY_CHIP_PADDING),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = text,
                // A chip of one line ("Key", "Capo 2") and one of a key line and its capo are drawn apart, crossfading as the
                // outline resizes between them: in one column the key line came and went at once and the lone capo changed
                // its size at once, so the outline jumped.
                contentKey = { it.keyLine.isSingleLine },
                transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) },
                contentAlignment = Alignment.Center,
            ) { shown ->
                if (shown.keyLine.isSingleLine) {
                    CrossfadingText(
                        text = shown.capo?.let { stringResource(Res.string.song_details_capo_short, it) } ?: keyLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    KeyAndCapoLines(
                        text = shown,
                        capo = shown.capo ?: lastCapo.value,
                        keyLabel = keyLabel,
                    )
                }
            }
        }
    }
}

/** [KeyChip]'s two lines: the key's, and the capo's over or under it wherever it is not zero. */
@Composable
private fun KeyAndCapoLines(
    text: KeyChipText,
    capo: Int,
    keyLabel: String,
) = Column(
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    // Over shapes the capo comes first, read as the chord chart's heading ("Capo 2, Em shapes"); over a key it is the
    // key's footnote. Two slots rather than one moved, so that a change of chord names glides it across.
    CapoLine(isVisible = text.capo != null && text.namesShapes, capo = capo, isAbove = true)
    when (text.keyLine) {
        KeyChipLine.LABELLED_KEY -> KeyLine(
            // The template as it is written, its words placed around the key by the language.
            label = keyLabelOf(textResource(if (text.namesShapes) Res.string.song_details_dock_shapes_short else Res.string.song_details_dock_key_short)),
            key = text.key.orEmpty(),
            transposition = text.transpositionOnChip,
        )
        KeyChipLine.LABELLED_SEMITONES -> KeyLine(
            label = keyLabelOf(keyLabel),
            // Isolated, or a sentence read from the right would draw "+2" as "2+".
            key = text.key.orEmpty().isolatedLeftToRight(),
            transposition = null,
        )
        KeyChipLine.LABEL_ALONE, KeyChipLine.NONE -> Unit
    }
    CapoLine(isVisible = text.capo != null && !text.namesShapes, capo = capo, isAbove = false)
}

/**
 * [KeyChip]'s capo line, growing in from and shrinking towards the key line it sits [isAbove] or under. Unclipped, fading
 * as its room opens or closes, rather than cut through by its slot's edge.
 */
@Composable
private fun CapoLine(
    isVisible: Boolean,
    capo: Int,
    isAbove: Boolean,
) = AnimatedVisibility(
    visible = isVisible,
    enter = fadeIn() + expandVertically(expandFrom = if (isAbove) Alignment.Bottom else Alignment.Top, clip = false),
    exit = fadeOut() + shrinkVertically(shrinkTowards = if (isAbove) Alignment.Bottom else Alignment.Top, clip = false),
) {
    Text(
        text = stringResource(Res.string.song_details_capo_short, capo),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

/**
 * The [key] [KeyChip] names, its small muted [label]'s words before or after it as the language orders them ("Key of G",
 * "G shapes"), and a moved song's semitones ([transposition]) small after them, in parentheses. Each part crossfades on
 * its own, so that a word that stays stands still while a capo put on or taken off turns "Key of" into "shapes".
 */
@Composable
private fun KeyLine(
    label: KeyLabel,
    key: String,
    transposition: String?,
) = Row(
    // The words are centred on the key rather than set on its baseline: on one baseline the small label sat low, reading
    // as a subscript of the key rather than as its caption.
    verticalAlignment = Alignment.CenterVertically,
) {
    val labelStyle = MaterialTheme.typography.labelSmall
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    CrossfadingText(text = label.before, style = labelStyle, color = labelColor, end = if (label.isBeforeSpaced) KEY_LABEL_GAP else 0.dp)
    CrossfadingText(text = key, style = MaterialTheme.typography.labelLarge, color = LocalSecondAccentColor.current)
    CrossfadingText(text = label.after, style = labelStyle, color = labelColor, start = if (label.isAfterSpaced) KEY_LABEL_GAP else 0.dp)
    // Isolated, or a sentence read from the right would draw "(+2)" as "(2+)".
    CrossfadingText(text = transposition?.let { "($it)".isolatedLeftToRight() }.orEmpty(), style = labelStyle, color = labelColor, start = TRANSPOSITION_GAP)
}

/**
 * One part of [KeyLine]: [text] crossfading into its next value and growing or shrinking to it, nothing where it is
 * empty, its gap from its neighbours ([start], [end]) going with it.
 */
@Composable
private fun CrossfadingText(
    text: String,
    style: TextStyle,
    color: Color,
    start: Dp = 0.dp,
    end: Dp = 0.dp,
) = AnimatedContent(
    targetState = text,
    // Unclipped, or a wider value would be cut at the old one's edges while its room grows to it.
    transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) },
    contentAlignment = Alignment.Center,
) { shownText ->
    if (shownText.isNotEmpty()) {
        Text(
            modifier = Modifier.padding(start = start, end = end),
            text = shownText,
            style = nameStyle(shownText, style),
            color = color,
            maxLines = 1,
        )
    }
}

/** The capo [KeyChip] last named. Not a state: it is written and read in the same composition. */
private class LastCapo(var value: Int = 0)

private val KEY_CHIP_PADDING = 8.dp
private val KEY_LABEL_GAP = 3.dp
private val TRANSPOSITION_GAP = 2.dp

/** Moderate corners: a pill's round ends would cut into the capo's line. */
private val KEY_CHIP_CORNER = 12.dp
