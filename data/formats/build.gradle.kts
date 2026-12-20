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
    id("campfire-library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":data:model"))
            implementation(project(":libs:chordpro"))
            // The extractors build the chord sheet the converter reads, and return it.
            api(project(":libs:chord-sheet"))
            // The extractors give way and rethrow a cancellation on long documents.
            implementation(libs.kotlin.coroutines)
        }
        commonTest.dependencies {
            implementation(project(":libs:testing"))
        }
    }
}
