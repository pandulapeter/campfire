/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.songDefaults

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_playing_description_library
import com.pandulapeter.campfire.presentation.resources.song_details_playing_description_setlist
import com.pandulapeter.campfire.presentation.resources.song_details_playing_edit
import com.pandulapeter.campfire.presentation.resources.song_details_playing_key_transposed
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.controls.TimeSignaturePicker
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.changedTo
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsUnsavedForm
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.components.rememberFieldValue
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.dialogs.forms.SongPlayingOverridesCard
import com.pandulapeter.campfire.presentation.ui.dialogs.rememberSingleConfirmation
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.dialogs.songLabel
import com.pandulapeter.campfire.presentation.ui.instrument.CapoControls
import com.pandulapeter.campfire.presentation.ui.metronome.TempoStepper
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.playing.transpositionLabel
import com.pandulapeter.campfire.presentation.ui.songInfo.label
import kotlin.math.absoluteValue
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.StateFlow
import com.pandulapeter.campfire.presentation.resources.song_details_playing_key_error
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer

/**
 * "Song defaults": what the song's own file declares for the four values it is played by — its key, its capo, its
 * tempo and its time signature — opened from the About the song sheet's Song defaults group, edited as a draft and
 * written on Save, the fields changed and only those. Opened over the editor — from the About the song sheet its menu
 * opens, or from its preview card's Song defaults group — it writes into the text being typed instead, on Done, like
 * the editor's other metadata sheets.
 *
 * The song's first section has a stepper for three of them, and those never touch the file: they override it for the
 * setlist the song is read through, or in the preferences for a song opened from the library. That difference is the
 * whole of what makes the four controls confusing, and the page has no room to explain it without putting the app's
 * own words among the song's, so it is explained here, where the two meet: the sheet opens with a line saying which
 * is which, and where the song is being played differently from its file, a card names how and takes it back. An
 * override equal to a value set here is no longer shown or named, since it plays what the file says; it is kept, so a
 * setlist that was told 100 still says 100 if the file later moves to 110. The editor has no steppers and reads the
 * song through no setlist, so there the sheet is the fields alone.
 *
 * Every value may be left undeclared, which lets the default stand — no key, no capo, the click's
 * [MetronomePattern.DEFAULT_BPM] and [TimeSignature.COMMON_TIME]. The capo and the tempo are set with the steppers the
 * song itself is played with, which show the file's value, or that default, plainly and one changed here highlighted,
 * their reset going back to it: a saved value is the song's own, with nothing to reset it to. A number the file holds outside the range is shown as its nearest end, which is what the app
 * plays it as, and stays in the file until it is changed here.
 * Each field goes with its feature: the key and the capo with the chords, the tempo and the time signature with the
 * metronome, so a reader who switched one off is not asked about it here either. The key is typed in the reader's
 * notation, and one that names no key is refused rather than saved as a key nothing can transpose. Like the metadata form it opens with no field focused, since it is opened to look the values up as often as
 * to change one.
 *
 * The key is the one the chords are written in, which a `{transpose}` the file opens with moves before anything is
 * shown: the page, the app bar and the stepper all name the moved one. Typed in from what the page reads, it would be
 * moved a second time, so where the file has one the key field says so.
 */
