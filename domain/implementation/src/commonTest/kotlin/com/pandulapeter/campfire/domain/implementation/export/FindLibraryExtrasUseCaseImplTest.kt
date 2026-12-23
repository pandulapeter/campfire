/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.export

import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.domain.implementation.FakeStyleRepository
import com.pandulapeter.campfire.domain.implementation.SongContentRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class FindLibraryExtrasUseCaseImplTest {

    private val styles = FakeStyleRepository()
    private var readCount = 0

    @Test
    fun `a plain library has nothing to leave out`() = runTest {
        assertEquals(emptySet(), extrasOf(listOf("{title: A}\nWords", "{title: B}")))
        assertEquals(emptySet(), extrasOf(emptyList()))
    }

    @Test
    fun `whatever any song holds is found`() = runTest {
        assertEquals(setOf(ChordProExtra.TAGS, ChordProExtra.IMAGES), extrasOf(listOf("{title: A}\n{tag: Slow}", "{title: B}\n{tag: Slow}", "{image: src=a.png}")))
    }

    @Test
    fun `a style of the library is backing`() = runTest {
        styles.files["folk.style"] = "{x_campfire_start_of_style: label=\"Folk\"}\n{x_campfire_end_of_style}\n"

        assertEquals(setOf(ChordProExtra.BACKING), extrasOf(listOf("{title: A}")))
    }

    @Test
    fun `no more songs are read once everything has been found`() = runTest {
        val everything = "{tag: a}\n{image: a.png}\n{meta: attachment a.pdf}\n{x_campfire_mark: x}\n{x_campfire_style: folk}"

        assertEquals(ChordProExtra.entries.toSet(), extrasOf(List(1_000) { everything }))
        assertEquals(64, readCount)
    }

    private suspend fun extrasOf(texts: List<String>): Set<ChordProExtra> {
        val files = texts.withIndex().associate { (index, text) -> "$index.cho" to text }
        return FindLibraryExtrasUseCaseImpl(
            songRepository = object : SongRepositoryStub() {
                override suspend fun loadSongFileSizes() = files.mapValues { it.value.length.toLong() }
            },
            songContentRepository = object : SongContentRepositoryStub() {
                override suspend fun loadSongContents(fileNames: List<String>) =
                    fileNames.map { SongContent(fileName = it, text = files.getValue(it)) }.also { readCount += it.size }
            },
            styleRepository = styles,
        ).invoke()
    }
}
