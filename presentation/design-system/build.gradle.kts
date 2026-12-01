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
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":presentation:foundation"))
            // The tempo chip's beat names the click's own time signatures.
            implementation(project(":libs:metronome:api"))
            // The tab chrome follows the back stack's predictive gestures.
            implementation(libs.androidx.navigation3.ui)
            // The cover images: decoding, the memory cache and the crossfade. It is given no network artifact, since
            // the bytes come from GetCoverArtUseCase, which is where the offline copy and the one HTTP client are.
            implementation(libs.coil.compose)
            // A setlist's date and countdown.
            implementation(libs.kotlin.datetime)
        }
    }
}
