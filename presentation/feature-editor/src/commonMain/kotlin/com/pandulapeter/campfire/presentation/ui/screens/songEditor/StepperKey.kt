/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.presentation.ui.components.controls.key.KeyChipText

/**
 * What the editor's transposition stepper says ([text]), and every key a step can reach, as the editor names them
 * ([widestKeys]), whose widest the stepper keeps its width for.
 */
@Immutable
internal data class StepperKey(
    val text: KeyChipText,
    val widestKeys: List<String>,
)
