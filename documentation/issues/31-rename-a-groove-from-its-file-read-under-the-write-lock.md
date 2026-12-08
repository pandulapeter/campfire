# Rename a groove from its file as read under the write lock, as a setlist's change is

**Kind:** bug (race with sync)  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`data/repository/api/src/commonMain/kotlin/com/pandulapeter/campfire/data/repository/api/GrooveRepository.kt`,
`data/repository/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/repository/implementation/GrooveRepositoryImpl.kt`,
`data/repository/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/repository/implementation/GrooveRepositoryImplTest.kt`,
`domain/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/domain/implementation/grooves/RenameGrooveUseCaseImpl.kt`,
`domain/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/domain/implementation/FakeGrooveRepository.kt`,
`domain/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/domain/implementation/RepositoryStubs.kt`,
`domain/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/domain/implementation/grooves/GrooveUseCasesTest.kt`,
`data/sync/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/sync/implementation/RecordingGrooveRepository.kt`,
`documentation/plans/backing-track.md` (one requirement sentence, step 8)
**Challenged:** amended — the sentence for step 8 no longer decides the refused Save's dialog (that is the screen's,
with the owner); the lambda's contract under the lock is spelled out; same lane as plan 30, before it.

Same lane as plans 30 and 34, in the order 31, 30, 34: all three change `GrooveRepository`'s API or its fakes
(`FakeGrooveRepository`, `RepositoryStubs`, `RecordingGrooveRepository`, `GrooveRepositoryImplTest`'s fake local source).

## Problem

`RenameGrooveUseCaseImpl.invoke` reads the file with no lock, builds the renamed text from it, and only then takes the
repository's write lock:

```kotlin
override suspend operator fun invoke(fileName: String, name: String): Groove? {
    val groove = grooveRepository.loadGroove(fileName) ?: return null
    val style = ChordProBacking.stylesIn(groove.text).firstOrNull() ?: return null
    if (name.isBlank()) return groove
    return grooveRepository.renameGroove(fileName, ChordProBacking.withStyleRenamed(groove.text, style.name, name))
}
```

`GrooveRepositoryImpl.renameGroove(fileName, text)` then writes that text under `writing {}` (its `writeMutex`, then
`LibraryFileLock`) to the new name and deletes the old one (`GrooveLocalSourceImpl.renameGroove` →
`fileStorage.moveFile`). The sync engine writes a downloaded file under `LibraryFileLock` (`SyncEngine`'s KDoc; "Every
local change happens under `LibraryFileLock`, which the repositories hold from their check to their write",
`run/CLAUDE.md`). A download landing between the use case's read and the repository's write (another device edited the
groove's tracks) is overwritten by the text from before it under the new name, and the old name, which held the
download, is deleted; the next run uploads the stale text and deletes the edited one remotely. Nothing reports it.

The model to follow is the setlist's: `SetlistRepositoryImpl.updateSetlist` and `renameSetlist` read the file inside
`writing {}`:

```kotlin
override suspend fun updateSetlist(fileName: String, transform: (Setlist) -> Setlist) = writing {
    latest(fileName)?.let(transform)?.let { write(it) }
}
```

(A song's rename, `RenameSongFileUseCaseImpl` → `SongRepository.copySongToItsName`, likewise reads and copies under the
repository's lock.)

## Fix

1. `GrooveRepository.renameGroove` takes the change rather than its result:
   `suspend fun renameGroove(fileName: String, rename: (text: String) -> String?): Groove?` — "Reads the groove stored
   under [fileName] under the write lock, writes what [rename] makes of its text, and moves the file to the name its
   style's new name gives. Null where there is no such file or [rename] gives null, and nothing is written." A lambda
   keeps `ChordProBacking` out of the repository, as `updateSetlist`'s `transform` keeps setlist editing out.
2. `GrooveRepositoryImpl.renameGroove`, all inside `writing {}`:
   ```kotlin
   override suspend fun renameGroove(fileName: String, rename: (text: String) -> String?) = writing {
       val groove = grooveLocalSource.loadGroove(fileName)
       if (groove == null) {
           dropFromCache(fileName)
           null
       } else {
           rename(groove.text)?.let { text ->
               grooveLocalSource.renameGroove(fileName, text).also { renamed -> written(renamed, replacing = fileName) }
           }
       }
   }
   ```
   (`loadGroove` may throw `LibraryStorageException` for an oversized or unreadable file: let it propagate, as today.)
   `rename` is **not** `suspend`, on purpose: it runs holding `writeMutex` and `LibraryFileLock` (neither reentrant)
   inside `NonCancellable`, so it must not be able to call the repository or anything else that takes them, and it
   should only compute. Say so in the KDoc. One that throws leaves the file and the cache as they were (`withLock`
   releases both). The rename still reaches sync as a deletion and a new file, as before; nothing here changes that.
3. `RenameGrooveUseCaseImpl`:
   ```kotlin
   override suspend operator fun invoke(fileName: String, name: String): Groove? {
       if (name.isBlank()) return grooveRepository.loadGroove(fileName)?.takeIf { ChordProBacking.stylesIn(it.text).isNotEmpty() }
       return grooveRepository.renameGroove(fileName) { text ->
           ChordProBacking.stylesIn(text).firstOrNull()?.let { style -> ChordProBacking.withStyleRenamed(text, style.name, name) }
       }
   }
   ```
   The blank-name branch writes nothing, so its read outside the lock is harmless; it keeps the `RenameGrooveUseCase`
   contract (null where there is no such groove or it holds no style; a blank name changes nothing).
4. Fakes follow the new signature: `FakeGrooveRepository.renameGroove` applies `rename` to its stored text;
   `RepositoryStubs` and `RecordingGrooveRepository` keep throwing.
5. **Requirement for the Backing screen's planned Save over a library groove**, added to step 8 of
   `documentation/plans/backing-track.md` after "**Save** writes it over the library groove it came from": see the
   sentence below. The data layer for it is not built here (no screen calls `saveGroove(fileName, text)` yet); only the
   requirement is written down, so the screen is not built last-writer-wins.

   > Save over a library groove passes the text the screen opened it with, and the repository writes only where the
   > file still holds it, checked and written under the write lock, as the song editor's every write passes
   > `expectedText` to `SaveSongContentUseCase`; where the file changed meanwhile it asks first, as Edit backing's Save
   > does, and never writes over a sync download silently.

   What the question offers is decided when the screen is built, not here.

## Tests

- `GrooveRepositoryImplTest`: a rename whose fake local source has the file changed "by sync" before the repository
  reads it (write `Folk` with a kick track, then, through the storage directly, `Folk` with a bass track added, then
  rename to `Waltz`): `waltz.groove` holds the bass track. With the old two-step use case the same sequence (the use
  case's read before the storage change) wrote the kick-only text; pin it at the repository by having `rename` record
  the text it was given and asserting it is the changed one. Update `a groove saved renamed and deleted is listed as its
  file is` and `a rename of a groove that is gone writes nothing` to the lambda.
- `GrooveUseCasesTest`: the existing rename tests pass unchanged in meaning; add: a rename of a file holding no style
  writes nothing and answers null (already `a rename of a groove that is gone or holds no style writes nothing`; keep it
  green), and a blank name answers the groove unchanged and writes nothing.
