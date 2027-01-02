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

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject

/**
 * Compiles a JNI library of the desktop app's own for the machine the build runs on, as jpackage packages for it alone.
 *
 * Where the host has no compiler for it the task writes nothing and says so: a fresh clone still builds and runs every
 * platform, and that build only lacks what the library does. A compiler that is there and fails fails the build, and so
 * does a missing one where [required] (the workflows), so that no release goes out without the library.
 *
 * @param missingHelper What a build without the library cannot do, as the warning about it starts.
 */
abstract class CompileNativeHelper(
    private val missingHelper: String,
) : DefaultTask() {

    @get:Inject
    abstract val execOperations: ExecOperations

    /** The `native/` folder, with a folder in it for each system the library is made for: `macos`, `windows`, `linux`. */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: DirectoryProperty

    /** The JDK whose `include` folder has the JNI headers. */
    @get:Input
    abstract val javaHome: Property<String>

    /** `macos`, `windows`, `linux`, or `other`, and the host's `os.arch`, which decide what is built. */
    @get:Input
    abstract val hostSystem: Property<String>

    @get:Input
    abstract val hostArchitecture: Property<String>

    /** Every GitHub runner sets CI, and a release built without the library would quietly lose what it does. */
    @get:Input
    abstract val required: Property<Boolean>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    init {
        val name = System.getProperty("os.name").orEmpty().lowercase()
        hostSystem.convention(listOf("mac" to "macos", "windows" to "windows", "linux" to "linux").firstOrNull { it.first in name }?.second ?: "other")
        hostArchitecture.convention(System.getProperty("os.arch").orEmpty())
        required.convention(project.providers.environmentVariable("CI").map { it == "true" }.orElse(false))
        // A compiler installed since is no input, so a build that had none asks again.
        outputs.upToDateWhen { task -> !(task as CompileNativeHelper).outputDirectory.get().asFileTree.isEmpty }
    }

    @TaskAction
    fun compile() {
        val output = outputDirectory.get().asFile
        output.deleteRecursively()
        output.mkdirs()
        compile(system = hostSystem.get(), sources = sources.get().asFile, include = File(javaHome.get(), "include"), output = output)
    }

    protected abstract fun compile(system: String, sources: File, include: File, output: File)

    /** With the Command Line Tools' clang, [options] being the frameworks and what else [source] needs. */
    protected fun compileWithClang(source: File, include: File, library: File, vararg options: String) {
        if (!succeeds("xcrun", "--find", "clang")) return skip("the Xcode Command Line Tools are not installed")
        val architecture = if (hostArchitecture.get() in setOf("aarch64", "arm64")) "arm64" else "x86_64"
        run(
            "xcrun", "clang", "-dynamiclib", "-Os", "-Wall", "-Werror",
            // The app's own minimum (minimumSystemVersion in :app:desktop).
            "-mmacosx-version-min=12.0", "-arch", architecture,
            "-I${include.path}", "-I${include.resolve("darwin").path}",
            *options,
            "-Wl,-S,-x", "-o", library.path, source.path,
        )
    }

    /** With the C compiler Linux calls `cc`. What else [source] needs it loads itself, as it may not be there. */
    protected fun compileWithCc(source: File, include: File, library: File) {
        if (!succeeds("cc", "--version")) return skip("there is no C compiler (cc)")
        run(
            "cc", "-shared", "-fPIC", "-Os", "-Wall", "-Werror", "-s",
            "-I${include.path}", "-I${include.resolve("linux").path}",
            "-o", library.path, source.path, "-ldl", "-lpthread",
        )
    }

    /** With MSVC, for x64 alone. The options are asked for only once there is a compiler to give them to. */
    protected fun compileWithMsvc(
        source: File,
        include: File,
        library: File,
        compilerOptions: () -> List<String> = { emptyList() },
        libraries: () -> List<String>,
    ) {
        if (hostArchitecture.get() !in setOf("amd64", "x86_64")) return skip("only x64 Windows gets one")
        val vcvars = visualStudioEnvironmentScript() ?: return skip("Visual Studio's C++ tools (MSVC) are not installed")
        val work = temporaryDir.resolve("windows").apply {
            deleteRecursively()
            mkdirs()
        }
        // cl needs the environment vcvars64.bat sets up, which only lives as long as the cmd that called it.
        val script = work.resolve("compile.cmd")
        val command = listOf("cl", "/nologo", "/O1", "/MT", "/W3", "/WX", "/LD") + compilerOptions() +
            listOf("/I\"${include.path}\"", "/I\"${include.resolve("win32").path}\"", "\"${source.path}\"", "/Fe\"${library.path}\"", "/link") +
            libraries()
        script.writeText(
            listOf(
                "@echo off",
                "call \"${vcvars.path}\" >nul || exit /b 1",
                // The objects land in the working folder, never next to the sources.
                "cd /d \"${work.path}\"",
                command.joinToString(" "),
            ).joinToString("\r\n", postfix = "\r\n"),
        )
        run("cmd", "/c", script.path)
        // The linker leaves an import library and an export file beside the DLL, which nothing loads.
        library.parentFile.listFiles { file -> file.extension in setOf("lib", "exp") }.orEmpty().forEach { it.delete() }
    }

    /** vcvars64.bat of the newest Visual Studio (Build Tools included) that has the x64 C++ tools, found by vswhere. */
    private fun visualStudioEnvironmentScript(): File? {
        val programFiles = System.getenv("ProgramFiles(x86)") ?: return null
        val vswhere = File(programFiles, "Microsoft Visual Studio/Installer/vswhere.exe").takeIf { it.isFile } ?: return null
        val path = output(
            vswhere.path, "-latest", "-products", "*", "-requires", "Microsoft.VisualStudio.Component.VC.Tools.x86.x64",
            "-find", "VC\\Auxiliary\\Build\\vcvars64.bat",
        )?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim()
        return path?.let(::File)?.takeIf { it.isFile }
    }

    protected fun skip(reason: String) {
        val message = "$missingHelper: $reason."
        if (required.get()) throw GradleException(message)
        logger.warn(message)
    }

    private fun succeeds(vararg command: String) = output(*command) != null

    /** What [command] prints, or null where it cannot be started or fails. */
    private fun output(vararg command: String): String? = try {
        val stream = ByteArrayOutputStream()
        val result = execOperations.exec {
            commandLine(*command)
            standardOutput = stream
            errorOutput = ByteArrayOutputStream()
            isIgnoreExitValue = true
        }
        if (result.exitValue == 0) stream.toString() else null
    } catch (_: Exception) {
        null
    }

    private fun run(vararg command: String) {
        execOperations.exec { commandLine(*command) }
    }
}
