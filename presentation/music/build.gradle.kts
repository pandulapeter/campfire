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
            api(project(":presentation:state"))
            // The click the metronome panels start and stop, and the readings the tuner shows.
            implementation(project(":libs:metronome:api"))
            implementation(project(":libs:tuner:api"))
            // A song's ABC tunes are heard as abc2svg plays them, and played by the backing.
            api(project(":libs:abc:api"))
        }
    }
}
