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

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.chart_from_chords
import com.pandulapeter.campfire.presentation.resources.song_details_arranger
import com.pandulapeter.campfire.presentation.resources.song_details_copyright
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_album
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_attachment
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_artist
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_capo
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_comment
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_comment_box
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_comment_italic
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_composer
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_cover_art
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_duration
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_image
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_key
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_key_change
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_language
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_link
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_lyricist
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_more_details
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_subtitle
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_tag
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_tempo
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_time
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_title
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_year
import com.pandulapeter.campfire.presentation.resources.song_editor_players
import com.pandulapeter.campfire.presentation.resources.song_editor_section_abc
import com.pandulapeter.campfire.presentation.resources.song_editor_section_grid
import com.pandulapeter.campfire.presentation.resources.song_editor_section_strum_pattern
import com.pandulapeter.campfire.presentation.resources.song_editor_section_tab
import com.pandulapeter.campfire.presentation.resources.song_editor_tab_any_instrument
import com.pandulapeter.campfire.presentation.ui.chords.chordShapeInstruments
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentLabel
import com.pandulapeter.campfire.presentation.ui.chordProField.TypingRequest
import com.pandulapeter.campfire.presentation.ui.tabs.sheetMusicInstruments
import com.pandulapeter.campfire.presentation.ui.tabs.tabInstruments

/**
 * The insertion rows of the editor's app bar: a button for every directive the parser understands, so that a format
 * whose vocabulary is only ever spelled out in its own documentation can be written without knowing any of it by
 * heart.
 *
 * There are two of them because the two halves are reached for at different moments: the second holds what goes into
 * nearly every line (its chords, the words' formatting, its sections), and the first everything a song needs now and
 * then: what it *is* and how it is played (its title, its key and tempo and the changes of them further down, its
 * tags), then the tabs, grids, sheet music, and comments a song holds a few of at most. The two are kept about as long
 * as each other, so that neither is the one always scrolled through, and what is reached for less often waits behind a
 * menu rather than lengthening its row.
 *
 * Where the caret stands in something with parts or values of its own ([EditorCaretContext]: a grid's row, a chord, a
 * backing directive), the second row offers those instead ([caretContextInsertions]), named by a label at its start.
 *
 * Each row scrolls horizontally rather than wrapping, because the alternative on a phone is four rows of buttons
 * over an editor that is two lines tall. The buttons take no focus ([Modifier.focusProperties]): a toolbar that
 * takes the caret out of the field closes the keyboard under itself on every tap, and the insertion the tap asked
 * for would land wherever the caret used to be.
 *
 * @param shortcuts Which set the rows offer ([EditorShortcuts]): every directive for a song, only what a style and a
 *   chart are written with for a backing draft.
 * @param userPreferences What the Chord shape menu writes a definition with for the instrument picked from it
 *   ([chordShapeInstruments], see `chordShapeInsertion`) and the empty staff the Tab button writes where nothing is
 *   selected ([rememberTabStaff]) are read from, in the field's [notation]; and whether the Backing menu and the
 *   backing's caret contexts are offered, which the Backing tracks switch takes away.
 * @param sheetMusicHeader The lines the Sheet music button writes above the caret where nothing is selected
 *   (`sheetMusicHeader`).
 * @param imagePick What the Image button does. Null where the song may not take a picture (read only mode), which leaves
 *   the button out.
 * @param typingRequest Made after a write that left a value to type ([leavesValueToType]), so that the keyboard comes
 *   up for it even where the user had put it away. Never for the formatting buttons: markup is toggled around what is
 *   there, and with nothing selected its empty pair waits for words as much as a section does.
 *   A section written only scrolls into view, since it may be further down than what the field shows.
 */
