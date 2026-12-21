/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.stylePicker

import com.pandulapeter.campfire.presentation.ui.components.SearchHighlightScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.resources.backing_style_built_in
import com.pandulapeter.campfire.presentation.resources.backing_style_name
import com.pandulapeter.campfire.presentation.resources.backing_style_from_songs
import com.pandulapeter.campfire.presentation.resources.backing_style_no_search_results
import com.pandulapeter.campfire.presentation.resources.backing_style_none_for_meter
import com.pandulapeter.campfire.presentation.resources.backing_style_search
import com.pandulapeter.campfire.presentation.resources.backing_style_songs_empty
import com.pandulapeter.campfire.presentation.resources.backing_style_songs_none_for_meter
import com.pandulapeter.campfire.presentation.resources.backing_style_yours
import com.pandulapeter.campfire.presentation.resources.backing_style_yours_empty
import com.pandulapeter.campfire.presentation.resources.backing_style_yours_none_for_meter
import com.pandulapeter.campfire.presentation.resources.backing_new_style
import com.pandulapeter.campfire.presentation.resources.style_default
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.delete_style
import com.pandulapeter.campfire.presentation.resources.delete_style_confirmation
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.field_problem_needs_newer_version
import com.pandulapeter.campfire.presentation.resources.style_from_scratch
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.rename_style
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.StyleChoice
import com.pandulapeter.campfire.presentation.ui.backing.StyleChoices
import com.pandulapeter.campfire.presentation.ui.backing.StylePickerTab
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.backing.styleChoicesMatching
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.HideKeyboardWhenScrolledDown
import com.pandulapeter.campfire.presentation.ui.components.RadioListItem
import com.pandulapeter.campfire.presentation.ui.components.ScrollToStartWhenChanged
import com.pandulapeter.campfire.presentation.ui.components.bounceScrollableContent
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.fadingVerticalEdges
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.dialogs.ConfirmationDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetContentScope
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.DIALOG_CHECKLIST_ROW_INSET
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.SheetFooterFrame
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.retainSheetContentHeight
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.workbench.StyleNameSheet
import org.jetbrains.compose.resources.painterResource

/**
 * The style pill's sheet: the styles of the grid's meter in three tabs, the built-ins, the library's own (Yours), and
 * the styles the library's songs define (From songs), each saying so in a line where none is of the meter. The tabs are
 * pinned at the sheet's bottom, as the Preferences' page buttons are ([SheetFooterFrame]), the list scrolling above them.
 * A style picked is a copy loaded onto the draft, and closes the sheet. The sheet opens on the tab of the style the
 * draft came from; a style is marked only while the draft plays it as picked from there, unchanged
 * ([StyleChoice.isPlayed]). New style, in the header across from the close button, is there whichever tab is open.
 * A section's picker has none, and leads every tab with the song's style instead ([onSongsStylePicked]; a lyric
 * section's, with its grid's, named by [defaultStyleTitle]). In a song's context it lists starting points
 * ([StyleStartSheet]): titled so ([title]), the song named under it ([subtitle]), marking nothing, and led on every tab
 * by From scratch ([onFromScratch], an action rather than a result, so a search never hides it) in place of the header's
 * New style. The search over the list narrows the open tab by a style's name or what tells it apart
 * ([styleChoicesMatching]), and starts empty each time. It is the tag sheet's field in look, but the sheet always opens
 * for browsing, the caret left out of the search; it keeps the tallest height it has had, so
 * that neither a search nor a shorter tab moves the field, and the list starts over at its top with every letter and
 * puts the keyboard away when it is scrolled down. A library style's row on Yours ends in a menu renaming or deleting
 * the style ([libraryStyles], [LibraryStyleRowMenu]; none in read only mode), its questions asked over the picker,
 * which stays open.
 * Breadcrumb: a sheet closed without a pick.
 *
 * @param choices Null until the built-ins are read, so that a line saying none fits never flashes in a meter that has some.
 */
