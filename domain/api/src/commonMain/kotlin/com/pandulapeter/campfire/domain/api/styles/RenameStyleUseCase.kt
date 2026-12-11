/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.styles

import com.pandulapeter.campfire.data.model.style.LibraryStyle

interface RenameStyleUseCase {

    /**
     * Gives the style stored under [fileName] the style name [name], every other line of its file kept, and moves the
     * file to the name that gives it, so the style that comes back may have another `fileName`. Null where there is no
     * such style or it holds no style, and nothing is written; a blank [name] changes nothing.
     */
    suspend operator fun invoke(fileName: String, name: String): LibraryStyle?
}
