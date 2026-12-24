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
 * The running operating system's version, in the platform's own numbering that the update check's answer names a minimum
 * in (`LatestVersionAnswer.Version`), or null where it is not known. Only ever compared on the device, never sent.
 */
internal expect suspend fun runningOperatingSystemVersion(): String?