@Composable
fun StylePickerSheet(
    choices: StyleChoices?,
    style: BackingStyle?,
    origin: StyleOrigin?,
    timeSignature: TimeSignature,
    normalizeForSearch: (String) -> String,
    onPicked: (StyleChoice, StylePickerTab) -> Unit,
    onNewStyle: (() -> Unit)?,
    libraryStyles: BackingStyles?,
    isSongsStylePicked: Boolean = false,
    onSongsStylePicked: (() -> Unit)? = null,
    defaultStyleTitle: String? = null,
    title: String? = null,
    subtitle: String = "",
    onFromScratch: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    // A plain holder: nothing is drawn of it, the dismissal only reads it.
    val isPicked = remember { booleanArrayOf(false) }
    StylePickerSheetFrame(
        title = title,
        subtitle = subtitle,
        onNewStyle = onNewStyle,
        onDismiss = {
            if (!isPicked[0]) println("Style picker closed without a pick")
            onDismiss()
        },
    ) { contentPadding ->
        StylePickerContent(
            choices = choices,
            style = style,
            origin = origin,
            timeSignature = timeSignature,
            normalizeForSearch = normalizeForSearch,
            libraryStyles = libraryStyles,
            onPicked = { choice, tab ->
                isPicked[0] = true
                onPicked(choice, tab)
            },
            songsStyle = onSongsStylePicked?.let { picked ->
                SongsStyle(
                    title = defaultStyleTitle ?: stringResource(Res.string.style_default),
                    isPicked = isSongsStylePicked,
                    onPicked = {
                        isPicked[0] = true
                        picked()
                    },
                )
            },
            onFromScratch = onFromScratch?.let { fromScratch ->
                {
                    isPicked[0] = true
                    fromScratch()
                }
            },
            contentPadding = contentPadding,
        )
    }
}

/** The sheet itself, its title, and the header's New style. */
@Composable
private fun StylePickerSheetFrame(
    title: String?,
    subtitle: String,
    onNewStyle: (() -> Unit)?,
    onDismiss: () -> Unit,
    content: @Composable BottomSheetContentScope.(contentPadding: PaddingValues) -> Unit,
) = CampfireBottomSheet(
    title = title ?: stringResource(Res.string.backing_style),
    subtitle = subtitle,
    actions = onNewStyle?.let { newStyle ->
        { close ->
            CampfireIconButton(
                icon = painterResource(Res.drawable.ic_add),
                label = stringResource(Res.string.backing_new_style),
                onClick = {
                    newStyle()
                    close()
                },
            )
        }
    },
    onDismiss = onDismiss,
    content = content,
)

/** The search, the open tab's list, and the tabs. */
@Composable
private fun BottomSheetContentScope.StylePickerContent(
    choices: StyleChoices?,
    style: BackingStyle?,
    origin: StyleOrigin?,
    timeSignature: TimeSignature,
    normalizeForSearch: (String) -> String,
    libraryStyles: BackingStyles?,
    onPicked: (StyleChoice, StylePickerTab) -> Unit,
    songsStyle: SongsStyle?,
    onFromScratch: (() -> Unit)?,
    contentPadding: PaddingValues,
) {
    CountAsOverlay()
    // The draft's style normalized once, as every choice is, for the rows to compare theirs with.
    val played = remember(style) { style?.normalized() }
    var tab by rememberSaveable { mutableStateOf(openingTabOf(choices, played, origin)) }
    // Kept across the tabs, so that a style not found in one is looked for in the next by a tap on it.
    var query by rememberSaveable { mutableStateOf("") }
    val sheet = this
    // A style is browsed for rather than searched for, so the keyboard stays away from the list until the field is chosen.
    StyleSearchField(query = query, label = stringResource(Res.string.backing_style_search), isFocused = false, onQueryChange = { query = it })
    SheetFooterFrame(
        modifier = Modifier.weight(1f, fill = false).retainSheetContentHeight(contentPadding),
        isFooterShown = true,
        footer = {
            SegmentedChoice(
                modifier = Modifier.padding(contentPadding.only(bottom = true)).padding(top = 8.dp),
                options = listOf(
                    StylePickerTab.BUILT_IN to stringResource(Res.string.backing_style_built_in),
                    StylePickerTab.YOURS to stringResource(Res.string.backing_style_yours),
                    StylePickerTab.FROM_SONGS to stringResource(Res.string.backing_style_from_songs),
                ),
                selected = tab,
                onSelected = { tab = it },
            )
        },
    ) {
        SearchHighlightScope(query = query, normalizeForSearch = normalizeForSearch) {
            StylePickerList(
                choices = choices,
                tab = tab,
                query = query,
                normalizeForSearch = normalizeForSearch,
                played = played,
                origin = origin,
                timeSignature = timeSignature,
                songsStyle = songsStyle,
                onFromScratch = onFromScratch,
                libraryStyles = libraryStyles,
                onPicked = onPicked,
                close = sheet::close,
            )
        }
    }
}

