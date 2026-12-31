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

import com.pandulapeter.campfire.presentation.ui.components.labels.TagColor
import androidx.compose.ui.state.ToggleableState
import com.pandulapeter.campfire.presentation.ui.components.SearchHighlightScope
import androidx.compose.material3.LocalTextStyle
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.songInfo.label
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.DIALOG_CHECKLIST_ROW_INSET
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.chordpro.text.asSingleLine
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.LabelSortingMode
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.song_details_tag_create
import com.pandulapeter.campfire.presentation.resources.song_details_tags_manage
import com.pandulapeter.campfire.presentation.resources.song_details_tags_search
import com.pandulapeter.campfire.data.model.song.Tag
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import kotlinx.coroutines.flow.StateFlow
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.checklist.CheckboxListItem
import com.pandulapeter.campfire.presentation.ui.components.HideKeyboardWhenScrolledDown
import com.pandulapeter.campfire.presentation.ui.components.labels.LabelSortingToggle
import com.pandulapeter.campfire.presentation.ui.components.checklist.KeepChecklistRowsInPlace
import com.pandulapeter.campfire.presentation.ui.components.checklist.checklistItems
import com.pandulapeter.campfire.presentation.ui.components.checklist.rememberChecklistOrder
import com.pandulapeter.campfire.presentation.ui.components.labels.tagColorOf
import com.pandulapeter.campfire.presentation.ui.components.ScrollToStartWhenChanged
import com.pandulapeter.campfire.presentation.ui.components.FieldTextSaver
import com.pandulapeter.campfire.presentation.ui.components.changedTo
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.ui.components.bounceScrollableContent
import com.pandulapeter.campfire.presentation.ui.components.FieldLabel
import org.jetbrains.compose.resources.painterResource

/**
 * Every tag of one song or of several, managed in one place: the library's tags as a checklist with the songs' own
 * ticked and at the top, and a field that narrows the list and creates a tag the library does not have yet. As with the
 * languages ([LanguagesSheet]), every tap is written as it happens, with no Save to forget: a tag is undone by tapping it
 * again, and what is typed into the field is only a search until it is entered, so letters left there write nothing.
 * The checked tags lead the list as a selected group ([ChecklistOrder]),
 * which a tag checked later joins as a copy while the row itself stays where it was tapped. Each row ends in the tag's
 * mark, which gives it a color ([TagColorButton]), a tag typed but not yet saved included.
 *
 * Offering the library's tags before anything is typed is the point of the list, because a library where the same idea
 * is filed under "christmas", "Christmas" and "xmas" is a library whose tags filter nothing. For the same reason what is
 * typed ticks the tag it spells, whatever its case, and a tag is only created where there is none to tick.
 *
 * Over several songs a tag only some of them carry is half ticked, and stays so in every file unless it is tapped
 * ([BulkLabelDraft]); over one song no row ever is, which is the case the one-song sheet ([SongTagsDialog]) is, and the
 * import's ([ImportTagsSheet]), whose one set of tags goes onto every song it writes.
 *
 * @param tagsPerSong The tags each song the sheet is about carries, one list per song.
 * @param sheetKey What the draft is kept under across a recreated Activity: the sheet it belongs to.
 * @param onChange Called after every tap with the draft, the row it changed, and the spelling each folded tag is offered
 *   under, which is how a tag is written.
 */
