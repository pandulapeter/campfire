/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.buildLogic.caching

import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.process.CommandLineArgumentProvider
import java.io.File

/**
 * A system property naming a file or folder of the checkout that a test reads, added to a `Test` task's
 * `jvmArgumentProviders` in place of `systemProperty(name, path.absolutePath)`. A plain system property is an input by
 * its value, the absolute path, so two checkouts (two worktrees, or CI's and a machine's) never share the test's result
 * from the build cache, and the file's content is no input at all. Here the content is the input, by its path within the
 * checkout, and the absolute path is only what the test is handed.
 */
class PathSystemProperty(
    @get:Input val name: String,
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) val path: File,
) : CommandLineArgumentProvider {

    override fun asArguments() = listOf("-D$name=${path.absolutePath}")
}
