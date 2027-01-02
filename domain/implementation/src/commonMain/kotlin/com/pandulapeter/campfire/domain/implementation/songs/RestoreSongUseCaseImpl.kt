/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.songs

import com.pandulapeter.campfire.chordpro.edit.libraryFilesNamedBy
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.preferences.withSongOverrides
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.setlist.SetlistItem
import com.pandulapeter.campfire.data.model.setlist.items
import com.pandulapeter.campfire.data.model.setlist.setlistEntriesOf
import com.pandulapeter.campfire.data.model.setlist.setlistItemsOf
import com.pandulapeter.campfire.data.model.setlist.withItems
import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.data.repository.api.ImageRepository
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import com.pandulapeter.campfire.domain.api.images.SaveWithDraftImagesUseCase
import com.pandulapeter.campfire.domain.api.songs.RestoreSongUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Factory

@Factory
internal class RestoreSongUseCaseImpl(
    private val recentlyDeletedRepository: RecentlyDeletedRepository,
    private val imageRepository: ImageRepository,
    private val songRepository: SongRepository,
    private val setlistRepository: SetlistRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val saveWithDraftImages: SaveWithDraftImagesUseCase,
    private val logger: Logger,
) : RestoreSongUseCase {

    /** Not cancellable, as the deletion's walk is not; the setlists only once the song they name is there. */
    override suspend operator fun invoke(deleted: RecentlyDeleted.Song, takeUnsavedTexts: suspend (List<EditorDraft>) -> Unit): Boolean = withContext(NonCancellable) {
        val isWhole = recentlyDeletedRepository.restoring(deleted) { restore(it, takeUnsavedTexts) } ?: return@withContext true
        imageRepository.releaseDeletedFiles()
        isWhole
    }

    private suspend fun restore(deleted: RecentlyDeleted.Song, takeUnsavedTexts: suspend (List<EditorDraft>) -> Unit): Boolean {
        val song = deleted.song
        val fileName = saveWithDraftImages(song.text) { write(song, it) }
        if (fileName != song.fileName) recentlyDeletedRepository.followRename(song.fileName, fileName, restoredId = deleted.id)
        // Every setlist is attempted, even after one fails.
        val setlistsRestored = song.setlists.map { place ->
            attempt {
                fun List<SetlistItem>.withSong() = withSongRestored(before = place.entries, fileName = song.fileName, restoredFileName = fileName)
                fun Setlist.withSong() = items.withSong()?.let { withItems(it) }
                // One deleted as the last of its setlist stays alone in its place: it comes back whatever the setlist holds by
                // then, which naming this song beside it would end.
                recentlyDeletedRepository.updatePlaces(place, restoredId = deleted.id) { if (it.size > 1) setlistItemsOf(it).withSong()?.let { items -> setlistEntriesOf(items) } else null }
                // Deleted after the song, it may wait to be restored itself. What the library has under its name is then another
                // one, unless the deletion was cut off before the file went: that one is the same still, but for its size.
                val waiting = recentlyDeletedRepository.updateSetlist(place.setlistFileName, deletedSince = place.since ?: deleted.deletedAt) { it.withSong() }
                var isInLibrary = false
                setlistRepository.updateSetlist(place.setlistFileName) { latest ->
                    val restored = latest.takeIf { isStillIn(place, deleted.id) }?.withSong()
                        ?.takeIf { waiting == null || it.copy(fileName = waiting.fileName, size = waiting.size) == waiting }
                    isInLibrary = restored != null
                    restored ?: latest
                }
                isInLibrary || waiting != null
            }
        }
        val haveOverridesReturned = attempt {
            userPreferencesRepository.updateUserPreferences { it.withSongOverrides(fileName, song.overrides) }
            true
        }
        // Last, so that what cannot be kept on a full device leaves nothing else undone; thrown, the deletion still holds it.
        if (song.unsavedTexts.isNotEmpty()) {
            takeUnsavedTexts(song.unsavedTexts.map { it.copy(fileName = fileName) })
            imageRepository.holdTakenBackFiles(song.unsavedTexts.flatMapTo(mutableSetOf()) { libraryFilesNamedBy(it.text) })
        }
        return haveOverridesReturned && setlistsRestored.all { it }
    }

    /**
     * Whether [place] is still the deleted song's: a setlist made under its name since the restore began has taken it, which
     * is known from under the file lock that one was written in. One that could not be kept is not listed, and has its places.
     */
    private fun isStillIn(place: DeletedSong.Place, id: String): Boolean {
        val listed = recentlyDeletedRepository.entries.value?.firstOrNull { it.id == id } as? RecentlyDeleted.Song ?: return true
        return listed.song.setlists.any { it.setlistFileName == place.setlistFileName && it.since == place.since }
    }

    /** The name the song is filed under: its own, also where another device's edit or a sync run put the same text back meanwhile. */
    private suspend fun write(song: DeletedSong, text: String): String {
        if (songRepository.confirmRestored(song.fileName, text)) return song.fileName
        val restored = songRepository.importSong(fileName = song.fileName, text = text, shouldReplace = false, takenNames = null)
        songRepository.adoptImported(listOf(restored))
        return restored.fileName
    }

    private suspend fun attempt(block: suspend () -> Boolean) = try {
        block()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        logger.log("A reference to a restored song could not be put back: ${exception.message}")
        false
    }
}
