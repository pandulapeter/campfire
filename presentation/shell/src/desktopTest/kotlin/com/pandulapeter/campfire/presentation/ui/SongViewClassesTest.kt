/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import java.io.File
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals

internal class SongViewClassesTest {

    private val classPath = System.getProperty("java.class.path")
    private val classes = classPath.split(File.pathSeparator).filter { it.endsWith(".jar") }
        .flatMap { jar -> ZipFile(jar).use { zip -> zip.entries().asSequence().map { it.name }.filter { it.endsWith(".class") }.toList() } }

    @Test
    fun `every package loaded before the first song is there to load`() {
        assertEquals(emptyList(), songViewPackages.filter { songViewPackage -> classes.none { it.startsWith(songViewPackage) } })
    }

    @Test
    fun `every class of the song view loads`() {
        assertEquals(classes.count { name -> songViewPackages.any { name.startsWith(it) } }, loadSongViewClasses(classPath))
    }
}
