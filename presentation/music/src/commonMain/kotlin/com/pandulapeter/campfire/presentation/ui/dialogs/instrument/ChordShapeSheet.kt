/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.instrument

import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.rememberChordShapes
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.voicings.ChordVoicings
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_chord_defined_standard_tuning
import com.pandulapeter.campfire.presentation.resources.song_details_chord_defined_standard_tuning_hide
import com.pandulapeter.campfire.presentation.resources.song_details_chord_defined_standard_tuning_show
import com.pandulapeter.campfire.presentation.resources.song_details_chord_shape_choose
import com.pandulapeter.campfire.presentation.resources.song_details_chord_tuning
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import kotlinx.coroutines.flow.StateFlow
import com.pandulapeter.campfire.presentation.ui.chords.SelectedShape
import com.pandulapeter.campfire.presentation.ui.chords.model.SongChord
import com.pandulapeter.campfire.presentation.ui.instrument.model.chordTuning
import com.pandulapeter.campfire.presentation.ui.chords.chordTuningLabel
import com.pandulapeter.campfire.presentation.ui.chords.selectShape
import com.pandulapeter.campfire.presentation.ui.chords.model.namedAsShapes
import com.pandulapeter.campfire.presentation.ui.chords.model.songChordsOf
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.ui.instrument.model.storedChordShapes
import com.pandulapeter.campfire.presentation.ui.chords.ScaleChipRow
import com.pandulapeter.campfire.presentation.ui.navigation.FeatureSwitches
import com.pandulapeter.campfire.presentation.ui.phrase.PhrasePlayer
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverridesSnapshot
import com.pandulapeter.campfire.presentation.ui.playing.shapeCapoFor
import com.pandulapeter.campfire.presentation.ui.playing.shapeNamesOf
import com.pandulapeter.campfire.presentation.ui.playing.songReadingOf
import com.pandulapeter.campfire.presentation.ui.playing.soundingTransposition
import com.pandulapeter.campfire.presentation.ui.playing.songPlaybackOf
import com.pandulapeter.campfire.presentation.ui.playing.tabCapoFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One chord of a song, opened by tapping its diagram in the Chords section: every way it can be played, as a grid of
 * diagrams larger than the section draws, with their fingers ([ChordShapeGrid]), under the chord's notes in the subtitle.
 * The shape picked there is the player's choice for that chord in that tuning in every song, written at once like the
 * page's own steppers write, so the sheet has nothing to save and its close button cancels nothing; the section behind it
 * follows. Its title
 * names the chord with its root in capitals, or in title case in Latin, however the song writes it. It reads the song
 * as the page shows it: in the chords that sound, transposed and spelled the same way, and finds the chord by the name
 * the page gave it. Under a capo every shape is the one fingered above it, drawn where it is played with the capo across
 * it, and named under the title (`G shape, capo 2` for an A), and the one picked is the player's choice for that shape's
 * chord, which every song played as a G draws. A tuning other than the standard one is named under the title, so
 * that a shape is never read for the wrong strings, and a chord the song defines for standard tuning, which such a
 * tuning does not draw, says so and offers to show the definition, named as standard tuning while it is shown. It ends
 * in the scales to play over the chord as it sounds there, each opening the scale sheet over it. Its header plays the
 * marked shape ([ChordPlayButton]).
 */