@Composable
fun EditorToolbar(
    modifier: Modifier = Modifier,
    textFieldState: TextFieldState,
    shortcuts: EditorShortcuts,
    contentPadding: PaddingValues,
    userPreferences: UserPreferences?,
    notation: UserPreferences.Notation,
    sheetMusicHeader: List<String>,
    imagePick: EditorImagePick?,
    typingRequest: TypingRequest,
) {
    val isBackingShown = userPreferences?.areBackingTracksEnabled != false
    val caretContext by rememberCaretContext(textFieldState, isBackingShown, notation.toChordNotation())
    val builtInStyles by rememberBuiltInStyles()
    val chordShapes = rememberEditorChordShapes(userPreferences, notation)
    val tabStaff = rememberTabStaff(userPreferences, notation)
    val gridMenu = rememberGridMenuActions(textFieldState)
    val backingMenu = rememberBackingMenuActions(textFieldState, typingRequest).takeIf { isBackingShown }
    val caretActions = rememberCaretActions(textFieldState, typingRequest)
    var isNamingSection by rememberSaveable { mutableStateOf(false) }
    val contentScrollState = rememberScrollState()
    val onInsert = onInsert@{ insertion: EditorInsertion ->
        insertion.action?.let { action ->
            action()
            return@onInsert
        }
        val textBefore = textFieldState.text.toString()
        val selectionBefore = textFieldState.selection
        val instrument = insertion.chordShapeInstrument
        if (instrument == null) textFieldState.insert(insertion) else textFieldState.insertChordShape(chordShapes, instrument)
        if (insertion.formatting == null && leavesValueToType(textBefore, selectionBefore, textFieldState.text.toString(), textFieldState.selection)) {
            typingRequest.request()
        } else if (insertion.isSongSection) {
            typingRequest.reveal()
        }
    }
    if (isNamingSection) {
        NamedSectionSheet(onInsert = onInsert, onDismiss = { isNamingSection = false })
    }
    Column(
        modifier = modifier.padding(bottom = TOOLBAR_PADDING),
        verticalArrangement = Arrangement.spacedBy(TOOLBAR_GAP),
    ) {
        EditorToolbarRow(
            groups = metadataInsertions(imagePick?.onAttach, shortcuts) + lineKindInsertions(gridMenu, backingMenu, tabStaff, sheetMusicHeader, imagePick, textFieldState, shortcuts),
            contentPadding = contentPadding,
            onInsert = onInsert,
        )
        // Keyed by the kind alone, so that a value list changing within one context (a chord's suggestions as the caret
        // moves along a line) is redrawn in place rather than faded.
        updateTransition(targetState = caretContext).Crossfade(contentKey = { it::class }) { shownContext ->
            EditorToolbarRow(
                groups = caretContextInsertions(
                    context = shownContext,
                    actions = caretActions,
                    builtIns = builtInStyles,
                    onCell = textFieldState::insertGridCell,
                    onNamedSection = { isNamingSection = true },
                    shortcuts = shortcuts,
                ),
                contentPadding = contentPadding,
                // Kept while another context's buttons stand in, so that coming back finds the row where it was.
                scrollState = if (shownContext == EditorCaretContext.Content) contentScrollState else rememberScrollState(),
                label = caretContextLabel(shownContext),
                onInsert = onInsert,
            )
        }
    }
}

/**
 * What the song says about itself and how it is played: every metadata directive the parser reads and the app then
 * shows somewhere, and the changes of key, tempo, and time signature further down.
 *
 * The metadata does not go to the caret: it belongs to the header and is put there, see `insertIntoHeader`. The title
 * and the artist, which nearly every song names, are buttons of their own; the credits and the rest that some songs
 * name (the subtitle, the composer, the lyricist, the album, the year, the duration, and the cover) wait in one menu
 * after them, in the order a header tends to list them. The directives that can only be true once - a song has one
 * title and came out in one year - take the caret to the line once the file carries one, instead of writing a second
 * (see `ChordProHeader.write`).
 *
 * How the song is played is a group of its own: the key and the capo, the key change, and the tempo and the time
 * signature. The key change is `{transpose}`, which from the caret on moves the chords by the semitones typed into it,
 * counted from the song as it is written, and which the viewer names the new key by; it goes to the caret, so one
 * written above the song's first line is what the directive means there: the transposition of all of it. The tempo
 * and the time signature go into the header the first time, and every later tap writes a change at the caret's line,
 * which the song details screen starts a page with. A `{key}` is not offered that way, since nothing in the app follows
 * a key change written as one; that is what the key change is for.
 *
 * The tags, the languages and the links of a song, which can be added again and again, are a group of their own after
 * them, with the Attach button ([onAttach], left out where it is null) after the links, which it writes beside once the
 * file it picks is kept; the row ends in the [lineKindInsertions].
 * `{new_song}` is left out, since it splits an imported file into several songs and the editor is only ever looking
 * at one of them. A backing draft's [shortcuts] keep only how it is played but the capo, which its written pitch ignores.
 */
