/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.preferences

import com.pandulapeter.campfire.data.model.preferences.MidiDevice
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory
import com.pandulapeter.campfire.data.model.preferences.PreferenceSync
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import kotlinx.serialization.json.JsonElement

/**
 * The part of [UserPreferences] every device connected to one cloud folder shares: how each song of the library is
 * played when it is opened from the library rather than from a setlist, the shape the player chose for each chord
 * ([chords], [UserPreferences.chordVoicings]), the color of each tag ([tags], [UserPreferences.tagColors]), the MIDI devices, and the preferences of the
 * categories the user picked ([settings]). A setlist's own overrides are in its file and travel with it, and everything
 * else in the preferences - the folded sections included - is one reader's own.
 *
 * @param settings This device's value of every [SyncedSettings] of each picked category, or of every category while none
 *   was picked yet; empty while [preferenceSync] is off.
 * @param preferenceSync This device's own, never in the document: here because a run decides which categories have joined.
 */
internal data class SyncedPreferences(
    val transpositions: Map<String, Int> = emptyMap(),
    val tempos: Map<String, Int> = emptyMap(),
    val capos: Map<String, Int> = emptyMap(),
    val autoScrollSpeeds: Map<String, Int> = emptyMap(),
    val beatLevels: Map<String, Map<String, List<String>>> = emptyMap(),
    val chords: Map<String, Map<String, String>> = emptyMap(),
    val tags: Map<String, String> = emptyMap(),
    val midiDevices: Map<String, MidiDevice> = emptyMap(),
    val midiNumbers: Map<String, Map<String, List<Int?>>> = emptyMap(),
    val settings: Map<PreferenceCategory, Map<String, JsonElement>> = emptyMap(),
    val preferenceSync: PreferenceSync = PreferenceSync(),
) {

    /**
     * [preferences] with what changed from [since] to this applied, value by value. A value that is no longer what it
     * was in [since] was changed on this device while the run was merging, and is kept: it differs from what the run
     * leaves behind as the last synced document, so the next run carries it.
     */
    fun applyTo(preferences: UserPreferences, since: SyncedPreferences) = preferences.copy(
        transpositions = preferences.transpositions.updated(from = since.transpositions, to = transpositions),
        tempos = preferences.tempos.updated(from = since.tempos, to = tempos),
        capos = preferences.capos.updated(from = since.capos, to = capos),
        autoScrollSpeeds = preferences.autoScrollSpeeds.updated(from = since.autoScrollSpeeds, to = autoScrollSpeeds),
        beatLevels = preferences.beatLevels.updated(from = since.beatLevels, to = beatLevels),
        chordVoicings = preferences.chordVoicings.flattened().updated(from = since.chords.flattened(), to = chords.flattened()).nested(),
        tagColors = preferences.tagColors.updated(from = since.tags, to = tags),
        midiDevices = preferences.midiDevices.updated(from = since.midiDevices, to = midiDevices),
        midiNumbers = preferences.midiNumbers.flattened().updated(from = since.midiNumbers.flattened(), to = midiNumbers.flattened()).nested(),
        preferenceSync = if (preferences.preferenceSync == since.preferenceSync) preferenceSync else preferences.preferenceSync,
    ).withSettings(since)

    private fun UserPreferences.withSettings(since: SyncedPreferences): UserPreferences {
        // Read after the update, so that a category switched off here during the merge is left alone.
        if (!preferenceSync.isEnabled) return this
        val shared = settings.filterKeys { category -> preferenceSync.categories?.let { category in it } ?: true }
        val updated = shared.entries.fold(this) { preferences, (category, values) ->
            SyncedSettings.of(category).fold(preferences) { result, setting ->
                val value = values[setting.key]
                val current = setting.read(result)
                if (value == null || value == current || current != since.settings[category]?.get(setting.key)) result else setting.write(result, value)
            }
        }
        return SyncedSettings.repaired(updated)
    }

    /**
     * These preferences with every song under the name [spelling] gives it. Where two names of one song both hold a
     * value for one field, the one under a name [isPreferred] says yes to wins, and failing that the first in sort order.
     */
    fun respelled(spelling: (String) -> String, isPreferred: (String) -> Boolean = { false }) = copy(
        transpositions = transpositions.respelled(spelling, isPreferred),
        tempos = tempos.respelled(spelling, isPreferred),
        capos = capos.respelled(spelling, isPreferred),
        autoScrollSpeeds = autoScrollSpeeds.respelled(spelling, isPreferred),
        beatLevels = beatLevels.respelled(spelling, isPreferred),
        midiNumbers = midiNumbers.respelled(spelling, isPreferred),
    )

    private fun <T> Map<String, T>.respelled(spelling: (String) -> String, isPreferred: (String) -> Boolean) =
        entries.groupBy { spelling(it.key) }.mapValues { (_, entries) ->
            (entries.firstOrNull { isPreferred(it.key) } ?: entries.minBy { it.key }).value
        }

    private fun <T> Map<String, T>.updated(from: Map<String, T>, to: Map<String, T>): Map<String, T> {
        val result = toMutableMap()
        (from.keys + to.keys).filter { this[it] == from[it] }.forEach { key ->
            val value = to[key]
            if (value == null) result -= key else result[key] = value
        }
        return result
    }

    /** The chords by instrument and chord, or the numbers by song and device, as one map, so that they are settled value by value like the songs' fields. */
    private fun <T> Map<String, Map<String, T>>.flattened() = entries.flatMap { (key, values) ->
        values.map { (innerKey, value) -> "$key$KEY_SEPARATOR$innerKey" to value }
    }.toMap()

    private fun <T> Map<String, T>.nested() = entries.groupBy({ it.key.substringBefore(KEY_SEPARATOR) }) {
        it.key.substringAfter(KEY_SEPARATOR) to it.value
    }.mapValues { (_, values) -> values.toMap() }

    companion object {
        fun of(preferences: UserPreferences) = SyncedPreferences(
            transpositions = preferences.transpositions,
            tempos = preferences.tempos,
            capos = preferences.capos,
            autoScrollSpeeds = preferences.autoScrollSpeeds,
            beatLevels = preferences.beatLevels,
            chords = preferences.chordVoicings,
            tags = preferences.tagColors,
            midiDevices = preferences.midiDevices,
            midiNumbers = preferences.midiNumbers,
            settings = with(preferences.preferenceSync) {
                if (isEnabled) SyncedSettings.read(preferences, categories ?: PreferenceCategory.entries) else emptyMap()
            },
            preferenceSync = preferences.preferenceSync,
        )

        /** No instrument id and no file name has one. */
        private const val KEY_SEPARATOR = '\u0000'
    }
}