@Composable
fun ChordShapeSheet(
    allSongs: StateFlow<List<Song>>,
    songTextStore: SongTextStore,
    preferencesController: PreferencesController,
    overrides: PlayingOverrides,
    songRenderer: SongRenderer,
    phrasePlayer: PhrasePlayer,
    dialogHost: DialogHost,
    dialog: DialogType.ChordShape,
) {
    val songs by allSongs.collectAsStateWithLifecycle()
    val song = songs.firstOrNull { it.fileName == dialog.song.fileName } ?: dialog.song
    val songTexts by songTextStore.songTexts.collectAsStateWithLifecycle()
    val userPreferences by preferencesController.userPreferences.collectAsStateWithLifecycle()
    val transpositions by overrides.transpositions.collectAsStateWithLifecycle()
    val capos by overrides.capos.collectAsStateWithLifecycle()
    val inferredKeys by songTextStore.inferredKeys.keys.collectAsStateWithLifecycle()
    // The sheet is opened from a song's Chords section, which an instrument without shapes leaves out, so only an
    // instrument changed while it was open gets here without a tuning; there are no shapes to offer then.
    val tuning = userPreferences.let { if (it == null) ChordTuning.GUITAR else it.chordTuning() } ?: return LaunchedEffect(Unit) { dialogHost.dismissSheet(dialog) }
    val spelling = userPreferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default
    val notation = spelling.notation.toChordNotation()
    val text = dialog.previewText ?: songTexts[song.fileName]
    val playback = songPlaybackOf(
        song = song,
        setlistFileName = dialog.setlistFileName,
        overrides = PlayingOverridesSnapshot(transpositions = transpositions, capos = capos, capoKeepsKey = userPreferences?.capoKeepsKey == true),
    )
    val transposition = playback.soundingTransposition
    val capo = playback.shapeCapoFor(userPreferences)
    // A numbering names the chords of a song naming no key by the steps of the key they suggest, as the page does.
    val inferredKey = inferredKeys[song.fileName]?.takeIf { song.key.isNullOrBlank() }?.let {
        songRenderer.movedKey(inferredKey = it, transposition = transposition, spelling = spelling)
    }
    // Named as the page names them, the shapes where it does (see `namedAsShapes`), since the page's name is what was tapped.
    val shapeNames = songRenderer.shapeNamesOf(song, playback, userPreferences, spelling, inferredKeys[song.fileName])
    // The page's tab capo keeps the two reads equal to the page's; with no tabs read it moves no name anyway.
    val tabCapo = playback.tabCapoFor(userPreferences)
    val chords by produceState<List<SongChord>?>(null, text, transposition, tabCapo, capo, spelling, tuning, inferredKey, shapeNames) {
        value = text?.let {
            withContext(Dispatchers.Default) {
                val reading = songRenderer.songReadingOf(it, transposition, tabCapo, spelling, tabs = null, shapeNames, inferredChordsKey = inferredKey)
                val sounding = songChordsOf(reading.transposed, notation, tuning, capo = capo, inferredKey = inferredKey)
                if (reading.shapeNames == null) sounding else sounding.namedAsShapes(reading.named, notation, reading.nameCapo, reading.namedInferredKey)
            }
        }
    }
    val chord = chords?.firstOrNull { it.name == dialog.chordName }
    // The page names the chord as the song is played there, so a transposition or an edit synced in while the sheet is up
    // may leave nothing by that name: the diagram that was tapped is gone, and with it the sheet.
    if (chords != null && chord == null) return LaunchedEffect(Unit) { dialogHost.dismissSheet(dialog) }
    val storedShapes = userPreferences?.storedChordShapes(tuning).orEmpty()
    // Kept per chord, like the grid's own state: a chord that takes this one's place under the open sheet starts over.
    var showsDefinition by rememberSaveable(chord?.shapeChord?.id, chord?.name) { mutableStateOf(false) }
    val definition = chord?.undrawnDefinition?.takeIf { showsDefinition }
    val shownChord = chord?.let { if (definition == null) it else it.copy(definition = definition) }
    val shownTuning = if (definition == null) tuning else ChordTuning.standard(tuning.instrument)
    val selection = shownChord?.let { selectShape(it, shownTuning, storedShapes) }
    val shapes = rememberChordShapes(shownChord?.shapeChord, shownTuning, isDefined = selection?.source == SelectedShape.Source.DEFINED)
    // Put up once the song's chords and this one's shapes are worked out (see rememberChordShapes), and kept up after.
    val shapesArrival = remember { ShapesArrival() }
    if (shapes != null) shapesArrival.value = true
    if (!shapesArrival.value || shownChord == null) return
    CampfireBottomSheet(
        // A numbering names the chord by its step, which reads as another chord in letters (`b7`), so it stays as it is.
        title = textResource(
            Res.string.song_details_chord_shape_choose,
            dialog.chordName.takeIf { notation.isNumbering }
                ?: ChordProNotation.canonicalName(dialog.chordName, notation)?.let(ChordProNotation::withAccidentalSigns)
                ?: dialog.chordName,
        ),
        // The notes rather than the song: the sheet is only ever opened from that song's page, and the notes say what the
        // shapes below have in common, which a line scrolled away with them would stop saying.
        subtitle = chordNoteNames(shownChord, notation),
        actions = (selection?.shape ?: shapes?.firstOrNull())?.let { shape ->
            { ChordPlayButton(phrasePlayer = phrasePlayer, shape = shape, tuning = shownTuning, capo = shownChord.capo) }
        },
        onDismiss = { dialogHost.dismissSheet(dialog) },
    ) { contentPadding ->
        // The grid's own state (the marked shape, the scroll) is never handed to another chord, nor kept between the
        // tuning's shapes and the song's definition.
        key(shownChord.shapeChord.id, shownChord.name, showsDefinition) {
            ChordShapeGrid(
                modifier = Modifier.weight(1f, fill = false),
                chord = shownChord,
                shapes = shapes,
                tuning = shownTuning,
                notation = notation,
                selection = selection,
                tuningLine = tuningLine(shownTuning, notation),
                capoLine = capoLine(shownChord, notation),
                contentPadding = contentPadding,
                onShapeSelected = { shape -> preferencesController.setChordVoicing(tuning.voicingKey, shownChord.shapeChord.id, shape?.let(ChordVoicings::write)) },
                footer = chordSheetFooter(
                    hasUndrawnDefinition = chord.undrawnDefinition != null,
                    isDefinitionShown = showsDefinition,
                    areScalesShown = FeatureSwitches.of(userPreferences).areScaleSuggestionsEnabled,
                    chord = shownChord,
                    notation = notation,
                    onDefinitionToggled = { showsDefinition = !showsDefinition },
                    onScaleSelected = { scaleId, rootName -> dialogHost.showDialog(DialogType.Scale(scaleId, rootName, showsChords = false, capo = capo)) },
                ),
            )
        }
    }
}

