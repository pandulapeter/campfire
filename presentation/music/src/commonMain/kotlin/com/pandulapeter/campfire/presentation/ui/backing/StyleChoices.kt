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

import com.pandulapeter.campfire.presentation.localization.joinIsolated
import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.text.NaturalOrder

/**
 * A style the style picker offers, normalized: a copy of it is what a pick loads onto the draft, [origin] becoming the
 * draft's (none for a song's style, which has no saved version of its own).
 *
 * @param description What tells it apart beside its name: a library style's file name where another has an equal name
 *   (a sync conflict copy, a numbered import), the title of the song a song's style was found in.
 */
@Immutable
data class StyleChoice(
    val style: BackingStyle,
    val origin: StyleOrigin?,
    val description: String?,
) {

    /**
     * Whether the draft plays this choice as picked: its style unchanged, and picked from here; [played] is the draft's
     * style normalized ([BackingStyle.normalized]), once for every choice it is compared with.
     */
    fun isPlayed(played: BackingStyle?, origin: StyleOrigin?) = style == played && this.origin == origin
}

/** The style picker's three lists, each in the order it is shown, of every meter. */
@Immutable
data class StyleChoices(
    val builtIns: List<StyleChoice>,
    val yours: List<StyleChoice>,
    val fromSongs: List<StyleChoice>,
)

/** The style picker's tabs, which its breadcrumbs name. */
enum class StylePickerTab {
    BUILT_IN,
    YOURS,
    FROM_SONGS,
}

/**
 * The [choices] a search for [query] finds: those whose name, or what tells them apart (a song's artist and title, a
 * file name),
 * holds it, both compared as [normalize] gives them, the way the app's other searches compare (accents, case, and
 * punctuation set aside). A blank query finds every one.
 */
fun styleChoicesMatching(choices: List<StyleChoice>, query: String, normalize: (String) -> String): List<StyleChoice> {
    val normalizedQuery = normalize(query)
    if (normalizedQuery.isEmpty()) return choices
    return choices.filter { choice -> normalizedQuery in normalize(choice.style.name) || choice.description?.let { normalizedQuery in normalize(it) } == true }
}

/**
 * The choices of every tab: the built-ins in their own order; the library's [styles] by name, equal names told apart by
 * their file names; and the distinct styles [songs] define in blocks of their own (`Song.backingStyles`, read by the
 * scan), by name, each told apart by its song's artist and title, but those equal to a built-in or a library style, which a song holds as a copy of that one and which
 * are offered there. A style whose style names nothing is offered by the name the library lists it by.
 */
fun styleChoicesOf(builtIns: List<Pair<String, BackingStyle>>, styles: List<LibraryStyle>, songs: Collection<Song>): StyleChoices {
    val yours = styles.mapNotNull { libraryStyle ->
        // A style saved before any track was added (New style) is still the player's, and offered.
        val styles = ChordProBacking.stylesIn(libraryStyle.text)
        (styles.firstOrNull { it.tracks.isNotEmpty() } ?: styles.firstOrNull())?.let { style ->
            val named = if (style.name.isBlank()) style.copy(name = libraryStyle.name) else style
            libraryStyle to named.normalized()
        }
    }.sortedWith(compareBy<Pair<LibraryStyle, BackingStyle>, String>(NaturalOrder) { it.second.name.lowercase() }.thenBy { it.first.fileName }).let { named ->
        // Folded once per name rather than once per pair, a library holding hundreds of styles.
        val keys = named.map { (_, style) -> LibraryFiles.identityKey(style.name) }
        val counts = keys.groupingBy { it }.eachCount()
        named.mapIndexed { index, (libraryStyle, style) ->
            val hasNamesake = counts.getValue(keys[index]) > 1
            StyleChoice(style = style, origin = StyleOrigin.Library(libraryStyle.fileName, libraryStyle.text), description = libraryStyle.fileName.takeIf { hasNamesake })
        }
    }
    val offered = (builtIns.map { it.second.normalized() } + yours.map { it.style }).toSet()
    val fromSongs = linkedMapOf<BackingStyle, String>()
    songs.sortedWith(compareBy(NaturalOrder) { it.title.lowercase() }).forEach { song ->
        song.backingStyles?.let(ChordProBacking::stylesIn)?.forEach { style ->
            val normalized = style.normalized()
            if (normalized !in offered && normalized !in fromSongs) fromSongs[normalized] = song.artistAndTitle()
        }
    }
    return StyleChoices(
        builtIns = builtIns.map { (id, style) -> StyleChoice(style = style.normalized(), origin = StyleOrigin.BuiltIn(id), description = null) },
        yours = yours,
        fromSongs = fromSongs.entries
            .sortedWith(compareBy(NaturalOrder) { it.key.name.lowercase() })
            .map { (style, song) -> StyleChoice(style = style, origin = null, description = song) },
    )
}

