/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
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
            // The Metronome page's sounds and beats are the click's own.
            implementation(project(":libs:metronome:api"))
            // The MIDI page lists the outputs there are.
            implementation(project(":libs:midi:api"))
        }
        androidMain.dependencies {
            // The result launcher Play's update flow starts from.
            implementation(libs.androidx.activity.compose)
            // Play's in-app update flow, the one thing only the Android build has, see ui/update/AppUpdate.kt.
            implementation(libs.google.playAppUpdate)
        }
    }
}
