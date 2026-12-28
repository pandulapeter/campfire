/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:Suppress("UnstableApiUsage")

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    includeBuild("gradle")
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    // Not FAIL_ON_PROJECT_REPOS, because the Kotlin/Wasm browser tooling insists on adding the Node.js and Yarn
    // download repositories to the root project. PREFER_SETTINGS ignores those in favour of the ones declared below.
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
        // The distributions the Kotlin/Wasm browser tooling downloads through Gradle.
        exclusiveContent {
            forRepository {
                ivy("https://nodejs.org/dist") {
                    name = "Node.js distributions"
                    patternLayout { artifact("v[revision]/[artifact](-v[revision]-[classifier]).[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeGroup("org.nodejs") }
        }
        exclusiveContent {
            forRepository {
                ivy("https://github.com/yarnpkg/yarn/releases/download") {
                    name = "Yarn distributions"
                    patternLayout { artifact("v[revision]/[artifact](-v[revision]).[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeGroup("com.yarnpkg") }
        }
        exclusiveContent {
            forRepository {
                ivy("https://github.com/WebAssembly/binaryen/releases/download") {
                    name = "Binaryen distributions"
                    patternLayout { artifact("version_[revision]/[artifact]-version_[revision]-[classifier].[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeGroup("com.github.webassembly") }
        }
    }
}

/**
 * `local.properties` is never committed, so it is where real signing credentials and API keys belong. Loading it
 * here, and letting it overwrite the matching Gradle property on every project, means the build files only ever read
 * an ordinary property and never learn that an override mechanism exists.
 *
 * Anything not overridden falls back to the default declared in `gradle.properties`, which is what lets a fresh
 * clone build every variant without being handed a single secret.
 */
val localProperties = java.util.Properties()
java.io.File(settingsDir, "local.properties").let { file ->
    // UTF-8 rather than the ISO-8859-1 Properties.load(InputStream) assumes: the workflows write the file with printf
    // and people write it in their editor, both in UTF-8, and a password or a path with an accent would otherwise be
    // read as something else. A file Properties.store wrote (Android Studio's sdk.dir) escapes non-ASCII as \uXXXX,
    // so it reads the same either way.
    if (file.exists()) file.reader(Charsets.UTF_8).use(localProperties::load)
}
gradle.beforeProject {
    localProperties.forEach { name, value -> extensions.extraProperties.set(name.toString(), value) }
}

rootProject.name = "Campfire"
include(
    ":app:android",
    ":app:desktop",
    ":app:di",
    ":app:ios",
    ":app:web",
    ":data:formats",
    ":data:model",
    ":data:repository:api",
    ":data:repository:implementation",
    ":data:source:local:api",
    ":data:source:local:implementation",
    ":data:source:remote:api",
    ":data:source:remote:implementation",
    ":data:source:remote:testing",
    ":data:sync:implementation",
    ":domain:api",
    ":domain:implementation",
    ":libs:abc:api",
    ":libs:abc:implementation",
    ":libs:audio-session",
    ":libs:chordpro",
    ":libs:chord-sheet",
    ":libs:metronome:api",
    ":libs:metronome:implementation",
    ":libs:midi:api",
    ":libs:midi:implementation",
    ":libs:midi:testing",
    ":libs:page-song",
    ":libs:testing",
    ":libs:tuner:api",
    ":libs:tuner:implementation",
    ":presentation:shell",
    ":presentation:design-system",
    ":presentation:feature-audience",
    ":presentation:feature-backing",
    ":presentation:feature-chords",
    ":presentation:feature-editor",
    ":presentation:feature-export",
    ":presentation:feature-import-report",
    ":presentation:feature-lookup",
    ":presentation:feature-metronome",
    ":presentation:feature-onboarding",
    ":presentation:feature-scales",
    ":presentation:feature-setlists",
    ":presentation:feature-settings",
    ":presentation:feature-shortcuts",
    ":presentation:feature-song-details",
    ":presentation:feature-songs",
    ":presentation:feature-spread-the-word",
    ":presentation:feature-tuner",
    ":presentation:feature-widget",
    ":presentation:foundation",
    ":presentation:music",
    ":presentation:resources",
    ":presentation:song-view",
    ":presentation:state",
    ":presentation:testing",
    ":tools:baseline-profile",
    ":tools:screenshots",
)
