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

import androidx.compose.runtime.Composable

/**
 * Whether this launch was marked as automated, which turns the update check off for the rest of the process
 * ([UpdateChecker.turnOffForThisRun]): every script that starts a release build (the release start checks, the Baseline
 * Profile generator) marks its launches, so that no machine is counted as a device. Not the build type, since those are
 * release builds. Android: the intent extra `com.pandulapeter.campfire.NO_UPDATE_CHECK` (`--ez … true`), iOS: the
 * launch argument `-CampfireNoUpdateCheck YES`, desktop: the environment variable `CAMPFIRE_NO_UPDATE_CHECK=1`.
 */
@Composable
internal expect fun isLaunchMarkedWithoutUpdateCheck(): Boolean
