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

// Stand-ins for the services sync reaches, for the tests of any module that syncs: an in-memory Google Drive and an
// in-memory Dropbox, each answering its HTTP calls. Never a dependency of main code. It knows nothing of Campfire's own modules beyond what the sync
// library extraction moves into its api (documentation/plans/sync-library-extraction.md), so it moves whole beside the
// providers.

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":data:source:local:api"))
            api(libs.ktor.client.mock)
            implementation(project(":data:model"))
            implementation(libs.kotlin.coroutines)
            implementation(libs.kotlin.serialization.json)
        }
    }
}
