/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.update

/**
 * The newer version the update check knows of, whether or not the user said Later to it.
 *
 * @param requiredOs The oldest operating system [version] installs on where the running one is older, as the answer names
 *   it (`LatestVersionAnswer.Version`), so that the update cannot be installed; null where it can.
 */
internal data class AvailableUpdate(
    val version: String,
    val requiredOs: String?,
)
