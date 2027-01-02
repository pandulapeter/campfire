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

import com.pandulapeter.campfire.data.model.preferences.MetronomeSettings
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.sync.implementation.merge.FolderDocumentJson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * `preferences.json`, the document at the top of the cloud folder that carries [SyncedPreferences], as
 * [SyncedPreferencesCodec] hands it to the merge every run settles it with (`MergedFolderDocument`).
 *
 * The document is kept as a JSON tree rather than decoded into a class, so that it can grow without an older version
 * losing what a newer one wrote: a song's entry may gain a field, and settings that have nothing to do with the songs
 * may join [SONGS] at the top level, and a version that does not know them passes them through untouched. This
 * version only ever writes the paths it owns ([TRANSPOSITION], [TEMPO], [CAPO], [AUTO_SCROLL_SPEED], [BEAT_LEVELS] and [MIDI] under each song of [SONGS], the
 * shape of each chord under its instrument in [CHORDS], the color of each tag in [TAGS], the devices of [MIDI_DEVICES] ([SyncedMidi]), and the [SyncedSettings] of the categories
 * this device shares in [SETTINGS]), and of those only the values it can read; everything else in
 * the document is carried over from the last synced one ([localDocument]), so to the merge it is simply unchanged here.
 *
 * ```json
 * {
 *   "version": 1,
 *   "songs": {
 *     "green_day-good_riddance.cho": { "transposition": 2, "capo": 1, "tempo": 92, "beatLevels": { "3/4": ["accent", "normal", "muted"] } }
 *   },
 *   "chords": {
 *     "guitar": { "F:0.4.7": "x x 3 2 1 1" }
 *   },
 *   "tags": { "christmas": "red" },
 *   "settings": { "text": { "lineSpacing": 1, "boldLyrics": false } }
 * }
 * ```
 *
 * A chord is keyed by its notes rather than by its name (`C#:0.3.7.10` is every spelling of C#m7), and its shape is
 * whatever the app wrote, which this version does not need to understand to keep: an instrument it does not know is
 * kept as it is, for the version that does. A chord's choice belongs to no song, so none is ever dropped with one.
 * Neither is a tag's color, which is keyed by the tag as `tagKey` files it and is a palette id this version does not
 * need to know either: a color a later version added travels on untouched. Nor is a MIDI device, nor a song's numbers with
 * the device they are for.
 *
 * Songs are keyed by file name, as the library keys them, and an entry left with no fields is dropped, so the
 * document only ever names songs that something is set for. A song with transposition, tempo, capo, and one 16-beat
 * signature's levels is about 30 tokens, so the bounds a folder document is read within hold about 20,000 configured songs;
 * the 4 levels the document nests are far within the depth.
 */
internal object SyncedPreferencesDocument {

    const val FILE_NAME = "preferences.json"

    private const val VERSION = "version"
    private const val FORMAT_VERSION = 1
    private const val SONGS = "songs"
    private const val TRANSPOSITION = "transposition"
    private const val TEMPO = "tempo"
    private const val CAPO = "capo"
    private const val AUTO_SCROLL_SPEED = "autoScrollSpeed"
    private const val BEAT_LEVELS = "beatLevels"
    private const val MIDI = "midi"
    private const val CHORDS = "chords"
    private const val TAGS = "tags"
    private const val MIDI_DEVICES = "midiDevices"
    const val SETTINGS = "settings"

    private val SONG_FIELDS = setOf(TRANSPOSITION, TEMPO, CAPO, AUTO_SCROLL_SPEED, BEAT_LEVELS, MIDI)
    private val TOP_LEVEL_FIELDS = setOf(CHORDS, TAGS, MIDI_DEVICES)

    /** The fields this version owns ([localDocument] replaces them). */
    val OWNED_FIELDS = SONG_FIELDS + TOP_LEVEL_FIELDS + SyncedSettings.all.map { it.path }

    /** What 4.7.0, the first version that synced this document, owned: an index with no list was written by it. */
    val OWNED_FIELDS_OF_4_7_0 = setOf(TRANSPOSITION, TEMPO, CAPO, CHORDS)

    /** The furthest a transposition can sensibly be from the key the song is written in: an octave either way. */
    private val TRANSPOSITION_RANGE = -11..11

    /**
     * Whether [document] holds what every document this version writes does, a [SONGS] object. One that does not is
     * replaced like one that does not decode.
     */
    fun isReadable(document: JsonObject) = document[SONGS] is JsonObject

    /**
     * Whether [document] declares a later format than this version writes. Fields a later version adds pass through on
     * their own, so it only bumps [VERSION] for a change that cannot be passed through - which this version must not
     * merge or write over.
     */
    fun isNewerFormat(document: JsonObject) =
        ((document[VERSION] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull ?: FORMAT_VERSION) > FORMAT_VERSION

    /**
     * What this device holds, as a document: [base] - the document the last run left behind, or null where there was
     * none - with the values of this version's own fields that it reads ([preferencesOf]) replaced by [preferences].
     * Everything else [base] carries stays as it was, since this device has no opinion on it - a value of one of those
     * fields that this version cannot read included, unless [preferences] sets that field, since this device never
     * held it and so cannot have removed it.
     */
    fun localDocument(base: JsonObject?, preferences: SyncedPreferences): JsonObject {
        val baseSongs = base?.get(SONGS) as? JsonObject
        val readable = base?.let(::preferencesOf) ?: SyncedPreferences()
        val names = baseSongs?.keys.orEmpty() + preferences.transpositions.keys + preferences.tempos.keys + preferences.capos.keys +
            preferences.autoScrollSpeeds.keys + preferences.beatLevels.keys + preferences.midiNumbers.keys
        val songs = names.mapNotNull { name ->
            val understood = listOfNotNull(
                TRANSPOSITION.takeIf { name in readable.transpositions },
                TEMPO.takeIf { name in readable.tempos },
                CAPO.takeIf { name in readable.capos },
                AUTO_SCROLL_SPEED.takeIf { name in readable.autoScrollSpeeds },
                BEAT_LEVELS.takeIf { name in readable.beatLevels },
                MIDI.takeIf { name in readable.midiNumbers },
            )
            val baseFields = (baseSongs?.get(name) as? JsonObject).orEmpty()
            val midi = SyncedMidi.withNumbers(base = baseFields[MIDI], numbers = preferences.midiNumbers[name].orEmpty())
            val fields = baseFields - understood.toSet() + listOfNotNull(
                preferences.transpositions[name]?.let { TRANSPOSITION to JsonPrimitive(it) },
                preferences.tempos[name]?.let { TEMPO to JsonPrimitive(it) },
                preferences.capos[name]?.let { CAPO to JsonPrimitive(it) },
                preferences.autoScrollSpeeds[name]?.let { AUTO_SCROLL_SPEED to JsonPrimitive(it) },
                preferences.beatLevels[name]?.let { bySignature ->
                    BEAT_LEVELS to JsonObject(bySignature.mapValues { (_, levels) -> JsonArray(levels.map(::JsonPrimitive)) })
                },
                midi.takeIf { it.isNotEmpty() }?.let { MIDI to JsonObject(it) },
            )
            fields.takeIf { it.isNotEmpty() }?.let { name to JsonObject(it) }
        }.toMap()
        val baseChords = base?.get(CHORDS) as? JsonObject
        val chords = (baseChords?.keys.orEmpty() + preferences.chords.keys).mapNotNull { instrument ->
            val baseShapes = (baseChords?.get(instrument) as? JsonObject).orEmpty()
            val fields = baseShapes.filterValues { !it.isReadableShape } + preferences.chords[instrument].orEmpty().mapValues { JsonPrimitive(it.value) }
            fields.takeIf { it.isNotEmpty() }?.let { instrument to JsonObject(it) }
        }.toMap()
        // Written only once there is something in it, so that a document from before the chords is left as it was.
        val chordsMember = if (chords.isEmpty() && baseChords == null) emptyMap() else mapOf(CHORDS to JsonObject(chords))
        val baseTags = base?.get(TAGS) as? JsonObject
        val tags = baseTags.orEmpty().filterValues { !it.isReadableShape } + preferences.tags.mapValues { JsonPrimitive(it.value) }
        // As the chords, so that a document from before the tag colors is left as it was too.
        val tagsMember = if (tags.isEmpty() && baseTags == null) emptyMap() else mapOf(TAGS to JsonObject(tags))
        val baseDevices = base?.get(MIDI_DEVICES) as? JsonObject
        val devices = SyncedMidi.withDevices(base = baseDevices, devices = preferences.midiDevices)
        val devicesMember = if (devices.isEmpty() && baseDevices == null) emptyMap() else mapOf(MIDI_DEVICES to JsonObject(devices))
        return JsonObject(
            base.orEmpty() +
                (VERSION to (base?.get(VERSION) ?: JsonPrimitive(FORMAT_VERSION))) +
                (SONGS to JsonObject(songs)) +
                chordsMember +
                tagsMember +
                devicesMember +
                settingsMember(base, preferences),
        )
    }

    /** [OWNED_FIELDS] without the settings whose value in [base] this version cannot read, as written into the index beside it. */
    fun ownedFieldsIn(base: JsonObject?) = OWNED_FIELDS - SyncedSettings.all.filter { it.isUnreadableIn(base) }.map { it.path }.toSet()

    private fun SyncedSetting<*>.isUnreadableIn(document: JsonObject?) = settingsOf(document, category)[key]?.let { !isReadable(it) } ?: false

    /**
     * [base] without the fields [ownedByWriter] does not name: the version that wrote it passed them through and never
     * read them, so it has no opinion on them, and read as this device's they would be removals of everything another
     * device set. A song's entry left empty is dropped, as [localDocument] never writes one. A setting this version
     * cannot read either stays: taken out, it would join again once another device sets a readable value, and ask about
     * the whole category instead of following.
     */
    fun withoutFieldsNotOwnedBy(base: JsonObject, ownedByWriter: Set<String>): JsonObject {
        val songFields = SONG_FIELDS - ownedByWriter
        val topLevelFields = TOP_LEVEL_FIELDS - ownedByWriter
        val songs = base[SONGS] as? JsonObject
        val strippedSongs = songs?.takeIf { songFields.isNotEmpty() }?.mapNotNull { (name, entry) ->
            if (entry is JsonObject) (entry - songFields).takeIf { it.isNotEmpty() }?.let { name to JsonObject(it) } else name to entry
        }?.toMap()
        val settings = base[SETTINGS] as? JsonObject
        val unowned = SyncedSettings.all.filter { it.path !in ownedByWriter && !it.isUnreadableIn(base) }.groupBy({ it.category.id }, { it.key })
        val strippedSettings = settings?.mapValues { (id, values) ->
            if (values is JsonObject) JsonObject(values - unowned[id].orEmpty().toSet()) else values
        }
        if (topLevelFields.none { it in base } && (strippedSongs == null || strippedSongs == songs) && strippedSettings == settings) return base
        return JsonObject(
            base - topLevelFields + listOfNotNull(
                strippedSongs?.let { SONGS to JsonObject(it) },
                strippedSettings?.let { SETTINGS to JsonObject(it) },
            ),
        )
    }

    /** The categories [document] holds a value this version reads for. */
    fun categoriesOf(document: JsonObject?) = PreferenceCategory.entries.filterTo(mutableSetOf()) { readableSettingsOf(document, it).isNotEmpty() }.toSet()

    /** Everything [document] holds under [category], what this version does not know included. */
    fun settingsOf(document: JsonObject?, category: PreferenceCategory): Map<String, JsonElement> =
        ((document?.get(SETTINGS) as? JsonObject)?.get(category.id) as? JsonObject).orEmpty()

    fun readableSettingsOf(document: JsonObject?, category: PreferenceCategory): Map<String, JsonElement> {
        val values = settingsOf(document, category)
        return SyncedSettings.of(category).mapNotNull { setting -> values[setting.key]?.takeIf(setting::isReadable)?.let { setting.key to it } }.toMap()
    }

    /** [document] with what [source] holds of [category] under [keys], and without those of them it does not hold. */
    fun withSettingsFrom(source: JsonObject?, category: PreferenceCategory, keys: Set<String>, document: JsonObject?): JsonObject? {
        val settings = settingsOf(document, category)
        val replaced = settings - keys + settingsOf(source, category).filterKeys { it in keys }
        return if (replaced == settings) document else document.withSettings(mapOf(category to replaced))
    }

    /**
     * [base]'s settings with those of the categories this device has joined replaced by its own. A value there that this
     * version cannot read stays: it is a newer version's, and what this device shows in its place is not a choice.
     */
    private fun settingsMember(base: JsonObject?, preferences: SyncedPreferences): Map<String, JsonElement> {
        val joined = preferences.settings.filterKeys { it in preferences.preferenceSync.joined }.mapValues { (category, values) ->
            val unreadable = settingsOf(base, category) - readableSettingsOf(base, category).keys
            settingsOf(base, category) + values + unreadable
        }
        return if (joined.isEmpty()) emptyMap() else base.withSettings(joined).filterKeys { it == SETTINGS }
    }

    private fun JsonObject?.withSettings(settings: Map<PreferenceCategory, Map<String, JsonElement>>) = JsonObject(
        orEmpty() + (SETTINGS to JsonObject((this?.get(SETTINGS) as? JsonObject).orEmpty() + settings.entries.associate { (category, values) -> category.id to JsonObject(values) })),
    )

    /** A shape or a color this version reads, which is a string: anything else in [CHORDS] or [TAGS] is passed through. */
    private val JsonElement.isReadableShape get() = this is JsonPrimitive && isString

    /**
     * Accents this version reads, a list of strings. A song's accents are read as a whole, so that one whose accents hold
     * a signature this version cannot read passes them all through as they were, rather than writing back only the ones
     * it could and dropping the rest.
     */
    private val JsonArray.isReadableBeatLevels get() = isNotEmpty() && all { it is JsonPrimitive && it.isString }

    /** The values of [document] this version understands; one that is not a value it could have written is left out. */
    fun preferencesOf(document: JsonObject): SyncedPreferences {
        val songs = (document[SONGS] as? JsonObject).orEmpty()
        fun field(name: String, range: IntRange) = songs.mapNotNull { (song, entry) ->
            ((entry as? JsonObject)?.get(name) as? JsonPrimitive)
                ?.takeUnless { it.isString }
                ?.intOrNull
                ?.takeIf { it in range }
                ?.let { song to it }
        }.toMap()
        return SyncedPreferences(
            transpositions = field(TRANSPOSITION, TRANSPOSITION_RANGE).filterValues { it != 0 },
            tempos = field(TEMPO, MetronomeSettings.TEMPO_RANGE),
            capos = field(CAPO, Song.CAPO_RANGE),
            autoScrollSpeeds = field(AUTO_SCROLL_SPEED, SongLayout.AUTO_SCROLL_SPEED_RANGE),
            beatLevels = songs.mapNotNull { (song, entry) ->
                ((entry as? JsonObject)?.get(BEAT_LEVELS) as? JsonObject)
                    ?.takeIf { bySignature -> bySignature.isNotEmpty() && bySignature.values.all { it is JsonArray && it.isReadableBeatLevels } }
                    ?.let { bySignature -> song to bySignature.mapValues { (_, levels) -> (levels as JsonArray).map { (it as JsonPrimitive).content } } }
            }.toMap(),
            chords = (document[CHORDS] as? JsonObject).orEmpty().mapNotNull { (instrument, shapes) ->
                (shapes as? JsonObject)
                    ?.filterValues { it.isReadableShape && (it as JsonPrimitive).content.isNotBlank() }
                    ?.mapValues { (it.value as JsonPrimitive).content }
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { instrument to it }
            }.toMap(),
            tags = (document[TAGS] as? JsonObject).orEmpty()
                .filterValues { it.isReadableShape && (it as JsonPrimitive).content.isNotBlank() }
                .mapValues { (it.value as JsonPrimitive).content },
            midiDevices = SyncedMidi.devicesOf(document[MIDI_DEVICES]),
            midiNumbers = songs.mapValues { (_, entry) -> SyncedMidi.numbersOf((entry as? JsonObject)?.get(MIDI)) }.filterValues { it.isNotEmpty() },
        )
    }

    /** The names of the songs [document] holds an entry for. */
    fun songNamesOf(document: JsonObject?) = (document?.get(SONGS) as? JsonObject)?.keys.orEmpty()

    /**
     * [document] with every song under the name [spelling] gives it. Two entries of one song are collapsed field by
     * field: the fields of the one already under that name win, and among the others those of the first in sort order.
     */
    fun withSongsSpelled(document: JsonObject, spelling: (String) -> String): JsonObject {
        val songs = document[SONGS] as? JsonObject ?: return document
        val respelled = songs.entries.groupBy { spelling(it.key) }.mapValues { (name, entries) ->
            entries.singleOrNull()?.value ?: JsonObject(
                entries
                    .sortedWith(compareBy<Map.Entry<String, JsonElement>> { it.key == name }.thenByDescending { it.key })
                    .fold(emptyMap<String, JsonElement>()) { fields, entry -> fields + (entry.value as? JsonObject).orEmpty() },
            )
        }
        return JsonObject(document + (SONGS to JsonObject(respelled)))
    }

    /**
     * [document] without the songs [isKept] says no to, whatever is set for them: a song deleted from the library takes
     * its preferences with it, on this device and in the cloud folder alike.
     */
    fun withSongsWhere(document: JsonObject, isKept: (String) -> Boolean): JsonObject {
        val songs = document[SONGS] as? JsonObject ?: return document
        return JsonObject(document + (SONGS to JsonObject(songs.filterKeys(isKept))))
    }

    /** [FolderDocumentJson.merge], without the entries it leaves empty that [localDocument] would never write. */
    fun merge(base: JsonObject?, local: JsonObject, remote: JsonObject?): JsonObject {
        val merged = withMidiSettled(FolderDocumentJson.merge(base, local, remote))
        // Each side can take a different field off one song, which leaves an entry neither of them holds any more.
        val withoutEmptySongs = withSongsWhere(merged) { (merged[SONGS] as? JsonObject)?.get(it) != JsonObject(emptyMap()) }
        val chords = withoutEmptySongs[CHORDS] as? JsonObject ?: return withoutEmptySongs
        // The same for an instrument each side took a different shape off. Kept out because [localDocument] never writes
        // one, so the next run would read it as a change and upload the document again; the chords member itself stays,
        // since that one [localDocument] does write once a base had it.
        return JsonObject(withoutEmptySongs + (CHORDS to JsonObject(chords.filterValues { it != JsonObject(emptyMap()) })))
    }

    /** [document] without what a merge leaves of a MIDI device removed on one side, and of a song's numbers each side took a different one off. */
    private fun withMidiSettled(document: JsonObject): JsonObject {
        val songs = (document[SONGS] as? JsonObject)?.mapValues { (_, entry) ->
            if (entry is JsonObject && entry[MIDI] == JsonObject(emptyMap())) JsonObject(entry - MIDI) else entry
        }
        return JsonObject(
            document + listOfNotNull(
                songs?.let { SONGS to JsonObject(it) },
                (document[MIDI_DEVICES] as? JsonObject)?.let { MIDI_DEVICES to SyncedMidi.settledDevices(it) },
            ),
        )
    }
}
