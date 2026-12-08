# Move a section past the grids the chord lane hides, so Move up and Move down always move it on the lane

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:**
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/ChordLane.kt`,
`presentation/feature-backing/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/ChordLaneTest.kt`
**Challenged:** sound

Independent of plans 01 and 02; touches no `:libs:chordpro` file, so it does not meet plan 10 (`ChordProGridSections`'
one walk). Small enough to have been a review fix; planned because it was found while planning.

## Problem

The chord lane shows only the grids with a written bar (`ChordLane.kt`, `chordLaneOf`):

```kotlin
val sections = ChordProGridSections.sectionsOf(text).filter { it.bars.isNotEmpty() }.takeIf { it.isNotEmpty() } ?: return null
```

but a move counts its offset over **every** grid of the text (`ChordLane.withSectionMoved` hands the lane's offset on
unchanged):

```kotlin
fun withSectionMoved(text: String, section: Int, offset: Int) =
    sections.getOrNull(section)?.let { ChordProGridSections.withSectionMoved(text, it.environment, offset) } ?: text
```

`ChordProGridSections.withSectionMoved(text, environment, offset)` swaps with the next `offset` grids in the text,
hidden ones included. With an Intro, a strum-only grid (`{start_of_grid}` / `|S d u d u |` / `{end_of_grid}`, no chord
line, so no written bar), and a Verse, "Move down" on the Intro swaps it with the hidden grid: the lane still reads
Intro, Verse, and the move looks like nothing happened (it did write the text, and adds an undo step). Dragging a
section (`BackingChordLaneHost`'s `onSectionMoved`) goes through the same function.

The draft holds such a grid only from a typed text today (the Visual and Text toggle, planned in
`documentation/plans/backing-track.md` step 8, and Edit backing on a song's file) or a stored draft, so it is latent
until those land; plan 02 does not change it (a grid with no chord line has no heard bar either).

## Fix

Translate the lane's offset into the grids' own: move to where the target section of the lane stands.

```kotlin
/**
 * The text with the section at [section] moved [offset] places on the lane, the ones it passes each one place back. A
 * grid the lane does not show (a strum row alone) is passed over with them, so a move always lands on the lane's place.
 */
fun withSectionMoved(text: String, section: Int, offset: Int): String {
    val from = sections.getOrNull(section) ?: return text
    val to = sections.getOrNull(section + offset) ?: return text
    return ChordProGridSections.withSectionMoved(text, from.environment, to.environment - from.environment)
}
```

`ChordProGridSections.withSectionMoved` moves a grid to the place `environment + offset` and the grids it passes one
place back each, so the moved section lands right after (down) or right before (up) the target section, every hidden
grid it passes moving back with the shown ones. `canMoveUp`/`canMoveDown` (`SectionSheetHost`) already go by the lane's
indexes and the sheet follows `index + offset`, both unchanged.

## Tests

In `ChordLaneTest`, over a text of an Intro (`| A |`), a strum-only grid, and a Verse (`| D |`):

- `lane.withSectionMoved(text, 0, 1)` gives a text whose lane reads Verse, Intro;
- `lane.withSectionMoved(text, 1, -1)` gives the same;
- the strum-only grid is still in the text, once.
