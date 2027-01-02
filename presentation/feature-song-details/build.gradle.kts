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
            // The dock's click.
            implementation(project(":libs:metronome:api"))
            // The MIDI sheet says how each device stands.
            implementation(project(":libs:midi:api"))
            // The dock's instrument card names the tuning the diagrams are drawn for.
            implementation(project(":libs:tuner:api"))
            // A song's ABC tunes are drawn with the tablature of the player's instrument.
            implementation(project(":libs:abc:api"))
        }
    }
}