@Composable
private fun metadataInsertions(onAttach: (() -> Unit)?, shortcuts: EditorShortcuts): List<List<EditorInsertion>> = if (shortcuts == EditorShortcuts.BACKING) {
    listOf(
        listOf(
            EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_key), name = "key"),
            EditorInsertion.directive(stringResource(Res.string.song_editor_insert_key_change), name = "transpose"),
            EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_tempo), name = "tempo"),
            EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_time), name = "time"),
        ),
    )
} else listOf(
    listOf(
        EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_title), name = "title"),
        EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_artist), name = "artist"),
        EditorInsertion.menu(
            label = stringResource(Res.string.song_editor_insert_more_details),
            choices = listOf(
                EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_subtitle), name = "subtitle"),
                EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_composer), name = "composer"),
                EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_lyricist), name = "lyricist"),
                EditorInsertion.metadata(stringResource(Res.string.song_details_arranger), name = "arranger"),
                EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_album), name = "album"),
                EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_year), name = "year"),
                EditorInsertion.metadata(stringResource(Res.string.song_details_copyright), name = "copyright"),
                EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_duration), name = "duration"),
                EditorInsertion.meta(stringResource(Res.string.song_editor_insert_cover_art), key = "cover"),
            ),
        ),
    ),
    listOf(
        EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_key), name = "key"),
        EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_capo), name = "capo"),
        EditorInsertion.directive(stringResource(Res.string.song_editor_insert_key_change), name = "transpose"),
        EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_tempo), name = "tempo"),
        EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_time), name = "time"),
    ),
    listOfNotNull(
        EditorInsertion.metadata(stringResource(Res.string.song_editor_insert_tag), name = "tag"),
        EditorInsertion.meta(stringResource(Res.string.song_editor_insert_language), key = "language"),
        EditorInsertion.meta(stringResource(Res.string.song_editor_insert_link), key = "link"),
        onAttach?.let { EditorInsertion.action(stringResource(Res.string.song_editor_insert_attachment), action = it) },
    ),
)

/**
 * The other ways of writing lines down, which a song holds a few of at most and so belong to the first row: grids, then
 * tablature and sheet music (an `abc` block, labelled as the reader's section is, for what it holds rather than for the
 * notation it is written in) side by side, as the two that ask whom they are for, and the three kinds of comment as one
 * menu, a plain comment being the one usually wanted.
 *
 * Grids, tablature, and sheet music are a group of their own rather than more sections, because that is what they
 * are: a `{start_of_tab}` says how the next few lines are written and can open inside a solo or a verse without
 * breaking it in two, see [SectionType][com.pandulapeter.campfire.chordpro.model.SectionType].
 *
 * The Grid button asks whether the grid is of chords or a strum pattern, which starts as an empty row ([strumPatternEdit]),
 * and offers Chart from chords, a grid of the chords of the section at the caret written after it ([chartFromChordsOf]);
 * see [GridMenuActions]. The Backing menu after it ([backingMenu], null while the Backing tracks switch is off) starts
 * each part of a backing, whose values the second row then offers ([BackingMenuActions]).
 *
 * The Tab button first asks what the tab is for: any instrument, which writes a plain `{start_of_tab}`, or one of the
 * instruments with frets ([tabInstruments]), whose id becomes its selector (`{start_of_tab-ukulele}`), so that of the
 * tabs written one after the other for several instruments each player is shown theirs. A tab with nothing selected
 * starts as an empty staff of one bar ([tabStaff]) — the picked instrument's strings in standard tuning, the player's
 * own instrument's for any — named, so that the file says what it is written in for whoever reads it in another
 * tuning or on another instrument; with something selected, which is most likely a tab pasted in, it only puts the
 * environment around it. Sheet music likewise asks whom the tune is for, any instrument or one of
 * [sheetMusicInstruments], the readers of notation among them, starts an empty block with the header a tune needs to be
 * drawn (`sheetMusicHeader`), and only wraps a selection. A picture ([imagePick]) is a line of its own too, after them.
 * The row ends in Who it’s for ([EditorPlayersButton]), after the comments it mostly marks: who the directive or the
 * section at the caret of [textFieldState] is for.
 * A backing draft's [shortcuts] keep the Grid and Backing menus alone: nothing on the Backing screen plays or shows the rest.
 */
