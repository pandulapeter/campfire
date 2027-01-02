---
name: code-style
description: Code style, commenting, and documentation conventions for the Campfire codebase. MANDATORY — invoke this skill BEFORE writing or editing ANY source in this repo (every Write or Edit to a `.kt`/`.kts`/`strings.xml` file, new file or change to an existing one), with NO exceptions, even for a "trivial" one-line edit. It governs the MPL-2.0 header on new files, the KDoc-for-declarations / `//`-for-statements split, the "why, not what" comment voice, the trailing comma rule, `modifier` as the first parameter, one file per Composable and small cohesive files and packages, and string resources. Get these right while writing, not after.
---

# Campfire code style

Conventions for matching the pre-established style of this codebase. Architecture, the module graph,
the build, the coding conventions and a one-line index of the product rules are in the root `CLAUDE.md`;
the release pipeline is in `.github/CLAUDE.md`; everything else is in the nearest directory-scoped
`CLAUDE.md` (each module's, each shell source set's, and those of the packages that need one).
This skill is about how the code reads.

## License header

- **Every new file starts with the MPL-2.0 header**, copied verbatim from a sibling file: `.kt`, `.kts`,
  `.xml` (comment syntax), `.md` (HTML comment), `.gitignore`-style config (`#` lines). No exceptions —
  a new file without it is an incomplete change.
- **Every file a change adds or edits has its header's year range end in the current year** (`2017-<current year>`), set in
  the same edit; a sibling's may be older. Files the change does not touch keep theirs: never a sweep over all of them.
  The pre-commit hook refuses an older year, and `python3 .github/scripts/check_license_headers.py --update-years` sets
  it in every staged file, to be staged again.

## Comments

Campfire is a heavily commented codebase, but only in one direction: comments carry the **why**, never
the what. The bar for a comment is "a reader who understands Kotlin and Compose would still get this
wrong or undo it".

- **Never narrate routine code.** No comment above a `remember`, a `when`, a mapper, a `LaunchedEffect`
  that does the obvious thing, and no section-divider banners. If the code says it, the comment is noise.
- **Do comment the load-bearing decision.** Platform quirks, ordering constraints, API misbehavior,
  why a state is eager instead of `WhileSubscribed`, why a sheet clears `visibleDialog` itself, why a
  file input is wider than it looks like it should be. These are exactly the comments the codebase
  already has, and the ones a future "simplification" would otherwise delete.
- **Write them as prose, in full sentences,** in the voice of the existing comments and `CLAUDE.md`
  files: specific, technical, unhurried, several lines when the reason needs several lines. Wrap at the
  same width as the surrounding file (~130 columns). Not telegraphic fragments, not "// HACK".
- **Never write archaeology.** Once a fix has landed the code is simply how it works; no
  "this used to crash because…", no postmortems, no bug/ticket numbers. Where an unintuitive solution
  invites being optimized away, state the *constraint* that makes it necessary, in the present tense.
- **No TODOs, no commented-out code.** Delete it instead.

## Documentation (KDoc)

- **Declaration-level documentation is always KDoc (`/** … */`), never a `//` block** — including on
  `internal` and `private` declarations. `//` comments are for statements *inside* a function body.
- **`api` modules carry the contract.** Interfaces in `:data:source:*:api`, `:data:repository:api`,
  `:domain:api` and the public surface of `:libs:chordpro` are documented with KDoc that explains the rules
  a second implementation must honor (see `SyncProvider` for the tone): what the type is for, what is
  opaque, what may throw, what the caller must not assume. `@param` only where the parameter is not
  self-explanatory.
- **`implementation` modules are documented by naming and structure**, plus a class-level KDoc where a
  class's job isn't obvious from its name. Don't KDoc every member of an `Impl`.
- Keep KDoc in sync when you change a signature or its behavior; a stale KDoc is worse than none.

## Formatting

- **The mechanical rules are checked by ktlint** (Spotless, configured in the root `.editorconfig`):
  `./gradlew spotlessApply` fixes them and CI runs `spotlessCheck` with the tests. It checks only the rules
  the code already follows, the trailing comma rules not among them (ktlint cannot express the exceptions
  below), so everything in this skill is still the skill's job; a rule is enabled in a commit of its own that
  also applies it. The license header is checked by `.github/scripts/check_license_headers.py`. Unused imports fail
  ktlint, and the compiler's extra warnings (unused variables, a `var` that can be a `val`) fail the build.
