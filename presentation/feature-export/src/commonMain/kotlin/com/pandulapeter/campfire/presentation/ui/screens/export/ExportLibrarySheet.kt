/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.print_save
import com.pandulapeter.campfire.presentation.resources.settings_export_all
import com.pandulapeter.campfire.presentation.resources.settings_export_all_kept_description
import com.pandulapeter.campfire.presentation.resources.settings_export_all_left_out_description
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.platform.LocalFilePicker

/**
 * What the whole library's zip is saved with ([ExtrasOptions]), asked each time, since the file is often the only copy kept
 * of the library: it opens with everything in, and says what even that leaves out (the keys, capos, and tempos adjusted in
 * the library, which are preferences), and says that the file is no full copy once anything is out.
 */
@Composable
fun ExportLibrarySheet(
    exportController: ExportController,
    dialog: DialogType.ExportLibrary,
    onDismiss: () -> Unit,
) {
    val filePicker = LocalFilePicker.current
    var leftOut by rememberLeftOutExtras(dialog)
    CampfireBottomSheet(
        title = stringResource(Res.string.settings_export_all),
        actions = { close ->
            BottomSheetConfirmButton(
                onClick = {
                    exportController.exportLibrary(filePicker, leftOut)
                    close()
                },
            ) { Text(stringResource(Res.string.print_save)) }
        },
        onDismiss = onDismiss,
    ) { contentPadding ->
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .fadingTopEdge(scrollState, sheetContainerColor())
                .bounceVerticalScroll(scrollState)
                .padding(contentPadding),
        ) {
            ExtrasOptions(
                offered = dialog.extras,
                leftOut = leftOut,
                keptNote = stringResource(Res.string.settings_export_all_kept_description),
                leftOutNote = stringResource(Res.string.settings_export_all_left_out_description),
                onLeftOut = { leftOut = it },
            )
        }
    }
}
