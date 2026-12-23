/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.export

import com.pandulapeter.campfire.chordpro.edit.ChordProExtra

interface FindLibraryExtrasUseCase {

    /**
     * What an export of the whole library could leave out: each [ChordProExtra] any of its songs holds, and the backing
     * where it keeps styles of its own. Reads the song files as they are on disk, only until every one has been found. A file
     * that cannot be read says nothing.
     */
    suspend operator fun invoke(): Set<ChordProExtra>
}
