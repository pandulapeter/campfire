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
            // A release link otherwise builds, to drop the file initializer checks a caller has already made, a call graph
            // with one entry per possible callee of every virtual call. Each lambda the app gains adds a callee to every
            // call of a function type, so the graph grows with the square of the code: 70 million entries and over 3 GB
            // of the compiler's heap, more than everything else in the link together, which a 7 GB CI runner cannot
            // hold. Without the phase those checks stay (a flag read each), and the code is 0.1% larger.
            freeCompilerArgs += "-Xdisable-phases=RemoveRedundantCallsToStaticInitializersPhase"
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
