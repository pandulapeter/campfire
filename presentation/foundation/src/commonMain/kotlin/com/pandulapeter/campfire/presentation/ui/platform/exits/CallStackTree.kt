/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform.exits

/**
 * The stack of the thread a crash or a hang was on, of MetricKit's call stack tree ([json], `MXCallStackTree`'s own), then
 * each binary in it with its UUID and where it was loaded: the frames are addresses without names, and those two are what an
 * archive's symbols are looked up with (`app/ios/CLAUDE.md`). A hang's tree is of samples and branches, where the branch
 * seen most is followed. Empty where [json] is no such tree.
 */
internal fun stackOf(json: String): String {
    val stacks = jsonNodeOf(json)?.childrenAt("callStacks").orEmpty()
    val stack = stacks.firstOrNull { it.values["threadAttributed"] == "true" } ?: stacks.firstOrNull()
    val frames = generateSequence(stack?.mostSampled("callStackRootFrames")) { it.mostSampled("subFrames") }.take(MAX_FRAMES).toList()
    val binaries = LinkedHashMap<String, String>()
    val lines = frames.mapIndexed { index, frame ->
        val binary = frame.values["binaryName"] ?: "unknown"
        val address = frame.number("address")
        val offset = frame.number("offsetIntoBinaryTextSegment")
        if (binary !in binaries) binaries[binary] = "$binary ${frame.values["binaryUUID"]} loaded at ${(address - offset).asAddress()}"
        "  #$index $binary ${address.asAddress()} +$offset"
    }
    return (lines + binaries.values).joinToString("\n")
}

private fun JsonNode.mostSampled(key: String) = childrenAt(key).maxByOrNull { it.number("sampleCount") }

private fun JsonNode.number(key: String) = values[key]?.toLongOrNull() ?: 0

private const val MAX_FRAMES = 60
