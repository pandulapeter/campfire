/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretSections
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretTracks
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretWrites
import com.pandulapeter.campfire.chordpro.edit.ChordProGridRows
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_track
import com.pandulapeter.campfire.presentation.resources.backing_grids_groove
import com.pandulapeter.campfire.presentation.resources.backing_groove
import com.pandulapeter.campfire.presentation.resources.backing_groove_automatic
import com.pandulapeter.campfire.presentation.resources.backing_groove_built_in
import com.pandulapeter.campfire.presentation.resources.backing_hidden
import com.pandulapeter.campfire.presentation.resources.backing_no_backing
import com.pandulapeter.campfire.presentation.resources.backing_section_name
import com.pandulapeter.campfire.presentation.resources.backing_section_times
import com.pandulapeter.campfire.presentation.resources.backing_show_in_song
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove
import com.pandulapeter.campfire.presentation.resources.backing_sung_over_title
import com.pandulapeter.campfire.presentation.resources.backing_swing_title
import com.pandulapeter.campfire.presentation.resources.backing_track_fill
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_bar_line
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_time
import com.pandulapeter.campfire.presentation.resources.song_editor_section_grid
import com.pandulapeter.campfire.presentation.resources.song_editor_section_strum_pattern
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.workbench.instrumentNameOf
import com.pandulapeter.campfire.presentation.ui.workbench.stepChoicesOf
import com.pandulapeter.campfire.presentation.ui.workbench.stepMarkOf
import com.pandulapeter.campfire.presentation.ui.workbench.stepWordOf

/**
 * What names the [context] at the start of the second row, so that the row changing is legible: the kind of line or
 * value the caret stands in, the groovebox's name of a track's instrument; none for the content row.
 */
@Composable
internal fun caretContextLabel(context: EditorCaretContext): String? = when (context) {
    EditorCaretContext.Content -> null
    is EditorCaretContext.GridRow -> stringResource(
        if (context.kind == ChordProGridRows.Kind.STRUMS) Res.string.song_editor_section_strum_pattern else Res.string.song_editor_section_grid,
    )
    is EditorCaretContext.GrooveName, EditorCaretContext.GrooveLine -> stringResource(Res.string.backing_groove)
    is EditorCaretContext.GridName, is EditorCaretContext.GridStart -> stringResource(Res.string.song_editor_section_grid)
    EditorCaretContext.Times -> stringResource(Res.string.backing_section_times)
    EditorCaretContext.Meter -> stringResource(Res.string.song_editor_insert_time)
    is EditorCaretContext.Chord -> stringResource(Res.string.song_editor_insert_chord)
    is EditorCaretContext.TrackLine -> context.instrument?.let { instrument ->
        instrumentNameOf(instrument).let { if (context.isFill) textResource(Res.string.backing_track_fill, it) else it }
    } ?: stringResource(Res.string.backing_groove)
    EditorCaretContext.SungOverLine -> stringResource(Res.string.backing_sung_over_title)
}

/**
 * The second row's buttons where the caret stands in [context] ([EditorCaretContext]): a value context's values, a backing
 * line's parts (a value that can fall back to a default first: Automatic for a count, the groove it falls back to for a
 * groove, and No backing last for a grid's name), a grid row's cells ([gridRowInsertions], written by [onCell]), else the content row
 * ([contentInsertions], of the [shortcuts]' set). A groove's name offers the song's own grooves, then the [builtIns] (by id) of its meter in a
 * menu, shown by name and written as the id.
 */
