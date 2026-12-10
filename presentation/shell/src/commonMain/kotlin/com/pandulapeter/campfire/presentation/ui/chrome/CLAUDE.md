<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/chrome

The navigation chrome (bar, rail, transitions, and the Tools item).

## Chrome

- Kind (`navigationChromeKind`): bar under 600dp, rail above, expanded `WideNavigationRail` where three Songs columns
  still fit beside it, the fast scroller counted (from `minSongColumnWidth`).
- **Transitions** (`NavigationTransitions.kt`, every platform): tabs fade through in place, no slide; cards
  (`SongDetails`, `SongEditor`, and the export screen's hand-rolled slide) enter and leave at the end edge (the left in
  RTL) whatever the predictive gesture's edge, the screen beneath moving 12% under a scrim (theme `scrim` at 32%,
  a `veilOut` / `unveilIn` of the transition itself, the only kind Google's NavDisplay moves with the finger). Predictive pops use linear specs; going back from Setlists/Settings to
  Songs is a cross fade (a fade through held halfway would show neither screen). `navigationTransition` decides push vs.
  pop from scene depth itself, because Navigation 3's detection is wrong after an interrupted transition and leaves an
  invisible screen swallowing clicks. A finished onboarding is the one exception: zoomed away, no scrim.
- **A tab swap carries the New button, the search pill, and the tools' instrument pill, capo, key, and search over**
  (`components/tabChrome`): the parts record their drawing while they swap and one `TabChromeOverlay`, after `NavDisplay`
  in `ScreenDeck`, draws them in z order (no shared transition layout, whose lookahead measured every screen twice), each
  top level screen gets a `TabChromeScope` of its entry's visibility, and
  the specs mark the swap (`TabChrome.swap`, snapshot state: none for cards, so they move with their screen as before).
  The New button's spot is one part on every tab filling it: New, the Preferences pill, the Metronome's play button,
  the Tuner's reference tone, the Backing's play button; the search pill's is the Tuner's reference pitch and the
  Backing's pill of the click and Preferences too. Both copies draw in the overlay, never by Compose's shared bounds: their own rectangles (root
  coordinates, read while drawing) and the opened copy's `presence` make **one travelling rectangle**, so they never
  part, a reversed swap included. A screen being opened may
  not be drawn for its first frames, so until the left copy has drawn as that, the opened one draws the container. Only the left copy draws the container (the opened one reaches the overlay a frame
  late), its color going from its own to the other's; the icons ride it, clipped, the same one (`TabChromeContent`)
  never dimming, different ones scaling as they cross (`matchedContentScale`); the tools' search keeps its mark while
  only its hint and query cross (`tabChromeDiffering`). A part the other tab lacks only fades,
  on its screen's curves (several scaling in at once pulled the eye to as many places). A back gesture moves every part linearly.
- **A back gesture started mid-transition**: Android runs Google's newer NavDisplay (`androidx-navigation3-android`),
  which follows it. Elsewhere `MidTransitionBackHandler` (composed after `NavDisplay`) takes it and goes back on release,
  retargeting the running slide: the multiplatform 1.2.0 seeks the running transition to follow a finger, which replays
  the card's whole slide inside the strip uncovered and spoils the next transition. Never blocked, only not followed
  until the screen lands (`isBackGestureFollowedMidTransition`).
- Cards covering the chrome take no touches while moving (lifecycle below `RESUMED` in a `RESUMED` host): a double tap
  on the editor's Close otherwise hit the song's Back.
- **Chrome kind changes hand over rather than switch** (`NavigationChromeTransition`), the room interpolated so screens
  travel with it. Screens *decide* from the settled width (`settledRailWidth`, passed as `ListLayout` /
  `PageWidthLayout`), so a resize recomposes them only when a breakpoint flips and column counts never change
  mid-handover. The interpolated room (`NavigationChromeSize`) is read only in layout (`ChromeRoomPadding`,
  `KeyboardAwarePadding`), so the handover relayouts without recomposing; never read it while composing.
- Settings' item carries a dot while sync waits for the user (`SyncController.isWaitingForUser`), the dot its Library tab
  carries: every automatic run stops there, and nothing else outside Settings says so.
- A label that does not fit shrinks to 75% before it is cut (`NavigationItemLabel`). The collapsed rail is at least 96dp
  and keeps 4dp beside its widest label, so every language fits at the default text size; a larger one grows the rail
  rather than cutting the label.
- `NavigationChromeScaffold` measures the chrome before composing the screens: reporting its size back as state is one
  pass late, and the first frame would be laid out without chrome.
- **The chrome moves with the screen under a card**: while a card is dealt (until its pop has settled, two frames on),
  the covered top level screen draws the one chrome from its recorded layer (`ChromeLayers`), riding the 12% parallax
  and scrim, nothing composed on push or pop; the chrome records a window's width away, out of semantics and focus (in
  place it would be hovered into the recording and pressed through a card). The export screen does the same until its
  `ExportTransition` is back at zero. Tabs share the one chrome so its selection animates.
- **Each item's tooltip is its keys alone** (the label is on the item): Ctrl / Cmd + 1 to 8 number the screens switched
  on, Settings included, in the chrome's order (`screenShortcutOf`), and only while a main screen is on top (no own key
  for Settings, which would close a song to reach it); desktop and web only, so elsewhere items have none. The Tools item has no key; its tools keep their numbers, which their buttons name.
- **No top level screen has a title bar**; the rail reaches the top of the window, and so does `TopLevelScreenSurface`
  (opaque, inset by the chrome only): each screen keeps below the top inset itself (`screens/CLAUDE.md`).

## The Tools item

- A bar holds at most five items (`MAX_NAVIGATION_BAR_ITEMS`); with six or more screens on, Metronome, Tuner, Backing,
  Chords, and Scales go behind one Tools item (`areToolsGrouped`, tested), on the bar and on any rail too short to show every
  item whole at the reader's text size (`railCapacityIn` repeats Material's item heights, paddings, and gaps per rail,
  so a rail spreads the tools out the moment they fit). Five or fewer screens never group, nor does a lone tool.
- The tools are switched by a connected button group (`ToolsButtonGroup`), not tabs, so it does not read as pages to
  swipe; only the selected button is named and wider, or the names are cut at 360dp. It takes what its name needs, never
  less than 2.5 times the others (so wide windows keep that), the others narrowing to 40dp for it, its name shrinking a
  quarter at most from the width it is headed for (`selectedToolSizing`). **The tools switch, never page**,
  so a swipe never brings the tuner (and its microphone) on screen in passing.
- The tools stay top level destinations (addresses, restored stack, tuner listening unchanged). The item opens the tool
  on top, else `Navigator.lastTool`, else the first enabled; pressed again it scrolls to top, then goes to the first
  tool (`ScrollToTopRequest.destinationWhenAtTop`).
- **The group sits at the bottom**, above the navigation bar (next to the Tools item, in the thumb's reach): each tool
  screen keeps room under itself (`ToolScreenFrame`) and fades out at its bottom edge above it (`fadingBottomEdge`).
  It leaves while the keyboard is up (`rememberIsKeyboardUp`), the search and its results needing the room.
- One `SharedToolsButtonGroup` is laid over all tool screens so its selection morphs; under a card or the export screen
  it records out of the window and the tool screen's room draws it, like the chrome (in place it would take a song's
  bottom taps). It does the same while one tool screen swaps with a screen of no tool (`ToolScreenTransitions`), so it
  fades with that page, a back gesture included; it never fades by itself on navigation.
