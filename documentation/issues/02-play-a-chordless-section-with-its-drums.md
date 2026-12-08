# Play a section where no chord sounds as its bars, with the drums and no chord, once the chart has a chord

**Kind:** bug (missing bars) · product decision  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProGridPlayback.kt` (`barsOf`),
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProGrids.kt` (`gridsOf`'s KDoc),
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/PlayableGrid.kt` (`bars`' KDoc),
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/CLAUDE.md` (the playback bullet ending
"a grid where nothing sounds plays nothing", and "A song's grids": "one where nothing sounds is not offered"),
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProGridPlaybackTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProGridsTest.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingLoop.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayer.kt` (KDoc of
`start`, the "no grid with a chord to play" breadcrumb),
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md` ("One path for every source"),
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingLoopTest.kt`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/ChordLane.kt` (`chordLaneOf`'s KDoc),
`presentation/feature-backing/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/ChordLaneTest.kt`,
`documentation/plans/backing-track.md` ("What plays", step 2's test list)

**Challenged:** amended — "with its drums alone" is true only of a style that has drums (the automatic style has
**Decided** (owner, 2026-12-08): (a) a section with no chord plays its bars once any chord sounds in the chart, on the Backing screen and in songs.
none, so a chordless section is then silent bars): the docs' wording says so, with a test; and the consequence for
step 9's per-grid play button is named for the owner. The fix itself traced sound through `gridsOf`'s three callers
(`backingLoopOf`, `BackingDraftText.gridOf`, `chordLaneOf`), which then all agree on the first grid.

**Shared:** `grid/CLAUDE.md` and `ChordProGridsTest.kt` are touched by other plans of this sweep (11, 12, 13): edit only
the sentences and tests named here. Lands after plan 01 where both run (both edit `backingLoopOf`).

**Decision (the owner's, awaiting):** what a section with bars but no chord plays.
- **(a, recommended)** Once a text has a grid in which a chord sounds, every grid with a bar plays its bars, a grid
  where no chord sounds playing its drums with no chord sounding: on the Backing screen and in a song (step 9) alike.
  A text where no chord sounds anywhere still plays nothing. `ChordProGrids.gridsOf` then offers a chordless grid to
  step 9 too, whose "grid's play button" must say what such a grid's own button does (recommended there: none, the
  grid playing only as a part of the song's chart); nothing of step 9 is built yet, so nothing changes here.
- (b) The same on the Backing screen's draft only (a flag to `backingLoopOf`), a song's chordless grid left out.
- (c) Leave it: a chordless section is skipped.

## Problem

`ChordProGridPlayback.barsOf` gives nothing for a grid where no chord sounds (`ChordProGridPlayback.kt`):

```kotlin
return if (heard.any { bar -> bar.chords.any { it.name != null } }) heard else emptyList()
```

and `ChordProGrids.gridsOf` drops a grid with no bars (`Builder.build`: `if (bars.isEmpty()) return null`), its KDoc
saying "Every grid environment of [song] in which a chord sounds". `backingLoopOf` plays exactly those grids
(`bars = grids.flatMap { it.bars }`). So:

- A drums-only Intro (`{start_of_grid: label="Intro"}` / `| . . . . | . . . . |` / `{end_of_grid}`), a drum break
  between two sections, or a section whose chords were all cleared in the bar sheet is not heard at all, and the chord
  lane (`chordLaneOf`, which keeps every grid with a written bar) shows it while the loop skips it: `litBarOf` never
  lights it.
- Typing the first chord into such a section adds its bars to the loop mid-play, which moves the place of every bar
  after it.
- A silent first grid is skipped for the loop's tempo and meter too: `val grid = grids.firstOrNull()` is then the
  second grid, whose `{tempo}` and `{time}` apply instead of the first section's.

Inside a grid where a chord sounds, a `.` or `N.C.` bar does play (its drums, no chord), so the rule is only per grid.

How the two filters relate: `chordLaneOf` keeps a grid with a **written** bar (`ChordProGridSections.sectionsOf(text).filter { it.bars.isNotEmpty() }`),
`gridsOf` a grid in which a chord **sounds**. A grid with no chord line at all (a strum row alone, or an empty
`{start_of_grid}`/`{end_of_grid}`) has neither, so it is hidden from the lane and not played either way; that one is
plan 03's (its "Move" counts it). Once this plan lands the two filters are the same set: a grid with a written bar
always has a heard bar (an empty bar and a `%` with nothing before it are silent bars, `silentBar`).

## Fix

For option (a):

1. **`ChordProGridPlayback.barsOf`** returns `heard` as it is: empty only where no bar is heard (no chord line). KDoc:
   "Empty where the run has no bar; a bar where no chord sounds has chords named null, which is silence." A silent
   bar's chords are `GridPlayedChord(null, …)` already, for every caller.
2. **`ChordProGrids.gridsOf`**: KDoc "Every grid environment of [song] holding a bar, in the order the song writes
   them" (the `build` code is unchanged: a grid with no bar is still none). `PlayableGrid.bars`' KDoc: "never empty: a
   grid with no bar is no playable grid; one where no chord sounds is its bars, silent."
3. **`backingLoopOf`**: after `val grids = ChordProGrids.gridsOf(song)`, return null where no chord sounds anywhere:

   ```kotlin
   if (grids.none { grid -> grid.bars.any { bar -> bar.chords.any { it.name != null } } }) return null
   ```

   Its KDoc: "or null where no chord sounds in any of its grids. Every grid with a bar is played, one where no chord
   sounds with its drums alone, …". The first grid, silent or not, gives the tempo and meter (no code change: it is now
   `grids.first()`).
4. **`BackingPlayer`**: `start`'s KDoc "Nothing plays where the text has no grid with a chord" becomes "where no chord
   sounds in the text"; the breadcrumb `"Backing stopped: no grid with a chord to play"` becomes
   `"Backing stopped: no chord to play"`.
5. **`chordLaneOf`**'s KDoc: "A grid where nothing sounds, which no backing plays, is still a section of the lane" becomes
   "A grid where no chord sounds is a section of the lane like any other, played with its drums and lit as it plays."
6. **Under a style with no drum track** (the automatic style above all: a guitar alone) a chordless section is its
   bars in silence, the loop keeping its length and its place; "with its drums" in every sentence below reads "with
   the style's drums, where it has any".
7. **The bass and the pad need nothing**: a silent bar's sounds carry `chord = null`, which `BackingInstrumentNotes.notesOf`
   turns into no note for every voice but the drums; `chordBefore` skips a bar naming no chord, so the bass after a
   drum break counts the chord before the break as the one before (it plays its own role on a Verse opening on that
   same chord, the root on another).
8. **Docs** (the sentence "only a grid in which a chord sounds plays" in every form it is written):
   - `grid/CLAUDE.md`, the playback bullet: "…`N.C.` and anything before the first chord is silence, and a grid where
     nothing sounds plays nothing." becomes "…is silence; a grid where no chord sounds plays its bars, silent (whoever
     plays them decides whether a text with no chord at all plays anything)." "A song's grids": "one where nothing sounds
     is not offered" becomes "one with no bar (a strum row alone, an empty one) is not offered".
   - `ui/backing/CLAUDE.md`, "One path for every source": after "every grid, one after another in the text's order",
     add "(one where no chord sounds with the style's drums alone, in silence where it has none; nothing where no chord
     sounds anywhere)".
   - `backing-track.md`, "What plays", the "Loops" bullet: add "A section where no chord sounds (a drum intro, a break)
     plays its bars with the drums alone, once a chord sounds anywhere in the chart." Step 2's test list: "a grid with no
     chords (nothing to play)" becomes "a grid with no chords (silent bars)".

For option (b): steps 1, 2, 5, and 7 as above but `backingLoopOf` takes `playsSilentSections: Boolean` (true from
the Backing screen's draft, false for a song) and filters `grids` by "a chord sounds" when it is false.

## Tests

- `ChordProGridPlaybackTest`, "a grid with no chords plays nothing": `play("| . . . . | % | |")` is three bars whose
  chords are all named null; `play("|S d u d u |")` and `barsOf(emptyList())` stay empty. Rename to "a grid with no
  chords plays silent bars and a strum row alone none".
- `ChordProGridsTest`, "a grid where nothing sounds is not offered": becomes "a grid where nothing sounds is offered as
  silent bars" (environments `[0, 1]`, the first grid's bars all silent); `grids("[C]Words only")` stays empty; add a
  strum-only grid, not offered.
- `BackingLoopTest`:
  - a silent Intro grid (`{tempo: 80}` before it, `{tempo: 140}` before the Verse) then a Verse of `| C . . . |`: the
    loop is both grids' bars long, plays at 80, and the drum track has hits in the Intro's bars while the bass has none
    there;
  - a text whose only grid is silent plays nothing (null);
  - a drum break between two sections: its bars carry drum hits and no bass or pad hit;
  - the same text naming no style (the automatic one): the loop is as long, and no hit falls in the break's bars.
- `ChordLaneTest`, "a grid where nothing sounds is still a lane with nothing lit": `chordLaneOf` now hears the silent
  grid's bars, so `lane.litBarOf(0)` is 0, not null (nothing is lit on screen anyway, since no loop plays such a text
  and `BackingChordLaneHost` lights only `beat?.accompanimentBar?.takeIf { loop != null }`): rename it "a grid where
  nothing sounds is still a lane" and assert 0. Add: a silent Intro of two bars before a Verse lights the Intro's bars
  on loop bars 0 and 1 and the Verse's first bar on loop bar 2.
