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

import androidx.compose.ui.state.ToggleableState

/**
 * The songs of the selection's tag or language sheet one row's tap puts its label on ([addTo]) and takes it off
 * ([removeFrom]). Each tap is written as it happens, so the half ticked state a row returns to has to be written too:
 * it puts every song back as it was when the sheet opened.
 */
internal data class BulkRowWrite(
    val addTo: List<String>,
    val removeFrom: List<String>,
) {

    companion object {

        /**
         * The write for the row of [key] now [state], over the songs of [fileNames], [originalKeys] being the labels each
         * of them carried as the sheet opened.
         */
        fun of(state: ToggleableState, key: String, fileNames: List<String>, originalKeys: Map<String, Set<String>>) = when (state) {
            ToggleableState.On -> BulkRowWrite(addTo = fileNames, removeFrom = emptyList())
            ToggleableState.Off -> BulkRowWrite(addTo = emptyList(), removeFrom = fileNames)
            ToggleableState.Indeterminate -> fileNames.partition { key in originalKeys[it].orEmpty() }.let { (carrying, others) ->
                BulkRowWrite(addTo = carrying, removeFrom = others)
            }
        }
    }
}
