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

// Simulated MIDI devices behind the seam of :libs:midi:api, for the tests of any module. Never a dependency of main code.

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":libs:midi:api"))
            implementation(libs.kotlin.coroutines)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.coroutines.test)
        }
    }
}
