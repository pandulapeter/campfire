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
            // The preview engraves ABC tunes as song details does.
            implementation(project(":libs:abc:api"))
            // The Backing page's tempo is held to the engine's range.
            implementation(project(":libs:metronome:api"))
        }
    }
}
