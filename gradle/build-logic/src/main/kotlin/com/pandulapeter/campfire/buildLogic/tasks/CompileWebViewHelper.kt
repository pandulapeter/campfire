/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.buildLogic.tasks

import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * Compiles the desktop's web view helper (`campfirewebview`, the JNI library `NativeWebView.kt` in
 * `:data:source:remote:implementation` loads) for the machine the build runs on, as jpackage packages for it alone:
 * Objective-C over WebKit with the Command Line Tools' clang on macOS, C++ over WebView2 with MSVC on Windows (its
 * loader linked in statically from the pinned WebView2 SDK, fetched from NuGet and checked against its SHA-256), and C on
 * Linux, which reaches WebKitGTK through `dlopen` and so needs nothing but a C compiler.
 */
abstract class CompileWebViewHelper : CompileNativeHelper(
    missingHelper = "No web view helper is built, so this build cannot read pages",
) {

    @get:Input
    abstract val webView2Version: Property<String>

    @get:Input
    abstract val webView2Sha256: Property<String>

    /** Where the WebView2 SDK is downloaded to and unpacked, kept between builds. */
    @get:Internal
    abstract val downloadDirectory: DirectoryProperty

    override fun compile(system: String, sources: File, include: File, output: File) = when (system) {
        "macos" -> compileForMac(sources.resolve("macos/CampfireWebView.m"), include, output.resolve("libcampfirewebview.dylib"))
        "linux" -> compileForLinux(sources.resolve("linux/CampfireWebView.c"), include, output.resolve("libcampfirewebview.so"))
        "windows" -> compileForWindows(sources.resolve("windows/CampfireWebView.cpp"), include, output.resolve("campfirewebview.dll"))
        else -> skip("no web view helper is made for $system")
    }

    private fun compileForMac(source: File, include: File, library: File) =
        compileWithClang(source, include, library, "-fobjc-arc", "-framework", "Foundation", "-framework", "WebKit")

    private fun compileForLinux(source: File, include: File, library: File) {
        if (!succeeds("cc", "--version")) return skip("there is no C compiler (cc)")
        run(
            "cc", "-shared", "-fPIC", "-Os", "-Wall", "-Werror", "-s",
            "-I${include.path}", "-I${include.resolve("linux").path}",
            "-o", library.path, source.path, "-ldl", "-lpthread",
        )
    }

    private fun compileForWindows(source: File, include: File, library: File) {
        val sdk = lazy { webView2Sdk() }
        compileWithMsvc(
            source = source,
            include = include,
            library = library,
            compilerOptions = { listOf("/EHsc", "/std:c++17", "/I\"${sdk.value.resolve("include").path}\"") },
            libraries = {
                listOf("\"${sdk.value.resolve("WebView2LoaderStatic.lib").path}\"") +
                    listOf("ole32.lib", "oleaut32.lib", "user32.lib", "advapi32.lib", "shell32.lib", "version.lib")
            },
        )
    }

    /**
     * The WebView2 SDK's headers and static loader for x64, from the NuGet package of the pinned version, downloaded
     * once and refused unless it is the exact package its SHA-256 names.
     */
    private fun webView2Sdk(): File {
        val folder = downloadDirectory.get().asFile.resolve("webview2-${webView2Version.get()}")
        val unpacked = folder.resolve("sdk")
        if (unpacked.resolve("WebView2LoaderStatic.lib").isFile) return unpacked
        folder.mkdirs()
        val nupkg = folder.resolve("microsoft.web.webview2.${webView2Version.get()}.nupkg")
        URI("https://www.nuget.org/api/v2/package/Microsoft.Web.WebView2/${webView2Version.get()}").toURL().openStream().use { input ->
            nupkg.outputStream().use { input.copyTo(it) }
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(nupkg.readBytes()).joinToString("") { "%02x".format(it) }
        if (digest != webView2Sha256.get().lowercase()) {
            nupkg.delete()
            throw GradleException("The WebView2 SDK ${webView2Version.get()} downloaded from NuGet has the SHA-256 $digest, not ${webView2Sha256.get()}.")
        }
        unpacked.resolve("include").mkdirs()
        ZipFile(nupkg).use { zip ->
            mapOf(
                "build/native/include/WebView2.h" to "include/WebView2.h",
                "build/native/include/WebView2EnvironmentOptions.h" to "include/WebView2EnvironmentOptions.h",
                "build/native/x64/WebView2LoaderStatic.lib" to "WebView2LoaderStatic.lib",
            ).forEach { (entry, target) ->
                val found = zip.getEntry(entry) ?: throw GradleException("The WebView2 SDK has no $entry.")
                zip.getInputStream(found).use { input -> unpacked.resolve(target).outputStream().use { input.copyTo(it) } }
            }
        }
        nupkg.delete()
        return unpacked
    }
}
