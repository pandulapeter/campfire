/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.groove.Groove
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.song.Song

/**
 * A style the groove picker offers, normalized: a copy of it is what a pick loads onto the draft, [origin] becoming the
 * draft's (none for a song's style, which has no saved version of its own).
 *
 * @param description What tells it apart beside its name: a library groove's file name where another has an equal name
 *   (a sync conflict copy, a numbered import), the title of the song a song's style was found in.
 */
@Immutable
data class GrooveChoice(
    val style: BackingStyle,
    val origin: GrooveOrigin?,
    val description: String?,
) {

    /**
     * Whether the draft plays this choice as picked: its style unchanged, and picked from here; [played] is the draft's
     * style normalized ([BackingStyle.normalized]), once for every choice it is compared with.
     */
    fun isPlayed(played: BackingStyle?, origin: GrooveOrigin?) = style == played && this.origin == origin
}

/** The groove picker's three lists, each in the order it is shown, of every meter. */
@Immutable
data class GrooveChoices(
    val builtIns: List<GrooveChoice>,
    val yours: List<GrooveChoice>,
    val fromSongs: List<GrooveChoice>,
)

/** The groove picker's tabs, which its breadcrumbs name. */
enum class GroovePickerTab {
    BUILT_IN,
    YOURS,
    FROM_SONGS,
}

/**
 * The [choices] a search for [query] finds: those whose name, or what tells them apart (a song's title, a file name),
 * holds it, both compared as [normalize] gives them, the way the app's other searches compare (accents, case, and
 * punctuation set aside). A blank query finds every one.
 */
fun grooveChoicesMatching(choices: List<GrooveChoice>, query: String, normalize: (String) -> String): List<GrooveChoice> {
    val normalizedQuery = normalize(query)
    if (normalizedQuery.isEmpty()) return choices
    return choices.filter { choice -> normalizedQuery in normalize(choice.style.name) || choice.description?.let { normalizedQuery in normalize(it) } == true }
}

/**
 * The choices of every tab: the built-ins in their own order; the library's [grooves] by name, equal names told apart by
 * their file names; and the distinct styles [songs] define in blocks of their own (`Song.backingStyles`, read by the
 * scan), by name, but those equal to a built-in or a library groove, which a song holds as a copy of that one and which
 * are offered there. A groove whose style names nothing is offered by the name the library lists it by.
 */
fun grooveChoicesOf(builtIns: List<Pair<String, BackingStyle>>, grooves: List<Groove>, songs: Collection<Song>): GrooveChoices {
    val yours = grooves.mapNotNull { groove ->
        // A groove saved before any track was added (New groove) is still the player's, and offered.
        val styles = ChordProBacking.stylesIn(groove.text)
        (styles.firstOrNull { it.tracks.isNotEmpty() } ?: styles.firstOrNull())?.let { style ->
            val named = if (style.name.isBlank()) style.copy(name = groove.name) else style
            groove to named.normalized()
        }
    }.sortedWith(compareBy({ it.second.name.lowercase() }, { it.first.fileName })).let { named ->
        // Folded once per name rather than once per pair, a library holding hundreds of grooves.
        val keys = named.map { (_, style) -> LibraryFiles.identityKey(style.name) }
        val counts = keys.groupingBy { it }.eachCount()
        named.mapIndexed { index, (groove, style) ->
            val hasNamesake = counts.getValue(keys[index]) > 1
            GrooveChoice(style = style, origin = GrooveOrigin.Library(groove.fileName, groove.text), description = groove.fileName.takeIf { hasNamesake })
        }
    }
    val offered = (builtIns.map { it.second.normalized() } + yours.map { it.style }).toSet()
    val fromSongs = linkedMapOf<BackingStyle, String>()
    songs.sortedBy { it.title.lowercase() }.forEach { song ->
        song.backingStyles?.let(ChordProBacking::stylesIn)?.forEach { style ->
            val normalized = style.normalized()
            if (normalized !in offered && normalized !in fromSongs) fromSongs[normalized] = song.title
        }
    }
    return GrooveChoices(
        builtIns = builtIns.map { (id, style) -> GrooveChoice(style = style.normalized(), origin = GrooveOrigin.BuiltIn(id), description = null) },
        yours = yours,
        fromSongs = fromSongs.entries
            .sortedBy { it.key.name.lowercase() }
            .map { (style, title) -> GrooveChoice(style = style, origin = null, description = title) },
    )
}

/**
 * The style the draft's [origin] was saved as, which its `*` compares it with: a built-in's (null until [builtIns] are
 * read), or the one its library file held; none where the draft has no origin.
 */
fun savedStyleOf(origin: GrooveOrigin?, builtIns: List<Pair<String, BackingStyle>>?): BackingStyle? = when (origin) {
    is GrooveOrigin.BuiltIn -> builtIns?.firstOrNull { it.first == origin.id }?.second
    is GrooveOrigin.Library -> ChordProBacking.stylesIn(origin.text).firstOrNull()
    null -> null
}?.normalized()

/**
 * Whether the draft's [style] differs from the version its [origin] was saved as, compared normalized: never where it
 * has no origin, which has no saved version to differ from, nor before a built-in's is read, so that no `*` flashes.
 */
fun isGrooveEdited(style: BackingStyle?, origin: GrooveOrigin?, builtIns: List<Pair<String, BackingStyle>>?): Boolean {
    if (style == null || origin == null) return false
    val saved = savedStyleOf(origin, builtIns) ?: return origin is GrooveOrigin.Library
    return saved != style.normalized()
}

/**
 * The library groove Save writes over, or null where Save is Save as new: a built-in's, none, or a library groove that
 * sync deleted or renamed since ([grooves] null until the library is read, the file then taken as there).
 */
fun saveTargetOf(origin: GrooveOrigin?, grooves: List<Groove>?): GrooveOrigin.Library? =
    (origin as? GrooveOrigin.Library)?.takeIf { library -> grooves == null || grooves.any { it.fileName == library.fileName } }

/**
 * Whether the menu offers Save, and whether it can be pressed: only for a groove of the library, which Save writes over
 * (null for a built-in's, a song's, a new one, or one whose file is gone, which only Save as new… keeps), pressable
 * while it differs from its file, as its `*` says.
 */
fun grooveSaveEnabledOf(
    style: BackingStyle?,
    origin: GrooveOrigin?,
    grooves: List<Groove>?,
    builtIns: List<Pair<String, BackingStyle>>?,
): Boolean? = saveTargetOf(origin, grooves)?.let { isGrooveEdited(style = style, origin = origin, builtIns = builtIns) }

/** The library groove of a name the same file would take as [name] (`LibraryFiles.isSameLibraryName`), if any. */
fun grooveNamed(name: String, grooves: List<Groove>?) = grooves?.firstOrNull { LibraryFiles.isSameLibraryName(it.name, name.trim()) }