@Composable
fun SongPlayingDialog(
    userPreferencesFlow: StateFlow<UserPreferences?>,
    playingOverrides: PlayingOverrides,
    setSongPlaying: (target: SongEditTarget, values: Map<Field, String>, offeredValues: Map<Field, String>) -> Deferred<Boolean>?,
    onDismiss: () -> Unit,
    dialog: DialogType.SongPlaying,
) {
    val offeredValues = dialog.values
    val userPreferences by userPreferencesFlow.collectAsStateWithLifecycle()
    val shouldShowChords = userPreferences?.areChordsEnabled != false
    val shouldShowTempo = userPreferences?.isMetronomeEnabled != false
    var values by rememberSaveable(dialog.song.fileName, stateSaver = songPlayingSaver) { mutableStateOf(offeredValues) }
    // Read the way the click reads it, so that a {time: C} is the common time it stands for rather than nothing.
    val timeSignature = remember(values[Field.TIME]) {
        timeSignatureOf(values[Field.TIME]) ?: TimeSignature.COMMON_TIME
    }
    var isKeyWrong by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val confirmOnce = rememberSingleConfirmation()
    val fileTranspose = dialog.song.transpose
    val keyNote = if (fileTranspose == 0) {
        null
    } else {
        pluralTextResource(
            Res.plurals.song_details_playing_key_transposed,
            fileTranspose.absoluteValue,
            transpositionLabel(transposition = fileTranspose, key = null),
        )
    }
    val hasChanges = SONG_PLAYING_FIELDS.any { values[it].orEmpty().trim() != offeredValues[it].orEmpty().trim() }
    CountAsUnsavedForm(hasChanges && !confirmOnce.isConfirmed)
    TextFieldBottomSheet(
        onDismissRequest = onDismiss,
        confirmation = confirmOnce,
        title = stringResource(Res.string.song_details_playing_edit),
        subtitle = songLabel(dialog.song),
        text = { contentPadding ->
            Column(
                modifier = Modifier.fillMaxWidth().fadingTopEdge(scrollState, sheetContainerColor()).bounceVerticalScroll(scrollState).padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (dialog.target is SongEditTarget.File) {
                    Text(
                        text = stringResource(
                            if (dialog.setlistFileName == null) {
                                Res.string.song_details_playing_description_library
                            } else {
                                Res.string.song_details_playing_description_setlist
                            },
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SongPlayingOverridesCard(
                        playingOverrides = playingOverrides,
                        userPreferencesFlow = userPreferencesFlow,
                        song = dialog.song,
                        setlistFileName = dialog.setlistFileName,
                    )
                }
                // A value of a feature switched off is left out rather than shown: the value it holds is kept as the
                // file has it, since only the fields changed are written.
                if (shouldShowChords) {
                    SongKeyField(
                        value = values[Field.KEY].orEmpty(),
                        note = keyNote,
                        isWrong = isKeyWrong,
                        onValueChange = {
                            values = values + (Field.KEY to it)
                            isKeyWrong = false
                        },
                    )
                }
                if (shouldShowChords || shouldShowTempo) {
                    SongDefaultSteppers(
                        valueOf = { values[it] },
                        offeredValueOf = { offeredValues[it].orEmpty() },
                        isCapoShown = shouldShowChords,
                        isTempoShown = shouldShowTempo,
                        onValueChange = { field, value -> values = values + (field to value) },
                    )
                }
                if (shouldShowTempo) {
                    // Named as the Metronome tab names the same picker, as a settings row's title.
                    Text(
                        modifier = Modifier.padding(top = 8.dp),
                        text = stringResource(Field.TIME.label),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TimeSignaturePicker(
                        timeSignature = timeSignature,
                        horizontalPadding = 0.dp,
                        onChange = { values = values + (Field.TIME to it.toString()) },
                    )
                }
            }
        },
        confirmButton = { close ->
            BottomSheetConfirmButton(
                enabled = hasChanges,
                onClick = {
                    isKeyWrong = isKeyRefused(typed = values[Field.KEY].orEmpty(), offered = offeredValues[Field.KEY].orEmpty())
                    if (isKeyWrong) {
                        println("Song defaults refused: no key")
                    } else {
                        confirmOnce(close) { setSongPlaying(dialog.target, values, offeredValues) }
                    }
                },
            ) { Text(stringResource(if (dialog.target is SongEditTarget.EditorDraft) Res.string.done else Res.string.save)) }
        },
    )
}

/**
 * The capo and the tempo side by side, the tempo going under the capo where a large text size leaves no room for both.
 * The steppers keep their length while they are used, so neither moves under the finger.
 *
 * @param offeredValueOf The file's value, which a reset goes back to.
 * @param valueOf The draft's value as it stands when asked, so that steps faster than a frame all count.
 */
@Composable
private fun SongDefaultSteppers(
    valueOf: (Field) -> String?,
    offeredValueOf: (Field) -> String,
    isCapoShown: Boolean,
    isTempoShown: Boolean,
    onValueChange: (Field, String) -> Unit,
) = FlowRow(
    modifier = Modifier.padding(top = 8.dp),
    // As wide as still leaves both on one line on a phone 360 dp wide, where touch makes the steppers their longest.
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
    if (isCapoShown) {
        val setCapo = { fret: Int -> onValueChange(Field.CAPO, capoValueOf(fret = fret, offeredValue = offeredValueOf(Field.CAPO))) }
        SongDefaultStepper(modifier = placement, field = Field.CAPO) {
            CapoControls(
                capo = EffectiveCapo(fret = capoOf(valueOf(Field.CAPO)), songFret = capoOf(offeredValueOf(Field.CAPO))),
                onStep = { frets -> setCapo(capoOf(valueOf(Field.CAPO)) + frets) },
                onReset = { onValueChange(Field.CAPO, offeredValueOf(Field.CAPO)) },
            )
        }
    }
    if (isTempoShown) {
        val setTempo = { bpm: Int -> onValueChange(Field.TEMPO, tempoValueOf(bpm = bpm, offeredValue = offeredValueOf(Field.TEMPO))) }
        SongDefaultStepper(modifier = placement, field = Field.TEMPO) {
            TempoStepper(
                bpm = tempoOf(valueOf(Field.TEMPO)),
                isDefault = valueOf(Field.TEMPO).orEmpty() == offeredValueOf(Field.TEMPO),
                onStep = { delta -> setTempo(tempoOf(valueOf(Field.TEMPO)) + delta) },
                onSet = setTempo,
                onReset = { onValueChange(Field.TEMPO, offeredValueOf(Field.TEMPO)) },
            )
        }
    }
}

/** A value of the sheet set with a stepper, named above it as the time signature is. */
@Composable
private fun SongDefaultStepper(
    modifier: Modifier = Modifier,
    field: Field,
    stepper: @Composable () -> Unit,
) = Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    Text(
        text = stringResource(field.label),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
    stepper()
}

/** Whether the key [typed] over the one [offered] names none: the file's own is left as it is, whatever it says. */
internal fun isKeyRefused(typed: String, offered: String) = typed.isNotBlank() && typed.trim() != offered.trim() &&
    !ChordProTransposer.isKey(ChordProTransposer.typedKey(typed, isLowercaseMinor = false))

/**
 * The key, typed: anything a directive can hold, as the metadata form's fields do, its placeholder-less emptiness being
 * the song declaring no key. A [note] is said under the field, or that it names no key where it [isWrong].
 */
@Composable
private fun SongKeyField(
    value: String,
    note: String?,
    isWrong: Boolean,
    onValueChange: (String) -> Unit,
) {
    var held by rememberFieldValue(value)
    val longest = remember { maxOf(MAX_KEY_LENGTH, value.length) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
        value = held,
        onValueChange = { typed ->
            val before = held.text
            held = held.changedTo(typed, longest, clean = ChordProDirectiveValues::typed)
            if (held.text != before) onValueChange(held.text)
        },
        label = {
            Text(
                text = stringResource(Field.KEY.label),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        isError = isWrong,
        supportingText = (if (isWrong) stringResource(Res.string.song_details_playing_key_error) else note)?.let { { Text(it) } },
        trailingIcon = rememberClearTextButton(isVisible = value.isNotEmpty(), focusRequester = focusRequester, onClear = { onValueChange("") }),
        singleLine = true,
        textStyle = LocalTextStyle.current.forSingleLineField(),
        keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            imeAction = ImeAction.Done,
        ),
    )
}

/** The fields of the sheet, in the order the draft is saved in, which is what Android's saved state takes. */
private val SONG_PLAYING_FIELDS = listOf(
    Field.KEY,
    Field.CAPO,
    Field.TEMPO,
    Field.TIME,
)

private val songPlayingSaver = listSaver<Map<Field, String>, String>(
    save = { values -> SONG_PLAYING_FIELDS.map { values[it].orEmpty() } },
    restore = { saved -> SONG_PLAYING_FIELDS.zip(saved).toMap() },
)

/** Room for the longest key anybody writes (`C#m7b5`), and a little for a mode named in words. */
private const val MAX_KEY_LENGTH = 16