/**
 * The style the draft's [origin] was saved as, which its `*` compares it with: a built-in's (null until [builtIns] are
 * read), or the one its library file held; none where the draft has no origin.
 */
private fun savedStyleOf(origin: StyleOrigin?, builtIns: List<Pair<String, BackingStyle>>?): BackingStyle? = when (origin) {
    is StyleOrigin.BuiltIn -> builtIns?.firstOrNull { it.first == origin.id }?.second
    is StyleOrigin.Library -> ChordProBacking.stylesIn(origin.text).firstOrNull()
    null -> null
}?.normalized()

/**
 * Whether the draft's [style] differs from the version its [origin] was saved as, compared normalized: never where it
 * has no origin, which has no saved version to differ from, nor before a built-in's is read, so that no `*` flashes.
 */
fun isStyleEdited(style: BackingStyle?, origin: StyleOrigin?, builtIns: List<Pair<String, BackingStyle>>?): Boolean {
    if (style == null || origin == null) return false
    val saved = savedStyleOf(origin, builtIns) ?: return origin is StyleOrigin.Library
    return saved != style.normalized()
}

/**
 * Whether [style] is held nowhere but in the draft, so that putting another in its place loses it: none of [choices] is it
 * (null until they are read, when it is taken to be the player's), and it has a track to lose. Unlike [isStyleEdited] this
 * tells a style of no origin made by the player from one taken from a song.
 */
fun isStyleOnlyInDraft(style: BackingStyle?, choices: StyleChoices?): Boolean {
    if (style == null || style.tracks.isEmpty()) return false
    val normalized = style.normalized()
    return choices == null || listOf(choices.builtIns, choices.yours, choices.fromSongs).none { tab -> tab.any { it.style == normalized } }
}

/**
 * The library style Save writes over, or null where Save is Save as new: a built-in's, none, or a library style that
 * sync deleted or renamed since ([styles] null until the library is read, the file then taken as there).
 */
fun saveTargetOf(origin: StyleOrigin?, styles: List<LibraryStyle>?): StyleOrigin.Library? =
    (origin as? StyleOrigin.Library)?.takeIf { library -> styles == null || styles.any { it.fileName == library.fileName } }

/**
 * Whether the menu offers Save, and whether it can be pressed: only for a style of the library, which Save writes over
 * (null for a built-in's, a song's, a new one, or one whose file is gone, which only Save as new… keeps), pressable
 * while it differs from its file, as its `*` says.
 */
fun styleSaveEnabledOf(
    style: BackingStyle?,
    origin: StyleOrigin?,
    styles: List<LibraryStyle>?,
    builtIns: List<Pair<String, BackingStyle>>?,
): Boolean? = saveTargetOf(origin, styles)?.let { isStyleEdited(style = style, origin = origin, builtIns = builtIns) }

/** The library style of a name the same file would take as [name] (`LibraryFiles.isSameLibraryName`), if any. */
fun libraryStyleNamed(name: String, styles: List<LibraryStyle>?) = styles?.firstOrNull { LibraryFiles.isSameLibraryName(it.name, name.trim()) }

/**
 * [name], or where a library style takes it already ([libraryStyleNamed]), the first of "[name] 2", "[name] 3", … that
 * none takes, so that a name offered for a new library style is never one Save would ask about.
 */
fun freeLibraryStyleName(name: String, styles: List<LibraryStyle>?) =
    (sequenceOf(name) + generateSequence(2) { it + 1 }.map { "$name $it" }).first { libraryStyleNamed(it, styles) == null }

/** The song's artist and title as one line, the title alone for a song naming no artist. */
private fun Song.artistAndTitle() = listOf(artist, title).filter { it.isNotBlank() }.let { parts -> parts.singleOrNull() ?: parts.joinIsolated(" - ") }
