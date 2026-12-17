/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReadAsImportedFilesTest {

    private fun folder(build: File.() -> Unit): File = Files.createTempDirectory("campfire-drop").toFile().apply {
        try {
            build()
        } finally {
            deleteOnExit()
        }
    }

    private fun File.file(path: String, text: String = "x") = File(this, path).apply {
        parentFile.mkdirs()
        writeText(text)
    }

    private fun File.importedNames() = listOf(absolutePath).readAsImportedFiles(receiver = null).map { it.name }

    @Test
    fun `a dropped folder is read through the folders inside it, each in name order`() {
        val root = folder {
            file("songs/b.cho")
            file("songs/a.cho")
            file("setlists/night.setlist.json")
            file("top.txt")
        }

        assertEquals(listOf("night.setlist.json", "a.cho", "b.cho", "top.txt"), root.importedNames())
    }

    @Test
    fun `a folder reports the files the import does not know as skipped, unread, and leaves out hidden entries`() {
        val root = folder {
            file("a.cho")
            file("._a.cho")
            file(".git/config.cho")
            file("photo.jpg", text = "not a zip")
        }

        val files = listOf(root.absolutePath).readAsImportedFiles(receiver = null)

        assertEquals(listOf("a.cho", "photo.jpg"), files.map { it.name })
        assertEquals(listOf(true, false), files.map { it.bytes.isNotEmpty() })
    }

    @Test
    fun `a folder reads a file under an unknown name only where it starts as an archive does`() {
        // A zip's local file header, which is all the peek looks at.
        val zip = byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 3, 4) + ByteArray(100)
        val root = folder {
            File(this, "backup.bak").writeBytes(zip)
            File(this, "photo.heic").writeBytes(ByteArray(4096) { 7 })
        }

        val files = listOf(root.absolutePath).readAsImportedFiles(receiver = null)

        assertEquals(listOf("backup.bak", "photo.heic"), files.map { it.name })
        assertContentEquals(zip, files.first().bytes)
        assertEquals(ImportedFile.unread("photo.heic"), files.last())
    }

    @Test
    fun `a folder reads an extensionless chord sheet as text`() {
        val root = folder { file("Riverlight", text = "G   D\nDown by the river\n") }

        val file = listOf(root.absolutePath).readAsImportedFiles(receiver = null).single()

        assertEquals("Riverlight", file.name)
        assertTrue(file.isPlainTextByContent)
    }

    @Test
    fun `a folder is read no deeper than the depth limit`() {
        val root = folder {
            val deepest = (1 until ImportLimits.MAX_FOLDER_DEPTH).joinToString("/") { "d$it" }
            file("$deepest/inside.cho")
            file("$deepest/d/outside.cho")
        }

        assertEquals(listOf("inside.cho"), root.importedNames())
    }

    @Test
    fun `a file that may not be read says so and does not lose the one next to it`() {
        val root = folder {
            file("a.cho")
            file("b.cho")
        }
        val locked = File(root, "a.cho").apply { setReadable(false) }
        // Permissions mean nothing to a superuser or on Windows, and the case cannot be set up there.
        if (locked.canRead()) return

        val files = listOf(root.absolutePath).readAsImportedFiles(receiver = null)

        assertEquals(listOf(ImportedFile.UnreadReason.COULD_NOT_READ, null), files.sortedBy { it.name }.map { it.unreadReason })
    }

    @Test
    fun `a named file that is not there says so and does not lose the one next to it`() {
        val root = folder { file("a.cho") }

        val files = listOf(File(root, "gone.cho").absolutePath, File(root, "a.cho").absolutePath).readAsImportedFiles(receiver = null)

        assertEquals(listOf("gone.cho", "a.cho"), files.map { it.name })
        assertEquals(listOf(ImportedFile.UnreadReason.COULD_NOT_READ, null), files.map { it.unreadReason })
    }

    @Test
    fun `a file named on its own is handed over whatever it is called, to be reported as skipped`() {
        val root = folder { file("photo.jpg") }

        assertEquals(listOf("photo.jpg"), listOf(File(root, "photo.jpg").absolutePath).readAsImportedFiles(receiver = null).map { it.name })
    }
}
