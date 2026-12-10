/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.groovePicker

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_groove
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.resources.backing_style_built_in
import com.pandulapeter.campfire.presentation.resources.backing_style_from_songs
import com.pandulapeter.campfire.presentation.resources.backing_groove_none_for_meter
import com.pandulapeter.campfire.presentation.resources.backing_groove_no_search_results
import com.pandulapeter.campfire.presentation.resources.backing_groove_search
import com.pandulapeter.campfire.presentation.resources.backing_groove_songs_empty
import com.pandulapeter.campfire.presentation.resources.backing_groove_songs_none_for_meter
import com.pandulapeter.campfire.presentation.resources.field_problem_needs_newer_version
import com.pandulapeter.campfire.presentation.resources.groove_from_scratch
import com.pandulapeter.campfire.presentation.resources.backing_style_yours
import com.pandulapeter.campfire.presentation.resources.backing_groove_yours_empty
import com.pandulapeter.campfire.presentation.resources.backing_style_yours_none_for_meter
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.backing.GrooveChoice
import com.pandulapeter.campfire.presentation.ui.backing.GrooveChoices
import com.pandulapeter.campfire.presentation.ui.backing.GroovePickerTab
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.backing.grooveChoicesMatching
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.HideKeyboardWhenScrolledDown
import com.pandulapeter.campfire.presentation.ui.components.MAX_SEARCH_QUERY_LENGTH
import com.pandulapeter.campfire.presentation.ui.components.RadioListItem
import com.pandulapeter.campfire.presentation.ui.components.ScrollToStartWhenChanged
import com.pandulapeter.campfire.presentation.ui.components.bounceScrollableContent
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.fadingVerticalEdges
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetContentScope
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.DIALOG_CHECKLIST_ROW_INSET
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.SheetFooterFrame
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.retainSheetContentHeight
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import org.jetbrains.compose.resources.painterResource

/**
 * The style pill's sheet: the grooves of the grid's meter in three tabs, the built-ins, the library's own (Yours), and
 * the styles the library's songs define (From songs), each saying so in a line where none is of the meter. The tabs are
 * pinned at the sheet's bottom, as the Preferences' page buttons are ([SheetFooterFrame]), the list scrolling above them.
 * A groove picked is a copy loaded onto the draft, and closes the sheet. The sheet opens on the tab of the groove the
 * draft came from; a groove is marked only while the draft plays it as picked from there, unchanged
 * ([GrooveChoice.isPlayed]). New groove, in the header across from the close button, is there whichever tab is open.
 * A section's picker has none, and leads every tab with the song's groove instead ([onSongsGroovePicked]; a lyric
 * section's, with its grid's, named by [defaultGrooveTitle]). In a song's context it lists starting points
 * ([GrooveStartSheet]): titled so ([title]), the song named under it ([subtitle]), marking nothing, and led on every tab
 * by From scratch ([onFromScratch], an action rather than a result, so a search never hides it) in place of the header's
 * New groove; it opens for browsing, the caret left out of the search. The search over the list narrows the open tab by
 * a groove's name or what tells it apart ([grooveChoicesMatching]), and starts empty each time. It is the tag sheet's
 * field in look and in use: elsewhere the sheet opens with the caret in it; it keeps the tallest height it has had, so
 * that neither a search nor a shorter tab moves the field, and the list starts over at its top with every letter and
 * puts the keyboard away when it is scrolled down. Breadcrumb: a sheet closed without a pick.
 *
 * @param choices Null until the built-ins are read, so that a line saying none fits never flashes in a meter that has some.
 */
