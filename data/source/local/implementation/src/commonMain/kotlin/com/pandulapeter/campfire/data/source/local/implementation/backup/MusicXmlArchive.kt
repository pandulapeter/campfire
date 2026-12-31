/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import com.pandulapeter.campfire.data.formats.document.XmlElement
import com.pandulapeter.campfire.data.formats.document.parseXml
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.decodeLibraryText

/**
 * A compressed MusicXML score, the `.mxl` every notation program exports: a zip archive whose `META-INF/container.xml`
 * names the score inside it, or an `opus`, a list of several. What else it holds (a PDF of the score, its pictures) is
 * the program's own rendering, and is left out unreported.
 */
internal object MusicXmlArchive {

    private const val CONTAINER = "META-INF/container.xml"

    /**
     * Whether [entryName] is what makes an archive one [read] looks into: asked first, since an archive may hold 200,000
     * entries, whose names and files [read] lists all over again.
     */
    fun isContainer(entryName: String) = pathOf(entryName) == CONTAINER

    /**
     * The songs of the archive holding [files] (the entries called [entryNames], in the same order, those left unread too), one
     * per score, a listed one that is unread or not there reported by its name, or null where it is none, as an e-book is, which
     * has a container too. A score naming no title is titled by [archiveName] (the archive's own name without its extension), or
     * among several by its entry's.
     */
    suspend fun read(entryNames: List<String>, files: List<ImportedFile>, archiveName: String?): List<ImportedFile>? {
        val byName = entryNames.mapIndexed { index, name -> pathOf(name) to files[index] }.toMap()
        val container = byName[CONTAINER]?.let(::parsed) ?: return null
        val roots = container.child("rootfiles")?.children.orEmpty().filter { it.localName == "rootfile" }
            .mapNotNull { it.attribute("full-path") }.map(::pathOf)
        // The first one is the score; the others are the same score in other formats.
        val root = roots.firstOrNull() ?: return null
        val text = byName[root]?.bytes?.decodeLibraryText() ?: return null
        val usedNames = BatchNames()
        if (MusicXmlFile.isScore(text)) {
            val title = archiveName ?: titleOf(root)
            return listOf(MusicXmlFile.read(text, fallbackTitle = title, usedNames = usedNames) ?: ImportedFile.unread(title + LibraryFiles.SCORE_ARCHIVE_EXTENSION, ImportedFile.UnreadReason.COULD_NOT_READ))
        }
        val opus = byName[root]?.let(::parsed)?.takeIf { it.localName == "opus" } ?: return null
        val folder = root.substringBeforeLast('/', "")
        val songs = scoresOf(opus).map { pathOf(if (folder.isEmpty()) it else "$folder/$it") }.distinct().translatedOrUnread(nameOf = { it.substringAfterLast('/') }) { path, _ ->
            val score = byName[path] ?: return@translatedOrUnread null
            if (score.unreadReason != null) score else MusicXmlFile.read(score.bytes.decodeLibraryText(), fallbackTitle = titleOf(path), usedNames = usedNames)
        }
        return songs.ifEmpty { null }
    }

    /** The files an opus lists, those of the collections nested in it too. */
    private fun scoresOf(opus: XmlElement): List<String> = opus.children.flatMap { child ->
        when (child.localName) {
            "score" -> listOfNotNull(child.attribute("href"))
            "opus" -> scoresOf(child)
            else -> emptyList()
        }
    }

    private fun titleOf(path: String) = path.substringAfterLast('/').substringBeforeLast('.')

    private fun pathOf(name: String) = name.replace('\\', '/').removePrefix("/").removePrefix("./")

    private fun parsed(file: ImportedFile) = try {
        parseXml(file.bytes.decodeLibraryText())
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    }
}