- **A constructor `val` only the initialization reads is a plain parameter** (the IDE's "Constructor parameter is never
  used as a property"): `.github/scripts/check_constructor_properties.py` fails one after every edit, before every
  commit, and in CI.
- **Always use trailing commas** on the last element of any multi-line comma-separated list — function
  parameters and arguments, constructor parameters, collection literals, `enum` entries, `when` with
  multiple guards. This keeps diffs minimal and reordering clean.
- The whole codebase has them, so a list without one is an oversight rather than an older style. The
  closing bracket decides: a `)` or `]` that starts a line of its own ends a list that wants a trailing
  comma; one that sits at the end of the last element's line does not. A parameter list broken across
  lines counts even with a single parameter in it, since a second one is the expected next edit — but a
  single-argument *call* written that way does not, and neither does a `js("""…""")` block.
- `enum` entries follow the same rule, except where the list ends in a `;` because members come after it.
  A `when` branch with several conditions keeps the last one on the arrow's line, so there is nothing
  to put a comma after.
- **Expression bodies wherever the function is one expression**, including Composables that are a single
  layout call (`private fun ScreenSurface(...) = Surface(...)`) and one-line overrides that just delegate.
- Match the surrounding file's indentation, import order and idiom rather than reformatting to a
  personal preference. Don't reorder imports of files you touch.
- Named arguments for anything where the call site would otherwise be a row of positional values —
  Koin wiring, use case invocations, multi-parameter Composables.

## Kotlin Multiplatform rules

- **A `commonMain` dependency must publish a wasmJs variant**: read its `.module` file (Maven Central, dl.google.com)
  for `wasmJsApiElements-published` before adding it (Room published none, and a Ktorfit converter miscompiled on
  Kotlin/Wasm whatever the toolchain). One only some platforms need goes into their source sets instead.
- **`commonMain` stays JVM-free**: no `java.*`, no `KoinJavaComponent`, no JVM-only libraries. Use
  `kotlin.uuid.Uuid`, `androidx.compose.ui.text.intl.Locale`, `KoinPlatform.getKoin()` and
  `import kotlinx.coroutines.IO` for `Dispatchers.IO`.
- Platform behavior goes into `androidMain` / `desktopMain` / `iosMain` / `wasmJsMain` behind
  `expect`/`actual`, with every platform's actual in the same change (one in `jvmSharedMain` serves Android
  and desktop); an `expect` a platform lacks does not build.
- Implementation classes are `internal` and named `<Interface>Impl`; Compose components in
  `:presentation`'s modules are `internal` too, unless another module of it uses them. Use cases are
  `operator fun invoke`.
- **Never give a defaulted parameter to the constructor of a `@Single` / `@Factory` / `@KoinViewModel`
  class, or to a `@Single` module function.** The Koin compiler plugin runs with `skipDefaultValues = true`:
  such a parameter compiles, passes `:app:di`'s graph check and silently gets its default in production.
  A collaborator that tests replace and production does not is built in a `@Single` module function that
  passes every argument explicitly.
- Cross layers through the `mapper/` packages; never leak a document/entity type upwards.
- `Regex.findAllInOnePass` (`:libs:chordpro`), never `findAll`, in code Android runs: on Android every match of
  `findAll` copies the whole input. `replaceInOnePass` likewise, never `replace` with a lambda, where the text may be long.

## Files and packages

- **One file, one thing, named after it.** A top-level class, interface or object gets a file of its own;
  small private helpers used only by it stay with it. Shared non-UI helpers (constants, state classes,
  `Modifier` extensions, `remember…` functions) go into a file named for what they are
  (`SongCardDefaults.kt`, `ListItemMetrics.kt`, `SearchBarMotion.kt`) — never `Utils.kt` / `Helpers.kt`.
- **Files stay small: a change may not push one past a limit, nor grow one already past it.** A main source file is at
  most 500 lines, a top-level function — a Composable above all — at most 120, a class's primary constructor at most 12
  parameters (nested classes included; a data class's are its fields and are not counted), a `CLAUDE.md` at most 2,500
  words at the root, 1,500 in a module, `.github` or a source set, and 1,000 in a package. Split by cohesion in the change that would cross a limit:
  private state classes become `internal` top-level classes in files of their own, a pure algorithm moves next to its
  users in a file named for it, a Composable's visual groups become named children. `.github/scripts/check_sizes.py`
  fails a crossing, and a file, function or constructor already past its limit that ends the change longer than it
  began, judged against the base revision — after every edit and every shell command (the Claude Code hooks in
  `.claude/settings.json`), before every commit (`.githooks/pre-commit`), and in CI (`tests.yml`, on a pull request or a
  push to `main`). One already past it may stay as long or shrink, so a change it needs moves as many lines out as it
  adds (a new responsibility gets a file of its own); splitting the rest is a planned refactor, not a side task. A
  `CLAUDE.md` never fails, and gets a note when an edit leaves it longer (below). Moves and renames are judged against the
  old path. Pure data is exempt by name in the script's `EXEMPT` list (the chord tables, the PDF glyph names, the color
  schemes; `strings.xml` and tests are never measured), added there in a commit of its own.
