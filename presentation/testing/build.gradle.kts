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

// What the tests of several :presentation modules share: stand-ins for use cases and fixtures. Never a dependency of
// main code; every module's tests get it from campfire-presentation.

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":presentation:state"))
        }
    }
}
