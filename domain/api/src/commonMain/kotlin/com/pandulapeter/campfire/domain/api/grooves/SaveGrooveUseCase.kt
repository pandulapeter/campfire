/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.grooves

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.groove.Groove

interface SaveGrooveUseCase {

    /**
     * Writes [style], normalized, as the style block a groove file holds, and returns the groove it became. With
     * [fileName] it is written over that groove (Save; a file deleted meanwhile is written again); without one it is a
     * new groove (Save as new), its file named by the style's name, normalized, and numbered beside a taken name: a new
     * groove's [style] must have a name, or this throws [IllegalArgumentException]. One saved over a file may have none,
     * since the library lists a groove whose style names nothing by its file's name.
     */
    suspend operator fun invoke(style: BackingStyle, fileName: String?): Groove
}
