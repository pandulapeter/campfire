/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.labels

import com.pandulapeter.campfire.chordpro.text.Graphemes
import com.pandulapeter.campfire.chordpro.text.asSingleLine
import com.pandulapeter.campfire.presentation.ui.components.SearchHighlightScope
import androidx.compose.material3.LocalTextStyle
import com.pandulapeter.campfire.presentation.ui.components.WholeWordText
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.songInfo.label
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.DIALOG_CHECKLIST_ROW_INSET
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.followSheetGrowth
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.reachingDialogEdges
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongLanguage
import com.pandulapeter.campfire.data.model.preferences.LabelSortingMode
import com.pandulapeter.campfire.presentation.localization.currentLanguage
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_languages_edit
import com.pandulapeter.campfire.presentation.resources.song_details_language_no_search_results
import com.pandulapeter.campfire.presentation.resources.song_details_language_search
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import kotlinx.coroutines.flow.StateFlow
import com.pandulapeter.campfire.presentation.ui.components.checklist.CheckboxListItem
import com.pandulapeter.campfire.presentation.ui.components.HideKeyboardWhenScrolledDown
import com.pandulapeter.campfire.presentation.ui.components.labels.LabelSortingToggle
import com.pandulapeter.campfire.presentation.ui.components.MAX_SEARCH_QUERY_LENGTH
import com.pandulapeter.campfire.presentation.ui.components.checklist.KeepChecklistRowsInPlace
import com.pandulapeter.campfire.presentation.ui.components.checklist.checklistItems
import com.pandulapeter.campfire.presentation.ui.components.checklist.rememberChecklistOrder
import com.pandulapeter.campfire.presentation.ui.components.ScrollToStartWhenChanged
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import com.pandulapeter.campfire.presentation.ui.components.labels.PickableLanguage
import com.pandulapeter.campfire.presentation.ui.components.labels.pickableLanguages
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.components.bounceScrollableContent
import com.pandulapeter.campfire.presentation.ui.components.FieldLabel

/**
 * The languages of one song or of several, each tap written as it happens, with no Save to forget: a language is undone
 * by tapping it again. Over several songs a language only some of them are sung in is half ticked, and stays so in
 * every file unless it is tapped ([BulkLabelDraft]).
 *
 * The list is ordered by the name the platform gives each language in the language the app is set to (see
 * [languageName]), under a selected group of the checked ones ([ChecklistOrder]), which a language checked later joins
 * as a copy while the row itself stays where it was tapped.
 *
 * What is listed before anything is typed is what can be named, plus the languages the song and the library already
 * use. Ordered by usage, the library's come first, most used first: the next song to be filed is far likelier to be in
 * one of them than in any of the six hundred the library has never held. Ordered alphabetically, they are among the
 * rest, since that order is asked for by somebody who looks a language up by its name. Everything else — on the web that is most languages, see
 * [pickableLanguages] — is found by typing its code, which is also what such a row is labelled with. A language
 * nobody can name is still a language the file can be filed under, and the code is the one thing the app always
 * knows about it.
 *
 * The keyboard's Search ticks the only language left by what is typed, and puts the keyboard away.
 *
 * @param sheetKey What the draft is kept under across a recreated Activity: the sheet it belongs to.
 * @param onChange Called after every tap with the draft and the code of the row it changed.
 */