/** The row a section's picker leads every tab with: the song's style (a lyric section's, its grid's). */
private class SongsStyle(
    val title: String,
    val isPicked: Boolean,
    val onPicked: () -> Unit,
)

/**
 * The open tab's styles of the grid's meter that the search finds, under From scratch where a starting point picker
 * offers it (whatever the search) and the song's style where a section's picker offers it (shown while the search finds
 * its name too), or the line saying why there are none. A row is keyed by its
 * style's place in the tab, which a search leaves as it was, so the rows it still finds move together as the tag
 * sheet's do, their radio buttons in line with the field's edge.
 */
@Composable
private fun StylePickerList(
    choices: StyleChoices?,
    tab: StylePickerTab,
    query: String,
    normalizeForSearch: (String) -> String,
    played: BackingStyle?,
    origin: StyleOrigin?,
    timeSignature: TimeSignature,
    songsStyle: SongsStyle?,
    onFromScratch: (() -> Unit)?,
    libraryStyles: BackingStyles?,
    onPicked: (StyleChoice, StylePickerTab) -> Unit,
    close: () -> Unit,
) {
    // Held here rather than in a row, which a rename or a sync can dispose of while its question is up.
    var asked by remember { mutableStateOf<LibraryStyleQuestion?>(null) }
    if (libraryStyles != null) asked?.let { question -> LibraryStyleQuestionHost(question = question, styles = libraryStyles, onDone = { asked = null }) }
    // Read only mode hides every write to the library, a library style's Rename and Delete among them.
    val canChangeLibrary = libraryStyles != null && libraryStyles.isLibraryReadOnly.collectAsStateWithLifecycle().value.not()
    val all = when (tab) {
        StylePickerTab.BUILT_IN -> choices?.builtIns
        StylePickerTab.YOURS -> choices?.yours
        StylePickerTab.FROM_SONGS -> choices?.fromSongs
    }
    val fitting = remember(all, timeSignature) { all?.filter { it.style.fits(timeSignature) } }
    val found = remember(all, fitting, query, normalizeForSearch) {
        placesIn(all = all.orEmpty(), part = styleChoicesMatching(fitting.orEmpty(), query, normalizeForSearch))
    }
    val listState = rememberLazyListState()
    HideKeyboardWhenScrolledDown(listState)
    ScrollToStartWhenChanged(listState = listState, key = tab to query, contents = found)
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .bounceScrollableContent(listState)
            .padding(top = 8.dp)
            .fadingVerticalEdges(listState, sheetContainerColor()),
        contentPadding = PaddingValues(bottom = 8.dp),
        state = listState,
    ) {
        if (onFromScratch != null) {
            item(key = FROM_SCRATCH_KEY) {
                ActionListItem(
                    modifier = listItemAnimation(listState),
                    title = stringResource(Res.string.style_from_scratch),
                    icon = painterResource(Res.drawable.ic_add),
                    horizontalInset = DIALOG_CHECKLIST_ROW_INSET,
                    onClick = {
                        onFromScratch()
                        close()
                    },
                )
            }
        }
        if (songsStyle != null && normalizeForSearch(query) in normalizeForSearch(songsStyle.title)) {
            item(key = SONGS_STYLE_KEY) {
                RadioListItem(
                    modifier = listItemAnimation(listState).padding(horizontal = DIALOG_CHECKLIST_ROW_INSET),
                    title = songsStyle.title,
                    isSelected = songsStyle.isPicked,
                    onSelected = {
                        songsStyle.onPicked()
                        close()
                    },
                )
            }
        }
        if (fitting != null && found.isEmpty()) {
            item(key = LINE_KEY) {
                StylePickerLine(
                    modifier = listItemAnimation(listState),
                    text = if (fitting.isEmpty()) {
                        emptyLineOf(tab = tab, isEmpty = all.isNullOrEmpty(), timeSignature = timeSignature)
                    } else {
                        stringResource(Res.string.backing_style_no_search_results)
                    },
                )
            }
        }
        items(items = found, key = { "${tab.name}-${it.index}" }, contentType = { STYLE_CONTENT_TYPE }) { (_, choice) ->
            RadioListItem(
                modifier = listItemAnimation(listState).padding(horizontal = DIALOG_CHECKLIST_ROW_INSET),
                title = choice.style.name,
                // A style this version cannot play says so in place of what tells it apart.
                description = if (choice.style.needsNewerVersion) stringResource(Res.string.field_problem_needs_newer_version) else choice.description,
                isSelected = choice.isPlayed(played, origin),
                trailingContent = (choice.origin as? StyleOrigin.Library)?.takeIf { canChangeLibrary }?.let { library ->
                    {
                        LibraryStyleRowMenu(
                            onRename = { asked = LibraryStyleQuestion(fileName = library.fileName, name = choice.style.name, isDelete = false) },
                            onDelete = { asked = LibraryStyleQuestion(fileName = library.fileName, name = choice.style.name, isDelete = true) },
                        )
                    }
                },
                onSelected = {
                    onPicked(choice, tab)
                    close()
                },
            )
        }
    }
}

