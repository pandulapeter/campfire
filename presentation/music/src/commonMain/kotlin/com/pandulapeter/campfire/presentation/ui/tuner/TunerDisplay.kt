/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.tuner

import com.pandulapeter.campfire.presentation.resources.decimal_separator
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.tuner_cents
import com.pandulapeter.campfire.presentation.resources.tuner_frequency
import com.pandulapeter.campfire.presentation.resources.tuner_in_tune
import com.pandulapeter.campfire.presentation.resources.tuner_play_a_note
import com.pandulapeter.campfire.presentation.resources.tuner_reading_flat
import com.pandulapeter.campfire.presentation.resources.tuner_reading_sharp
import com.pandulapeter.campfire.presentation.resources.tuner_reading_coarse_flat
import com.pandulapeter.campfire.presentation.resources.tuner_reading_coarse_sharp
import com.pandulapeter.campfire.presentation.resources.tuner_reading_far_flat
import com.pandulapeter.campfire.presentation.resources.tuner_reading_far_sharp
import com.pandulapeter.campfire.presentation.resources.tuner_reading_in_tune
import com.pandulapeter.campfire.presentation.resources.tuner_reading_tone
import com.pandulapeter.campfire.presentation.resources.tuner_reference_tone
import com.pandulapeter.campfire.presentation.resources.tuner_target_frequency
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor
import com.pandulapeter.campfire.tuner.api.Pitch
import com.pandulapeter.campfire.tuner.api.model.TunerListening
import com.pandulapeter.campfire.tuner.api.model.TunerState
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import com.pandulapeter.campfire.presentation.ui.tuner.model.noteOctave
import com.pandulapeter.campfire.presentation.ui.tuner.model.shownNoteName

/**
 * What the tuner hears, as the instrument the page is: the note, as large as the display is wide, with its octave
 * beside it; the cents meter under it; under that the reading in words, the signed cents or that it is in tune; and
 * last, small, the frequency heard and the target's. In tune, the note and the reading take the second accent color
 * and the meter's notch closes into a check, so it is never said by color alone. With nothing heard the meter rests
 * and the note's place says to play one; while a reference tone sounds, it names that note and the meter rests.
 *
 * A short window sets the note beside the rest, in one row, at a size the row has room for. The Tuner tab and the sheet
 * over a song draw it at the same height, however wide the tab's page is, since what scrolls under it is the room left.
 */
@Composable
fun TunerDisplay(
    modifier: Modifier = Modifier,
    state: State<TunerState>,
    notation: ChordNotation,
    referencePitch: Int,
    isCompact: Boolean,
) {
    val tunerState = state.value
    val tone = tunerState.tone
    val reading = (tunerState.listening as? TunerListening.Hearing)?.reading?.takeIf { tone == null }
    val note = tone ?: reading?.note
    val isInTune = reading?.isInTune == true
    // Kept as the state and read only by the texts, so that a frame of the color's spring recomposes them alone rather
    // than the whole display, which already recomposes with every reading.
    val accent = animateColorAsState(if (isInTune) LocalSecondAccentColor.current else MaterialTheme.colorScheme.onSurface)
    val exactDescription = when {
        tone != null -> stringResource(Res.string.tuner_reading_tone, spokenNoteName(tone, notation))
        reading == null -> stringResource(Res.string.tuner_play_a_note)
        else -> {
            val name = spokenNoteName(reading.note, notation)
            val cents = reading.cents.roundToInt()
            when {
                isInTune -> stringResource(Res.string.tuner_reading_in_tune, name)
                cents == 0 -> name
                cents < 0 -> pluralTextResource(Res.plurals.tuner_reading_flat, -cents, name, (-cents).toString())
                else -> pluralTextResource(Res.plurals.tuner_reading_sharp, cents, name, cents.toString())
            }
        }
    }
    val current = reading?.let { TunerAnnouncement(note = it.note, offset = tunerOffsetOf(it.cents, it.isInTune)) }
    var announced by remember { mutableStateOf<TunerAnnouncement?>(null) }
    LaunchedEffect(current) {
        // Said only once it has held: a reading crossing a step and back within a breath is not news to anyone tuning. The
        // hold covers nothing heard too, so the announcement goes with the reading rather than staying over the prompt.
        delay(ANNOUNCEMENT_HOLD_MILLIS)
        announced = current
    }
    val announcedText = announced?.let {
        stringResource(
            when (it.offset) {
                TunerOffset.FAR_FLAT -> Res.string.tuner_reading_far_flat
                TunerOffset.FLAT -> Res.string.tuner_reading_coarse_flat
                TunerOffset.IN_TUNE -> Res.string.tuner_reading_in_tune
                TunerOffset.SHARP -> Res.string.tuner_reading_coarse_sharp
                TunerOffset.FAR_SHARP -> Res.string.tuner_reading_far_sharp
            },
            spokenNoteName(it.note, notation),
        )
    }
    val noteLabel: @Composable (Modifier) -> Unit = { labelModifier ->
        TunerNoteLabel(
            modifier = labelModifier,
            note = note,
            notation = notation,
            color = accent,
            isCompact = isCompact,
        )
    }
    val meter: @Composable (Modifier) -> Unit = { meterModifier ->
        TunerMeter(
            modifier = meterModifier,
            cents = reading?.cents,
            isInTune = isInTune,
            // The target rather than the animated accent, so the meter's parameters hold still through the spring; its
            // notch eases to it on its own.
            accentColor = LocalSecondAccentColor.current,
            height = if (isCompact) COMPACT_METER_HEIGHT else METER_HEIGHT,
        )
    }
    val readingLine = @Composable {
        TunerReadingLine(
            cents = reading?.cents,
            isInTune = isInTune,
            color = accent,
        )
    }
    val frequencies = @Composable {
        TunerFrequencies(
            heard = reading?.frequency,
            target = note?.let { Pitch.frequencyOf(it, referencePitch) },
            isTone = tone != null,
        )
    }
    Box(modifier = modifier) {
        // A reading every 33 ms would be a queue of speech the microphone hears too, so what is announced is a node of its
        // own that changes only with the note and a coarse step. It draws nothing, and comes first so that touch finds the
        // exact reading over it; hiding it from accessibility would silence it too.
        Box(
            modifier = Modifier.matchParentSize().clearAndSetSemantics {
                announcedText?.let { contentDescription = it }
                liveRegion = LiveRegionMode.Polite
            },
        )
        Column(
            // Explored as one, with the exact reading, rather than as the pieces it is drawn in.
            modifier = Modifier
                .fillMaxWidth()
                // The large note's own line already leaves the room of its ascent above the letter, so nothing is added.
                .padding(start = 16.dp, end = 16.dp, top = if (isCompact) 4.dp else 0.dp, bottom = if (isCompact) 4.dp else 16.dp)
                .clearAndSetSemantics { contentDescription = exactDescription },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isCompact) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    noteLabel(Modifier.width(COMPACT_NOTE_WIDTH * LocalDensity.current.fontScale))
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        meter(Modifier.fillMaxWidth())
                        readingLine()
                        frequencies()
                    }
                }
            } else {
                noteLabel(Modifier.fillMaxWidth().trimNoteAscent())
                meter(Modifier.fillMaxWidth().padding(top = 8.dp))
                readingLine()
                frequencies()
            }
        }
    }
}

