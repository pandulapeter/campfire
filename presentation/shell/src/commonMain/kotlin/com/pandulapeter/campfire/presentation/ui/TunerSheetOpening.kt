/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.tuner.TunerController

/** Opens the tuner sheet over the song from its tuner button or menu entry, see [TunerController.markOpenedByTap]. */
internal fun CampfireViewModel.openTunerSheet() {
    dialogHost.showDialog(DialogType.Tuner)
    if (dialogHost.visibleDialog.value is DialogType.Tuner) tunerController.markOpenedByTap()
}
