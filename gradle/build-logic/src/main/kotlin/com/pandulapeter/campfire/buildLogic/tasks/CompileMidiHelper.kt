/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.buildLogic.tasks

import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import java.io.File

/**
 * Compiles the one C file each system has in [sources] over its MIDI: CoreMIDI, WinMM, or ALSA. A system without one
 * gets no library and no warning.
 */
abstract class CompileMidiHelper : CompileNativeHelper(
    missingHelper = "No MIDI helper is built, so this build cannot send MIDI",
) {

    /** The library's, without what a system puts around it. */
    @get:Input
    abstract val libraryName: Property<String>

    override fun compile(system: String, sources: File, include: File, output: File) {
        val source = sources.resolve(system).listFiles { file -> file.extension == "c" }?.singleOrNull() ?: return
        val name = libraryName.get()
        when (system) {
            "macos" -> compileWithClang(source, include, output.resolve("lib$name.dylib"), "-framework", "CoreFoundation", "-framework", "CoreMIDI")
            "linux" -> compileWithCc(source, include, output.resolve("lib$name.so"))
            "windows" -> compileWithMsvc(source = source, include = include, library = output.resolve("$name.dll"), libraries = { listOf("winmm.lib") })
        }
    }
}