@Composable
private fun lineKindInsertions(
    gridMenu: GridMenuActions,
    backingMenu: BackingMenuActions?,
    tabStaff: (UserPreferences.Instrument?) -> List<String>,
    sheetMusicHeader: List<String>,
    imagePick: EditorImagePick?,
    textFieldState: TextFieldState,
    shortcuts: EditorShortcuts,
): List<List<EditorInsertion>> = listOf(
    if (shortcuts == EditorShortcuts.BACKING) listOfNotNull(gridInsertion(gridMenu), backingMenu?.let { backingMenuInsertion(it) }) else listOfNotNull(
        gridInsertion(gridMenu),
        backingMenu?.let { backingMenuInsertion(it) },
        EditorInsertion.menu(
            label = stringResource(Res.string.song_editor_section_tab),
            choices = listOf(EditorInsertion.tab(stringResource(Res.string.song_editor_tab_any_instrument), selector = null, staff = tabStaff(null))) +
                tabInstruments.map { instrument -> EditorInsertion.tab(instrumentLabel(instrument), selector = instrument.id, staff = tabStaff(instrument)) },
        ),
        EditorInsertion.menu(
            label = stringResource(Res.string.song_editor_section_abc),
            choices = listOf(EditorInsertion.sheetMusic(stringResource(Res.string.song_editor_tab_any_instrument), selector = null, header = sheetMusicHeader)) +
                sheetMusicInstruments.map { instrument -> EditorInsertion.sheetMusic(instrumentLabel(instrument), selector = instrument.id, header = sheetMusicHeader) },
        ),
        imagePick?.let { EditorInsertion.image(stringResource(Res.string.song_editor_insert_image), imagePick = it) },
        EditorInsertion.menu(
            label = stringResource(Res.string.song_editor_insert_comment),
            choices = listOf(
                EditorInsertion.comment(stringResource(Res.string.song_editor_insert_comment), name = "comment"),
                EditorInsertion.comment(stringResource(Res.string.song_editor_insert_comment_italic), name = "comment_italic"),
                EditorInsertion.comment(stringResource(Res.string.song_editor_insert_comment_box), name = "comment_box"),
            ),
        ),
        EditorInsertion.players(stringResource(Res.string.song_editor_players), textFieldState),
    ),
)

/** The Grid menu: a grid of chords, a strum pattern, or Chart from chords ([GridMenuActions]). */
@Composable
private fun gridInsertion(gridMenu: GridMenuActions) = EditorInsertion.menu(
    label = stringResource(Res.string.song_editor_section_grid),
    choices = listOf(
        EditorInsertion.section(stringResource(Res.string.song_editor_section_grid), name = "grid"),
        EditorInsertion.action(stringResource(Res.string.song_editor_section_strum_pattern), action = gridMenu.onStrumPattern),
        EditorInsertion.action(stringResource(Res.string.chart_from_chords), action = gridMenu.onChartFromChords),
    ),
)
