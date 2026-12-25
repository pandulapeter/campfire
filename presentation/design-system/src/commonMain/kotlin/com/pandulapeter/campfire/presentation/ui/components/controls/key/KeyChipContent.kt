/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.controls.key

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.localization.listSeparator
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_capo
import com.pandulapeter.campfire.presentation.resources.song_details_capo_short
import com.pandulapeter.campfire.presentation.resources.song_details_dock_key
import com.pandulapeter.campfire.presentation.resources.song_details_dock_key_short
import com.pandulapeter.campfire.presentation.resources.song_details_dock_shapes_short
import com.pandulapeter.campfire.presentation.resources.song_details_dock_transposition
import com.pandulapeter.campfire.presentation.resources.song_details_key_change
import com.pandulapeter.campfire.presentation.resources.song_details_shapes_of
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor

/**
 * What a key chip holds: small muted words naming the key, before or after it as the language orders them ("Key of G",
 * "G hangnem"; [keyLabelOf]), the key in the colour chords are written in, a moved song's semitones muted and smaller after
 * the words in parentheses, and the capo wherever it is not zero on a second, smaller line ("Capo 2"), over the shapes'
 * line where the key names them and under the key's otherwise. A new key or label crossfades, and the capo's line grows in
 * and shrinks away. Where no key is named it is one line, "Key" or else the capo in the key's size, crossfading with the two
 * lines as what holds it resizes between them. It is read aloud as one description ([keyChipDescription]) and grows with the system's text size only so far ([appBarKeyDensity]).
 *
 * @param areWordsShown Whether the muted words stand around the key, for a place that may be too narrow for them
 *   ([keyChipWidth]): the key and the capo always stay.
 */
@Composable
fun KeyChipContent(
    modifier: Modifier = Modifier,
    text: KeyChipText,
    areWordsShown: Boolean = true,
) = CompositionLocalProvider(LocalDensity provides appBarKeyDensity()) {
    // Kept while it shrinks away, so that it leaves naming the capo it had.
    val lastCapo = remember { LastCapo() }
    text.capo?.let { lastCapo.value = it }
    val description = keyChipDescription(text)
    AnimatedContent(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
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
                text = singleLineOf(shown),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                autoSize = MaterialTheme.typography.labelLarge.fontSize.shrinkToFit(),
            )
        } else {
            KeyAndCapoLines(
                text = shown,
                capo = shown.capo ?: lastCapo.value,
                areWordsShown = areWordsShown,
            )
        }
    }
}

/**
 * What a screen reader hears a key chip as: one description, since one of the key alone would hide the transposition and
 * the capo, and read in full rather than shortened ("Capo 2, Em shapes").
 */
@Composable
fun keyChipDescription(text: KeyChipText): String {
    val capo = text.capo?.let { stringResource(Res.string.song_details_capo, it) }
    return listOfNotNull(
        capo.takeIf { text.namesShapes },
        text.key?.let { textResource(if (text.namesShapes) Res.string.song_details_shapes_of else Res.string.song_details_key_change, it) }
            ?: stringResource(Res.string.song_details_dock_key).takeIf { text.keyLine == KeyChipLine.LABEL_ALONE },
        text.transpositionOnChip?.let { stringResource(Res.string.song_details_dock_transposition, it) },
        capo.takeUnless { text.namesShapes },
    ).joinToString(listSeparator())
}

/**
 * How wide [KeyChipContent] is with its words, measured as text before anything is drawn, for a place that leaves them out
 * where they do not fit.
 */
