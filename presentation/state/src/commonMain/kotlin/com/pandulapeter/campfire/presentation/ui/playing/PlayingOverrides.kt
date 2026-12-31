/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.selectors
import com.pandulapeter.campfire.domain.api.setlists.UpdateSetlistUseCase
import com.pandulapeter.campfire.domain.api.deletion.GetRecentlyDeletedUseCase
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.setlists.UpdateDeletedSetlistsUseCase
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import com.pandulapeter.campfire.presentation.ui.state.asState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

/**
 * How every song is played where it is opened - its transposition, tempo and capo - as the preferences and the setlists
 * hold them, with the tempos and capos set here and still on their way to the store over them, and the steppers that
 * set all three.
 *
 * @param songsByFileName The library by file name, which the steppers read the song's own values from.
 * @param songFiles The song files' texts, which [saveIntoSong] writes.
 * @param updateSetlist A setlist changed as one step (`UpdateSetlistUseCase`), archived or not: an archived one is changed
 *   only by [saveIntoSong], which keeps it playing as it did, never by a stepper.
 * @param pendingWrites How long a stepper has to hold still before its value is written, and what writes it on the way out.
 */
class PlayingOverrides(
    scope: CoroutineScope,
    private val userPreferences: StateFlow<UserPreferences?>,
    private val setlists: StateFlow<List<Setlist>>,
    private val songsByFileName: StateFlow<Map<String, Song>>,
    private val songFiles: SongFileTexts,
    private val updateUserPreferences: UpdateUserPreferencesUseCase,
    private val updateSetlist: suspend (fileName: String, transform: (Setlist) -> Setlist) -> Setlist?,
    private val updateDeletedSetlists: UpdateDeletedSetlistsUseCase,
    private val getRecentlyDeleted: GetRecentlyDeletedUseCase,
    private val messageSink: MessageSink,
    pendingWrites: PendingWrites,
) {

    /**
     * Where a song's transposition is kept depends on how it was opened, so both places are folded into one lookup:
     * a song opened from a setlist reads the setlist's entry, one opened from the library reads the preferences.
     */
    private val storedTranspositions = stored(PlayingOverrideKind.TRANSPOSITION).asState(scope, SongOverrides())

    /** What the screens read over the stores and the library while [saveIntoSong] moves a song's file and overrides. */
    private val holds = SaveHolds()

    /**
     * Held by every change of a transposition and by every save, so that a save's moves and a step tapped meanwhile apply
     * one after the other, each to what the last one left, and a second save starts from what the first one wrote.
     */
    private val saveMutex = Mutex()

    val transpositions = combine(storedTranspositions, holds.pins) { stored, pins -> Transpositions(holds.over(stored, pins)) }
        .asState(scope, Transpositions())

    /** The tempo overrides as the preferences and the setlists hold them, folded the way [transpositions] are. */
    private val storedTempos = stored(PlayingOverrideKind.TEMPO).asState(scope, Tempos())

    /** The tempos set here whose writes are waiting or still on their way back, see [changeTempo]. */
    private val tempoOverrides = PendingOverrides(
        scope = scope,
        pendingWrites = pendingWrites,
        stored = storedTempos,
        name = "tempo",
        launchWrite = { messageSink.launch(it) },
        write = { place, bpm -> writeOverride(kind = PlayingOverrideKind.TEMPO, place = place, value = bpm) },
        onFailed = { messageSink.sendMessage(Message.OperationFailed) },
    )

    /** Every song's tempo override, as the screens and the click read it. */
    val tempos = tempoOverrides.effective.asState(scope, Tempos())

    /** The capo overrides as the preferences and the setlists hold them, folded the way [tempos] are. */
    private val storedCapos = stored(PlayingOverrideKind.CAPO).asState(scope, Capos())

    /** The capos set here whose writes are waiting or still on their way back, exactly as [tempoOverrides] are. */
    private val capoOverrides = PendingOverrides(
        scope = scope,
        pendingWrites = pendingWrites,
        stored = storedCapos,
        name = "capo",
        launchWrite = { messageSink.launch(it) },
        write = { place, fret -> writeOverride(kind = PlayingOverrideKind.CAPO, place = place, value = fret) },
        onFailed = { messageSink.sendMessage(Message.OperationFailed) },
    )

    private val debounced = listOf(tempoOverrides, capoOverrides)

    /** Every song's capo override, as the song details screen and the lists that name a sounding key read it. */
    val capos = capoOverrides.effective.asState(scope, Capos())

    private fun stored(kind: PlayingOverrideKind) = combine(userPreferences, setlists, songsByFileName) { userPreferences, setlists, songs ->
        storedOverridesOf(kind = kind, preferences = userPreferences, setlists = setlists, songs = songs)
    }

    /**
     * The three overrides of how a song is played as one value, for the screens that read all three, with what a capo
     * put on means to this reader.
     */
    val playingOverrides = combine(transpositions, capos, tempos, userPreferences, holds.writtenSongs) { transpositions, capos, tempos, userPreferences, writtenSongs ->
        PlayingOverridesSnapshot(
            transpositions = transpositions,
            capos = capos,
            tempos = tempos,
            capoKeepsKey = userPreferences?.capoKeepsKey == true,
            writtenSongs = writtenSongs,
        )
    }.asState(scope, PlayingOverridesSnapshot())

    /**
     * One step of the transposition stepper. A song opened from a setlist transposes inside that setlist; one opened from
     * the library, in the preferences.
     */
    fun stepTransposition(songFileName: String, setlistFileName: String?, semitones: Int): Job =
        changeTransposition(songFileName = songFileName, setlistFileName = setlistFileName) { _, stored -> stored + semitones }

    /** The stepper's value tapped: the song goes back to the key its file is written in. */
    fun resetTransposition(songFileName: String, setlistFileName: String?) =
        changeTransposition(songFileName = songFileName, setlistFileName = setlistFileName) { _, _ -> 0 }

    /**
     * Applies [change] to the transposition the store holds when the write runs rather than to the one the stepper was
     * drawn with. A setlist's entry only reaches the screen once its write has been round tripped through the
     * repository, and every tap inside that round trip reads the same number off the stepper, so an absolute value would
     * turn five quick taps into two. The setlist's transform is handed the latest version of the file, one write at a
     * time ([UpdateSetlistUseCase]), and the preferences' is applied to what the repository holds when it runs
     * ([UpdateUserPreferencesUseCase]): [userPreferences] is a few hops downstream of it and may not have the previous
     * tap yet.
     *
     * A setlist that is gone by now is not brought back, and saying nothing would leave a stepper that does nothing.
     *
     * The result is wrapped around the octave ([wrapTransposition]), so the stepper never runs into an end.
     */
    internal fun changeTransposition(songFileName: String, setlistFileName: String?, change: (place: SongPlace, stored: Int) -> Int) = messageSink.launchLibraryChange("change the transposition") {
        val file = songFiles.following(songFileName)
        saveMutex.withLock {
            songFiles.inTurn(file) { fileName ->
                val place = SongPlace(songFileName = fileName ?: return@inTurn, setlistFileName = setlistFileName)
                // A transposition a save holds on screen moves with the step, since the step lands in the store after the save's.
                holds.change(place) { change(place, it) }
                if (!writeTransposition(place) { change(place, it) }) messageSink.sendMessage(Message.OperationFailed)
            }
        }
    }

    /**
     * Applies [change] to the transposition [place]'s store holds when the write runs, see [changeTransposition], and
     * answers whether it was written: false where the setlist is gone, no longer holds the song, or is archived and not
     * [isArchiveChanged].
     */
    private suspend fun writeTransposition(place: SongPlace, isArchiveChanged: Boolean = false, change: (Int) -> Int): Boolean {
        val setlistFileName = place.setlistFileName
        val songFileName = place.songFileName
        FollowedName.parse(songFileName)?.let { name ->
            return writeFollowed(kind = PlayingOverrideKind.TRANSPOSITION, name = name, place = place) { semitones -> wrapTransposition(change(semitones ?: 0)).takeIf { it != 0 } }
        }
        return if (setlistFileName == null) {
            updateUserPreferences { preferences ->
                val transposition = wrapTransposition(change(preferences.transpositions[songFileName] ?: 0))
                preferences.copy(
                    transpositions = if (transposition == 0) {
                        preferences.transpositions - songFileName
                    } else {
                        preferences.transpositions + (songFileName to transposition)
                    }
                )
            }
            true
        } else {
            var hasEntry = false
            updateSetlist(setlistFileName) { setlist ->
                if (setlist.isArchived && !isArchiveChanged) {
                    setlist
                } else {
                    setlist.withEntry(songFileName) { it.copy(transposition = wrapTransposition(change(it.transposition))) }.also { hasEntry = it != null } ?: setlist
                }
            } != null && hasEntry
        }
    }

    /**
     * The tempo a song plays at where it is opened, the override waiting to be written included, over what its file says to
     * the reader, or to another player as [reading] has it.
     */
    fun effectiveTempoOf(songFileName: String, setlistFileName: String?, reading: Song? = null) =
        effectiveTempo(song = reading ?: readingOf(songFileName), setlistFileName = setlistFileName, tempos = tempos.value, songFileName = songFileName)

    /** One step of the tempo stepper, in the setlist the song was opened from or in the preferences, like a transposition. */
    fun stepTempo(songFileName: String, setlistFileName: String?, delta: Int) =
        changeTempo(songFileName = songFileName, setlistFileName = setlistFileName) { it + delta }

    /** A tempo tapped in. */
    fun setTempo(songFileName: String, setlistFileName: String?, bpm: Int) =
        changeTempo(songFileName = songFileName, setlistFileName = setlistFileName) { bpm }

    /**
     * The stepper's value tapped: the override is removed rather than set to the file's number, so that a `{tempo}`
     * edited later shows through. Written at once, and a step still waiting to be written is dropped, so that it cannot
     * land after the reset.
     */
    fun resetTempo(songFileName: String, setlistFileName: String?) {
        tempoOverrides.reset(SongPlace(songFileName = songFileName, setlistFileName = setlistFileName))
    }

    /**
     * Sets the override to [change] of the tempo on screen, and writes it once the stepper has held still: a setlist
     * write is a sync run, and a held stepper is a step every few frames. Unlike [changeTransposition] the value is
     * absolute, which is safe here because while a value is pending nothing reads the store's instead. A value equal to
     * the song's own removes the override.
     */
    private fun changeTempo(songFileName: String, setlistFileName: String?, change: (Int) -> Int) {
        val effective = effectiveTempoOf(songFileName, setlistFileName)
        val bpm = MetronomePattern.coerceBpm(change(effective.bpm))
        tempoOverrides.set(SongPlace(songFileName = songFileName, setlistFileName = setlistFileName), bpm.takeIf { it != effective.songBpm })
    }

    /**
     * Writes a tempo or capo override, null removing it: into the setlist the song was opened from, or into the
     * preferences for one opened from the library. Answers whether it was written and is expected to come back from the
     * store, see [PendingOverrides]. Nothing is written for a song deleted before its turn came, which is not missed.
     */
    private suspend fun writeOverride(kind: PlayingOverrideKind, place: SongPlace, value: Int?) = songFiles.inTurn(songFiles.following(place.songFileName)) { fileName ->
        fileName == null || writeInTurn(kind, place.copy(songFileName = fileName), value)
    }

    private suspend fun writeInTurn(kind: PlayingOverrideKind, place: SongPlace, value: Int?): Boolean {
        val setlistFileName = place.setlistFileName
        FollowedName.parse(place.songFileName)?.let { name -> return writeFollowed(kind = kind, name = name, place = place) { value } }
        return if (setlistFileName == null) {
            updateUserPreferences { preferences ->
                val overrides = kind.of(preferences)
                kind.with(preferences, if (value == null) overrides - place.songFileName else overrides + (place.songFileName to value))
            }
            true
        } else {
            // A song a sync run took out of the setlist while its screen stayed open has no entry to hold the value,
            // and nothing would ever settle it. A reset has nothing left to clear there, so that one still counts.
            var hasEntry = false
            updateSetlist(setlistFileName) { setlist ->
                if (setlist.isArchived) setlist else setlist.withEntry(place.songFileName) { kind.with(it, value) }.also { hasEntry = it != null } ?: setlist
            }?.takeUnless { it.isArchived } != null && (hasEntry || value == null)
        }
    }

    /** An override of the followed song [name] changed in its link's own record, false where the link no longer brings it. */
    private suspend fun writeFollowed(kind: PlayingOverrideKind, name: FollowedName, place: SongPlace, change: (Int?) -> Int?): Boolean {
        val entry = place.setlistFileName?.let { setlistFileName ->
            setlists.value.firstOrNull { it.fileName == setlistFileName }?.entryOf(place.songFileName) ?: return false
        }
        val song = songsByFileName.value[place.songFileName]
        var isWritten = false
        updateUserPreferences { preferences ->
            val changed = preferences.withFollowedOverride(kind = kind, name = name, song = song, entry = entry, change = change)
            isWritten = changed != null
            changed ?: preferences
        }
        return isWritten
    }

    /** The fret a song is capoed at where it is opened, as [effectiveTempoOf] answers its tempo. */
    fun effectiveCapoOf(songFileName: String, setlistFileName: String?, reading: Song? = null) =
        effectiveCapo(song = reading ?: readingOf(songFileName), setlistFileName = setlistFileName, capos = capos.value, songFileName = songFileName)

    /** The song as the library lists it, or as its file was just written to say ([WrittenSong]) until it does. */
    internal fun readingOf(songFileName: String) = songsByFileName.value[songFileName]?.let { song -> holds.writtenSongs.value[songFileName]?.applyTo(song) ?: song }

    /** One step of the capo stepper, in the setlist the song was opened from or in the preferences, like a tempo. */
    fun stepCapo(songFileName: String, setlistFileName: String?, delta: Int) =
        changeCapo(songFileName = songFileName, setlistFileName = setlistFileName) { it + delta }

    /**
     * The stepper's value tapped: the override is removed rather than set to the file's fret, so that a `{capo}` edited
     * later shows through, and a step still waiting to be written is dropped, exactly as [resetTempo] does it.
     */
    fun resetCapo(songFileName: String, setlistFileName: String?) {
        capoOverrides.reset(SongPlace(songFileName = songFileName, setlistFileName = setlistFileName))
    }

    /** [changeTempo] for a fret: absolute, debounced, and a value equal to the song's own removing the override. */
    private fun changeCapo(songFileName: String, setlistFileName: String?, change: (Int) -> Int) {
        val effective = effectiveCapoOf(songFileName, setlistFileName)
        val fret = change(effective.fret).coerceIn(Song.CAPO_RANGE)
        capoOverrides.set(SongPlace(songFileName = songFileName, setlistFileName = setlistFileName), fret.takeIf { it != effective.songFret })
    }

    /**
     * Follows the song file [from] being renamed [to], once the rename has moved what the store holds: the tempos and
     * capos set here are written under the new name ([PendingOverrides.followRename]). A transposition is written as it
     * is stepped, so none waits.
     */
    fun followSongRename(from: String, to: String) = debounced.forEach { it.followRename(from, to) }

    /** Returns once whatever was set of the song file [fileName] is written: what still waits to be, and every step before this. */
    suspend fun writeWaiting(fileName: String) = debounced.forEach { it.writeWaiting(fileName) }.also { saveMutex.withLock { } }

    /** Lets go of the tempos and capos set of the song file [fileName], which is deleted, see [PendingOverrides.forget]. */
    fun onSongDeleted(fileName: String) = debounced.forEach { it.forget(fileName) }

    /**
     * Writes [part] of how a song is played where it is opened into its file ([songSaveOf], `SongAsPlayed.applyTo`, the one
     * rewriter of a song as played), as the player's instrument reads it, and takes back the overrides it wrote, so that
     * the file says what the screen played and the song stays as it sounded. What is written is worked out when the save
     * runs, after any save before it, from what plays then: pressed twice, the second finds the file saying it all. Nothing is written where the file would not then say
     * it ([writtenInto]) or has changed since the screen read it, and nothing is taken back where the write did not land.
     *
     * The text reaches the screens on the frame it is written, the stores and the library's listing on their own time, so
     * until each catches up the screens read what it is about to say ([SaveHolds]): the transposition, moved in the store
     * before the file is written and back again if it is not, held where it was until the file's chords show it moved;
     * the song's own key, capo, and tempo as the file now says them; and the tempo and capo overrides, equal to those,
     * removed on that frame, so that a step taken after it is one of its own.
     */
    fun saveIntoSong(songFileName: String, setlistFileName: String?, part: SongSavePart) =
        messageSink.launchLibraryChange("save how a song is played into its file") {
            val file = songFiles.following(songFileName)
            val listed = songsByFileName.value[songFileName]
            saveMutex.withLock {
                songFiles.inTurn(file) { fileName -> if (fileName != null) save(SongPlace(songFileName = fileName, setlistFileName = setlistFileName), part, listed) }
            }
        }

    /** [saveIntoSong] once it has its turn, the song read as it was [listed] where the library has yet to list it by a name it was just given. */
    private suspend fun save(place: SongPlace, part: SongSavePart, listed: Song?) {
        val fileName = place.songFileName
        val song = (songsByFileName.value[fileName] ?: listed?.copy(fileName = fileName))?.let(holds::readingOf)
        val preferences = userPreferences.value
        val asPlayed = song?.let { songSaveOf(songPlaybackOf(it, place.setlistFileName, snapshotNow()), preferences, part, isKeyShown = place.setlistFileName != null) }
        if (song == null || asPlayed == null) {
            println("Save to song: nothing to write")
            return
        }
        val selectors = preferences?.instrument?.selectors.orEmpty()
        val text = songFiles.songTexts.value[fileName] ?: songFiles.readSongText(fileName)
        val written = text?.let { asPlayed.writtenInto(SongFileReadings(text = it, selectors = selectors), song) }
        if (text == null || written == null) {
            println("Save to song: nothing written, the file would not say it")
            return
        }
        val semitones = asPlayed.transposition
        // From the first store moved to the file written or every store moved back, nothing stops halfway: a store left
        // moved over a file that was not would play the song in another key everywhere from then on.
        withContext(NonCancellable) { moveIntoFile(place, text, written, selectors, semitones, asPlayed) }
    }

    /** What [save] writes once it knows what: every store moved with the file, or none of them. */
    private suspend fun moveIntoFile(place: SongPlace, text: String, written: String, selectors: List<String>, semitones: Int, asPlayed: SongAsPlayed) {
        val fileName = place.songFileName
        val places = placesTransposing(fileName, library = userPreferences.value?.transpositions.orEmpty(), setlists = setlists.value) + place
        val moved = if (semitones == 0) MovedTranspositions() else moveTranspositions(fileName, places, deletions = null, -semitones) ?: return
        val move = SongFileMove(
            place = place,
            file = songFiles.following(fileName),
            before = text,
            after = written,
            selectors = selectors,
            semitones = semitones,
            moved = moved,
            tempo = tempoOverrides.current()[place].takeIf { asPlayed.tempo != null },
            capo = capoOverrides.current()[place].takeIf { asPlayed.capo != null },
        )
        val result = songFiles.tryToReplaceSongText(fileName = fileName, expectedText = text, text = written) {
            holds.hold(writtenSongOf(fileName = fileName, text = written, selectors = selectors))
            holds.settle(moved.places, -semitones)
            if (move.tempo != null) tempoOverrides.reset(place)
            if (move.capo != null) capoOverrides.reset(place)
        }
        if (result.getOrDefault(false)) {
            println("Save to song: written")
            messageSink.sendMessage(Message.MovedToSongFile { undo(move) })
        } else {
            println("Save to song: not written")
            moveBack(fileName, moved, semitones)
            holds.settle(moved.places, 0)
            messageSink.saySongFileNotWritten(result)
        }
    }

    /**
     * Writes back the text a save replaced and every override it took back, the other places' transpositions included,
     * only over the text the save wrote: a file edited or synced since is never written over, and is said so instead.
     */
    private fun undo(move: SongFileMove) = messageSink.launchLibraryChange("undo saving how a song is played into its file") {
        saveMutex.withLock {
            songFiles.inTurn(move.file) { fileName ->
                if (fileName == null || (songFiles.songTexts.value[fileName] ?: songFiles.readSongText(fileName)) != move.after) {
                    println("Save to song: not undone, the file changed")
                    messageSink.sendMessage(Message.MoveToSongFileUndoGone)
                } else {
                    withContext(NonCancellable) { undoIntoFile(move.under(fileName)) }
                }
            }
        }
    }

    /** What [undo] writes once it holds the lock: every store moved back with the file, or none of them. */
    private suspend fun undoIntoFile(move: SongFileMove) {
        val fileName = move.place.songFileName
        val moved = moveBack(fileName, move.moved, move.semitones) ?: return
        val result = songFiles.tryToReplaceSongText(fileName = fileName, expectedText = move.after, text = move.before) {
            holds.hold(writtenSongOf(fileName = fileName, text = move.before, selectors = move.selectors))
            holds.settle(moved.places, move.semitones)
            // A tempo or capo set since the save is newer than the one it took back, and stays.
            move.tempo?.takeIf { tempoOverrides.current()[move.place] == null }?.let { tempoOverrides.set(move.place, it) }
            move.capo?.takeIf { capoOverrides.current()[move.place] == null }?.let { capoOverrides.set(move.place, it) }
        }
        if (result.getOrDefault(false)) {
            println("Save to song: undone")
        } else {
            println("Save to song: not undone")
            moveBack(fileName, moved, -move.semitones)
            holds.settle(moved.places, 0)
            if (result.isFailure) messageSink.saySongFileNotWritten(result) else messageSink.sendMessage(Message.MoveToSongFileUndoGone)
        }
    }

    /** [playingOverrides] as they are now, read from their sources rather than from the flow, which may be a turn behind. */
    internal fun snapshotNow() = PlayingOverridesSnapshot(
        transpositions = Transpositions(holds.over(storedTranspositions.value, holds.pins.value)),
        capos = capoOverrides.current(),
        tempos = tempoOverrides.current(),
        capoKeepsKey = userPreferences.value?.capoKeepsKey == true,
        writtenSongs = holds.writtenSongs.value,
    )

    /**
     * Moves the stored transposition of every place of [places] by [semitones], each store in one step of its own, each
     * held on screen where it was until [SaveHolds.settle], and answers the places moved: a setlist that is gone or no
     * longer holds the song had nothing to move. Null where a store failed, after moving back the ones moved, with
     * nothing held and the failure said.
     *
     * The setlists that wait to be restored go with them, [deletions] of them or, for null, every one that transposes
     * [fileName]: the file they come back to is the moved one.
     */
    private suspend fun moveTranspositions(fileName: String, places: Set<SongPlace>, deletions: Set<String>?, semitones: Int): MovedTranspositions? {
        val stored = storedTranspositions.value
        val shown = holds.over(stored, holds.pins.value)
        holds.pin(places.associateWith { wrapTransposition(shown[it] ?: 0) }, stored)
        val moved = mutableSetOf<SongPlace>()
        val since = Clock.System.now().toEpochMilliseconds()
        try {
            places.forEach { place -> if (writeTransposition(place, isArchiveChanged = true) { it + semitones }) moved += place }
        } catch (exception: Exception) {
            if (exception is CancellationException) throw exception
            println("Save to song: a transposition could not be moved: ${exception.message}")
            moved.forEach { place -> writeTransposition(place, isArchiveChanged = true) { it - semitones } }
            holds.drop(places)
            messageSink.sendMessage(Message.OperationFailed)
            return null
        }
        holds.drop(places - moved)
        val movedDeletions = updateDeletedSetlists(fileName, deletions) { entry ->
            if (deletions == null && wrapTransposition(entry.transposition) == 0) entry else entry.copy(transposition = wrapTransposition(entry.transposition + semitones))
        }
        return MovedTranspositions(moved, movedDeletions, since)
    }

    /** [moveTranspositions] of what one move [moved], a setlist deleted or restored since where it is by now. */
    private suspend fun moveBack(fileName: String, moved: MovedTranspositions, semitones: Int): MovedTranspositions? {
        val deletions = getRecentlyDeleted().first().entries.filterIsInstance<RecentlyDeleted.Setlist>()
        return moveTranspositions(fileName, moved.placesNow(fileName, deletions, setlists.value), moved.deletionsNow(deletions), semitones)
    }

    /**
     * Lets the tempos and capos set here go once the store says the same, see [PendingOverrides.start], and what a save
     * holds once the stores and the library have caught up with it, see [SaveHolds.start].
     */
    private fun startSettling(scope: CoroutineScope) {
        debounced.forEach { it.start() }
        holds.start(scope = scope, stored = storedTranspositions, songTexts = songFiles.songTexts, songsByFileName = songsByFileName)
    }

    init {
        startSettling(scope)
    }
}