@Composable
internal fun caretContextInsertions(
    context: EditorCaretContext,
    actions: CaretActions,
    builtIns: List<Pair<String, BackingStyle>>,
    onCell: (String) -> Unit,
    onNamedSection: () -> Unit,
    shortcuts: EditorShortcuts,
): List<List<EditorInsertion>> = when (context) {
    EditorCaretContext.Content -> contentInsertions(onNamedSection, shortcuts)
    is EditorCaretContext.GridRow -> gridRowInsertions(context.kind, onCell)
    is EditorCaretContext.GrooveName -> {
        val meter = context.meter?.let { (beats, unit) -> TimeSignature(beats, unit) } ?: TimeSignature.COMMON_TIME
        val fitting = builtIns.filter { (_, style) -> style.fits(meter) }.map { (id, style) -> EditorInsertion.action(style.name) { actions.onValue(id) } }
        // A menu with no entries would draw as a button of its own; the built-ins are left out until they are read.
        val fallback = context.scope?.takeIf { it != ChordProCaretSections.GrooveScope.SONG }?.let { scope ->
            // Named for what the section then plays: a grid's groove falls back to the song's, a sung part's to its grid's.
            val label = stringResource(if (scope == ChordProCaretSections.GrooveScope.GRID) Res.string.backing_songs_groove else Res.string.backing_grids_groove)
            EditorInsertion.action(label, action = actions::onGrooveRemoved)
        }
        listOfNotNull(
            fallback?.let(::listOf),
            context.grooves.map { EditorInsertion.action(it) { actions.onValue(it) } } +
                listOfNotNull(fitting.takeIf { it.isNotEmpty() }?.let { EditorInsertion.menu(label = stringResource(Res.string.backing_groove_built_in), choices = it) }),
        )
    }
    is EditorCaretContext.GridName -> listOf(
        context.names.map { EditorInsertion.action(it) { actions.onValue(it) } },
        listOf(EditorInsertion.action(stringResource(Res.string.backing_no_backing)) { actions.onValue(ChordProCaretWrites.NO_BACKING) }),
    )
    // Automatic takes the count off: a sung part with none plays as many passes as its chords take.
    EditorCaretContext.Times -> listOf(
        listOf(EditorInsertion.action(stringResource(Res.string.backing_groove_automatic)) { actions.onAttributeRemoved(TIMES_ATTRIBUTE) }),
        TIMES.map { EditorInsertion.action(it.toString()) { actions.onValue(it.toString()) } },
    )
    EditorCaretContext.Meter -> listOf(METERS.map { EditorInsertion.action(it) { actions.onValue(it) } })
    is EditorCaretContext.Chord -> listOf(context.suggestions.map { EditorInsertion.action(it) { actions.onChord(it) } })
    is EditorCaretContext.TrackLine -> trackLineInsertions(context, actions)
    EditorCaretContext.GrooveLine -> listOf(
        listOf(
            EditorInsertion.action(stringResource(Res.string.backing_section_name)) { actions.onAttribute(LABEL) },
            EditorInsertion.action(stringResource(Res.string.song_editor_insert_time)) { actions.onAttribute(TIME) },
            EditorInsertion.action(stringResource(Res.string.backing_swing_title)) { actions.onAttribute(SWING, default = DEFAULT_SWING) },
        ),
        listOf(addTrackMenu(actions)),
    )
    is EditorCaretContext.GridStart -> listOf(
        listOfNotNull(
            EditorInsertion.action(stringResource(Res.string.backing_section_name)) { actions.onAttribute(LABEL) },
            EditorInsertion.action(stringResource(Res.string.backing_groove), action = actions::onGroove),
            context.passes?.let {
                EditorInsertion.menu(
                    label = stringResource(Res.string.backing_section_times),
                    choices = (1..PASSES).map { passes -> EditorInsertion.action(passes.toString()) { actions.onPasses(passes) } },
                )
            },
            // Named for what a press does: a grid shown is hidden by it, a hidden one shown again.
            EditorInsertion.action(stringResource(if (context.isHidden) Res.string.backing_show_in_song else Res.string.backing_hidden), action = actions::onHidden),
        ),
    )
    EditorCaretContext.SungOverLine -> listOf(
        listOf(
            EditorInsertion.action(stringResource(Res.string.song_editor_section_grid)) { actions.onAttribute(LABEL) },
            EditorInsertion.action(stringResource(Res.string.backing_groove), action = actions::onGroove),
            EditorInsertion.action(stringResource(Res.string.backing_section_times)) { actions.onAttribute(TIMES_ATTRIBUTE) },
        ),
    )
}

/**
 * A track line's steps, as the groovebox's dropdown offers them on its instrument ([stepChoicesOf]: a drum's rest, hit, and
 * accent), each named by its word ([stepWordOf]), then Bar line, Add track, and Fill where the track is no fill.
 */
@Composable
private fun trackLineInsertions(context: EditorCaretContext.TrackLine, actions: CaretActions): List<List<EditorInsertion>> {
    val isDrum = context.instrument?.isDrum == true
    return listOf(
        stepChoicesOf(context.instrument).map { step -> EditorInsertion.action(stringResource(stepWordOf(step, isDrum))) { actions.onStep(tokenOf(step)) } },
        listOfNotNull(
            EditorInsertion.action(stringResource(Res.string.song_editor_insert_bar_line)) { actions.onStep(ChordProCaretTracks.BAR_LINE) },
            addTrackMenu(actions),
            context.instrument?.takeUnless { context.isFill }?.let { instrument ->
                EditorInsertion.action(textResource(Res.string.backing_track_fill, instrumentNameOf(instrument)), action = actions::onFill)
            },
        ),
    )
}

/** Add track: every instrument, named as the groovebox names it. */
@Composable
private fun addTrackMenu(actions: CaretActions) = EditorInsertion.menu(
    label = stringResource(Res.string.backing_add_track),
    choices = BackingInstrument.entries.map { instrument -> EditorInsertion.action(instrumentNameOf(instrument)) { actions.onAddTrack(instrument.id) } },
)

/** The token [step] is written as: its mark, but for a rest, which a cell draws as a centred dot. */
private fun tokenOf(step: BackingStep) = if (step == BackingStep.Rest) "." else stepMarkOf(step)

private val TIMES = listOf(1, 2, 3, 4, 6, 8)
private val METERS = listOf("2/4", "3/4", "4/4", "6/8", "12/8")
private const val PASSES = 8
private const val LABEL = "label"
private const val TIME = "time"
private const val SWING = "swing"
private const val DEFAULT_SWING = "0.5"
private const val TIMES_ATTRIBUTE = "times"
