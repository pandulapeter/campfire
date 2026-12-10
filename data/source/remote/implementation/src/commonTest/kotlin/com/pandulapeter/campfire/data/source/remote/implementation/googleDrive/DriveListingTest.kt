/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.googleDrive

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.remote.implementation.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DriveListingTest {

    @Test
    fun `a name held once is listed as it is and needs no repair`() {
        val resolution = resolve(songs = listOf(file("a", "song.cho", time = 1)))
        assertEquals(expected = listOf("song.cho" to "a"), actual = resolution.songs())
        assertTrue(resolution.repairs.isEmpty())
    }

    @Test
    fun `an edit whose old version was not trashed lists only the new one and finishes the trash`() {
        val resolution = resolve(
            songs = listOf(
                file("old", "song.cho", time = 1, bytes = "v1"),
                file("new", "song.cho", time = 2, bytes = "v2", replaces = "old"),
            ),
        )
        assertEquals(expected = listOf("song.cho" to "new"), actual = resolution.songs())
        assertEquals(expected = listOf<DriveRepair>(DriveRepair.Trash(id = "old", supersededBy = "new")), actual = resolution.repairs)
    }

    @Test
    fun `a chain of unfinished edits lists only the last version`() {
        val resolution = resolve(
            songs = listOf(
                file("v3", "song.cho", time = 3, bytes = "3", replaces = "v2"),
                file("v1", "song.cho", time = 1, bytes = "1"),
                file("v2", "song.cho", time = 2, bytes = "2", replaces = "v1"),
            ),
        )
        assertEquals(expected = listOf("song.cho" to "v3"), actual = resolution.songs())
        assertEquals(
            expected = setOf<DriveRepair>(DriveRepair.Trash(id = "v1", supersededBy = "v2"), DriveRepair.Trash(id = "v2", supersededBy = "v3")),
            actual = resolution.repairs.toSet(),
        )
    }

    @Test
    fun `a version taken back out of the trash while its replacement stands goes back to the trash`() {
        val resolution = resolve(
            songs = listOf(
                file("old", "song.cho", time = 1, bytes = "v1", supersededBy = "new"),
                file("new", "song.cho", time = 2, bytes = "v2", replaces = "old"),
            ),
        )
        assertEquals(expected = listOf("song.cho" to "new"), actual = resolution.songs())
        assertEquals(expected = listOf<DriveRepair>(DriveRepair.Trash(id = "old", supersededBy = "new")), actual = resolution.repairs)
    }

    @Test
    fun `a version taken back out of the trash whose replacement was edited since goes back to the trash in favour of the last edit`() {
        val resolution = resolve(
            songs = listOf(
                file("old", "song.cho", time = 1, bytes = "v1", supersededBy = "middle"),
                file("new", "song.cho", time = 3, bytes = "v3", replaces = "middle"),
            ),
            supersededTrashed = mapOf("middle" to "new"),
        )
        assertEquals(expected = listOf("song.cho" to "new"), actual = resolution.songs())
        assertEquals(expected = listOf<DriveRepair>(DriveRepair.Trash(id = "old", supersededBy = "new")), actual = resolution.repairs)
    }

    @Test
    fun `a version taken back out of the trash whose versions after it are all gone is the user’s restore`() {
        val resolution = resolve(
            songs = listOf(
                file("old", "song.cho", time = 1, bytes = "v1", supersededBy = "middle"),
                file("other", "Song.cho", time = 3, bytes = "other"),
            ),
            supersededTrashed = mapOf("middle" to "deleted"),
        )
        assertEquals(expected = listOf("song.cho" to "old", "Song (2).cho" to "other"), actual = resolution.songs())
        assertEquals(expected = listOf<DriveRepair>(DriveRepair.Rename(id = "other", name = "Song (2).cho")), actual = resolution.repairs)
    }

    @Test
    fun `a restored folder bringing back every version of a name lists only the last`() {
        val resolution = resolve(
            songs = listOf(
                file("v2", "song.cho", time = 2, bytes = "2", replaces = "v1", supersededBy = "v3"),
                file("v3", "song.cho", time = 3, bytes = "3", replaces = "v2"),
                file("v1", "song.cho", time = 1, bytes = "1", supersededBy = "v2"),
            ),
        )
        assertEquals(expected = listOf("song.cho" to "v3"), actual = resolution.songs())
        assertEquals(
            expected = setOf<DriveRepair>(DriveRepair.Trash(id = "v1", supersededBy = "v3"), DriveRepair.Trash(id = "v2", supersededBy = "v3")),
            actual = resolution.repairs.toSet(),
        )
    }

    @Test
    fun `a deleted file back with its folder goes back to the trash and leaves the name to the edit made beside it`() {
        val resolution = resolve(
            songs = listOf(
                file("deleted", "song.cho", time = 1, bytes = "old", isDeleted = true),
                file("edit", "song.cho", time = 2, bytes = "current"),
                file("gone", "gone.cho", time = 1, isDeleted = true),
            ),
        )
        assertEquals(expected = listOf("song.cho" to "edit"), actual = resolution.songs())
        assertEquals(expected = setOf<DriveRepair>(DriveRepair.TrashDeleted(id = "deleted"), DriveRepair.TrashDeleted(id = "gone")), actual = resolution.repairs.toSet())
    }

    @Test
    fun `a version superseded by a deleted one back with their folder goes back to the trash with it`() {
        val resolution = resolve(
            songs = listOf(
                file("v1", "song.cho", time = 1, bytes = "1", supersededBy = "v2"),
                file("v2", "song.cho", time = 2, bytes = "2", replaces = "v1", isDeleted = true),
            ),
        )
        assertEquals(expected = emptyList(), actual = resolution.songs())
        assertEquals(expected = setOf<DriveRepair>(DriveRepair.TrashDeleted(id = "v1"), DriveRepair.TrashDeleted(id = "v2")), actual = resolution.repairs.toSet())
    }

    @Test
    fun `a version whose deleted head is back in the trash already goes back to the trash and is never listed`() {
        val resolution = resolve(
            songs = listOf(
                file("v1", "song.cho", time = 1, bytes = "1", supersededBy = "v2"),
                file("w1", "other.cho", time = 1, bytes = "w1", supersededBy = "w2"),
                file("kept", "kept.cho", time = 1),
            ),
            supersededTrashed = mapOf("w2" to "w3"),
            deletedTrashed = setOf("v2", "w3"),
        )
        assertEquals(expected = listOf("kept.cho" to "kept"), actual = resolution.songs())
        assertEquals(expected = setOf<DriveRepair>(DriveRepair.TrashDeleted(id = "v1"), DriveRepair.TrashDeleted(id = "w1")), actual = resolution.repairs.toSet())
    }

    @Test
    fun `a version superseded by a live one whose deleted head is back in the trash goes back to the trash with it`() {
        val resolution = resolve(
            songs = listOf(
                file("v1", "song.cho", time = 1, bytes = "1", supersededBy = "v2"),
                file("v2", "song.cho", time = 2, bytes = "2", replaces = "v1", supersededBy = "v3"),
            ),
            deletedTrashed = setOf("v3"),
        )
        assertEquals(expected = emptyList(), actual = resolution.songs())
        assertEquals(expected = setOf<DriveRepair>(DriveRepair.TrashDeleted(id = "v1"), DriveRepair.TrashDeleted(id = "v2")), actual = resolution.repairs.toSet())
    }

    @Test
    fun `a version a writer outside Campfire changed during an edit stands beside the edit`() {
        val resolution = resolve(
            songs = listOf(
                file("old", "song.cho", time = 1, bytes = "outside", supersededBy = "new", keptBeside = "new"),
                file("new", "song.cho", time = 2, bytes = "v2", replaces = "old"),
            ),
        )
        assertEquals(expected = listOf("song.cho" to "old", "song (2).cho" to "new"), actual = resolution.songs())
        assertEquals(expected = listOf<DriveRepair>(DriveRepair.Rename(id = "new", name = "song (2).cho")), actual = resolution.repairs)
    }

    @Test
    fun `a version kept beside an edit and replaced by its own edit since goes back to the trash once restored`() {
        val resolution = resolve(
            songs = listOf(
                file("old", "song.cho", time = 1, bytes = "outside", supersededBy = "edited", keptBeside = "new"),
                file("new", "song.cho", time = 2, bytes = "v2", replaces = "old"),
                file("edited", "song.cho", time = 3, bytes = "v3", replaces = "old"),
            ),
        )
        assertEquals(expected = setOf("song.cho" to "new", "song (2).cho" to "edited"), actual = resolution.songs().toSet())
        assertTrue(DriveRepair.Trash(id = "old", supersededBy = "edited") in resolution.repairs)
    }

    @Test
    fun `two devices editing at once keep both versions and the older keeps the name`() {
        val resolution = resolve(
            songs = listOf(
                file("second", "song.cho", time = 3, bytes = "b", replaces = "base"),
                file("first", "song.cho", time = 2, bytes = "a", replaces = "base"),
            ),
        )
        assertEquals(expected = listOf("song.cho" to "first", "song (2).cho" to "second"), actual = resolution.songs())
    }

    @Test
    fun `three concurrent versions are numbered in the order they were made`() {
        val resolution = resolve(
            songs = listOf(
                file("c", "song.cho", time = 3, bytes = "c"),
                file("a", "song.cho", time = 1, bytes = "a"),
                file("b", "song.cho", time = 2, bytes = "b"),
            ),
        )
        assertEquals(expected = listOf("song.cho" to "a", "song (2).cho" to "b", "song (3).cho" to "c"), actual = resolution.songs())
    }

    @Test
    fun `the same bytes twice under one name keep the oldest and trash the other`() {
        val resolution = resolve(songs = listOf(file("b", "song.cho", time = 2, bytes = "x"), file("a", "song.cho", time = 1, bytes = "x")))
        assertEquals(expected = listOf("song.cho" to "a"), actual = resolution.songs())
        assertEquals(expected = listOf<DriveRepair>(DriveRepair.Trash(id = "b", supersededBy = "a")), actual = resolution.repairs)
    }

    @Test
    fun `files without a checksum are never taken for the same bytes`() {
        val resolution = resolve(songs = listOf(file("a", "song.cho", time = 1, bytes = null), file("b", "song.cho", time = 2, bytes = null)))
        assertEquals(expected = listOf("song.cho" to "a", "song (2).cho" to "b"), actual = resolution.songs())
    }

    @Test
    fun `names differing only by case or Unicode form are one name`() {
        val resolution = resolve(
            songs = listOf(
                file("a", "Café.cho", time = 1, bytes = "a"),
                file("b", "cafe\u0301.cho", time = 2, bytes = "b"),
            ),
        )
        assertEquals(expected = listOf("Café.cho" to "a", "cafe\u0301 (2).cho" to "b"), actual = resolution.songs())
    }

    @Test
    fun `a numbered name already taken is skipped`() {
        val resolution = resolve(
            songs = listOf(
                file("a", "song.cho", time = 1, bytes = "a"),
                file("taken", "Song (2).cho", time = 1, bytes = "t"),
                file("b", "song.cho", time = 2, bytes = "b"),
            ),
        )
        assertEquals(expected = listOf("Song (2).cho" to "taken", "song.cho" to "a", "song (3).cho" to "b"), actual = resolution.songs())
    }

    @Test
    fun `a setlist is numbered before its two part extension`() {
        val resolution = resolve(
            setlists = listOf(file("a", "gig.setlist.json", time = 1, bytes = "a"), file("b", "gig.setlist.json", time = 2, bytes = "b")),
        )
        assertEquals(
            expected = listOf("gig.setlist.json", "gig (2).setlist.json"),
            actual = resolution.listed.getValue(DriveRole.Collection(LibraryCollections.SETLISTS)).map { it.name },
        )
    }

    @Test
    fun `different bytes under a content name keep the oldest only`() {
        val resolution = resolve(files = listOf(file("b", "ab12.jpg", time = 2, bytes = "damaged"), file("a", "ab12.jpg", time = 1, bytes = "intact")))
        assertEquals(expected = listOf("ab12.jpg" to "a"), actual = resolution.listed.getValue(FILES).map { it.name to it.file.id })
        assertEquals(expected = listOf<DriveRepair>(DriveRepair.Trash(id = "b", supersededBy = "a")), actual = resolution.repairs)
    }

    @Test
    fun `two writers of a folder document leave the older one listed`() {
        val resolution = DriveListing.resolve(
            mapOf(DriveRole.Documents to listOf(file("late", "shared-links.json", time = 2, bytes = "b"), file("early", "shared-links.json", time = 1, bytes = "a"))),
            supersededTrashed = emptyMap(),
            deletedTrashed = emptySet(),
            newestLibraryCreated = null,
            mergedNames = emptySet(),
        )
        assertEquals(expected = listOf("early"), actual = resolution.listed.getValue(DriveRole.Documents).map { it.file.id })
        assertEquals(expected = listOf<DriveRepair>(DriveRepair.Trash(id = "late", supersededBy = "early")), actual = resolution.repairs)
    }

    @Test
    fun `a folder document written since the newest library folder was made stands over one from before it`() {
        val resolution = resolveDocuments(
            documents = listOf(
                file("restored", "shared-links.json", time = 1, bytes = "restored"),
                file("current", "shared-links.json", time = 5, bytes = "current"),
                file("later", "shared-links.json", time = 6, bytes = "later"),
            ),
            newestLibraryCreated = 3,
        )
        assertEquals(expected = listOf("shared-links.json" to "current"), actual = resolution.documents())
        assertEquals(
            expected = setOf<DriveRepair>(DriveRepair.Trash(id = "restored", supersededBy = "current"), DriveRepair.Trash(id = "later", supersededBy = "current")),
            actual = resolution.repairs.toSet(),
        )
    }

    @Test
    fun `a folder document from before the newest library folder stands where nothing was written since`() {
        val resolution = resolveDocuments(documents = listOf(file("restored", "preferences.json", time = 1)), newestLibraryCreated = 3)
        assertEquals(expected = listOf("preferences.json" to "restored"), actual = resolution.documents())
        assertTrue(resolution.repairs.isEmpty())
    }

    @Test
    fun `a folder document with a merge keeps its other versions for the merge and trashes only an equal one`() {
        val resolution = resolveDocuments(
            documents = listOf(
                file("other", "Shared-Links.json", time = 1, bytes = "other"),
                file("kept", "shared-links.json", time = 5, bytes = "kept"),
                file("same", "shared-links.json", time = 6, bytes = "kept"),
                file("preferences", "preferences.json", time = 1, bytes = "a"),
                file("later", "preferences.json", time = 6, bytes = "b"),
            ),
            newestLibraryCreated = 3,
            mergedNames = setOf("shared-links.json"),
        )
        assertEquals(expected = setOf("preferences.json" to "later", "shared-links.json" to "kept"), actual = resolution.documents().toSet())
        assertEquals(
            expected = setOf(
                DriveRepair.Merge(id = "kept", others = listOf("other")),
                DriveRepair.Trash(id = "same", supersededBy = "kept"),
                DriveRepair.Trash(id = "preferences", supersededBy = "later"),
            ),
            actual = resolution.repairs.toSet(),
        )
    }

    @Test
    fun `a file listed twice is one file`() {
        val resolution = resolve(songs = listOf(file("a", "song.cho", time = 1), file("a", "song.cho", time = 1)))
        assertEquals(expected = listOf("song.cho" to "a"), actual = resolution.songs())
        assertTrue(resolution.repairs.isEmpty())
    }

    @Test
    fun `devices listing the folder in different orders make the same repairs`() {
        val files = listOf(
            file("a", "one.cho", time = 1, bytes = "a"),
            file("b", "ONE.cho", time = 2, bytes = "b"),
            file("c", "one (2).cho", time = 2, bytes = "c"),
            file("d", "two.cho", time = 1, bytes = "d"),
            file("e", "two.cho", time = 1, bytes = "d"),
            file("f", "two.cho", time = 3, bytes = "f", replaces = "d"),
        )
        val first = resolve(songs = files)
        val second = resolve(songs = files.reversed())
        assertEquals(expected = first.repairs.toSet(), actual = second.repairs.toSet())
        assertEquals(expected = first.songs().toSet(), actual = second.songs().toSet())
    }

    @Test
    fun `a large listing is resolved in time proportional to its size`() = assertTakesTimeInProportion(
        wholeSize = 3_008,
        inputOf = { size ->
            mapOf<DriveRole, List<DriveFile>>(
                SONGS to List(size) { index ->
                    file(id = "id$index", name = "song${index / 2}.cho", time = index.toLong(), bytes = "$index", replaces = "id${index - 2}".takeIf { index % 3 == 0 })
                },
            )
        },
        read = { DriveListing.resolve(it, supersededTrashed = emptyMap(), deletedTrashed = emptySet(), newestLibraryCreated = null, mergedNames = emptySet()) },
    )

    @Test
    fun `many versions of one name are resolved in time proportional to their number`() = assertTakesTimeInProportion(
        wholeSize = 3_008,
        inputOf = { size ->
            mapOf<DriveRole, List<DriveFile>>(
                SONGS to List(size) { index -> file(id = "id$index", name = "song.cho", time = index.toLong(), bytes = "${index / 2}") },
            )
        },
        read = { DriveListing.resolve(it, supersededTrashed = emptyMap(), deletedTrashed = emptySet(), newestLibraryCreated = null, mergedNames = emptySet()) },
    )

    @Test
    fun `a restored folder holding every version of one name is resolved in time proportional to their number`() = assertTakesTimeInProportion(
        wholeSize = 3_008,
        inputOf = { size ->
            mapOf<DriveRole, List<DriveFile>>(
                SONGS to List(size) { index ->
                    file(
                        id = "id$index",
                        name = "song.cho",
                        time = index.toLong(),
                        bytes = "$index",
                        replaces = "id${index - 1}".takeIf { index > 0 },
                        supersededBy = "id${index + 1}".takeIf { index < size - 1 },
                    )
                },
            )
        },
        read = { DriveListing.resolve(it, supersededTrashed = emptyMap(), deletedTrashed = emptySet(), newestLibraryCreated = null, mergedNames = emptySet()) },
    )

    private fun resolve(
        songs: List<DriveFile> = emptyList(),
        setlists: List<DriveFile> = emptyList(),
        files: List<DriveFile> = emptyList(),
        supersededTrashed: Map<String, String> = emptyMap(),
        deletedTrashed: Set<String> = emptySet(),
    ) = DriveListing.resolve(
        children = mapOf(SONGS to songs, DriveRole.Collection(LibraryCollections.SETLISTS) to setlists, FILES to files),
        supersededTrashed = supersededTrashed,
        deletedTrashed = deletedTrashed,
        newestLibraryCreated = null,
        mergedNames = emptySet(),
    )

    private fun resolveDocuments(documents: List<DriveFile>, newestLibraryCreated: Long?, mergedNames: Set<String> = emptySet()) = DriveListing.resolve(
        children = mapOf(DriveRole.Documents to documents),
        supersededTrashed = emptyMap(),
        deletedTrashed = emptySet(),
        newestLibraryCreated = newestLibraryCreated?.let(::timeOf),
        mergedNames = mergedNames,
    )

    private fun DriveListing.Resolution.songs() = listed.getValue(SONGS).map { it.name to it.file.id }

    private fun DriveListing.Resolution.documents() = listed.getValue(DriveRole.Documents).map { it.name to it.file.id }

    private fun file(
        id: String,
        name: String,
        time: Long,
        bytes: String? = id,
        replaces: String? = null,
        supersededBy: String? = null,
        keptBeside: String? = null,
        isDeleted: Boolean = false,
    ) = DriveFile(
        id = id,
        name = name,
        headRevisionId = "head-$id",
        sha256Checksum = bytes?.let { "sha-$it" },
        size = bytes?.length?.toLong() ?: 1,
        createdTime = timeOf(time),
        replaces = replaces,
        supersededBy = supersededBy,
        keptBeside = keptBeside,
        isDeleted = isDeleted,
    )

    private fun timeOf(time: Long) = "2026-12-07T10:00:${time.toString().padStart(6, '0')}Z"

    private companion object {
        val SONGS = DriveRole.Collection(LibraryCollections.SONGS)
        val FILES = DriveRole.Collection(LibraryCollections.FILES)
    }
}
