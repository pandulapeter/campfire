/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.groove.Groove
import com.pandulapeter.campfire.data.repository.api.GrooveRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The grooves folder in memory, [files] by name, named as the storage names them in the simplest case: the style's name
 * in lowercase with its spaces as underscores, numbered `_2`, `_3`… beside a taken name.
 */
internal class FakeGrooveRepository(
    val files: MutableMap<String, String> = mutableMapOf(),
) : GrooveRepository {

    override val grooves = MutableStateFlow<DataState<List<Groove>>>(DataState.Idle(emptyList()))

    override suspend fun loadGroovesIfNeeded() = files.map { (name, text) -> grooveOf(name, text) }.also { publish() }

    override suspend fun rescan() = publish()

    override suspend fun refresh(fileNames: Set<String>) = publish()

    override suspend fun loadGroove(fileName: String) = files[fileName]?.let { grooveOf(fileName, it) }

    override suspend fun createGroove(text: String) = write(freeName(desiredName(text)), text)

    override suspend fun saveGroove(fileName: String, text: String, expectedText: String?): Groove? {
        if (expectedText != null && files[fileName] != expectedText) return null
        return write(fileName, text)
    }

    private fun write(fileName: String, text: String): Groove {
        files[fileName] = text
        publish()
        return grooveOf(fileName, text)
    }

    override suspend fun renameGroove(fileName: String, rename: (text: String) -> String?): Groove? {
        val text = rename(files[fileName] ?: return null) ?: return null
        files.remove(fileName)
        return write(freeName(desiredName(text)), text)
    }

    override suspend fun parseGroove(fileName: String, text: String) = grooveOf(
        fileName = ChordProBacking.stylesIn(text).firstOrNull()?.name?.takeIf { it.isNotBlank() }?.let { desiredName(text) } ?: fileName,
        text = text,
    )

    override suspend fun importGroove(groove: Groove, shouldReplace: Boolean) =
        write(if (shouldReplace) groove.fileName else freeName(groove.fileName), groove.text)

    override suspend fun adoptImported(grooves: Collection<Groove>) = publish()

    override suspend fun loadGrooveFileSizes() = files.mapValues { it.value.encodeToByteArray().size.toLong() }

    override suspend fun deleteGroove(fileName: String) {
        files.remove(fileName)
        publish()
    }

    override suspend fun deleteAllGrooves() {
        files.clear()
        publish()
    }

    private fun publish() = grooves.update { DataState.Idle(files.map { (name, text) -> grooveOf(name, text) }) }

    private fun grooveOf(fileName: String, text: String) = Groove(
        fileName = fileName,
        name = ChordProBacking.stylesIn(text).firstOrNull()?.name ?: fileName.removeSuffix(".groove"),
        text = text,
        size = text.encodeToByteArray().size.toLong(),
    )

    private fun desiredName(text: String) = ChordProBacking.stylesIn(text).first().name.lowercase().replace(' ', '_') + ".groove"

    private fun freeName(desired: String): String {
        if (desired !in files) return desired
        val base = desired.removeSuffix(".groove")
        return generateSequence(2) { it + 1 }.map { "${base}_$it.groove" }.first { it !in files }
    }
}
