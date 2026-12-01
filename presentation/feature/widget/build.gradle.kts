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
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // A cover's size is read from its header before its thumbnail is made.
            implementation(project(":data:formats"))
            // The next gig and the countdown are worked out from the device's day.
            implementation(libs.kotlin.datetime)
            // The snapshot the widgets read is written as JSON.
            implementation(libs.kotlin.serialization.json)
        }
    }
}
