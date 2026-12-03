<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Match a loose picture or attachment to the song of its own folder before any by its bare name

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** desktop (folder pick, drop, or songs picked alone) and the
web's dropped folder; Android, iOS, and plain multi-file picks unchanged
**Files:**
`data/model/src/commonMain/kotlin/com/pandulapeter/campfire/data/model/importing/ImportedFile.kt`,
`data/model/src/commonMain/kotlin/com/pandulapeter/campfire/data/model/importing/SongFileReference.kt`,
`data/model/src/commonTest/kotlin/com/pandulapeter/campfire/data/model/importing/SongFileReferenceTest.kt` (new),
`data/model/CLAUDE.md`,
`domain/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/domain/implementation/importing/LooseSongFiles.kt`,
`domain/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/domain/implementation/importing/LooseSongFilesTest.kt` (new),
`domain/implementation/CLAUDE.md`,
`presentation/foundation/src/desktopMain/kotlin/com/pandulapeter/campfire/presentation/ui/platform/FilesBesideSong.kt`,
`presentation/foundation/src/wasmJsMain/kotlin/com/pandulapeter/campfire/presentation/ui/platform/FilePicker.wasmJs.kt`,
`presentation/foundation/src/desktopTest/kotlin/com/pandulapeter/campfire/presentation/ui/platform/ArchiveCopyTest.kt`,
`presentation/state/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/state/importing/ImportWork.kt`.
Read, not changed: `domain/implementation/.../importing/CLAUDE.md` (it says nothing of how loose files are matched),
`presentation/state/.../ui/state/importing/CLAUDE.md` (its "Loose files find their songs" line stays true).
Applies after plan 01 (same lane), which renamed `receiveCompanion` in `FilesBesideSong.kt` to `companionOf` and added
`ArchiveReceiver.receiveCompanion`.
**Challenged:** amended — `songFilePathKey` resolved `..` within the `src` alone, so its own test (`..\\B\\c.png`
from `/x/A`) failed and a web song naming `../A/cover.jpg` lost the file another song claims; it now resolves against
the folder. `atPath` now tries what `fileBeside` tries (the path, then the bare name, each also under `images/`), so a
song naming `images/cover.jpg` with the file beside it still finds its own when a sibling has one too; addresses never
match. The desktop parameter is renamed rather than shadowed; `folder` is never logged.

## Problem

`LooseFileNames.find` (`LooseSongFiles.kt`) matches a song's `src` by bare name across the whole batch:

```kotlin
suspend fun find(source: String, isContentSearched: Boolean): IndexedValue<ImportedFile>? {
    val named = songFileReferenceKey(source)?.let(byName::get).orEmpty()
    (named.singleOrNull() ?: named.singleOrNull { it.value.name == source })?.let { return it }
    if (!isContentSearched || !LibraryFiles.isLibraryFileName(source)) return null
    return candidates.firstOrNull { source in contentNamesOf(it) }
}
```

The common folder-per-song layout goes wrong on the desktop, whose intake brings the file beside each song
(`File.fileBeside` in `FilesBesideSong.kt`) but hands the domain only the file, never where it lay:

- **(a)** `Songs/A/a.cho` + `Songs/A/cover.jpg` and `Songs/B/b.cho` + `Songs/B/cover.jpg`, both songs naming
  `cover.jpg`: both covers are received as companions, two files answer to one name, and `cover.jpg` is no library
  (content) name, so **neither song gets its cover** and both are reported as skipped.
- **(b)** The same without `Songs/B/cover.jpg`: one `cover.jpg` answers, so **song B is imported showing song A's
  picture**.

Verified for the desktop by reading: the folder walk (`filesBelow`) leaves pictures and recordings unread by name, and
`withFilesBesideSongs` receives exactly the files `fileBeside` finds beside a song (or in its `images/`), so in (b) only
A's cover is in the batch and it is the single bare-name answer.