private const val ANNOUNCEMENT_HOLD_MILLIS = 700L

/**
 * The compact label's width: the widest note the notations write, Latin `Sol#4`, with room to spare, and two lines of the
 * prompt. One width whatever the label says, so the meter beside it never moves as a note comes and goes; it grows with
 * the text size, since the note is never wrapped.
 */
private val COMPACT_NOTE_WIDTH = 128.dp

/** The note's size on the page: as large as the display's width lets it be, down to the display style's own. */
private val NOTE_MAX_FONT_SIZE = 96.sp
private val NOTE_MIN_FONT_SIZE = 57.sp

/**
 * The room above a capital that the note's line keeps for taller glyphs, at the smallest the note is drawn: Inter's ascent
 * less its cap height, a quarter of an em. Every note starts with a capital, and what rises past one (the `l` and the `i` of
 * Latin notation's `Sol` and `Si`) only reaches a sliver into it, so it is all but empty, and at the note's size it would
 * stand as a gap under the bar above twice the one the Metronome and Chords tabs leave.
 */
private val NOTE_ASCENT_TRIM = NOTE_MIN_FONT_SIZE * 0.24f

/** Lays the content out [NOTE_ASCENT_TRIM] shorter at its top, drawing what is cut off over the room above. */
private fun Modifier.trimNoteAscent() = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val trim = NOTE_ASCENT_TRIM.roundToPx().coerceAtMost(placeable.height)
    layout(placeable.width, placeable.height - trim) { placeable.place(0, -trim) }
}

private val METER_HEIGHT = 48.dp
private val COMPACT_METER_HEIGHT = 40.dp

/**
 * The note and its octave, or the line asking for one, crossfading as it changes. The prompt is laid out over an invisible
 * note, so that the two states are one height whatever the text size and the room make of either, and nothing under the
 * label moves as a note comes and goes.
 */
@Composable
private fun TunerNoteLabel(
    modifier: Modifier,
    note: Int?,
    notation: ChordNotation,
    color: State<Color>,
    isCompact: Boolean,
) = AnimatedContent(
    modifier = modifier,
    targetState = note,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
    label = "tunerNote",
) { shownNote ->
    Box(
        // Each state fills the label's whole width, so that a note and the prompt are centred in the same box rather than
        // aligned inside whatever size the other left.
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        if (shownNote == null) {
            TunerNoteName(
                modifier = Modifier.alpha(0f),
                note = REFERENCE_NOTE,
                notation = notation,
                color = color,
                isCompact = isCompact,
            )
            Text(
                text = stringResource(Res.string.tuner_play_a_note),
                style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                // Two lines of it stay within the height of a compact note, so the row keeps one height as a note arrives.
                maxLines = if (isCompact) 2 else Int.MAX_VALUE,
            )
        } else {
            TunerNoteName(
                note = shownNote,
                notation = notation,
                color = color,
                isCompact = isCompact,
            )
        }
    }
}