- **Package by role, not by first user.** A screen's package (`ui.screens.<screen>`) holds only that
  screen; a building block a second screen needs moves to a shared package (`ui.components`, `ui.chords`,
  `ui.metronome`, `ui.playing`, `ui.search`, `ui.songLayout`, …) rather than being imported out of the
  screen that first used it. A full screen lives under `ui.screens` even if it is shown over the app
  (`ui.screens.export`), and `ui.dialogs` holds dialog and sheet content. Tests sit in the package of the
  code they test. The packages live in the modules `:presentation` is split into (`presentation/CLAUDE.md`): a
  feature's in its own module, what a second feature needs in a shared one, each package in one module, as
  `.github/scripts/check_layers.py` checks after every edit, before every commit, and in CI.
- **No god objects.** When a class gains a responsibility unrelated to the ones it has, give that
  responsibility a collaborator of its own instead of another dozen members. A facade such as
  `CampfireViewModel` builds its holders and exposes them as `internal val`s, which screens call directly; logic it
  would grow goes into the holder it belongs to, and no member only forwards to a holder unless a module outside
  `:presentation` needs it. Interfaces are as narrow as
  their clients (split one that two clients use halves of); a long-lived class takes its
  `CoroutineScope`, dispatcher and clocks rather than building them, so a test can pass virtual time.
- **A behaviour-preserving split moves code verbatim**: the same declarations, KDoc with its declaration,
  `private` widened to `internal` only where another file now needs it (check the package for a name clash
  first), and nothing else changed in the same commit.

## Compose

- **`modifier: Modifier = Modifier` is the first parameter** of a Composable that takes one — this repo's
  order, even though the Compose guidelines say otherwise. Follow the repo.
- Material 3 Expressive only (`org.jetbrains.compose.material3`). Never import `androidx.compose.material`
  (M2). Icons are vector drawables in `composeResources/drawable/`, loaded with `painterResource` and
  passed around as `Painter`.
- Nothing appears or disappears abruptly: new UI states animate in and out the way the neighboring
  screens' empty/error states do.
- **Every icon-only control is a `CampfireIconButton`, or wrapped in `CampfireTooltip`** (filled and floating
  buttons, toggles, a clickable `Surface`): never a raw `IconButton`. Its tooltip is the string it gives screen readers,
  a toggle's naming what a press does; a parent's `weight` goes on the wrapper. The rules are in
  `ui/components/CLAUDE.md`.
- **Every keyboard shortcut is an entry of `KeyShortcut`** (`ui/components/shortcuts`), matched through it, never by
  comparing keys by hand; the control it presses passes it as `shortcut`, so its tooltip or menu entry shows the keys.
  An app-wide one goes into `appShortcutOf`, heard at the app's root on every platform.

## Composable structure

- **Every top-level UI Composable that is not `private` lives in a file of its own, named exactly after
  it** (`SongCard` in `SongCard.kt`). Its `private` sub-Composables and helpers used only by it stay in that
  file; the moment a second file needs one, it becomes `internal` and moves to a file of its own. Value
  Composables (`rememberX`, `textResource`, `Modifier` extensions) are not UI Composables: group them by
  cohesion in a file named for them.
- **A Composable reads as a short, flat list of named children**, not a deep tree of layout primitives
  interleaved with logic. When a body grows several distinct visual groups, extract each into a
  Composable named for what it *is* in the UI (`SongFilters`, `SectionHeader`, `PlaybackControls`), not
  where it sits (`MiddleRow`). Extract when a group has a clear name, nests more than ~2 layout levels
  inside its parent, or the parent has outgrown a screenful; a single focused widget needs no extraction.
