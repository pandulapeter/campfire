/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.forms

import com.pandulapeter.campfire.presentation.ui.components.list.fadingWithRemoval
import com.pandulapeter.campfire.presentation.ui.components.list.StagedRemoval
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.model.ChordProAttachment
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_attachment_add
import com.pandulapeter.campfire.presentation.resources.song_details_attachment_missing
import com.pandulapeter.campfire.presentation.resources.song_details_attachment_remove
import com.pandulapeter.campfire.presentation.resources.song_details_attachments_edit
import com.pandulapeter.campfire.presentation.resources.song_details_attachments_hint
import com.pandulapeter.campfire.presentation.resources.song_details_link_name
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.RemoveButton
import com.pandulapeter.campfire.presentation.ui.components.HideKeyboardWhenScrolledDown
import com.pandulapeter.campfire.presentation.ui.components.bounceScrollableContent
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.components.formattedSize
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsUnsavedForm
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.components.FieldLabel
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.dialogs.songLabel
import com.pandulapeter.campfire.presentation.ui.platform.LocalFilePicker
import com.pandulapeter.campfire.presentation.ui.songInfo.attachmentIcon
import com.pandulapeter.campfire.presentation.ui.songInfo.attachmentLabel
import com.pandulapeter.campfire.presentation.ui.state.songText.SongAttachmentEditing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

/**
 * The song's attachments as a draft written together on Save, like the links' sheet: Add file in the header picks one
 * more (`SongAttachmentEditing.pick`, kept on the draft shelf until Save moves it into the library, or the shelf is let
 * go of), each row names its file with a field (blank for the type's name) and removes it with a button, and the close
 * button cancels. The rows are keyed by their file, which is unique among them, so a removed row folds away in place.
 * Over the editor ([SongEditTarget.EditorDraft]) Save is Done and changes the text being typed.
 */
@Composable
fun SongAttachmentsDialog(
    songAttachmentEditing: SongAttachmentEditing,
    onDismiss: () -> Unit,
    dialog: DialogType.SongAttachments,
) {
    var rows by rememberSaveable(dialog.song.fileName, stateSaver = attachmentRowsSaver) { mutableStateOf(dialog.attachments) }
    val fileSizes by songAttachmentEditing.fileSizes.collectAsStateWithLifecycle()
    val filePicker = LocalFilePicker.current
    val listState = rememberLazyListState()
    val removal = remember { StagedRemoval() }
    val scope = rememberCoroutineScope()
    var isSaving by remember { mutableStateOf(false) }
    LaunchedEffect(songAttachmentEditing, dialog.target) {
        songAttachmentEditing.picked.collect { picked ->
            if (picked.target == dialog.target && rows.none { it.source == picked.attachment.source }) {
                rows = rows + picked.attachment
                listState.animateScrollToItem(rows.size)
            }
        }
    }
    CountAsUnsavedForm(rows != dialog.attachments)
    TextFieldBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.song_details_attachments_edit),
        subtitle = songLabel(dialog.song),
        retainHeight = true,
        text = { contentPadding ->
            // Only as the list is dragged: it also scrolls by itself, to bring the row typed into above the keyboard that
            // row has just raised.
            HideKeyboardWhenScrolledDown(listState, isEnabled = listState.interactionSource.collectIsDraggedAsState().value)
            val currentRows = removal.shownRowsFor(rows = rows, key = { it.source })
            LazyColumn(
                modifier = Modifier.bounceScrollableContent(listState).fillMaxWidth().fadingTopEdge(listState, sheetContainerColor()),
                state = listState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = HINT_KEY) {
                    Text(
                        text = stringResource(Res.string.song_details_attachments_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(items = currentRows, key = { it.source }) { attachment ->
                    SongAttachmentFields(
                        modifier = Modifier.animateItem().fadingWithRemoval(attachment.source, removal),
                        attachment = attachment,
                        size = fileSizes?.get(attachment.source),
                        onChange = { updated -> rows = rows.map { if (it.source == attachment.source) updated else it } },
                        onRemove = { rows = rows.filterNot { it.source == attachment.source } },
                    )
                }
            }
        },
        startButton = {
            CampfireIconButton(
                icon = painterResource(Res.drawable.ic_add),
                label = stringResource(Res.string.song_details_attachment_add),
                onClick = { songAttachmentEditing.pick(dialog.target, filePicker::pickAttachment) },
            )
        },
        confirmButton = { close ->
            val attachmentsToSave = songAttachmentsToSave(draft = rows, offered = dialog.attachments)
            BottomSheetConfirmButton(
                enabled = attachmentsToSave != null && !isSaving,
                onClick = {
                    if (attachmentsToSave != null) {
                        isSaving = true
                        // Closed once written: a write that fails (a full disk) leaves the rows as they are, its message said.
                        scope.launch {
                            if (songAttachmentEditing.save(target = dialog.target, attachments = attachmentsToSave, offered = dialog.attachments).await()) {
                                close()
                            } else {
                                isSaving = false
                            }
                        }
                    }
                },
            ) { Text(stringResource(if (dialog.target is SongEditTarget.EditorDraft) Res.string.done else Res.string.save)) }
        },
    )
}

/** One attachment of the sheet: its type's icon, the field naming it (with its size, or that it is not here, under it), and Remove. */
@Composable
private fun SongAttachmentFields(
    modifier: Modifier = Modifier,
    attachment: ChordProAttachment,
    size: Long?,
    onChange: (ChordProAttachment) -> Unit,
    onRemove: () -> Unit,
) = Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val unnamed = attachmentLabel(attachment.copy(name = null))
    Row(
        modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.padding(end = 12.dp),
            painter = attachmentIcon(attachment),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
            value = attachment.name.orEmpty(),
            onValueChange = { name -> onChange(attachment.copy(name = ChordProDirectiveValues.typed(name))) },
            label = { FieldLabel(stringResource(Res.string.song_details_link_name)) },
            placeholder = { Text(unnamed) },
            supportingText = { Text(if (size == null) stringResource(Res.string.song_details_attachment_missing) else formattedSize(size)) },
            trailingIcon = rememberClearTextButton(isVisible = !attachment.name.isNullOrEmpty(), focusRequester = focusRequester, onClear = { onChange(attachment.copy(name = null)) }),
            singleLine = true,
            textStyle = LocalTextStyle.current.forSingleLineField(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
        )
        RemoveButton(
            label = textResource(Res.string.song_details_attachment_remove, attachment.name?.takeIf { it.isNotBlank() } ?: unnamed),
            onClick = onRemove,
        )
    }
}

private const val HINT_KEY = "hint"

private val attachmentRowsSaver = listSaver<List<ChordProAttachment>, String>(
    save = { rows -> rows.flatMap { listOf(it.source, it.name.orEmpty()) } },
    restore = { values -> values.chunked(2).map { ChordProAttachment(source = it[0], name = it[1].takeIf(String::isNotEmpty)) } },
)

/**
 * The attachments an Attachments draft writes, or null while it would write what the song already has: compared by their
 * files and their names as the file will hold them (blank and surrounding spaces being no name), in their order.
 */
internal fun songAttachmentsToSave(draft: List<ChordProAttachment>, offered: List<ChordProAttachment>): List<ChordProAttachment>? =
    draft.takeIf { it.map(ChordProAttachment::normalized) != offered.map(ChordProAttachment::normalized) }

private fun ChordProAttachment.normalized() = copy(name = ChordProDirectiveValues.name(name))