/** A note in the reader's notation, with its octave set smaller after it, on its right in every language. */
@Composable
private fun TunerNoteName(
    modifier: Modifier = Modifier,
    note: Int,
    notation: ChordNotation,
    color: State<Color>,
    isCompact: Boolean,
) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    NoteAndOctave(
        modifier = modifier,
        note = note,
        notation = notation,
        color = color,
        isCompact = isCompact,
    )
}

/** [TunerNoteName] from the left. */
@Composable
private fun NoteAndOctave(
    modifier: Modifier = Modifier,
    note: Int,
    notation: ChordNotation,
    color: State<Color>,
    isCompact: Boolean,
) = Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.Bottom,
) {
    if (isCompact) {
        Text(
            text = shownNoteName(note, notation),
            style = nameStyle(shownNoteName(note, notation), MaterialTheme.typography.displayMedium),
            fontWeight = FontWeight.Bold,
            color = color.value,
            softWrap = false,
            maxLines = 1,
        )
    } else {
        Text(
            // Sized to the room rather than wrapped: a note is one word, and the width it has differs between a phone held
            // upright and the page of a tablet. The weight leaves the octave its room, and not filling it is what lets the
            // arrangement centre the pair.
            modifier = Modifier.weight(1f, fill = false),
            text = shownNoteName(note, notation),
            style = nameStyle(shownNoteName(note, notation), MaterialTheme.typography.displayLarge),
            fontWeight = FontWeight.Bold,
            color = color.value,
            softWrap = false,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(
                minFontSize = NOTE_MIN_FONT_SIZE,
                maxFontSize = NOTE_MAX_FONT_SIZE,
            ),
        )
    }
    Text(
        modifier = Modifier.padding(start = 2.dp, bottom = if (isCompact) 8.dp else 14.dp),
        text = noteOctave(note).toString(),
        style = if (isCompact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
        color = color.value,
        softWrap = false,
        maxLines = 1,
    )
}

/** The reading in words: how many cents off, with its sign, or that it is in tune; nothing while nothing is heard. */
@Composable
private fun TunerReadingLine(
    cents: Float?,
    isInTune: Boolean,
    color: State<Color>,
) {
    // The crossfade is for the line changing what it says, so it is keyed by the kind of reading; the number of a reading
    // changes in place, read from here by the shown content alone. A fading-out reading keeps the last number heard once
    // the string has died, and the write is during composition so that the first frame already shows the number.
    var lastCents by remember { mutableStateOf(0f) }
    if (cents != null) lastCents = cents
    AnimatedContent(
        modifier = Modifier.padding(top = 4.dp),
        targetState = tunerReadingKindOf(cents, isInTune),
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        contentAlignment = Alignment.Center,
        label = "tunerReading",
    ) { kind ->
        Text(
            // The line keeps its height with nothing to say, so the frequencies under it do not move as a note arrives.
            text = when (kind) {
                TunerReadingKind.NONE -> ""
                TunerReadingKind.IN_TUNE -> stringResource(Res.string.tuner_in_tune)
                TunerReadingKind.CENTS -> pluralTextResource(Res.plurals.tuner_cents, abs(lastCents.roundToInt()), signedCents(lastCents))
            },
            style = MaterialTheme.typography.titleMedium,
            color = if (isInTune) color.value else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** What is heard and what it is tuned to, or that what sounds is the reference tone. */
@Composable
private fun TunerFrequencies(
    heard: Float?,
    target: Float?,
    isTone: Boolean,
) = Row(
    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    val style = MaterialTheme.typography.labelMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val decimalSeparator = stringResource(Res.string.decimal_separator)
    Text(
        modifier = Modifier.weight(1f),
        text = when {
            isTone -> stringResource(Res.string.tuner_reference_tone)
            heard != null -> stringResource(Res.string.tuner_frequency, oneDecimal(heard, decimalSeparator))
            else -> ""
        },
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = style.fontSize.shrinkToFit(),
    )
    Text(
        modifier = Modifier.weight(1f),
        text = target?.let { stringResource(Res.string.tuner_target_frequency, oneDecimal(it, decimalSeparator)) }.orEmpty(),
        style = style,
        color = color,
        textAlign = TextAlign.End,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = style.fontSize.shrinkToFit(),
    )
}

/**
 * A frequency to a tenth of a hertz, which is a cent and a half at the low E and what the readings are steady to, the tenth
 * after [decimalSeparator], the app language's own.
 */
internal fun oneDecimal(value: Float, decimalSeparator: String): String {
    val tenths = (value * 10).roundToInt()
    return "${tenths / 10}$decimalSeparator${tenths % 10}"
}
