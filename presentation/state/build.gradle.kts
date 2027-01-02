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
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":presentation:design-system"))
            // The deflater the QR code's PNG compresses with, the same one the zip writer uses, and the picture formats.
            implementation(project(":data:formats"))
            // Text pasted or shared into the app is read as a chord sheet.
            implementation(project(":libs:chord-sheet"))
            // Its page clutter is cropped first by the page model, whose weights are one of the resources.
            implementation(project(":libs:page-song"))
            // ABC tunes are engraved as staff notation by abc2svg, behind its own module like the click.
            implementation(project(":libs:abc:api"))
            // The click is the app's rather than a screen's, and is handed a complete pattern by the view model.
            implementation(project(":libs:metronome:api"))
            // The song's sound on the player's MIDI devices.
            implementation(project(":libs:midi:api"))
            implementation(project(":libs:tuner:api"))
            // The destinations are Navigation 3 keys, which every module that opens one sees.
            api(libs.androidx.navigation3.ui)
            // The cover images, decoded from the bytes GetCoverArtUseCase hands over.
            implementation(libs.coil.compose)
            // The one place the shared UI needs a calendar: the local date and time of the last sync.
            implementation(libs.kotlin.datetime)
            // The back stack, written into the view model's saved state so that it survives the process being killed.
            implementation(libs.kotlin.serialization.json)
        }
        commonTest.dependencies {
            implementation(project(":libs:testing"))
            implementation(project(":libs:midi:testing"))
        }
        desktopTest {
            // The round-trip tests read the song corpus :libs:chordpro's own round trips run over.
            resources.srcDir(rootProject.file("libs/chordpro/src/desktopTest/resources"))
        }
        wasmJsMain.dependencies {
            // The address bar the back stack mirrors.
            implementation(libs.kotlin.browser)
        }
    }
}
