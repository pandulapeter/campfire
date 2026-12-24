/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songBacking

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.SongStyleEditing
import com.pandulapeter.campfire.presentation.ui.backing.SongStyleTarget
import com.pandulapeter.campfire.presentation.ui.dialogs.LocalIsDialogCloseRequested
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.workbench.SongStyleSheet

/**
 * The style sheet ([SongBackingControls.styleSheet]), opened on a style of the song or on one new for the section it
 * was opened for ([songStyleTargetOf]): a [SongStyleEditing] over the text the song holds as it opens ([SongStyleWrites.textOf]), built
 * here and started by an effect, gone with the sheet. However the sheet goes (its close button, a swipe, Escape, back, or
 * the screen leaving with it), its loop stops and the styles edited are written once ([SongStyleEditing.close]), as they
 * are when the app is paused meanwhile, through [writes]; the screen then draws the song as after a style picked. Its
 * loop hears the song's tabs as [tabs] reads them, and its ABC tunes as [tunes] heard them. Where the styles come to be
 * edited in place while it is open ([SongBackingControls.inPlace]: the window widened, the Visual pane's side panel
 * arriving), the sheet closes itself, since the two would show one style twice, each from a text of its own, and hands
 * the style it showed over once its edits are written.
 */
@Composable
fun SongStyleSheetHost(
    controls: SongBackingControls?,
    styles: BackingStyles,
    writes: SongStyleWrites,
    controller: MetronomeController,
    tabs: TabPlayer?,
    tunes: Map<Int, PlayableTune>,
) {
    val opening = controls?.styleSheet ?: return
    val builtIns by controls.builtIns.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val names = newStyleNamesOf(sectionLabelOf(opening.pick))
    val editing = remember(opening, builtIns != null) {
        val text = writes.textOf(opening.pick.fileName)
        val read = builtIns
        if (text == null || read == null) {
            null
        } else {
            SongStyleEditing(
                scope = scope,
                fileName = opening.pick.fileName,
                fileText = text,
                playback = opening.pick.playback,
                builtIns = read,
                player = controller.backingPlayer,
                styleName = opening.styleName,
                target = songStyleTargetOf(opening.pick),
                startingPoint = opening.start,
                names = names,
                tabs = tabs,
                tunes = tunes,
            )
        }
    }
    if (editing == null) {
        // The page's text is read before its style chips are drawn, so this is a song whose file went meanwhile.
        LaunchedEffect(opening) {
            println("Song style sheet not opened: the song's text is not read")
            controls.styleSheet = null
        }
        return
    }
    DisposableEffect(editing) {
        editing.start()
        onDispose {
            val shown = editing.session.editedStyleName.value
            editing.close(writes) {
                // Only after the write, as the style may be one made in the sheet, which the song did not hold until now.
                controls.inPlace?.let { edit ->
                    println("Song style sheet's style handed to the side panel")
                    edit(SongStyleOpening(opening.pick, styleName = shown, start = null))
                }
            }
        }
    }
    // Asked as the stack of dialogs asks one of its sheets, so that it slides away, and the sheets over it with it.
    CompositionLocalProvider(LocalIsDialogCloseRequested provides (LocalIsDialogCloseRequested.current || controls.inPlace != null)) {
        SongStyleSheet(
            editing = editing,
            styles = styles,
            onDismiss = { controls.styleSheet = null },
        )
    }
}

/** The section [pick] names, which a style created on its style sheet is given. */
internal fun songStyleTargetOf(pick: SongStylePick) = SongStyleTarget(
    environments = (pick.place as? BackingPlace.Grids)?.environments.orEmpty(),
    sung = (pick.place as? BackingPlace.Sung)?.ordinal,
    timeSignature = pick.timeSignature,
    isAutomatic = !pick.style.isOwn && pick.style.name == null,
    tune = pick.tune,
    tabs = (pick.place as? BackingPlace.Tabs)?.environments.orEmpty(),
)

/**
 * The label the section [pick] names shows, which titles the sheet of its styles and names a new style made for it, or
 * null where it has none.
 */
internal fun sectionLabelOf(pick: SongStylePick): String? = sectionLabelOf(pick.text, pick.place)

/** The label the section at [place] of the song [text] shows, or null where it has none. */
internal fun sectionLabelOf(text: String, place: BackingPlace): String? = when (place) {
    is BackingPlace.Grids -> ChordProGridSections.sectionsOf(text).firstOrNull { it.environment == place.environments.firstOrNull() }?.label
    is BackingPlace.Sung -> ChordProSungSections.sectionsOf(text).firstOrNull { it.sungOver?.ordinal == place.ordinal }?.let { it.sungOver?.name ?: it.label }
    is BackingPlace.Tabs -> ChordProParser.parse(text).blocks.asSequence()
        .filterIsInstance<ChordProBlock.Section>()
        .flatMap { it.lines }
        .firstNotNullOfOrNull { line -> (line as? ChordProLine.Tab)?.takeIf { it.environment in place.environments }?.label }
    // A tune is named by its section's label, else its first title, as a lyric section sung over it names it.
    is BackingPlace.Tune -> ChordProParser.parse(text).let { song ->
        val pieces = ChordProTunes.piecesOf(song)
        ChordProTunes.tunesOf(song).withIndex()
            .firstOrNull { (environment, tune) -> tune.text.trim() == place.text || pieces[environment].any { it.text.trim() == place.text } }
            ?.index?.let(ChordProTunes.namesOf(song)::get)
    }
}?.takeIf { it.isNotBlank() }
