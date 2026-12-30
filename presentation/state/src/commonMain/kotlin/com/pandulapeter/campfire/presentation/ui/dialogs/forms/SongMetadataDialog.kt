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

import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsUnsavedForm
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.dialogs.rememberSingleConfirmation
import com.pandulapeter.campfire.presentation.ui.dialogs.songLabel
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.LocalIsSheetClosing
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.ic_manage_search
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_lookup
import com.pandulapeter.campfire.presentation.resources.song_details_metadata_edit
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.StateFlow
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.songInfo.SONG_METADATA_FIELDS
import com.pandulapeter.campfire.presentation.ui.songInfo.SortNameFields
import com.pandulapeter.campfire.presentation.ui.songInfo.fromSongMetadataDraft
import com.pandulapeter.campfire.presentation.ui.songInfo.songMetadataSaver
import com.pandulapeter.campfire.presentation.ui.songInfo.toSongMetadataDraft
import org.jetbrains.compose.resources.painterResource

/**
 * What a song is, as a form: every field is edited as a draft and only the ones changed are written, together, on Save.
 * How it is played — its key, capo, tempo and time — is not here but in the "Song defaults" sheet (`SongPlayingDialog`),
 * opened from the Song defaults group of the About the song sheet. The values are
 * saved as a list of strings, which is what Android's saved state takes. Unlike the
 * dialogs that ask for one thing it opens with no field focused: it is opened to look the song up as often as to
 * correct one field of it, and a keyboard brought up over the title would hide half the form. Only a field that was
 * itself pressed ([DialogType.SongMetadata.focusedField]) is given the caret.
 *
 * The header's search button puts the song details lookup up in its place, handing it the draft, which the lookup
 * hands back — with what the user picked filled in — as [DialogType.SongMetadata.draft]: the form resets its fields to
 * that draft on every fill (keyed by [DialogType.SongMetadata.fillCount], so a fill equal to the one before still does),
 * and Save still compares it with the values the form was first offered, so that it writes what the lookup changed.
 */
@Composable
fun SongMetadataDialog(
    userPreferencesFlow: StateFlow<UserPreferences?>,
    showSongDetailsLookup: (dialog: DialogType.SongMetadata, draft: Map<Field, String>) -> Unit,
    setSongMetadata: (target: SongEditTarget, values: Map<Field, String>, offeredValues: Map<Field, String>) -> Deferred<Boolean>?,
    onDismiss: () -> Unit,
    dialog: DialogType.SongMetadata,
) {
    // Compared with the draft the form opened with rather than with the file's text, so that a duration the field
    // could not show, and so opened empty, is only removed when the user typed into it.
    val offeredValues = remember(dialog.values) { dialog.values.toSongMetadataDraft() }
    val sortNames = remember(offeredValues, dialog.song.filedArtist) { SortNameFields(offered = offeredValues, filedArtist = dialog.song.filedArtist) }
    var values by rememberSaveable(dialog.song.fileName, dialog.fillCount, stateSaver = songMetadataSaver) { mutableStateOf(dialog.draft ?: sortNames.draft) }
    val offeredNow = sortNames.offeredFor(values)
    val userPreferences by userPreferencesFlow.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val confirmOnce = rememberSingleConfirmation()
    val focusRequester = rememberFirstFieldFocusRequester(isFocused = dialog.focusedField != null)
    val field: @Composable (Modifier, Field) -> Unit = { modifier, field ->
        SongMetadataField(
            modifier = if (field == dialog.focusedField) modifier.focusRequester(focusRequester) else modifier,
            field = field,
            value = (values[field] ?: offeredNow[field]).orEmpty(),
            onValueChange = { value -> values = values + (field to value) },
            isLast = field == SONG_METADATA_FIELDS.last(),
            isOpenedOn = field == dialog.focusedField,
        )
    }
    val hasChanges = values.any { (field, value) -> value.trim() != offeredNow[field].orEmpty().trim() }
    CountAsUnsavedForm(hasChanges && !confirmOnce.isConfirmed)
    TextFieldBottomSheet(
        onDismissRequest = onDismiss,
        confirmation = confirmOnce,
        title = stringResource(Res.string.song_details_metadata_edit),
        subtitle = songLabel(dialog.song),
        text = { contentPadding ->
            Column(
                modifier = Modifier.fillMaxWidth().fadingTopEdge(scrollState, sheetContainerColor()).bounceVerticalScroll(scrollState).padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                field(Modifier.fillMaxWidth(), Field.TITLE)
                field(Modifier.fillMaxWidth(), Field.SUBTITLE)
                field(Modifier.fillMaxWidth(), Field.ARTIST)
                field(Modifier.fillMaxWidth(), Field.ALBUM)
                field(Modifier.fillMaxWidth(), Field.COMPOSER)
                field(Modifier.fillMaxWidth(), Field.LYRICIST)
                field(Modifier.fillMaxWidth(), Field.ARRANGER)
                field(Modifier.fillMaxWidth(), Field.COPYRIGHT)
                field(Modifier.fillMaxWidth(), Field.SORT_TITLE)
                field(Modifier.fillMaxWidth(), Field.SORT_ARTIST)
                SongMetadataShortFields(field)
            }
        },
        startButton = if (userPreferences?.isSongDetailsLookupEnabled == true) {
            {
                val isClosing = LocalIsSheetClosing.current
                CampfireIconButton(
                    icon = painterResource(Res.drawable.ic_manage_search),
                    label = stringResource(Res.string.song_details_lookup),
                    onClick = { if (!isClosing()) showSongDetailsLookup(dialog, values) },
                )
            }
        } else {
            null
        },
        confirmButton = { close ->
            BottomSheetConfirmButton(
                enabled = hasChanges,
                onClick = { confirmOnce(close) { setSongMetadata(dialog.target, values.fromSongMetadataDraft(), offeredNow.fromSongMetadataDraft()) } },
            ) { Text(stringResource(if (dialog.target is SongEditTarget.EditorDraft) Res.string.done else Res.string.save)) }
        },
    )
}
