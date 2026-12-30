/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.songs

import com.pandulapeter.campfire.domain.implementation.RecordingSongRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class CreateSongUseCaseImplTest {

    @Test
    fun `writes the title and the artist over an empty verse to edit`() = runTest {
        val repository = RecordingSongRepository()
        CreateSongUseCaseImpl(repository)(title = " Title ", artist = " Artist ")
        assertEquals("{title: Title}\n{artist: Artist}\n{key: }\n{capo: 0}\n{tempo: 120}\n{time: 4/4}\n\n{start_of_verse}\n\n{end_of_verse}\n", repository.text)
        assertEquals("Title" to "Artist", repository.name)
    }

    @Test
    fun `a title alone leaves the artist to be filled in`() = runTest {
        val repository = RecordingSongRepository()
        CreateSongUseCaseImpl(repository)(title = "Title", artist = "")
        assertEquals("{title: Title}\n{artist: }\n{key: }\n{capo: 0}\n{tempo: 120}\n{time: 4/4}\n\n{start_of_verse}\n\n{end_of_verse}\n", repository.text)
        assertEquals("Title" to "", repository.name)
    }
}