What an `ImportedFile` (`ImportedFile.kt`) carries about where it came from today: nothing. `name` is "a plain file name;
entries coming out of an archive have their path stripped"; there is no path or folder field (`origin` is the
preparation's `IncomingFile.origin`, the picked archive an entry came out of, not a folder). The desktop's
`readAsImportedFiles` knows each `File` but drops it; the web's dropped folder (`listenForDrops` in
`FilePicker.wasmJs.kt`) hands over `{ file, isInFolder }` with no path, and its companions are chosen by bare name
(`LibraryFiles.identityKey(imported.name) in named`), so the web has (a) and (b) too. Android and iOS hand over files
without folders.

An archive matches by path (`ArchiveImagePaths.resolve`, `data/source/local/implementation`): beside the song, then in
an `images/` folder at the root or beside the song, then the one entry of that file name anywhere, then the one of that
name in another case. Note: that last fallback means an **archive** shaped like (b) also gives song B song A's
picture; this plan leaves archives alone (another module and lane; say so in the lane report, not in code).

## Fix

Carry the folder a file lay in where the platform knows it, and let a song find its file by path first, where and in
the order the desktop's `fileBeside` looks (the path, then the bare name, each beside it and then in its `images/`
folder), falling back to the bare name across the batch only when exactly one file answers and no other song of the
batch finds that file by path. Content-named matching and the library's restoring stay
as they are. A file without a folder (Android, iOS, a plain pick on the web, anything from an archive) matches exactly
as today.

1. **`ImportedFile.kt`** (101 lines): add the last field `val folder: String? = null`, in `equals` and `hashCode`, and
   a KDoc paragraph: "[folder] is the folder the file lay in, `/`-separated, where the platform says (the desktop: its
   real parent folder; the web: a dropped folder's path within the drop), null elsewhere: a song finds the files of its
   own folder first (see `songFilePathKey`). Held only while the batch is prepared: never logged, never stored." Keep
   the `name` sentence. (Nothing logs an `ImportedFile` whole today; the generated `toString` would print the folder.)
