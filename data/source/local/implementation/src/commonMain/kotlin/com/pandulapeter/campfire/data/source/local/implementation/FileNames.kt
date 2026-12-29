/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation

import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.conflictCopyName
import com.pandulapeter.campfire.data.model.library.nameWithSuffix
import com.pandulapeter.campfire.data.model.library.normalizedToNfc
import com.pandulapeter.campfire.data.model.library.numberedNameExtension
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory

internal const val SONG_EXTENSION = LibraryFiles.SONG_EXTENSION
internal const val SETLIST_EXTENSION = LibraryFiles.SETLIST_EXTENSION

/**
 * The name a song's own metadata gives it, by the one rule ([LibraryFiles.songBaseName]). It is the name an export
 * hands out as well, so a song that is named this way leaves the app under the name it already has.
 *
 * @param extension The one the file is stored under, since the library reads the whole ChordPro family and renaming
 *   a file is no reason to claim its contents are written differently than they are.
 */
internal fun songFileName(title: String, artist: String, extension: String = SONG_EXTENSION): String =
    LibraryFiles.songBaseName(title, artist) + extension

/**
 * The name a setlist is stored under, normalized the way a song's is ([LibraryFiles.normalizedName]). A setlist
 * carries its title inside the document rather than in its file name, which is why its file simply follows the title
 * whenever that changes (`SetlistLocalSource.renameSetlist`), where a song's has to be asked for.
 */
internal fun setlistFileName(title: String) = LibraryFiles.normalizedName(title) + SETLIST_EXTENSION

/** The name a style is stored under: its style's name, normalized as a setlist's title is, so it follows a rename too. */
internal fun styleFileName(name: String) = LibraryFiles.normalizedName(name) + LibraryFiles.STYLE_EXTENSION

/**
 * The first free variant of [desired], numbered before the extension. Nothing in the library is ever overwritten
 * implicitly, so imports and new songs land next to a name they collide with rather than replacing it.
 *
 * A name is taken where any file of the directory has it under any case or Unicode form ([LibraryFiles.identityKey]),
 * not only where the file system says so: Android, Linux and the web tell `Song.cho` and `song.cho` apart, but the sync
 * service and the other devices' file systems take them for one file, so a second one would be a collision there. That
 * costs one listing per call, which also tells every number of a family at once, unless the caller passes [takenKeys].
 *
 * @param collisionSuffix How the number is written. Every name Campfire gives a file is normalized, so the default is
 *   the underscore that name is already built out of: `tukorfurogep-arviz_2`, rather than a space and a pair of
 *   brackets in a name that has neither. [arrivingCollisionSuffix] is for the one caller that writes a file under a
 *   name it did not invent.
 * @param currentName The name of the file being renamed, if this is a rename. A case-insensitive file system (macOS,
 *   Windows and iOS by default) says a name that differs from it only in case or in Unicode form (a Mac hands names
 *   out decomposed) is taken, and it is taken by this very file, which is not a reason to number it. The listing
 *   decides about such a candidate instead, leaving this file out: on a case-sensitive file system a different file
 *   may well be there under it.
 * @param takenKeys The identity keys of the directory's names, where the caller already holds them (an import writing
 *   many songs one after another), in place of the listing. Every candidate is still asked of the file system, so a
 *   file the set does not know under its exact name, or under a spelling the file system folds, is never overwritten.
 *   The set may be stale in both directions: a file gone since makes a name look taken, costing one number more, and a
 *   file added since under another case or form, on a file system that tells them apart (Android, Linux and the web;
 *   Windows for the form), makes it look free, which gives that file a sibling differing from it in case or form only.
 * @param isTaken Names that are not free for a reason the directory cannot see - a file of that name elsewhere that
 *   will arrive here. Consulted for every candidate alongside the directory itself.
 */
internal suspend fun FileStorage.uniqueName(
    directory: StorageDirectory,
    desired: String,
    collisionSuffix: (index: Int) -> String = ::normalizedCollisionSuffix,
    currentName: String? = null,
    takenKeys: Set<String>? = null,
    isTaken: (name: String) -> Boolean = { false },
): String {
    fun isOwnName(candidate: String) = currentName != null && candidate.isSameFileNameAs(currentName)
    // exists() still has the last word on a name the listing does not show, since it knows the file system's own folding.
    val keys = takenKeys ?: listNames(directory).filter { it != currentName }.mapTo(hashSetOf(), LibraryFiles::identityKey)
    suspend fun isFree(candidate: String) =
        LibraryFiles.identityKey(candidate) !in keys && !isTaken(candidate) && (isOwnName(candidate) || !exists(directory, candidate))
    if (isFree(desired)) return desired
    val extension = desired.knownExtension()
    val base = desired.removeSuffix(extension)
    var index = 2
    while (true) {
        val candidate = nameWithSuffix(base = base, suffix = collisionSuffix(index) + extension)
        if (isFree(candidate)) return candidate
        index++
    }
}

/**
 * Moves a file from [currentName] to [newName] (a name [uniqueName] gave out) by writing it anew with [write], then
 * removing the old one. Written before the old one is removed, so that a move that fails halfway leaves the file twice
 * over rather than not at all.
 */
