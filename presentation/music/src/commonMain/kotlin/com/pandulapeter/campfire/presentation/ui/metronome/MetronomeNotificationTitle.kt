/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import com.pandulapeter.campfire.metronome.api.model.MetronomePattern

/**
 * What the platform's notification (Now Playing, the browser's media session) names for the [pattern] being heard: the
 * song it plays for, else the backing track where one plays (from its count-in on, and with the clicks on or off), else
 * the metronome. Read from the heard pattern, so it changes as a backing comes in or is taken away, not as it is asked for.
 */
internal fun metronomeNotificationTitleOf(
    pattern: MetronomePattern,
    songTitle: String?,
    metronomeTitle: String,
    backingTitle: String,
) = songTitle ?: if (pattern.accompaniment != null) backingTitle else metronomeTitle