- **Each extracted Composable takes only the state and callbacks it uses**, plus a `modifier` when its
  parent positions it. Nothing but the `ui` package takes the `CampfireViewModel`, as `check_layers.py` checks: a
  destination's entry file (`*Screen.kt`, `ExportHost.kt`) takes its screen's `*Holders` (what it uses of the view
  model, built in `ui/ScreenHolders.kt`), and hands the rest the holders they use several members of, else values and
  callbacks. Keep lambdas stable
  (`remember` them or pass method references) so lists don't recompose on every frame.
- **Extraction must not change the rendered output.** A Composable is layout-transparent: one that emits
  several siblings without a wrapper drops them straight into the caller's `Row` / `Column`, so don't add a
  `Row`/`Column`/`Box` a group didn't have, don't drop one it relied on, and apply parent-scope modifiers
  (`Modifier.weight`) at the call site, passing the result in as the child's `modifier`.
- **Decisions are pure functions, not Composable bodies.** Geometry, filtering, ranking, rounding, which
  item index a key is at — anything computed from plain data — is an `internal` function next to its
  Composable, and gets a test in `commonTest`. The Composable only remembers its result and draws it.
- **No service-locator calls inside a Composable** beyond what the root composable wires up; a component
  gets what it needs as a parameter or a `CompositionLocal` provided once near the root.

## User-facing strings

- **No hardcoded user-facing strings in UI code** — `Text`, `contentDescription`, titles, labels, hints,
  dialog and notification text all come from `composeResources/values/strings.xml`.
- Read them with `com.pandulapeter.campfire.presentation.localization.stringResource(Res.string.x)`.
  **Never** the `org.jetbrains.compose.resources` overload: it ignores the in-app language. Each key is a generated
  extension property, so the call site also imports it (`import com.pandulapeter.campfire.presentation.resources.x`,
  as beside `Res`): without it every target says "Unresolved reference", and a clean build does not help.
- **Every new or changed user-facing string is translated into every supported language in the same change.**
  The supported languages are the `values-*` folders beside `values/` in `composeResources` (list them, never
  assume): add a new key to each one's `strings.xml`, in the same commented group in each file, and when the
  English wording of an existing key changes, rewrite every translation to match it rather than leaving it
  stale. Translate properly, never copy the English in. A missing key is a build-time hole that shows up
  as "???". Strings outside `composeResources` follow the same rule: the iOS share extension's,
  microphone prompt's, and home screen widgets' text in every `*.lproj` folder (`app/ios/iosApp/ShareExtension`,
  `iosApp`, and `CampfireWidgets`), the Android widgets' gallery texts in every
  `app/android/src/main/res/values-*/strings.xml` (Hebrew is `values-iw`), and the web loading screen's in every
  language of `TEXTS` in `app/web/src/wasmJsMain/resources/index.html`.
