/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
plugins {
    id("campfire-presentation")
    alias(libs.plugins.kotlin.serialization)
}

// The app version is declared in gradle.properties; this makes it visible to the shared UI.
val generateVersionFile = tasks.register("generateVersionFile") {
    val versionName = project.property("campfire.versionName").toString()
    val outputDirectory = layout.buildDirectory.dir("generated/version/kotlin")
    inputs.property("versionName", versionName)
    outputs.dir(outputDirectory)
    doLast {
        outputDirectory.get().asFile.resolve("com/pandulapeter/campfire/presentation").let { directory ->
            directory.mkdirs()
            directory.resolve("CampfireVersion.kt").writeText(
                """
                package com.pandulapeter.campfire.presentation

                const val CAMPFIRE_VERSION_NAME = "$versionName"

                """.trimIndent()
            )
        }
    }
}

kotlin {
    sourceSets {
        commonMain {
            kotlin.srcDir(generateVersionFile)
            dependencies {
                api(project(":presentation:resources"))
                // The picture formats the re-encoder tries.
                implementation(project(":data:formats"))
                // A pasted page's HTML and a share's subject are read as a chord sheet's.
                implementation(project(":libs:chord-sheet"))
                // A song's time signature is mapped onto the click's own.
                implementation(project(":libs:metronome:api"))
                implementation(libs.kotlin.serialization.json)
            }
        }
        commonTest.dependencies {
            // The lyrics search is timed against itself, see :libs:testing.
            implementation(project(":libs:testing"))
        }
        desktopTest.dependencies {
            // The image tests decode and draw real bitmaps off screen and therefore need Skia's native runtime.
            implementation(compose.desktop.currentOs)
        }
        androidMain.dependencies {
            // Edge-to-edge system bar styling and the activity result contracts of the file and photo pickers.
            implementation(libs.androidx.activity.compose)
            // The shared link a first launch was installed from, see ui/platform/InstallReferrer.kt.
            implementation(libs.google.playInstallReferrer)
        }
        iosTest.dependencies {
            // A text field's hand-over to UIKit is driven through Compose's own.
            implementation(libs.compose.ui.test)
        }
        wasmJsMain.dependencies {
            // Opening URLs in a new tab and the browser's own file input.
            implementation(libs.kotlin.browser)
        }
    }
}
