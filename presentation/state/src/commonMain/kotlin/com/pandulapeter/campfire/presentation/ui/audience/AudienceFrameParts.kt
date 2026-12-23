/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.audience

/** The runs of the [AudienceFrame.sections] shown together where the song is shown by the section. */
val AudienceFrame.parts: List<IntRange>
    get() {
        val starts = sections.indices.filter { it == 0 || !sections[it].isContinued }
        return starts.mapIndexed { index, start -> start until (starts.getOrNull(index + 1) ?: sections.size) }
    }
