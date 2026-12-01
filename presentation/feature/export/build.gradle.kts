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
            // A song's ABC tunes are engraved into the PDF as on screen.
            implementation(project(":libs:abc:api"))
            // The covers the print preview draws.
            implementation(libs.coil.compose)
            // The setlist's date on its PDF.
            implementation(libs.kotlin.datetime)
        }
    }
}
