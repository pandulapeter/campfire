/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.data.formats.zip.ZipEntry
import com.pandulapeter.campfire.data.formats.zip.ZipWriter
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores
import com.pandulapeter.campfire.testing.HardName
import com.pandulapeter.campfire.testing.HardText
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Every [HardName] as the title and the artist, and with every [HardText] among the words, of a song in every format the
 * import reads, one import of them all a format.
 */
internal class HardInputImportTest {

    private class Format(val name: String, val fileName: (Int) -> String, val write: suspend (title: String, words: String) -> ByteArray)

    private val formats = listOf(
        Format("chordpro", { "$it.cho" }) { t, w -> "{title: $t}\n{artist: $t}\n[G]Down by the [D]river\n$w\n[C]Sang until morning".encodeToByteArray() },
        Format("text", { "$it.txt" }) { t, w -> "$t\n\nG           D\nDown by the river\n$w\nC           G\nSang until morning".encodeToByteArray() },
        Format("onsong", { "$it.onsong" }) { t, w -> "$t\n$t\nKey: G\n\nVerse 1:\n[G]Down by the [D]river\n$w\n[C]Sang until morning".encodeToByteArray() },
        Format("cpm", { "$it.cpm" }) { t, w -> "{title: $t}\n{artist: $t}\n[G]Down by the [D]river\n$w\n[C]Sang until morning".encodeToByteArray() },
        Format("abc", { "$it.abc" }) { t, w -> "X:1\nT:$t\nC:$t\nM:4/4\nL:1/4\nK:G\n\"G\"GABc|\"D\"dcBA|\nw: Down by the ri-ver\nW: ${w.lines().joinToString("\nW: ")}\n".encodeToByteArray() },
        Format("opensong", { "$it" }) { t, w -> "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<song><title>${t.xml()}</title><author>${t.xml()}</author><lyrics>[V1]\n.G           D\n Down by the river\n ${w.xml()}\n.C           G\n Sang until morning</lyrics></song>".encodeToByteArray() },
        Format("openlyrics", { "$it.xml" }) { t, w -> ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<song xmlns=\"http://openlyrics.info/namespace/2009/song\" version=\"0.9\"><properties><titles><title>${t.xml()}</title></titles><authors><author>${t.xml()}</author></authors></properties>" +
            "<lyrics><verse name=\"v1\"><lines>Down by the <chord name=\"D\"/>river<br/>${w.xml()}<br/>Sang until morning</lines></verse></lyrics></song>").encodeToByteArray() },
        Format("justchords", { "$it.justchords" }) { t, w -> "{\"songs\": [{\"id\": \"1\", \"title\": ${JsonPrimitive(t)}, \"artist\": ${JsonPrimitive(t)}, \"rawData\": ${JsonPrimitive("G           D\nDown by the river\n$w\nC           G\nSang until morning")}}]}".encodeToByteArray() },
        Format("json", { "$it.json" }) { t, w -> "[{\"title\": ${JsonPrimitive(t)}, \"artist\": ${JsonPrimitive(t)}, \"content\": ${JsonPrimitive("G           D\nDown by the river\n$w\nC           G\nSang until morning")}}]".encodeToByteArray() },
        Format("musicxml", { "$it.musicxml" }) { t, w ->
            MusicXmlScores.score(listOf(MusicXmlScores.attributes() + MusicXmlScores.note("G4", 4, MusicXmlScores.lyric("Down")) + MusicXmlScores.note("A4", 4, MusicXmlScores.lyric(w.xml())) + MusicXmlScores.note("G4", 4, MusicXmlScores.lyric("until")) + MusicXmlScores.note("G4", 4, MusicXmlScores.lyric("morning"))), title = t.xml(), composer = t.xml()).encodeToByteArray()
        },
        Format("docx", { "$it.docx" }) { t, w ->
            fun paragraph(text: String) = text.split('\n').joinToString("") { "<w:p><w:r><w:rPr><w:rFonts w:ascii='Courier New'/></w:rPr><w:t xml:space='preserve'>${it.xml()}</w:t></w:r></w:p>" }
            ZipWriter.write(listOf(ZipEntry("[Content_Types].xml", "<Types/>".encodeToByteArray()), ZipEntry("word/document.xml", ("<?xml version='1.0'?><w:document xmlns:w='urn:w'><w:body>" + paragraph("$t\n\nG           D\nDown by the river\n$w\nC           G\nSang until morning") + "<w:sectPr/></w:body></w:document>").encodeToByteArray())))
        },
    )

    @Test
    fun `a song of any name and words in any format is imported and the library survives its export`() = runBlocking {
        formats.forEach { format ->
            val inputs = HardName.entries.map { Input("title ${it.name}", title = it.text, words = "la la") } +
                HardName.entries.map { Input("words ${it.name}", title = "River", words = it.text) } +
                HardText.entries.map { Input("words ${it.name}", title = "River", words = it.text) }
            ImportApp().use { app ->
                val outcome = app.importPicked(inputs.mapIndexed { index, input -> format.fileName(index) to format.write(input.title, "${input.words}\nverse $index of the song") })
                assertEquals(null, outcome.failure, format.name)
                val texts = outcome.library.keys.filter { it.startsWith("songs/") }.map(app::libraryText)
                val lost = inputs.filterIndexed { index, _ -> texts.none { "verse $index of the song" in it } }.map { it.name }
                // Bytes that no text file holds are a file of something else, which is reported.
                assertEquals(outcome.plan?.skippedFiles?.size, lost.size, "${format.name}: lost $lost but skipped ${outcome.plan?.skippedFiles}")
                // An object with no title is a song only among songs that have one, and here each is alone in its file.
                val unread = listOf("words NUL", "words CONTROLS") + if (format.name == "json") listOf("title EMPTY", "title SPACES") else emptyList()
                assertEquals(emptyList(), lost - unread, format.name)
                // A song is a file of the library whatever it was read from, so one format that keeps every name and text is enough.
                if (format.name == "chordpro") assertExportsWhole(app, format.name)
            }
        }
    }

    /** A backup of many songs tells of each one it could not bring over, whatever the others are. */
    @Test
    fun `every song of a backup of songs of any name is imported or reported`() = runBlocking {
        val songs = HardName.entries.mapIndexed { index, name ->
            "{\"id\": \"$index\", \"title\": ${JsonPrimitive(name.text)}, \"rawData\": ${JsonPrimitive("G           D\nDown by the river\nverse $index of the song")}}"
        }
        ImportApp().use { app ->
            val outcome = app.importPicked("backup.justchords", songs.joinToString(prefix = "{\"songs\": [", postfix = "]}").encodeToByteArray())
            val texts = outcome.library.keys.map(app::libraryText)
            val lost = HardName.entries.filterIndexed { index, _ -> texts.none { "verse $index of the song" in it } }
            assertEquals(outcome.plan?.skippedFiles?.size, lost.size, "Lost $lost but skipped ${outcome.plan?.skippedFiles}")
        }
    }

    private suspend fun assertExportsWhole(app: ImportApp, name: String) = ImportApp().use { other ->
        val outcome = other.import("library.zip", app.exportLibrary())
        assertEquals(null, outcome.failure, name)
        // Imported, a song is tidied and filed by its header, which is all that may differ.
        val songs = { it: ImportApp -> it.library().keys.map { path -> ChordProPrettifier.prettify(it.libraryText(path)) }.toSet() }
        assertEquals(emptyList(), (songs(app) - songs(other)).map { it.take(200) }, "$name exported and imported, skipped ${outcome.plan?.skippedFiles}")
    }

    private class Input(val name: String, val title: String, val words: String)

    private fun String.xml() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
