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
 * seen most is followed. A crash's stack begins where it happened and a hang's at its outermost caller, by others' reports
 * alone, so a long one keeps both ends and loses its middle. Empty where [json] is no such tree.
 */
internal fun stackOf(json: String): String {
    val stacks = jsonNodeOf(json)?.childrenAt("callStacks").orEmpty()
    val stack = stacks.firstOrNull { it.values["threadAttributed"] == "true" } ?: stacks.firstOrNull()
    val frames = generateSequence(stack?.mostSampled("callStackRootFrames")) { it.mostSampled("subFrames") }.toList()
    val binaries = LinkedHashMap<String, String>()
    val shown = frames.withIndex().filter { (index, _) -> index < END_FRAMES || index >= frames.size - END_FRAMES }
    val lines = shown.map { (index, frame) ->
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

private const val END_FRAMES = 30

/** An object of a JSON text: its numbers, texts, and booleans as written, and the objects it holds, alone or in a list, by [key]. */
private class JsonNode(val key: String?) {
    val values = mutableMapOf<String, String>()
    val children = mutableListOf<JsonNode>()

    fun childrenAt(key: String) = children.filter { it.key == key }
}

/**
 * The outermost object of a JSON text, or as much of it as there is, read without recursion: a call stack tree nests twice for
 * every frame, and the one of an endless recursion is deeper than the serialization library reads.
 */
private fun jsonNodeOf(text: String): JsonNode? {
    class Container(val node: JsonNode, val isList: Boolean, var key: String?)

    val open = mutableListOf<Container>()
    var root: JsonNode? = null
    var isValue = false
    var position = 0
    while (position < text.length) {
        val start = position++
        when (val character = text[start]) {
            '{' -> {
                val parent = open.lastOrNull()
                val node = JsonNode(parent?.key)
                if (parent == null) root = root ?: node else parent.node.children += node
                open += Container(node = node, isList = false, key = null)
                isValue = false
            }
            '[' -> open.lastOrNull()?.let { open += Container(node = it.node, isList = true, key = it.key) }
            '}', ']' -> open.removeLastOrNull()
            ':' -> isValue = true
            ',' -> isValue = false
            else -> if (!character.isWhitespace()) {
                if (character == '"') {
                    while (position < text.length && text[position] != '"') position += if (text[position] == '\\') 2 else 1
                    position++
                } else {
                    while (position < text.length && text[position] !in " \n\r\t,:]}") position++
                }
                val token = text.substring(start, position.coerceAtMost(text.length)).removeSurrounding("\"")
                val container = open.lastOrNull()
                when {
                    container == null || container.isList -> Unit
                    isValue -> container.key?.let { container.node.values[it] = token }
                    else -> container.key = token
                }
            }
        }
    }
    return root
}
