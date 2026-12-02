/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.buildLogic.plugins

import com.pandulapeter.campfire.buildLogic.extensions.libs
import com.pandulapeter.campfire.buildLogic.testing.PathSystemProperty
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Every `:presentation:*` module: the Compose library setup, Koin, and the libraries nearly every screen and
 * holder reads (Compose, lifecycle, coroutines, the use cases, the ChordPro model), so that a file moved between them
 * finds what it used before. What only some of them need is declared in their own build files.
 *
 * A feature (`:presentation:feature-*`) is given the shared modules too, and may depend on no other feature and not on
 * the shell (`:presentation:shell`): a feature opens another through a destination on the shared back stack, and the
 * shell is what puts the features together. The rule fails the configuration that declares such a dependency, as
 * `campfire-library` does for `:libs:*`.
 */
class PresentationPlugin : Plugin<Project> {

    override fun apply(target: Project): Unit = with(target) {
        with(pluginManager) {
            apply(ComposeLibraryPlugin::class.java)
            apply(KoinPlugin::class.java)
        }
        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.getByName("commonMain").dependencies {
                implementation(project(":domain:api"))
                implementation(project(":libs:chordpro"))
                COMMON_LIBRARIES.forEach { alias -> implementation(libs.findLibrary(alias).get()) }
                if (path.startsWith(FEATURE)) {
                    implementation(project(":presentation:song-view"))
                }
            }
            if (path != TESTING) {
                sourceSets.getByName("commonTest").dependencies {
                    implementation(project(TESTING))
                }
            }
        }
        if (path.startsWith(FEATURE)) {
            requireNoFeatureOrShellDependencies()
        }
        // Tests that read a font, a demo song, or a license file read it where :presentation:resources keeps it, from
        // whichever module they sit in, so the folder's content is an input of every one of them.
        val resources = rootProject.layout.projectDirectory.dir("presentation/resources/src").asFile
        tasks.withType<Test>().configureEach {
            jvmArgumentProviders.add(PathSystemProperty(RESOURCES_PROPERTY, resources))
        }
    }

    private fun Project.requireNoFeatureOrShellDependencies() {
        val featurePath = path
        configurations.configureEach {
            val configurationName = name
            dependencies.configureEach {
                if (this is ProjectDependency && this.path != featurePath && (this.path == SHELL || this.path.startsWith(FEATURE))) {
                    throw GradleException(
                        "$featurePath depends on ${this.path} in $configurationName, but a feature may depend on neither another feature nor the shell.",
                    )
                }
            }
        }
    }

    private companion object {
        const val RESOURCES_PROPERTY = "campfire.presentationResources"
        const val SHELL = ":presentation:shell"
        const val TESTING = ":presentation:testing"
        const val FEATURE = ":presentation:feature-"
        val COMMON_LIBRARIES = listOf(
            "androidx-lifecycle-runtime-compose",
            "androidx-lifecycle-viewmodel-compose",
            "compose-animation",
            "compose-components-resources",
            "compose-foundation",
            "compose-material3",
            "compose-runtime",
            "compose-ui",
            "koin-compose",
            "kotlin-coroutines",
        )
    }
}