- Formatted strings are always called with their arguments (`%1$s`, `%1$d`); never concatenate a literal
  with a value. A sentence that takes text somebody else wrote — a title, a tag, a header value, a file
  or account name, a chord or a key — is read with `textResource(Res.string.x, text)` (`:presentation:resources`'
  `localization/TextResource.kt`) instead: the plugin's formatter scans its own output a second time, and
  the `% s` in `100% sure` is a format specifier to it, and `textResource` puts each text in a direction isolate.
  Text that leaves the screen (a field's first value, the PDF, a template filled later) takes
  `plainTextResource`. Every `<plurals>` is read with `pluralTextResource(Res.plurals.x, count, count.grouped())` (a
  count of items or of time units; a musical or physical value takes `toString()`), and a `<string>` counting items with
  `plainTextResource(key, count.grouped())`, never `pluralStringResource`: it picks the item by the language's rule. A list joined in code for display is
  `joinIsolated(" · ")`. Keys are lower_snake_case, grouped by intent, and an existing key is reused rather
  than duplicated.
- **Hints name no input device**: every platform is used with a mouse, a finger, or a keyboard, so a hint says
  "Select a string", never "Tap" or "Click" (Hungarian: "Válassz ki", never "Koppints" or "Kattints"), and an
  accident is "by accident", not "an accidental tap". Where any input will do, say so ("Select anything on the page or
  press a key"). Exempt: a feature named for its gesture (Tap tempo) and a named shortcut (Ctrl+V).
- Exempt: file names, preference keys, serialization identifiers, ChordPro directive names.

## Breadcrumbs

- **Every user-facing feature leaves breadcrumbs in the process log, in the same change**: a `println` where each
  action takes effect (not per button), its outcome, and the reason for every dead end the user is told about (a
  refusal, a failure, a message instead of a result). The rules for what may be logged are `ui/platform/CLAUDE.md`'s
  (kinds, counts, and names, never typed text, a song's content, or an address); check what `state/Breadcrumbs.kt`
  already records (screens, dialogs, imports, settings) so nothing is logged twice.

## Clean up after changes

- **Never leave anything unused behind.** When a change removes the last usage of a declaration, delete
  the declaration: unused imports, private/internal functions, properties, classes, `expect`/`actual`
  pairs, drawables, and string keys — **in every locale file**.
- After editing, grep for each symbol and resource you stopped using and confirm there is no remaining
  reference before you call the task done.

## Refactor old code when a change outgrows it

- **Refactor what your change makes wrong.** A new feature often leaves a name, signature or structure
  that no longer fits — fix it as part of the change instead of bolting on.
- **Rename when scope changes.** If `loadFile` starts saving too, or a `…Toggles` Composable gains a
  slider, the name now lies. Rename it and every call site, with no stragglers.
- Stay within the spirit of the change: leave touched code cleaner, don't start unrelated rewrites.
- **A refactor changes nothing a user can see**; a bug found on the way is a commit of its own. A move carries its tests,
  annotations, script flags, and every mention in docs and skills; compare the declarations before and after
  (`git diff --color-moved=dimmed-zebra`).

## Tests

- What is tested, and the command that runs it, are in the root `CLAUDE.md`'s Tests section. **When you change tested
  logic, add or update its tests in the same change** and run them.
- **Code that rewrites text or files, reads foreign input, or keeps state across layout and gestures is held by a generated
  test** of what the user is promised for every input (`GeneratedSongs`, `SyncSimulationTest`, `RandomWalk`), since most
  serious defects were inputs nobody had thought of an example for. A new kind of input, and the input of every defect
  fixed there, enters the area's generator in the same change; where there is none, a new feature adds it, a fix does not.
- **A test never returns early where it cannot run**, which reports it as passed: `assumeTrue` in a JVM test skips it, and a
  common test goes into the source set where it can run.
- Logic is tested in its own module; what only the running app shows (layout, navigation, a sheet over the keyboard)
  gets a UI test in `tools/screenshots` (its `CLAUDE.md`). Don't add another test module or framework.
- **Tests assert behaviour, not implementation.** Check what a user or a caller could observe — a returned value, a
  file on disk, an emitted state — never a private constant copied into the test, an exact count of internal calls or
  a pretty-printed format searched as text (decode it). A call order on a fake is asserted only where the order is
  itself the documented behaviour. Time is virtual (`runTest`), never a `delay` on a real dispatcher.
- **Every test is named as a backtick sentence** in the present tense (`` `a keep-both import numbers the new file` ``),
  uses `kotlin.test` only, and sits in the package of the code it tests, in the module that owns that code (UI tests:
  `tools/screenshots`, in the screen's package). A module's repository and use case fakes are shared stubs in its test
  sources (each unused member failing the same way), not a copy per test file. A common test's name has no ASCII
  apostrophe, comma, or plus (write ’), which Android's DEX refuses (`check_test_names.py`).

## The CLAUDE.md files hold rulings only

- **A `CLAUDE.md` is edited only when a change makes, changes, or removes a ruling, an invariant, or a constraint**, and
  is fixed when it says something false. What a change builds needs no doc beyond the KDoc its declarations would have
  anyway: no sentence describing a screen, its controls, or a class. The test for a sentence is that it says no to
  something (it forbids, picks one way over another, or gives a why); in doubt, it stays. `check_sizes.py` notes every
  edit that leaves one longer.
- Each rule goes into the nearest directory-scoped one: the module's own, or inside `:presentation`'s modules the
  package's or source set's; a rule several `:presentation` or `:data` modules share into `presentation/CLAUDE.md` or
  `data/CLAUDE.md`. The root `CLAUDE.md` changes only for a coding convention, the architecture, the build, or a line of
  its `## Product rules` index; the release pipeline and the workflows are `.github/CLAUDE.md`'s.
- **No paragraph runs past ~1,500 characters**, and lines are hard-wrapped at ~120 columns, so `grep -n` and a diff
  still point at something readable. Match their prose voice and keep it terse.
- After a sweep, `python3 .github/scripts/check_doc_names.py [paths…]` lists the names in these files that no longer exist:
  each is put right or dropped, nothing else is trimmed.

## Committing

- How and when to commit (a worktree per session, committing each step unasked, landing on `main`, never pushing)
  is the `commit-messages` skill's: load it before the first edit.
