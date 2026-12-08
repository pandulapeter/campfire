# Write the review's design notes for the steps still to build into the backing tracks plan

**Kind:** docs  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `documentation/plans/backing-track.md`, `documentation/ROADMAP.md`
**Challenged:** not challenged: it changes no code, and every note below is a reviewer's finding verified against the code
**Decided** (owner, 2026-12-08): note 14, step 10 builds both a groove per section and tempo and meter per section before the release, with the engine work it needs (a tempo and meter map in the engine, and the playhead, click, and count-in over it) named in the step and in the estimate; note 15, no question on the main Backing screen (the `*` marks an unsaved groove and the draft is kept), a question only under Edit backing on a song, as the editor asks.

Docs only. Each note goes where the plan already speaks of its subject (step 8 unless said otherwise), in the plan's own
voice, as a requirement of the step, not as a report of this review. Read the whole plan first; where the plan already
says a note, leave it. Plans 01, 02, 11, 21, and 31 each add a sentence of their own to the same file: do not write
theirs. A `**Decided**` line under this header overrides the note it names.

## Problem

The 73rd review found the remaining steps of `documentation/plans/backing-track.md` undefined or at odds with the code
in the places below. Left as they are, each is met again while the step is built, when it costs more.

## Fix

Add, each as one or two sentences in the step that builds it:

1. **Where a groove came from (step 8, saving grooves).** The draft is only ChordPro text, so the `*` mark and "Save
   over the library groove it came from" need the origin kept beside the draft: a library groove's file name or a
   built-in's id, cleared by Save as new and by picking another. An origin that sync deleted or renamed turns Save into
   Save as new. A sync conflict copy (`folk (2).groove`) and a numbered import (`folk_2.groove`) hold the same `name=`,
   so the picker tells equal names apart by their file names, and Save as new on a taken name (compared as
   `LibraryFiles.isSameLibraryName` does) offers Replace or another name.
2. **A song's copy and its groove (step 8, Edit backing).** A song holds a copy, as decided; editing a library groove
   changes no song. The picker and Edit backing show a song's style that differs from the library groove of its name as
   the song's own, so picking the library's again is the explicit update. A song naming a style it does not define, and
   that is neither a built-in nor in the library, plays the automatic style, as today.
3. **Typing in Text mode (step 8, the Visual / Text toggle).** A run of typing is one step of the draft's history (50
   steps, one text each), and the field's own undo is off so Ctrl / Cmd + Z has one owner; a typed text reaches the
   player once the typing rests (about 300 to 500 ms), not on every key, so a half-typed directive never rearranges the
   loop; the draft is kept in a file of its own as the editor's is (`EditorDraftLocalSource`), not inside the
   preferences document, which a debounced write rewrites whole and which a whole song's text would join under Edit
   backing.
4. **Problems shown in Text mode (step 8).** The readers report no positions today: `ChordProBacking` reads totally,
   `GridSectionPasses.passesOf` answers null alike for a volta, an inner repeat, an unclosed `|:`, a `:|` with no `|:`,
   and a count followed by text, and `GridWrittenBar` and `GridWrittenLine` carry no text ranges. The step builds a
   problem reader in `:libs:chordpro` (each problem its kind and its character range), run off the main thread per text
   version and drawn as an overlay, as `AbcProblems` is, not inside the per-line highlighter, since a problem can span
   lines (a repeat left open, a pattern against its meter). A volta or an inner repeat, which the section sheet only
   cannot write, is no error.
5. **Where a section is added in a song (step 8, Edit backing and Chart from chords).**
   `ChordProGridSections.withSectionAdded` inserts only directly after a grid's `{end_of_grid}`, so in a song whose last
   grid stands inside `{start_of_chorus}`…`{end_of_chorus}` a new section lands inside the chorus, and nothing inserts
   before a section. The step builds both: a section added after a grid goes after the end of every environment
   enclosing it, and a chart is inserted at a given line (Chart from chords' chart, above the song's first section),
   each tested on a grid inside a chorus.
6. **One home for the shared controls (step 8).** The text field and its highlighting leave
   `:presentation:feature-editor` for a shared module, and the roadmap's interactive editor reuses the chart's controls
   (`ChordLane`, the section and bar sheets), which today sit in `:presentation:feature-backing`. Name the one module
   both move to, so neither moves twice; say the same in the ROADMAP's interactive editor entry.
7. **The Features switch (Switches and the rest).** With Backing switched off, sync, export, import, and Delete library
   keep carrying the grooves, and the import review keeps its groove rows: the switch only hides.
8. **Read only mode (Switches and the rest).** It hides Save, Save as new, and Save as song on the Backing screen, as it
   hides every way to change the library; the draft's edits stay.
9. **Measured before step 9.** Rearranging a whole song's chart on every edit, and rendering it at the start, are
   measured on the Galaxy S9 and in a wasm tab before step 9 makes them reachable from every song (plan 04 of this
   review measures the desktop); the style names of the library's songs in the picker come from the scan's own parse,
   checked on the 3,000-song benchmark.
10. **Tests named in step 8's list**: a groove's origin and its `*` across a restart; a conflict copy in the picker;
    Save as new on a taken name; typing in Text mode as one undo step.
11. **Estimate.** The two parts and their previews are built; add the Visual / Text toggle (the shared field, the
    problem reader, the typing history) and step 10's engine work as lines of their own.
12. **Open for step 9, recorded as a question, not answered**: Chart from chords writes grids above the song's first
    section, which the song view then draws, adding pages against the rule that a song reads in the fewest pages; the
    step decides whether a chart is drawn as written or can be folded while reading.
13. **The ROADMAP's backing entry**: add that custom grooves are saved in the library and synced, songs holding a copy.

Two more, each only as the owner decides (README, Decisions 4 and 5), written from the `**Decided**` line:

14. **Step 10's scope**: a groove per section alone (the arranger's work), or tempo and meter per section too, which is
    engine work the plan does not name (`Accompaniment` and the sequencer loop bars of one signature and tempo; the lit
    step, the click, and the count-in assume one of each).
15. **Leaving the Backing screen with a groove unsaved**: the plan says both "no confirmation" (the screen's rule) and
    "asks Save, Discard, or Cancel"; state the decided one once and delete the other.

## Tests

None: no code changes. `python3 .github/scripts/check_doc_names.py` and `check_sizes.py` over the two files.