@Composable
fun GroovePickerSheet(
    choices: GrooveChoices?,
    style: BackingStyle?,
    origin: GrooveOrigin?,
    timeSignature: TimeSignature,
    normalizeForSearch: (String) -> String,
    onPicked: (GrooveChoice, GroovePickerTab) -> Unit,
    onNewGroove: (() -> Unit)?,
    isSongsGroovePicked: Boolean = false,
    onSongsGroovePicked: (() -> Unit)? = null,
    defaultGrooveTitle: String? = null,
    title: String? = null,
    subtitle: String = "",
    onFromScratch: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    // A plain holder: nothing is drawn of it, the dismissal only reads it.
    val isPicked = remember { booleanArrayOf(false) }
    GroovePickerSheetFrame(
        title = title,
        subtitle = subtitle,
        onNewGroove = onNewGroove,
        onDismiss = {
            if (!isPicked[0]) println("Groove picker closed without a pick")
            onDismiss()
        },
    ) { contentPadding ->
        GroovePickerContent(
            choices = choices,
            style = style,
            origin = origin,
            timeSignature = timeSignature,
            normalizeForSearch = normalizeForSearch,
            onPicked = { choice, tab ->
                isPicked[0] = true
                onPicked(choice, tab)
            },
            songsGroove = onSongsGroovePicked?.let { picked ->
                SongsGroove(
                    title = defaultGrooveTitle ?: stringResource(Res.string.backing_songs_groove),
                    isPicked = isSongsGroovePicked,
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

/** The sheet itself, its title, and the header's New groove. */
@Composable
private fun GroovePickerSheetFrame(
    title: String?,
    subtitle: String,
    onNewGroove: (() -> Unit)?,
    onDismiss: () -> Unit,
    content: @Composable BottomSheetContentScope.(contentPadding: PaddingValues) -> Unit,
) = CampfireBottomSheet(
    title = title ?: stringResource(Res.string.backing_style),
    subtitle = subtitle,
    actions = onNewGroove?.let { newGroove ->
        { close ->
            CampfireIconButton(
                icon = painterResource(Res.drawable.ic_add),
                label = stringResource(Res.string.backing_new_groove),
                onClick = {
                    newGroove()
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
private fun BottomSheetContentScope.GroovePickerContent(
    choices: GrooveChoices?,
    style: BackingStyle?,
    origin: GrooveOrigin?,
    timeSignature: TimeSignature,
    normalizeForSearch: (String) -> String,
    onPicked: (GrooveChoice, GroovePickerTab) -> Unit,
    songsGroove: SongsGroove?,
    onFromScratch: (() -> Unit)?,
    contentPadding: PaddingValues,
) {
    CountAsOverlay()
    var tab by remember { mutableStateOf(openingTabOf(choices, style, origin)) }
    // Kept across the tabs, so that a groove not found in one is looked for in the next by a tap on it.
    var query by rememberSaveable { mutableStateOf("") }
    val sheet = this
    // A starting point is browsed for rather than searched for, so the keyboard stays away until the field is chosen.
    GrooveSearchField(query = query, isFocused = onFromScratch == null, onQueryChange = { query = it })
    SheetFooterFrame(
        modifier = Modifier.weight(1f, fill = false).retainSheetContentHeight(contentPadding),
        isFooterShown = true,
        footer = {
            SegmentedChoice(
                modifier = Modifier.padding(contentPadding.only(bottom = true)).padding(top = 8.dp),
                options = listOf(
                    GroovePickerTab.BUILT_IN to stringResource(Res.string.backing_style_built_in),
                    GroovePickerTab.YOURS to stringResource(Res.string.backing_style_yours),
                    GroovePickerTab.FROM_SONGS to stringResource(Res.string.backing_style_from_songs),
                ),
                selected = tab,
                onSelected = { tab = it },
            )
        },
    ) {
        GroovePickerList(
            choices = choices,
            tab = tab,
            query = query,
            normalizeForSearch = normalizeForSearch,
            style = style,
            origin = origin,
            timeSignature = timeSignature,
            songsGroove = songsGroove,
            onFromScratch = onFromScratch,
            onPicked = onPicked,
            close = sheet::close,
        )
    }
}

/**
 * The search over the list, drawn and behaving as the tag sheet's field: outlined under its label, at that sheet's
 * margin and text size, taking the caret as the sheet opens.
 */
@Composable
private fun GrooveSearchField(query: String, isFocused: Boolean, onQueryChange: (String) -> Unit) {
    val focusRequester = rememberFirstFieldFocusRequester(isFocused = isFocused)
    val keyboardController = LocalSoftwareKeyboardController.current
    ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth().padding(horizontal = FIELD_MARGIN).padding(top = 8.dp).focusRequester(focusRequester),
            value = query,
            onValueChange = { onQueryChange(it.replace("\n", "").take(MAX_SEARCH_QUERY_LENGTH)) },
            label = { Text(stringResource(Res.string.backing_groove_search)) },
            trailingIcon = rememberClearTextButton(isVisible = query.isNotEmpty(), onClear = { onQueryChange("") }),
            singleLine = true,
            // A style's name is as often no word of the keyboard's language, and autocorrect would make one of it.
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
        )
    }
}

/** The row a section's picker leads every tab with: the song's groove (a lyric section's, its grid's). */
private class SongsGroove(
    val title: String,
    val isPicked: Boolean,
    val onPicked: () -> Unit,
)

/**
 * The open tab's grooves of the grid's meter that the search finds, under From scratch where a starting point picker
 * offers it (whatever the search) and the song's groove where a section's picker offers it (shown while the search finds
 * its name too), or the line saying why there are none. A row is keyed by its
 * groove's place in the tab, which a search leaves as it was, so the rows it still finds move together as the tag
 * sheet's do, their radio buttons in line with the field's edge.
 */
@Composable
private fun GroovePickerList(
    choices: GrooveChoices?,
    tab: GroovePickerTab,
    query: String,
    normalizeForSearch: (String) -> String,
    style: BackingStyle?,
    origin: GrooveOrigin?,
    timeSignature: TimeSignature,
    songsGroove: SongsGroove?,
    onFromScratch: (() -> Unit)?,
    onPicked: (GrooveChoice, GroovePickerTab) -> Unit,
    close: () -> Unit,
) {
    val all = when (tab) {
        GroovePickerTab.BUILT_IN -> choices?.builtIns
        GroovePickerTab.YOURS -> choices?.yours
        GroovePickerTab.FROM_SONGS -> choices?.fromSongs
    }
    val fitting = remember(all, timeSignature) { all?.filter { it.style.fits(timeSignature) } }
    val found = remember(all, fitting, query, normalizeForSearch) {
        placesIn(all = all.orEmpty(), part = grooveChoicesMatching(fitting.orEmpty(), query, normalizeForSearch))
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
                    title = stringResource(Res.string.groove_from_scratch),
                    icon = painterResource(Res.drawable.ic_add),
                    horizontalInset = DIALOG_CHECKLIST_ROW_INSET,
                    onClick = {
                        onFromScratch()
                        close()
                    },
                )
            }
        }
        if (songsGroove != null && normalizeForSearch(query) in normalizeForSearch(songsGroove.title)) {
            item(key = SONGS_GROOVE_KEY) {
                RadioListItem(
                    modifier = listItemAnimation(listState).padding(horizontal = DIALOG_CHECKLIST_ROW_INSET),
                    title = songsGroove.title,
                    isSelected = songsGroove.isPicked,
                    onSelected = {
                        songsGroove.onPicked()
                        close()
                    },
                )
            }
        }
        if (fitting != null && found.isEmpty()) {
            item(key = LINE_KEY) {
                GroovePickerLine(
                    modifier = listItemAnimation(listState),
                    text = if (fitting.isEmpty()) {
                        emptyLineOf(tab = tab, isEmpty = all.isNullOrEmpty(), timeSignature = timeSignature)
                    } else {
                        stringResource(Res.string.backing_groove_no_search_results)
                    },
                )
            }
        }
        items(items = found, key = { "${tab.name}-${it.index}" }) { (_, choice) ->
            RadioListItem(
                modifier = listItemAnimation(listState).padding(horizontal = DIALOG_CHECKLIST_ROW_INSET),
                title = choice.style.name,
                // A groove this version cannot play says so in place of what tells it apart.
                description = if (choice.style.needsNewerVersion) stringResource(Res.string.field_problem_needs_newer_version) else choice.description,
                isSelected = choice.isPlayed(style, origin),
                onSelected = {
                    onPicked(choice, tab)
                    close()
                },
            )
        }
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
private fun emptyLineOf(tab: GroovePickerTab, isEmpty: Boolean, timeSignature: TimeSignature) = when (tab) {
    GroovePickerTab.BUILT_IN -> stringResource(Res.string.backing_groove_none_for_meter, timeSignature.toString())
    GroovePickerTab.YOURS -> if (isEmpty) {
        stringResource(Res.string.backing_groove_yours_empty)
    } else {
        stringResource(Res.string.backing_style_yours_none_for_meter, timeSignature.toString())
    }
    GroovePickerTab.FROM_SONGS -> if (isEmpty) {
        stringResource(Res.string.backing_groove_songs_empty)
    } else {
        stringResource(Res.string.backing_groove_songs_none_for_meter, timeSignature.toString())
    }
}

@Composable
private fun GroovePickerLine(modifier: Modifier = Modifier, text: String) = Text(
    modifier = modifier.fillMaxWidth().padding(horizontal = FIELD_MARGIN, vertical = 8.dp),
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** The tab of the groove the draft came from: a library groove's Yours, a song's style From songs, else Built-in. */
private fun openingTabOf(choices: GrooveChoices?, style: BackingStyle?, origin: GrooveOrigin?) = when {
    origin is GrooveOrigin.Library -> GroovePickerTab.YOURS
    origin == null && choices?.fromSongs?.any { it.isPlayed(style, null) } == true -> GroovePickerTab.FROM_SONGS
    else -> GroovePickerTab.BUILT_IN
}

/** What the tag sheet keeps at either side of its field (`TextFieldBottomSheet`), kept here beside this one's. */
private val FIELD_MARGIN = 24.dp

private const val SONGS_GROOVE_KEY = "song"
private const val FROM_SCRATCH_KEY = "scratch"
private const val LINE_KEY = "line"