/** A library style's Rename style or Delete style ([isDelete]) asked about: the style in [fileName], named [name]. */
private data class LibraryStyleQuestion(val fileName: String, val name: String, val isDelete: Boolean)

/**
 * [question] asked over the picker: the style's new name, its own offered (a name another library style has or a
 * reserved one refused), or whether to delete it, which songs playing it survive with their own copy.
 */
@Composable
private fun LibraryStyleQuestionHost(question: LibraryStyleQuestion, styles: BackingStyles, onDone: () -> Unit) {
    if (question.isDelete) {
        ConfirmationDialog(
            title = stringResource(Res.string.delete_style),
            text = textResource(Res.string.delete_style_confirmation, question.name),
            confirmLabel = stringResource(Res.string.delete),
            onDismiss = {
                println("Backing library style delete cancelled")
                onDone()
            },
            onConfirm = {
                styles.delete(question.fileName)
                onDone()
            },
        )
    } else {
        StyleNameSheet(
            title = stringResource(Res.string.rename_style),
            label = stringResource(Res.string.backing_style_name),
            name = question.name,
            confirmLabel = stringResource(Res.string.done),
            isNameFree = { styles.isLibraryNameFree(it, exceptFileName = question.fileName) },
            isNameReserved = ChordProBacking::isReservedName,
            onNamed = { name ->
                if (name != question.name) styles.rename(fileName = question.fileName, name = name)
                onDone()
            },
            onDismiss = onDone,
        )
    }
}

/** The items of [part], which holds some of [all]'s in their order, each with its place in [all]. */
private fun <T> placesIn(all: List<T>, part: List<T>): List<IndexedValue<T>> {
    var place = 0
    return part.map { item ->
        while (all[place] !== item) place++
        IndexedValue(place++, item)
    }
}

/** The line a tab shows in place of its list: that it holds nothing yet, or nothing of the grid's meter. */
@Composable
private fun emptyLineOf(tab: StylePickerTab, isEmpty: Boolean, timeSignature: TimeSignature) = when (tab) {
    StylePickerTab.BUILT_IN -> stringResource(Res.string.backing_style_none_for_meter, timeSignature.toString())
    StylePickerTab.YOURS -> if (isEmpty) {
        stringResource(Res.string.backing_style_yours_empty)
    } else {
        stringResource(Res.string.backing_style_yours_none_for_meter, timeSignature.toString())
    }
    StylePickerTab.FROM_SONGS -> if (isEmpty) {
        stringResource(Res.string.backing_style_songs_empty)
    } else {
        stringResource(Res.string.backing_style_songs_none_for_meter, timeSignature.toString())
    }
}

/** The tab of the style the draft came from: a library style's Yours, a song's style From songs, else Built-in. */
private fun openingTabOf(choices: StyleChoices?, played: BackingStyle?, origin: StyleOrigin?) = when {
    origin is StyleOrigin.Library -> StylePickerTab.YOURS
    origin == null && choices?.fromSongs?.any { it.isPlayed(played, null) } == true -> StylePickerTab.FROM_SONGS
    else -> StylePickerTab.BUILT_IN
}

private const val SONGS_STYLE_KEY = "song"
private const val FROM_SCRATCH_KEY = "scratch"
private const val LINE_KEY = "line"
private const val STYLE_CONTENT_TYPE = "style"