internal suspend fun FileStorage.moveFile(
    directory: StorageDirectory,
    currentName: String,
    newName: String,
    write: suspend (name: String) -> Unit,
) {
    if (copyForMove(directory, currentName = currentName, newName = newName, write = write)) delete(directory, currentName)
}

/**
 * The first half of [moveFile], for a caller with something to do between writing the new file and removing the old
 * one: writes [newName] with [write] and answers whether [currentName] is still there for the caller to delete.
 *
 * A name that differs from the current one only in case or in Unicode form is moved whole here instead, through a
 * temporary name, and the answer is false: on a file system that ignores those, writing it is writing the current
 * file, and a deletion of the current name would remove the only copy. That costs three writes, for a move that
 * happens once to a file somebody named by hand.
 */
internal suspend fun FileStorage.copyForMove(
    directory: StorageDirectory,
    currentName: String,
    newName: String,
    write: suspend (name: String) -> Unit,
): Boolean {
    if (newName.isSameFileNameAs(currentName)) {
        val extension = newName.knownExtension()
        val temporaryName = uniqueName(directory, nameWithSuffix(base = newName.removeSuffix(extension), suffix = TEMPORARY_MOVE_SUFFIX + extension))
        write(temporaryName)
        delete(directory, currentName)
        write(newName)
        delete(directory, temporaryName)
        return false
    }
    write(newName)
    return true
}

/**
 * Whether [other] names the same file as this on a file system that ignores case and Unicode form - macOS by default,
 * and Windows for case - where writing the one is writing the other. [uniqueName] and [copyForMove] have to agree about
 * it: a name taken for another file's by the first and for this file's by the second is a move that deletes what it
 * just wrote.
 */
private fun String.isSameFileNameAs(other: String) = LibraryFiles.isSameLibraryName(this, other)

/** The collision suffix of a name the app derived itself, which is every name it writes into the library. */
internal fun normalizedCollisionSuffix(index: Int) = LibraryFiles.NAME_SEPARATOR + index

/**
 * The collision suffix of a file arriving under a name of someone else's making: a copy that sync brings down of a
 * file changed on both sides. Its name is whatever the other device called it - Campfire may not even be able to
 * parse the file - so the number is added the way it would be to any document, without pretending the name it is
 * joined to was built out of underscores. The name it makes is [conflictCopyName]'s, which a cloud service numbering two
 * files of one name also gives.
 */
internal fun arrivingCollisionSuffix(index: Int) = " ($index)"

/**
 * The number [arrivingCollisionSuffix] gave this name as a variant of [name] in [uniqueName], under any case or Unicode
 * form ([LibraryFiles.identityKey]), or null if it is not such a variant. Read loosely and then checked by building the
 * variant again, so the naming rule stays the one [uniqueName] follows.
 */
internal fun String.arrivingVariantNumberOf(name: String): Int? {
    val extension = name.knownExtension()
    val key = LibraryFiles.identityKey(this)
    val withoutExtension = key.removeSuffix(LibraryFiles.identityKey(extension))
    val number = ARRIVING_VARIANT_NUMBER.find(withoutExtension)?.groupValues?.get(1)?.toIntOrNull() ?: return null
    return number.takeIf { it >= 2 && LibraryFiles.identityKey(conflictCopyName(name, it)) == key }
}

private val ARRIVING_VARIANT_NUMBER = Regex("""\((\d+)\)$""")

/**
 * Whether this file is already named [desired], the number a collision may have added included: a file that had to
 * make way for another one is named as well as it can be, and an offer to rename it again would be one that never
 * goes away however often it is taken.
 *
 * Neither case nor Unicode form counts. A name that differs from [desired] only in those is the same file to the file
 * systems the library lives on by default - APFS on a Mac and an iPhone ignores both, NTFS ignores case - and to the
 * sync service, so moving it would be a move nothing else can see: another device keeps the old spelling while the
 * setlists that follow the move reach it, and shows the song as missing from them. A file named on a Mac arrives
 * decomposed, and one written by an older version may be capitalised; either keeps its spelling until something that
 * is part of the name changes. Composing it does not rename anything.
 */
internal fun String.isNamed(desired: String): Boolean {
    val extension = knownExtension()
    if (!extension.equals(desired.knownExtension(), ignoreCase = true)) return false
    val base = removeSuffix(extension).normalizedToNfc()
    val desiredBase = desired.removeSuffix(desired.knownExtension())
    return LibraryFiles.isSameLibraryName(base, desiredBase) ||
        LibraryFiles.withoutCollisionSuffix(base)?.let { LibraryFiles.isSameLibraryName(it, desiredBase) } == true
}

/**
 * ".setlist.json" has to win over ".json", so the compound extensions are matched first and only then the part after
 * the last dot.
 */
internal fun String.knownExtension() = numberedNameExtension(this)

internal fun String.withoutExtension() = removeSuffix(knownExtension())

private const val TEMPORARY_MOVE_SUFFIX = "_renaming"
