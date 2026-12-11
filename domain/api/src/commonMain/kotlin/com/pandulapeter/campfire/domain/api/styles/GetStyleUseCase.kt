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

interface GetStyleUseCase {

    /**
     * The style stored under [fileName] as its file holds it now, which a sync run may have changed since the list was
     * read. Null where there is no such file; throws where it cannot be read.
     */
    suspend operator fun invoke(fileName: String): LibraryStyle?
}
