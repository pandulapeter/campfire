/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs

import androidx.compose.material3.LocalTextStyle
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.LocalIsSheetClosing
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.asSingleLine
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.settings_library_delete
import com.pandulapeter.campfire.presentation.resources.settings_library_delete_confirmation
import com.pandulapeter.campfire.presentation.resources.settings_library_delete_confirmation_shared
import com.pandulapeter.campfire.presentation.resources.settings_library_delete_confirmation_sync
import com.pandulapeter.campfire.presentation.resources.settings_library_delete_confirmation_sync_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_library_delete_prompt
import com.pandulapeter.campfire.data.model.share.Share
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportController
import kotlinx.coroutines.flow.StateFlow
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.FieldLabel
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReport
import com.pandulapeter.campfire.presentation.ui.sync.providerString

/**
 * The one confirmation that is typed rather than tapped: every song and setlist on the device goes with it, and a
 * button in the place where every other dialog's confirmation sits is one a hand reaches out of habit. The word is
 * [DELETE_LIBRARY_CONFIRMATION] in every language, so that it is the same word whatever the app is set to, and what is
 * typed is put in capitals as it is typed, so that the only thing left to get right is the word itself.
 *
 * The sync sentence is there only while an account is connected, and in the error color: the deletion starts a run
 * that carries it to the cloud folder without asking again (`DeleteLibraryUseCase`), so every other device loses the
 * library too, and that is the part of the dialog somebody who means "this phone" must not skim past. So is the one
 * about shared links, there while anything is shared: every link stops working, for people far from any device.
 */
@Composable
fun DeleteLibraryDialog(
    syncStateFlow: StateFlow<SyncState>,
    sharesFlow: StateFlow<List<Share>>,
    importController: ImportController,
    importReportFlow: StateFlow<ImportReport?>,
    onDismiss: () -> Unit,
) {
    val syncState by syncStateFlow.collectAsStateWithLifecycle()
    val shares by sharesFlow.collectAsStateWithLifecycle()
    val isImporting by importController.isImporting.collectAsStateWithLifecycle()
    val importReport by importReportFlow.collectAsStateWithLifecycle()
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val isConfirmed = value.text.trim() == DELETE_LIBRARY_CONFIRMATION
    // Files dropped or opened with the app while the sheet is up are imported against the library it would delete, so
    // Delete waits, greyed, until that import is over, its reading, its failure, and its review included.
    val canDelete = isConfirmed && !isImporting && importReport.let { it !is ImportReport.Loading && it !is ImportReport.Failed && it !is ImportReport.Review }
    val focusRequester = rememberFirstFieldFocusRequester()
    val scrollState = rememberScrollState()
    val confirmOnce = rememberSingleConfirmation()
    val deleteLibrary = { close: () -> Unit ->
        confirmOnce {
            importController.deleteLibrary()
            close()
        }
    }
    TextFieldBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_library_delete),
        text = { contentPadding ->
            val keyboardController = LocalSoftwareKeyboardController.current
            val closeSheet = { close() }
            val isClosing = LocalIsSheetClosing.current
            Column(
                modifier = Modifier.fadingTopEdge(scrollState, sheetContainerColor()).bounceVerticalScroll(scrollState).padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(Res.string.settings_library_delete_confirmation))
                (syncState as? SyncState.Connected)?.let { connected ->
                    Text(
                        text = stringResource(
                            providerString(
                                connected.account.providerId,
                                Res.string.settings_library_delete_confirmation_sync,
                                Res.string.settings_library_delete_confirmation_sync_google_drive,
                            ),
                        ),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (shares.isNotEmpty()) {
                    Text(
                        text = stringResource(Res.string.settings_library_delete_confirmation_shared),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    value = value,
                    onValueChange = { typed ->
                        // A letter whose capital is longer than itself (ß) makes the text longer than the selection
                        // was measured against.
                        val text = typed.text.asSingleLine().uppercase().take(MAX_DELETE_LIBRARY_CONFIRMATION_LENGTH)
                        value = typed.copy(
                            text = text,
                            selection = TextRange(typed.selection.start.coerceAtMost(text.length), typed.selection.end.coerceAtMost(text.length)),
                        )
                    },
                    label = { FieldLabel(stringResource(Res.string.settings_library_delete_prompt, DELETE_LIBRARY_CONFIRMATION)) },
                    trailingIcon = rememberClearTextButton(isVisible = value.text.isNotEmpty(), onClear = { value = TextFieldValue() }),
                    singleLine = true,
                    textStyle = LocalTextStyle.current.forSingleLineField(),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done,
                    ),
                    // The close button leaves the keyboard up, so a Done during the slide that follows it is dropped.
                    keyboardActions = KeyboardActions(
                        onDone = {
                            when {
                                isClosing() -> Unit
                                canDelete -> deleteLibrary(closeSheet)
                                else -> keyboardController?.hide()
                            }
                        },
                    ),
                )
            }
        },
        confirmButton = { close ->
            BottomSheetConfirmButton(
                enabled = canDelete,
                isSaveShortcut = false,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                onClick = { deleteLibrary(close) },
            ) { Text(stringResource(Res.string.delete)) }
        },
    )
}

private const val DELETE_LIBRARY_CONFIRMATION = "DELETE"

private const val MAX_DELETE_LIBRARY_CONFIRMATION_LENGTH = 30
