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
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
    id("campfire-style")
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }
    sourceSets {
        iosMain.dependencies {
            implementation(project(":app:di"))
            implementation(project(":data:model"))
            implementation(project(":data:source:remote:implementation"))
            implementation(project(":domain:api"))
            implementation(project(":libs:metronome:api"))
            implementation(project(":presentation:shell"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.ui)
            // The screen tour's view model, shared by the tour and the app it drives (ScreenTourStart.kt).
            implementation(libs.koin.compose.viewmodel)
        }
    }
}