2. **`SongFileReference.kt`** (20 lines): fix the KDoc of `songFileReferenceKey` ("a file that arrived beside a song,
   with no folder of its own" becomes "a loose file, by name alone") and add:
   ```kotlin
   /**
    * Where a file lies, as [songFileReferenceKey] compares names: [path] (a song's `src`, or a file's own name) resolved
    * against [folder], `\` read as `/` and `.` and `..` resolved (`../B/c.png` from `/x/A` is `/x/B/c.png`). Null for
    * an address, an absolute path, or one climbing above [folder]'s root. Only files already in the batch are compared
    * by it, so a path out of a song's folder reads nothing new.
    */
   fun songFilePathKey(folder: String, path: String): String? {
       if ("://" in path) return null
       val value = path.replace('\\', '/')
       if (value.startsWith('/') || value.getOrNull(1) == ':') return null
       if (value.substringAfterLast('/') in setOf("", ".", "..")) return null
       val segments = ArrayDeque(folder.replace('\\', '/').split('/').filter { it.isNotEmpty() && it != "." })
       value.split('/').forEach { segment ->
           when (segment) {
               "", "." -> Unit
               ".." -> segments.removeLastOrNull() ?: return null
               else -> segments.addLast(segment)
           }
       }
       return LibraryFiles.identityKey(segments.joinToString("/"))
   }
   ```
   (The second check refuses a `path` naming no file, such as `.`, `..`, or `a/`; the folder's own
   segments never hold `..`: the desktop's is a real path, the web's a `fullPath`. A leading `/` is dropped from the
   key alike for every file, so keys still compare among themselves.)
3. **`LooseSongFiles.kt`** (167 lines; ends near 210, well within 500; `of` stays under 60 lines):
   - `LooseFileNames` gains
     `private val byPath = candidates.groupBy { candidate -> candidate.value.folder?.let { songFilePathKey(it, candidate.value.name) } }`
     (the `null` key ignored) and
     ```kotlin
     /**
      * The file [source] means for a song in [folder], looked for where `FilesBesideSong.fileBeside` looks, in its order:
      * the path, then its bare name, each beside the song and then in its `images` folder. Null for an address.
      */
     fun atPath(folder: String?, source: String): IndexedValue<ImportedFile>? {
         if (folder == null || "://" in source) return null
         val path = source.replace('\\', '/')
         return listOf(path, path.substringAfterLast('/')).distinct()
             .flatMap { listOf(it, LibraryFiles.ARCHIVE_FILES_FOLDER + it) }
             .firstNotNullOfOrNull { candidate ->
                 val named = songFilePathKey(folder, candidate)?.let(byPath::get).orEmpty()
                 named.singleOrNull() ?: named.singleOrNull { it.value.name == candidate.substringAfterLast('/') }
             }
     }
     ```
   - `find` takes the asking song's place and folder and the files other songs found by path:
     ```kotlin
     suspend fun find(source: String, song: Int, folder: String?, claimed: Map<Int, Set<Int>>, isContentSearched: Boolean): IndexedValue<ImportedFile>? {
         atPath(folder, source)?.let { return it }
         // A file another song of the batch finds in its own folder is that song's, whatever it is called.
         val named = songFileReferenceKey(source)?.let(byName::get).orEmpty().filter { claimed[it.index]?.contains(song) ?: true }
         (named.singleOrNull() ?: named.singleOrNull { it.value.name == source })?.let { return it }
         if (!isContentSearched || !LibraryFiles.isLibraryFileName(source)) return null
         return candidates.firstOrNull { source in contentNamesOf(it) }
     }
     ```
   - In `of`, read each song's sources once, before the loop, then work out the claims, then match:
     ```kotlin
     val songSources = files.withIndex().mapNotNull { (index, file) ->
         if (!LibraryFiles.isSongFileName(file.name) || file.bytes.isEmpty() || file.isArchive) return@mapNotNull null
         val text = file.bytes.decodeLibraryText()
         Triple(index, ChordProImages.referencedSources(text), ChordProAttachments.referencedSources(text))
     }
     val claimed = mutableMapOf<Int, MutableSet<Int>>()
     songSources.forEach { (index, images, attachments) ->
         (images + attachments).forEach { source -> batch.atPath(files[index].folder, source)?.let { claimed.getOrPut(it.index, ::mutableSetOf) += index } }
     }
     ```
     and the existing loop runs over `songSources` instead of `files.forEachIndexed` (the song checks move into the
     `mapNotNull` above), `found` calling `batch.find(source, song = index, folder = files[index].folder, claimed =
     claimed, isContentSearched = source !in held)`. Everything after (`restoring`, `taken`) is unchanged.
   - Class KDoc: replace "Two files answering to one name are no answer." with "Where the platform says which folder each
     file lay in, a song first finds the file where the desktop looks beside it (its path, then its bare name, each
     also in an `images` folder); a file another song finds that way is never its by name alone, and two files
     answering to one name are no answer."
4. **Desktop, `FilesBesideSong.kt`**: every file `withFilesBesideSongs` returns carries its folder. Rename its
   parameter `read` to `arrived` (the KDoc's `[read]` too; its one caller, `readAsImportedFiles`, passes it by
   position), and start the body with
   ```kotlin
   val read = arrived.map { (file, imported) -> file to imported.copy(folder = file.folderPath()) }
   ```
   so the early `return` for no companions carries folders too; and `companionOf` ends `.copy(folder = file.folderPath())`, with
   ```kotlin
   /** The folder this file really lies in, as [ImportedFile.folder] says it, or null where it cannot be found. */
   private fun File.folderPath(): String? = realFile()?.parentFile?.path?.replace('\\', '/')
   ```
   The real path, since `fileBeside` looks beside a song's real file too (a song that is a link reads beside its
   target).
5. **Web, `FilePicker.wasmJs.kt`** (484 lines, plus plan 01's change; check with `wc -l` and keep it at most 500; if it
   would cross, move `toImportedFiles` and its companion logic into a new `DroppedFiles.wasmJs.kt` in the same package
   in this commit): in `listenForDrops`' `filesIn`, hand over the entry's path,
   `return [{ file: file, isInFolder: true, path: child.fullPath }];`, read with
   ```kotlin
   /** The folder of a dropped folder's file within the drop (`/Songs/A`), or null for a file dropped on its own. */
   private fun droppedFolderOf(item: JsAny): String? = js("item.path ? item.path.substring(0, item.path.lastIndexOf('/')) : null")
   ```
   beside `isDroppedInFolder`, and in `toImportedFiles`:
   `file.toImportedFile(...)?.let { file to if (isDrop) it.copy(folder = droppedFolderOf(item)) else it }`, the
   companion keeping it: `receiver.receiveCompanion(...) { … }.copy(folder = imported.folder)`.