@Composable
internal fun LanguagesSheet(
    libraryLanguagesFlow: StateFlow<List<SongLanguage>>,
    preferencesController: PreferencesController,
    songRenderer: SongRenderer,
    songs: List<Song>,
    sheetKey: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onChange: (draft: BulkLabelDraft, code: String) -> Unit,
) {
    val appLanguageCode = currentLanguage.value.code
    val libraryLanguages by libraryLanguagesFlow.collectAsStateWithLifecycle()
    val userPreferences by preferencesController.userPreferences.collectAsStateWithLifecycle()
    val sortingMode = userPreferences?.languageSortingMode ?: LabelSortingMode.BY_USAGE
    var query by rememberSaveable { mutableStateOf("") }
    // Saved, since the sheet outlives a recreated Activity and a row's next tap is written relative to it.
    var draft by rememberSaveable(sheetKey, stateSaver = BulkLabelDraft.saver) { mutableStateOf(BulkLabelDraft.of(songs.map { it.languages })) }
    val heldLibraryCodes = remember(sortingMode) { libraryLanguages.map { it.code } }
    val languages = remember(songs, libraryLanguages, heldLibraryCodes, appLanguageCode, sortingMode) {
        val declared = songs.flatMap { it.languages }.distinct()
        val libraryCodes = libraryLanguages.map { it.code }.filterNot { it == SongLanguage.UNKNOWN }.inHeldOrder(heldLibraryCodes)
        val pickable = pickableLanguages(appLanguageCode = appLanguageCode, alsoOffer = declared + libraryCodes, normalize = songRenderer::normalize)
        val leading = when (sortingMode) {
            LabelSortingMode.BY_USAGE -> libraryCodes.distinct()
            LabelSortingMode.ALPHABETICAL -> emptyList()
        }
        leading.mapNotNull { code -> pickable.firstOrNull { it.code == code } } + pickable.filterNot { it.code in leading }
    }
    val focusRequester = rememberFirstFieldFocusRequester()
    val matches = remember(languages, query) { languagesMatching(languages, query, songRenderer) }
    val languageOrder = rememberChecklistOrder(draft.checkedKeys, listOf(sortingMode, query, appLanguageCode))
    val languageLayout = remember(matches, languageOrder) { languageOrder.layout(matches) { it.code } }
    TextFieldBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.song_details_languages_edit),
        subtitle = subtitle,
        retainHeight = true,
        startButton = {
            LabelSortingToggle(sortingMode = sortingMode, onSortingModeSelected = preferencesController::setLanguageSortingMode)
        },
        text = { contentPadding ->
            val keyboardController = LocalSoftwareKeyboardController.current
            Column {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    value = query,
                    onValueChange = { query = Graphemes.take(it.asSingleLine(), MAX_SEARCH_QUERY_LENGTH) },
                    label = { FieldLabel(stringResource(Res.string.song_details_language_search)) },
                    trailingIcon = rememberClearTextButton(isVisible = query.isNotEmpty(), onClear = { query = "" }),
                    singleLine = true,
                    textStyle = LocalTextStyle.current.forSingleLineField(),
                    // What is typed here is as often a code as a name, and autocorrect would make a word of either.
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            matches.singleOrNull()?.code?.takeIf { query.isNotBlank() && draft.stateOf(it) != ToggleableState.On }?.let { code ->
                                draft = draft.checked(code)
                                onChange(draft, code)
                            }
                            keyboardController?.hide()
                        },
                    ),
                )
                if (matches.isEmpty()) {
                    WholeWordText(
                        modifier = Modifier.padding(top = 16.dp),
                        text = stringResource(Res.string.song_details_language_no_search_results),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val listState = rememberLazyListState()
                    HideKeyboardWhenScrolledDown(listState)
                    ScrollToStartWhenChanged(listState = listState, key = sortingMode to query, contents = matches)
                    KeepChecklistRowsInPlace(listState, languageLayout)
                    LazyColumn(
                        modifier = Modifier.bounceScrollableContent(listState)
                            .padding(top = 8.dp)
                            .reachingDialogEdges()
                            .weight(1f, fill = false)
                            .fadingTopEdge(listState, sheetContainerColor())
                            .followSheetGrowth(),
                        contentPadding = contentPadding,
                        state = listState,
                    ) {
                        checklistItems(
                            items = matches,
                            order = languageOrder,
                            key = { it.code },
                            listState = listState,
                            horizontalInset = DIALOG_CHECKLIST_ROW_INSET,
                        ) { language ->
                            SearchHighlightScope(query = query, normalizeForSearch = songRenderer::normalizeForSearch) {
                                CheckboxListItem(
                                    modifier = listItemAnimation(listState),
                                    title = language.label,
                                    // The code is under the name, and is the name itself where there is none to put above it.
                                    description = language.name?.let { language.code.uppercase() },
                                    state = draft.stateOf(language.code),
                                    horizontalInset = DIALOG_CHECKLIST_ROW_INSET,
                                    onClick = {
                                        draft = draft.toggled(language.code)
                                        onChange(draft, language.code)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
    )
}

/** The [languages] that [query] finds by name or code, those the sheet lists unasked where nothing is typed. */
private fun languagesMatching(languages: List<PickableLanguage>, query: String, songRenderer: SongRenderer): List<PickableLanguage> {
    val normalizedQuery = songRenderer.normalize(query)
    if (normalizedQuery.isEmpty()) return languages.filter { it.isListed }
    // What was typed may be a code, and not the one the library files the language under: `HUN`, `hu-HU` and `hu` all name
    // Hungarian, and whichever of them a reader knows has to find the single row that is.
    val queryCode = songRenderer.languageCode(query)
    return languages.filter { it.code == queryCode || normalizedQuery in it.sortKey || it.code.startsWith(normalizedQuery) }
}