@Composable
internal fun TagsSheet(
    libraryTagsFlow: StateFlow<List<Tag>>,
    preferencesController: PreferencesController,
    songRenderer: SongRenderer,
    tagsPerSong: List<List<String>>,
    sheetKey: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onChange: (draft: BulkLabelDraft, key: String, spellings: Map<String, String>) -> Unit,
) {
    val libraryTags by libraryTagsFlow.collectAsStateWithLifecycle()
    val userPreferences by preferencesController.userPreferences.collectAsStateWithLifecycle()
    val sortingMode = userPreferences?.tagSortingMode ?: LabelSortingMode.BY_USAGE
    val tagColors = userPreferences?.tagColors.orEmpty()
    var query by rememberSaveable(stateSaver = FieldTextSaver) { mutableStateOf(TextFieldValue()) }
    // Saved, since the sheet outlives a recreated Activity and a row's next tap is written relative to it.
    var draft by rememberSaveable(sheetKey, stateSaver = BulkLabelDraft.saver) {
        mutableStateOf(BulkLabelDraft.of(tagsPerSong.map { tags -> tags.map { it.lowercase() } }))
    }
    var createdTags by rememberSaveable(sheetKey, stateSaver = stringListSaver) { mutableStateOf(emptyList()) }
    // Keep the library's sorting order, using the songs' spelling where the same tag differs only by case.
    val libraryOrderedTags = remember(tagsPerSong, createdTags, libraryTags, sortingMode) {
        offeredTagsOf(libraryTags = libraryTags, sortingMode = sortingMode, ownTags = tagsPerSong.flatten() + createdTags)
    }
    val heldOrder = remember(sortingMode) { libraryOrderedTags }
    val offeredTags = remember(libraryOrderedTags, heldOrder) { libraryOrderedTags.inHeldOrder(heldOrder) { it.lowercase() } }
    val spellings = remember(offeredTags) { offeredTags.associateBy { it.lowercase() } }
    val searchableTags = remember(offeredTags) { offeredTags.map { it to songRenderer.normalizeForSearch(it) } }
    val matches = remember(searchableTags, query.text) {
        val normalizedQuery = songRenderer.normalizeForSearch(query.text)
        searchableTags.mapNotNull { (tag, name) -> tag.takeIf { normalizedQuery in name } }
    }
    val tagOrder = rememberChecklistOrder(draft.checkedKeys, sortingMode to query.text)
    val tagLayout = remember(matches, tagOrder) { tagOrder.layout(matches) { it.lowercase() } }
    val typedTag = query.text.trim()
    val spelledTag = spelledTagOf(typedTag, offeredTags)
    val change = { newDraft: BulkLabelDraft, key: String, newSpellings: Map<String, String> ->
        draft = newDraft
        onChange(newDraft, key, newSpellings)
    }
    val focusRequester = rememberFirstFieldFocusRequester()
    val enterTypedTag = {
        if (typedTag.isNotEmpty()) {
            val key = typedTag.lowercase()
            if (spelledTag == null) createdTags = createdTags + typedTag
            change(draft.checked(key), key, if (spelledTag == null) spellings + (key to typedTag) else spellings)
        }
        query = TextFieldValue()
    }
    TextFieldBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.song_details_tags_manage),
        subtitle = subtitle,
        retainHeight = true,
        startButton = {
            LabelSortingToggle(sortingMode = sortingMode, onSortingModeSelected = preferencesController::setTagSortingMode)
        },
        text = { contentPadding ->
            val hideKeyboardAfterEntering = rememberKeyboardHideAfterEntering()
            Column {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    value = query,
                    onValueChange = { query = query.changedTo(it, MAX_TAG_LENGTH, clean = String::asSingleLine) },
                    label = { FieldLabel(stringResource(Res.string.song_details_tags_search)) },
                    trailingIcon = rememberClearTextButton(isVisible = query.text.isNotEmpty(), onClear = { query = TextFieldValue() }),
                    singleLine = true,
                    textStyle = LocalTextStyle.current.forSingleLineField(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    // Done enters what is typed and puts the keyboard away, so that the list it narrowed is in view to
                    // be ticked; the next tag is a tap on the field away.
                    keyboardActions = KeyboardActions(
                        onDone = {
                            enterTypedTag()
                            hideKeyboardAfterEntering()
                        },
                    ),
                )
                val isCreatable = typedTag.isNotEmpty() && spelledTag == null
                if (isCreatable || matches.isNotEmpty()) {
                    val listState = rememberLazyListState()
                    HideKeyboardWhenScrolledDown(listState)
                    ScrollToStartWhenChanged(listState = listState, key = sortingMode to query.text, contents = matches)
                    KeepChecklistRowsInPlace(listState, tagLayout)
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
                        if (isCreatable) {
                            item(key = CREATE_TAG_KEY) {
                                ActionListItem(
                                    modifier = listItemAnimation(listState),
                                    title = textResource(Res.string.song_details_tag_create, typedTag),
                                    icon = painterResource(Res.drawable.ic_add),
                                    horizontalInset = DIALOG_CHECKLIST_ROW_INSET,
                                    onClick = enterTypedTag,
                                )
                            }
                        }
                        checklistItems(
                            items = matches,
                            order = tagOrder,
                            key = { it.lowercase() },
                            listState = listState,
                            horizontalInset = DIALOG_CHECKLIST_ROW_INSET,
                        ) { tag ->
                            TagRow(
                                modifier = listItemAnimation(listState),
                                tag = tag,
                                state = draft.stateOf(tag.lowercase()),
                                color = tagColorOf(tagColors, tag),
                                query = query.text,
                                normalizeForSearch = songRenderer::normalizeForSearch,
                                onColorSelected = { preferencesController.setTagColor(tag, it?.id) },
                                onClick = { tag.lowercase().let { key -> change(draft.toggled(key), key, spellings) } },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
    )
}

/** One tag of the sheet, with its color's button at its end. */
@Composable
private fun TagRow(
    modifier: Modifier,
    tag: String,
    state: ToggleableState,
    color: TagColor?,
    query: String,
    normalizeForSearch: (String) -> String,
    onColorSelected: (TagColor?) -> Unit,
    onClick: () -> Unit,
) = SearchHighlightScope(query = query, normalizeForSearch = normalizeForSearch) {
    CheckboxListItem(
        modifier = modifier,
        title = tag,
        state = state,
        horizontalInset = DIALOG_CHECKLIST_ROW_INSET,
        trailingContent = { TagColorButton(tag = tag, color = color, onColorSelected = onColorSelected) },
        onClick = onClick,
    )
}

/** The tags created in the tag sheet, as a Bundle can hold them. */
private val stringListSaver = listSaver<List<String>, String>(save = { it }, restore = { it })

/** A tag is a label to filter by, a word or two, and it sits in a pill next to others under a song's title. */
private const val MAX_TAG_LENGTH = 30

/**
 * The key of the tag sheet's create row. A tag row's key is its tag behind a prefix, since a tag is text anybody may
 * have written, and only the prefix keeps one spelled like this key from being listed under the same key as the row.
 */
private const val CREATE_TAG_KEY = "create"

/**
 * Puts the keyboard away two frames after it is called rather than straight away: the web build focuses its text input
 * again whenever the field's text changes, which entering a tag does, once at once and once more on the next frame, and
 * either would bring the keyboard back up the moment it had gone.
 */
@Composable
private fun rememberKeyboardHideAfterEntering(): () -> Unit {
    val keyboardController = LocalSoftwareKeyboardController.current
    var requests by remember { mutableIntStateOf(0) }
    LaunchedEffect(requests) {
        if (requests > 0) {
            repeat(2) { withFrameNanos { } }
            keyboardController?.hide()
        }
    }
    return { requests++ }
}
