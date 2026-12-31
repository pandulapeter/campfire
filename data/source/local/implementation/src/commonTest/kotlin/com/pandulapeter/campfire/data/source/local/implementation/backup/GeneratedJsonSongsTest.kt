/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import com.pandulapeter.campfire.testing.HardName
import com.pandulapeter.campfire.testing.TIMED_TEST_TIMEOUT
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What is promised of a backup of any shape: every object with a title and a sheet is a song however deep it is and whatever
 * its title, once, with its own words and no other's, and so is an untitled one in a list with a titled one. An untitled one
 * anywhere else may be a part of a song, and is left out.
 */
class GeneratedJsonSongsTest {

    @Test
    fun `every song of a backup of any shape is read once and holds its own words`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        SEEDS.forEach { seed ->
            val backup = GeneratedBackup(Random(seed))
            val json = Json.encodeToString(JsonElement.serializer(), backup.root())

            val texts = JsonSongs.read(json, fileName = "songs.json").map { it.bytes.decodeToString() }

            assertEquals(backup.songs.sorted(), texts.flatMap { text -> WORDS.findAll(text).map { it.value } }.sorted(), "Seed $seed\n$json")
            assertEquals(backup.songs.size, texts.size, "Seed $seed\n$json")
        }
    }

    /** One backup, and in [songs] the words that tell each of its songs. */
    private class GeneratedBackup(private val random: Random) {
        val songs = mutableListOf<String>()
        private var sheets = 0

        fun root(): JsonElement = if (random.nextBoolean()) list(depth = 0) else holder(depth = 0)

        /** A list of songs, some of them untitled, with folders and what is no song among them. */
        private fun list(depth: Int): JsonArray {
            val titled = List(random.nextInt(3)) { song(title()) }
            val untitled = if (titled.isEmpty()) emptyList() else List(random.nextInt(3)) { song(untitled()) }
            val others = List(random.nextInt(3)) { if (depth < MAX_DEPTH && random.nextBoolean()) if (random.nextBoolean()) holder(depth + 1) else list(depth + 1) else JsonPrimitive(random.nextInt()) }
            return JsonArray((titled + untitled + others).shuffled(random))
        }

        /** A folder or a wrapper, which may have a name, and beside its songs a part of one that says no title. */
        private fun holder(depth: Int): JsonObject = JsonObject(
            buildMap {
                if (random.nextBoolean()) put(random.key("title", "name"), title())
                if (random.nextInt(3) == 0) put("parts", JsonArray(List(2) { JsonObject(mapOf("content" to JsonPrimitive(sheet().first))) }))
                put(random.key("songs", "items", "data"), list(depth + 1).let { if (random.nextInt(4) == 0) JsonPrimitive(Json.encodeToString(JsonElement.serializer(), it)) else it })
                if (depth < MAX_DEPTH && random.nextInt(3) == 0) put("more", holder(depth + 1))
            },
        )

        private fun song(title: JsonElement?): JsonObject {
            val (sheet, words) = sheet()
            songs += words
            return JsonObject(
                buildMap {
                    if (title != null) put(random.key("title", "name", "songTitle"), title)
                    put(random.key("content", "lyrics", "text", "body"), JsonPrimitive(sheet))
                    if (random.nextBoolean()) put("artist", JsonPrimitive(HardName.entries.random(random).text))
                    // A song's own versions, which are not songs of the backup.
                    if (random.nextInt(4) == 0) put("history", JsonArray(listOf(JsonObject(mapOf("title" to JsonPrimitive("Before"), "content" to JsonPrimitive(sheet))))))
                },
            )
        }

        private fun sheet() = "verse number ${sheets++}".let { words -> "G           D\nDown by the river\n$words\nC           G\nSinging until morning" to words }

        /** A title a reader finds, which takes more than blanks and one line. */
        private fun title(): JsonPrimitive = JsonPrimitive(TITLES.random(random))

        private fun untitled() = listOf(null, JsonPrimitive(""), JsonPrimitive("One\nTwo"), JsonObject(emptyMap())).random(random)

        private fun Random.key(vararg names: String) = names.random(this).let { if (nextInt(4) == 0) it.uppercase() else it }
    }

    private companion object {
        val SEEDS = 1..300
        const val MAX_DEPTH = 4
        val WORDS = Regex("verse number [0-9]+")
        val TITLES = HardName.entries.map { it.text }.filter { it.isNotBlank() && '\n' !in it } + listOf("a".repeat(5_000), "🔥".repeat(300), "가 ".repeat(400))
    }
}