6. **`ImportWork.kt`** (`presentation/state`), `receivedFile` rebuilds the file and would drop the folder:
   ```kotlin
   ImportedFile(name = file.name, bytes = ByteArray(0), staged = receive(), isCompanion = file.isCompanion)
   ```
   gets `, folder = file.folder` (wrap at 150 columns).
7. **Docs**: `domain/implementation/CLAUDE.md`, "A song finds its files": "(by name, or by content under any name)"
   becomes "(where the platform says which folder each file lay in, first where the desktop looks beside it, and never
   by name alone one another song finds there; then by name, or by content under any name)". `data/model/CLAUDE.md`, the
   Import paragraph, after the `isCompanion` sentence: "`ImportedFile.folder` is where a loose file lay (the desktop,
   the web's dropped folder), so a song finds its own folder's file first (`songFilePathKey`)."

## Tests

- **`LooseSongFilesTest.kt`** (new, `domain/implementation` commonTest, `runTest`): call `LooseSongFiles.of(files,
  songRepository = object : SongRepositoryStub() { override suspend fun loadSongsIfNeeded() = emptyList<Song>() },
  songContentRepository = SongContentRepositoryStub(), imageRepository = FakeImageRepository())` with songs as
  `ImportedFile("a.cho", "{title: A}\n{image: src=cover.jpg}\n".encodeToByteArray(), folder = "/x/Songs/A")` and pictures
  as `ImportedFile("cover.jpg", bytes, folder = …)` (distinct bytes per picture), and check
  `songs[index]?.images?.single()?.content` (an `IncomingContent.Bytes`):
  - `songs in folders of their own each find the cover beside them` (case a): A gets A's bytes, B gets B's, both files
    taken.
  - `a song never takes the cover another song finds beside it` (case b): A gets A's, B has no entry in `songs`.
  - `a song finds a cover in the images folder beside it` (`folder = "/x/Songs/A/images"`).
  - `songs of one folder share the cover beside them` (both songs and the one cover in `/x/Songs`).
  - `files without folders are still found by their bare name` (no `folder` anywhere: one cover, one song, found; two
    covers of one name, not found, as today).
  - `a song finds the file beside it by its bare name whatever path it names` (A in `/x/Songs/A` and B in
    `/x/Songs/B` both naming `images/cover.jpg`, each cover beside its song: each gets its own).
  - `a song finds another folder's file by a path climbing to it` (A in `/Songs/A` naming `cover.jpg` beside it, B in
    `/Songs/B` naming `../A/cover.jpg`: both get A's cover, as today).
  Run (a) and (b) once without the fix and see them fail (lane report only).
- **`SongFileReferenceTest.kt`** (new, `data/model` commonTest): `songFilePathKey("/x/A", "cover.jpg")` equals
  `songFilePathKey("/x/A/", "./COVER.jpg")`; `"..\\B\\c.png"` from `/x/A` equals `"c.png"` from `/x/B`; `"../../../c.png"`
  from `/x`, `"/etc/c.png"`, `"C:\\c.png"`, and `"https://a/c.png"` are null.
- **`ArchiveCopyTest.kt`**, add `the desktop intake says which folder each file lay in`: two folders `A` and `B` in a
  temp folder, each with a song naming `cover.png` and a `cover.png`; `listOf(a.absolutePath, b.absolutePath)
  .readAsImportedFiles(receiver = receiver)` gives the two songs and the two companions, each with `folder` equal to
  `realFile` of its own folder's path (`folder.toPath().toRealPath().toString().replace('\\', '/')`; the temp folder is
  behind a link on macOS). Await the receptions as the neighbouring test does.
- `LooseFilesImportTest` (`data/source/local/implementation` desktopTest) must pass unchanged: its files carry no
  folder.