/**
 * What closes the grid of a song's chord: the note on a definition the tuning does not draw, and the scales to play over
 * the chord the page plays ([ScaleChipRow]), each only where there is one; null where there is neither.
 */
private fun chordSheetFooter(
    hasUndrawnDefinition: Boolean,
    isDefinitionShown: Boolean,
    areScalesShown: Boolean,
    chord: SongChord,
    notation: ChordNotation,
    onDefinitionToggled: () -> Unit,
    onScaleSelected: (scaleId: String, rootName: String) -> Unit,
): (@Composable () -> Unit)? = if (!hasUndrawnDefinition && !areScalesShown) {
    null
} else {
    {
        Column {
            if (hasUndrawnDefinition) {
                UndrawnDefinitionNote(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    isShown = isDefinitionShown,
                    onToggled = onDefinitionToggled,
                )
            }
            if (areScalesShown) {
                ScaleChipRow(
                    chord = chord,
                    notation = notation,
                    onScaleSelected = onScaleSelected,
                )
            }
        }
    }
}

/** Whether a chord's sheet has had shapes to show, after which it stays up whatever comes. */
private class ShapesArrival {
    var value = false
}

/** The tuning the shapes are drawn for, named under the title where it is not the standard one. */
@Composable
private fun tuningLine(tuning: ChordTuning, notation: ChordNotation) =
    if (tuning.isStandard) null else textResource(Res.string.song_details_chord_tuning, chordTuningLabel(tuning, notation))

/**
 * That the song defines the chord for standard tuning, which the tuning the sheet is in does not draw, with a button
 * showing the definition in the grid's place, and the tuning's shapes again.
 */
@Composable
private fun UndrawnDefinitionNote(
    modifier: Modifier = Modifier,
    isShown: Boolean,
    onToggled: () -> Unit,
) = Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text(
        modifier = Modifier.padding(top = 4.dp),
        text = stringResource(Res.string.song_details_chord_defined_standard_tuning),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
    )
    TextButton(onClick = onToggled) {
        Text(
            text = stringResource(
                if (isShown) Res.string.song_details_chord_defined_standard_tuning_hide else Res.string.song_details_chord_defined_standard_tuning_show,
            ),
        )
    }
}
