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

/** The packages of most of the classes the first song opened takes, those in the packages under them included. */
internal val songViewPackages = listOf(
    "com/pandulapeter/campfire/presentation/ui/screens/songDetails/",
    "com/pandulapeter/campfire/presentation/ui/songView/",
    "com/pandulapeter/campfire/presentation/ui/songLayout/",
    "com/pandulapeter/campfire/presentation/ui/songBacking/",
    "com/pandulapeter/campfire/presentation/ui/backing/",
    "com/pandulapeter/campfire/presentation/ui/metronome/",
    "com/pandulapeter/campfire/presentation/ui/chords/",
    "com/pandulapeter/campfire/presentation/ui/notation/",
    "androidx/compose/foundation/pager/",
)

/**
 * Loads and links every class of [songViewPackages] in the jars of [classPath], and returns how many. None is initialized, so
 * no code of theirs runs beside the window's: a class initialized on two threads at once may wait for itself forever.
 */
internal fun loadSongViewClasses(classPath: String = System.getProperty("java.class.path")): Int {
    val classLoader = CampfireViewModel::class.java.classLoader
    return classPath.split(File.pathSeparator).filter { it.endsWith(".jar") }.sumOf { jar -> songViewClassNames(File(jar)).count { isLoaded(it, classLoader) } }
}

private fun songViewClassNames(jar: File) = ZipFile(jar).use { zip ->
    zip.entries().asSequence()
        .map { it.name }
        .filter { name -> name.endsWith(CLASS_SUFFIX) && songViewPackages.any { name.startsWith(it) } }
        .map { it.removeSuffix(CLASS_SUFFIX).replace('/', '.') }
        .toList()
}

/** A class is linked before its methods are listed. One that cannot be, for want of an optional dependency, is left for whoever needs it. */
private fun isLoaded(name: String, classLoader: ClassLoader) = try {
    val _ = Class.forName(name, false, classLoader).declaredMethods
    true
} catch (_: LinkageError) {
    false
}

private const val CLASS_SUFFIX = ".class"
