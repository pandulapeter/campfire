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
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.repository.api.StyleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The styles folder in memory, [files] by name, named as the storage names them in the simplest case: the style's name
 * in lowercase with its spaces as underscores, numbered `_2`, `_3`… beside a taken name.
 */
internal class FakeStyleRepository(
    val files: MutableMap<String, String> = mutableMapOf(),
) : StyleRepository {

    /** What every import of a style fails with, as a full disk makes it, or null for none. */
    var writeFailure: Exception? = null

    override val styles = MutableStateFlow<DataState<List<LibraryStyle>>>(DataState.Idle(emptyList()))

    override suspend fun loadStylesIfNeeded() = files.map { (name, text) -> styleOf(name, text) }.also { publish() }

    override suspend fun rescan() = publish()

    override suspend fun refresh(fileNames: Set<String>) = publish()

    override suspend fun loadStyle(fileName: String) = files[fileName]?.let { styleOf(fileName, it) }

    override suspend fun createStyle(text: String) = write(freeName(desiredName(text)), text)

    override suspend fun saveStyle(fileName: String, text: String, expectedText: String?): LibraryStyle? {
        if (expectedText != null && files[fileName] != expectedText) return null
        return write(fileName, text)
    }

    private fun write(fileName: String, text: String): LibraryStyle {
        files[fileName] = text
        publish()
        return styleOf(fileName, text)
    }

    override suspend fun renameStyle(fileName: String, rename: (text: String) -> String?): LibraryStyle? {
        val text = rename(files[fileName] ?: return null) ?: return null
        files.remove(fileName)
        return write(freeName(desiredName(text)), text)
    }

    override suspend fun parseStyle(fileName: String, text: String) = styleOf(
        fileName = ChordProBacking.stylesIn(text).firstOrNull()?.name?.takeIf { it.isNotBlank() }?.let { desiredName(text) } ?: fileName,
        text = text,
    )

    override suspend fun importStyle(style: LibraryStyle, shouldReplace: Boolean): LibraryStyle {
        writeFailure?.let { throw it }
        return write(if (shouldReplace) style.fileName else freeName(style.fileName), style.text)
    }

    override suspend fun adoptImported(styles: Collection<LibraryStyle>) = publish()

    override suspend fun loadStyleFileSizes() = files.mapValues { it.value.encodeToByteArray().size.toLong() }

    override suspend fun deleteStyle(fileName: String) {
        files.remove(fileName)
        publish()
    }

    override suspend fun deleteAllStyles() {
        files.clear()
        publish()
    }

    private fun publish() = styles.update { DataState.Idle(files.map { (name, text) -> styleOf(name, text) }) }

    private fun styleOf(fileName: String, text: String) = LibraryStyle(
        fileName = fileName,
        name = ChordProBacking.stylesIn(text).firstOrNull()?.name ?: fileName.removeSuffix(".style"),
        text = text,
        size = text.encodeToByteArray().size.toLong(),
    )

    private fun desiredName(text: String) = ChordProBacking.stylesIn(text).first().name.lowercase().replace(' ', '_') + ".style"

    private fun freeName(desired: String): String {
        if (desired !in files) return desired
        val base = desired.removeSuffix(".style")
        return generateSequence(2) { it + 1 }.map { "${base}_$it.style" }.first { it !in files }
    }
}