@Composable
fun keyChipWidth(text: KeyChipText): Dp {
    val measurer = rememberTextMeasurer()
    val density = appBarKeyDensity()
    val small = MaterialTheme.typography.labelSmall
    val large = MaterialTheme.typography.labelLarge
    if (text.keyLine.isSingleLine) return measurer.widthOf(singleLineOf(text), large, density)
    val label = labelOf(text)
    val keyLine = listOf(
        measurer.widthOf(label.before, small, density) + if (label.isBeforeSpaced) KEY_LABEL_GAP else 0.dp,
        measurer.widthOf(text.key.orEmpty(), large, density),
        measurer.widthOf(label.after, small, density) + if (label.isAfterSpaced) KEY_LABEL_GAP else 0.dp,
        text.transpositionOnChip?.let { measurer.widthOf("($it)", small, density) + TRANSPOSITION_GAP } ?: 0.dp,
    ).fold(0.dp, Dp::plus)
    val capoLine = text.capo?.let { measurer.widthOf(stringResource(Res.string.song_details_capo_short, it), small, density) } ?: 0.dp
    return maxOf(keyLine, capoLine)
}

@Composable
private fun TextMeasurer.widthOf(text: String, style: TextStyle, density: Density) =
    if (text.isEmpty()) 0.dp else with(density) { measure(text = text, style = nameStyle(text, style), softWrap = false, density = density).size.width.toDp() }

/** The one line of a chip naming no key ([KeyChipLine.isSingleLine]): the capo, else the bare label. */
@Composable
private fun singleLineOf(text: KeyChipText) =
    text.capo?.let { stringResource(Res.string.song_details_capo_short, it) } ?: stringResource(Res.string.song_details_dock_key)

/** The muted words around the key of [text], the template as it is written, its words placed around the key by the language. */
@Composable
private fun labelOf(text: KeyChipText) = keyLabelOf(
    when {
        text.isSemitones -> stringResource(Res.string.song_details_dock_key)
        text.namesShapes -> textResource(Res.string.song_details_dock_shapes_short)
        else -> textResource(Res.string.song_details_dock_key_short)
    },
)

/** [KeyChipContent]'s two lines: the key's, and the capo's over or under it wherever it is not zero. */
@Composable
private fun KeyAndCapoLines(
    text: KeyChipText,
    capo: Int,
    areWordsShown: Boolean,
) = Column(
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    // Over shapes the capo comes first, read as the chord chart's heading ("Capo 2, Em shapes"); over a key it is the
    // key's footnote. Two slots rather than one moved, so that a change of chord names glides it across.
    CapoLine(isVisible = text.capo != null && text.namesShapes, capo = capo, isAbove = true)
    KeyLine(
        label = if (areWordsShown) labelOf(text) else NO_LABEL,
        // Semitones are isolated, or a sentence read from the right would draw "+2" as "2+".
        key = text.key.orEmpty().let { if (text.isSemitones) it.isolatedLeftToRight() else it },
        transposition = text.transpositionOnChip,
    )
    CapoLine(isVisible = text.capo != null && !text.namesShapes, capo = capo, isAbove = false)
}

/**
 * [KeyChipContent]'s capo line, growing in from and shrinking towards the key line it sits [isAbove] or under. Unclipped, fading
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
 * The [key] [KeyChipContent] names, its small muted [label]'s words before or after it as the language orders them ("Key of G",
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
 * empty, its gap from its neighbours ([start], [end]) going with it. The one line of a chip naming no key is the app's own
 * words, made smaller ([autoSize]) in a stepper with less room than they take.
 */
@Composable
private fun CrossfadingText(
    text: String,
    style: TextStyle,
    color: Color,
    start: Dp = 0.dp,
    end: Dp = 0.dp,
    autoSize: TextAutoSize? = null,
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
            overflow = if (autoSize == null) TextOverflow.Clip else TextOverflow.Ellipsis,
            autoSize = autoSize,
        )
    }
}

/** The capo [KeyChipContent] last named. Not a state: it is written and read in the same composition. */
private class LastCapo(var value: Int = 0)

private val KEY_LABEL_GAP = 3.dp
private val TRANSPOSITION_GAP = 2.dp

/** No words around the key, see [KeyChipContent]. */
private val NO_LABEL = KeyLabel(before = "", isBeforeSpaced = false, after = "", isAfterSpaced = false)
