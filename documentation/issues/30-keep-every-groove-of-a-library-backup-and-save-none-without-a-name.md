# Keep every groove of a library backup, the ones with no style name included, and save none without a name

**Kind:** bug (data loss on restore)  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`data/source/local/api/src/commonMain/kotlin/com/pandulapeter/campfire/data/source/local/api/GrooveLocalSource.kt`,
`data/source/local/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/source/local/implementation/source/GrooveLocalSourceImpl.kt`,
`data/source/local/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/source/local/implementation/source/GrooveLocalSourceImplTest.kt`,
`data/repository/api/src/commonMain/kotlin/com/pandulapeter/campfire/data/repository/api/GrooveRepository.kt`,
`data/repository/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/repository/implementation/GrooveRepositoryImpl.kt`,
`data/repository/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/repository/implementation/GrooveRepositoryImplTest.kt` (its fake local source),
`data/sync/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/sync/implementation/RecordingGrooveRepository.kt`,
`domain/api/src/commonMain/kotlin/com/pandulapeter/campfire/domain/api/grooves/SaveGrooveUseCase.kt`,
`domain/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/domain/implementation/grooves/SaveGrooveUseCaseImpl.kt`,
`domain/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/domain/implementation/importing/GroovePlanner.kt`,
`domain/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/domain/implementation/importing/PrepareImportUseCaseImpl.kt`,
`domain/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/domain/implementation/importing/CLAUDE.md`,
`domain/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/domain/implementation/FakeGrooveRepository.kt`,
`domain/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/domain/implementation/RepositoryStubs.kt`,
`domain/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/domain/implementation/importing/ImportGroovesTest.kt`,
`domain/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/domain/implementation/grooves/GrooveUseCasesTest.kt`,
`data/source/local/implementation/src/desktopTest/kotlin/com/pandulapeter/campfire/data/source/local/implementation/source/LooseFilesImportTest.kt` (or a new `GrooveBackupRoundTripTest.kt` beside it), and `ImportApp.kt` there (a helper writing a file under its private `root`'s `library/`)

**Challenged:** amended — the blank name is refused only for a new groove (Save over a library groove that holds a
nameless style must keep working, or its draft is stranded); "byte for byte" corrected to the decoded text; the size
cap and the names two nameless grooves come back under are stated; lane order with plans 31 and 34 added.

Same lane as plans 31 and 34, in the order 31, 30, 34 (all change `GrooveRepository`'s API or its fakes). Plan 34's
planner test calls `GroovePlanner.plan` with the signature this plan leaves.

## Problem

The library lists a groove the import of its own backup then drops. Export, then restore on a new device (or after
Delete library), and the restored library lacks it, with only a "skipped" line in the import report.

What the library holds and lists (`GrooveLocalSourceImpl.kt`):

```kotlin
override suspend fun createGroove(text: String): Groove =
    saveGroove(fileStorage.uniqueName(StorageDirectory.GROOVES, grooveFileName(styleNameIn(text).orEmpty())), text)
…
/** A file holding no style (written by hand, or by a later version) is still listed, by its file's base name. */
private fun grooveOf(fileName: String, text: String, size: Long) = Groove(
    fileName = fileName,
    name = styleNameIn(text) ?: fileName.withoutExtension(),
    …
/** The name of the first style [text] holds, or null where it holds none or one without a name. */
private fun styleNameIn(text: String) = ChordProBacking.stylesIn(text).firstOrNull()?.name?.takeIf { it.isNotBlank() }
```

So a style with a blank name is written (as `untitled.groove`, `LibraryFiles.normalizedName`'s fallback) and listed,
and a file holding no style at all (by hand, or a later version's format) is listed by its base name
(`GrooveLocalSourceImplTest`: `only groove files are listed and one holding no style is listed by its file name`).
`SaveGrooveUseCaseImpl` refuses neither: it writes `ChordProBacking.linesOf(style)` whatever `style.name` is.
`ExportLibraryUseCaseImpl` writes every file of `loadGrooveFileSizes()` into `grooves/`.

What the import makes of them (`GrooveLocalSourceImpl.parseGroove`):

```kotlin
override suspend fun parseGroove(text: String): Groove? = withContext(Dispatchers.Default) {
    styleNameIn(text)?.let { name -> Groove(fileName = grooveFileName(name), name = name, text = text, size = 0) }
}
```

null for both kinds, and `GroovePlanner.plan` then skips the file:

```kotlin
val groove = parse(file.bytes.decodeLibraryText()) ?: return@mapNotNull null.also { onSkipped(file.name) }
```

(`ImportGroovesTest`: `a file holding no style is skipped`; `importing/CLAUDE.md`: "A file holding no style is skipped.")

A second fault hides behind the first once such files are kept: the planner tells grooves apart by their styles alone,

```kotlin
private fun stylesOf(groove: Groove) = ChordProBacking.stylesIn(groove.text).map { it.normalized() }
```

and every file holding no style has `emptyList()`, so two different such files (or one and a library groove holding
none) would be planned `IDENTICAL` and the second never written.

Setlists for comparison: `SetlistLocalSourceImpl.parseSetlist` also drops a document with a blank title, but nothing in
the app writes one (`SetlistDetailsDialog`'s `isValid = setlistTitle.text.isNotBlank()`), so a blank one is hand-made.
Grooves have no such gate yet: the Backing screen's Save as new (a name sheet, `documentation/plans/backing-track.md`
step 8) is still to be built on `SaveGrooveUseCase`.

The importer can tell where a `.groove` came from: `PrepareImportUseCaseImpl.plan`'s `sort(file, origin)` has `origin
== null` for a file picked, dropped, or shared by itself and the picked archive's index for an archive's entry
(`IncomingFile.origin`); `ImportedFile.name` is the bare file name (paths are stripped). It keeps only the
`ImportedFile` for grooves today (`GROOVE_EXTENSION -> grooveFiles += file`).

## Fix

1. **Import keeps a styleless or nameless groove by its file's name** (the rule: the app never drops what it cannot
   fully read, and the library already lists it). `GrooveLocalSource.parseGroove` (and `GrooveRepository.parseGroove`)
   take the entry's file name too: `parseGroove(fileName: String, text: String): Groove?`. Where `styleNameIn(text)` is
   null, the groove is named by the base name, as `grooveOf` names it:
   `Groove(fileName = grooveFileName(base), name = base, text = text, size = 0)` with
   `base = fileName.withoutExtension()`; the text is kept as decoded (`decodeLibraryText`, as every imported text is:
   a file the app wrote is UTF-8 and comes back byte for byte, one in another encoding comes back as UTF-8).
   `grooveFileName` is idempotent over the names the app writes, so `untitled.groove` and a numbered
   `untitled_2.groove` come back under their own names, each named by its base name as the library listed it; a file
   named by hand (`My Notes.groove`) comes back under its normalized name, as any import's file does. Nothing new is
   let in by size: a `.groove` entry over `ImportLimits.MAX_TEXT_FILE_SIZE` is already reported as oversized before
   the planner (`ImportLimits.maxSizeOf`), so no groove is kept that `loadGrooves` would then leave out.
2. **What each origin keeps** (the planner gets the origin: keep `IncomingFile` in `grooveFiles` and pass
   `isFromArchive = incoming.origin != null` per file, or a `List<IncomingFile>`):
   - **From an archive** (a library backup's `grooves/`, or any zip holding a `.groove`): always kept, styled or not,
     named by its style or else by its file name, as above.
   - **Picked, dropped, or shared alone, holding no style at all** (`ChordProBacking.stylesIn(text).isEmpty()`): skipped
     as now, reported in `skippedFileNames`. Nothing of the user's library is lost (the file stays where it was), and a
     `.groove` of another program picked by mistake does not become an unplayable groove. One holding a style with a
     blank name is kept by its file name like an archive's.
   - Option rejected: keep every `.groove` whatever its origin. Simpler (no origin), but a stray file picked by hand
     becomes a groove nobody can play or tell apart. Choose it only if the owner prefers one rule.
   So `parseGroove` returns null only where it is told the file came alone and holds no style; simplest is to keep
   `parseGroove` total (never null, the file-name fallback) and let `GroovePlanner` skip
   `!isFromArchive && stylesIn(text).isEmpty()` before calling it.
3. **Identity of a styleless groove**: in `GroovePlanner`, compare grooves whose `stylesOf` is empty by their text
   (after `decodeLibraryText`, which the library's text also went through) rather than by the empty style list, for
   both the library match and the batch match (one key serves both: `stylesOf(groove).ifEmpty { groove.text }`). A
   style with a blank name is a style, compared as any other. Name collisions need nothing new: a styleless
   `folk.groove` beside the library's `Folk` raises the one Replace question a name always raised, and two of a batch
   wanting one name are numbered at the write. Keep everything else of the planner as it stands (the fixer's numbering
   of same-named batch grooves included).
4. **No new groove is saved without a name**: `SaveGrooveUseCaseImpl` refuses a blank `style.name` **where `fileName`
   is null** with `require(style.name.isNotBlank())` (a programming error: the Backing screen's name sheet must not
   offer Save with a blank name, as `SetlistDetailsDialog` does not). Document it on `SaveGrooveUseCase` ("a new
   groove's [style] must have a name"). **Not where `fileName` is given**: the library can hold a groove whose style
   has no name (written by hand, synced from elsewhere, or restored by this plan), listed by its file's name; the
   Backing screen's Save over it hands the use case that nameless style, and refusing it there would strand the draft
   with no way to save. Writing it over its own file loses nothing, since the file names it. Rejected alternative: name
   it after a fallback ("Groove") in the use case, which would hide a screen bug behind a file nobody named.
5. Update `importing/CLAUDE.md`'s Grooves bullet: "A file holding no style is kept by its file name where it came from
   an archive, skipped where it was picked alone; one holding a style without a name is kept by its file name. Two
   styleless grooves are the same where their texts are."

Fakes: `FakeGrooveRepository.parseGroove`, `RepositoryStubs.parseGroove`, `RecordingGrooveRepository.parseGroove`, and
`GrooveRepositoryImplTest`'s fake local source follow the new signature.

## Tests

- `GrooveLocalSourceImplTest`: replace the `assertNull(localSource.parseGroove("{title: A song}\n[G]Words"))` half of
  `an incoming groove is named by its style and a text with no style is none` with: a text holding no style parses to a
  groove named by the file's base name, its text unchanged; a style with `name=""` parses the same way.
- `ImportGroovesTest`: `a file holding no style is skipped` becomes two tests: a loose `notes.groove` holding no style
  is skipped; the same file from an archive (origin set) is new, named `notes.groove`, and written with its text. Add:
  two different styleless grooves of one archive are both written; a styleless groove identical to the library's is
  `IDENTICAL`.
- `GrooveUseCasesTest`: saving a new groove (`fileName = null`) whose style has a blank name throws and writes
  nothing; saving a blank-named style over an existing file writes it.
- **Round trip** (desktop, over the real graph, `ImportApp`; beside `LooseFilesImportTest`): a library holding
  `folk.groove` (a named style), `untitled.groove` (a style with `name=""`), and `later.groove` (text holding no style,
  such as `{x_campfire_rhythm: …}`) written straight into `library/grooves/` (through a new `ImportApp.writeLibraryFile(path, text)`, since `root` is private), exported with `app.exportLibrary()`,
  imported into a fresh `ImportApp`: `app.library()` is equal, file for file. Seen failing before the fix (two grooves
  missing).
