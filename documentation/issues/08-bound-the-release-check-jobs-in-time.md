# Bound the release builds' check jobs in time, so a hung check frees its runner in minutes, not six hours

**Kind:** CI · **Severity:** low · **Platforms:** CI only
**Files:** `.github/workflows/tests.yml`, `.github/CLAUDE.md`

**Challenged:** amended — re-measured over the last 60 `tests.yml` and 10 `publish-all.yml` runs: `ios-release` reached
90 minutes on a push and 91 on a release (its release link alone took 60), so its bound is 180, twice that, not 150;
the app-driving steps get bounds of their own, since a job that times out is cancelled and its `if: failure()` steps,
which upload what the screen showed, never run.

Independent of 06 and 07 (another file); lane C, after them. A `.github/workflows/` change: `fix-issues.yml` skips it,
so it is landed by hand or by an interactive session.

## Problem

No job in `tests.yml` sets `timeout-minutes` (`grep -n timeout-minutes .github/workflows/tests.yml` finds none), so a
job whose step hangs holds its runner for GitHub's default of 360 minutes. The jobs that start a release build drive
a real app through tools that can wait on it indefinitely: Maestro on an emulator or a simulator, `xcodebuild`,
`reactivecircus/android-emulator-runner`'s emulator, a headless Chrome over DevTools. The scripts bound their own waits
(`wait_for … 600`), but a tool's own hang is outside them. On macOS that is a runner of the five an account may use
at once, so a hung `ios-release` also delays the App Store's and Mac App Store's tests behind it in a release
(`.github/CLAUDE.md`, "No more than five macOS jobs at once"). Other workflows already bound theirs
(`screenshots.yml` 90–120, `finish-release.yml` 90, `ui-test-gaps.yml` 180).

Durations of the jobs that passed (minutes, from a runner taking the job to its end, from the API: the last 60
`tests.yml` runs, pushes, dispatches, and schedules, and the last 10 `publish-all.yml` runs, which run the tests from
scratch; the longest failed one in brackets where it was longer):

| Job (`tests.yml` id) | Name | Pushes and dispatches | Releases (fresh) |
|---|---|---|---|
| `compile` | Compile every platform (the web start check and flows, the Linux amd64 desktop start) | 13–31 | 8–32 |
| `android-release` | Start the Android release build (start check and flows) | 4–16 | 9–11 |
| `ios-release` (and `-again`, `-third`) | Start the iOS release build | 46–90 (98) | 77–91 |
| `desktop-release-macos` (and `-again`, `-third`) | Start the macOS desktop release build | 9–34 | 27–29 |
| `desktop-release-windows` | Start the Windows desktop release build | 12–23 | 21–22 |
| `desktop-release-linux-arm64` | Start the Linux arm64 desktop release build | 11–19 | 13–18 |

Within `ios-release`, the build step (the release link) took 60 minutes in a fresh run and a push alike, the start
check 13–14, the flows 6; within `android-release`, the build 6–8, the start check and the flows 2 each.

## Fix

Add `timeout-minutes` at job level, about twice the longest seen, so a slow runner on a cold cache still passes and a
hang ends within the hour or two:

| Job | `timeout-minutes` |
|---|---|
| `compile` | 60 |
| `android-release` | 30 |
| `ios-release`, `ios-release-again`, `ios-release-third` | 180 |
| `desktop-release-macos`, `-again`, `-third` | 60 |
| `desktop-release-windows` | 45 |
| `desktop-release-linux-arm64` | 45 |

- The `-again` and `-third` jobs reuse the first's `steps` and `env` by YAML anchors (`steps: *ios-release`); a job's
  `timeout-minutes` is a key of its own, so it is written on each of the three (or anchored the same way, if the
  implementer prefers one value: `timeout-minutes: &ios-release-timeout 150` and `*ios-release-timeout`).
- A job's time counts from when a runner takes it, so the wait for a macOS runner, and an unacquired job's
  cancellation after a quarter of an hour, are untouched. A job that times out is reported `cancelled` but has a
  runner and steps, so `unacquired_jobs.py`'s test (`conclusion == "cancelled" and not runner_name and not steps`)
  does not take it for an unacquired one and does not try it again: a hang is a failure, as it should be. Check that
  line is still the rule when implementing.
- The Kotlin/Native release link is not cacheable and took `ios-release` an hour of its time in the runs measured
  (`.github/CLAUDE.md` still says three quarters; correct it in the same change); a runner that swaps takes several
  times as long (`with_memory_samples.sh`'s reason), so 180 keeps room for a slow link, the start check (its tour up to
  ten minutes by its own bound), and the flows, where 150 left under twice the longest run seen.
- A job that times out is cancelled, so its `if: failure()` steps ("Upload what the simulator showed", "… the flows
  saw", "… the emulator showed") never run, and a hang would leave no picture of the screen. The steps that drive the
  app, where a tool hangs on the app, get a step-level `timeout-minutes` too, which fails the step (and runs those
  uploads) rather than cancelling the job: `ios-release`'s "Start the release build on the simulator" 40 and "Drive the
  release build through its flows on the simulator" 30 (they are in the `&ios-release` anchor, so the `-again` and
  `-third` jobs get them as well); `android-release`'s emulator steps (start check and flows) 20 each. The job bounds
  stay for everything else (`xcodebuild`, Gradle, an emulator that never boots).
- Leave the other jobs (the unit tests, `compile-ios`'s legs, `test-android`) alone here: they run no app outside
  Gradle's own test timeouts; a bound for them is a separate decision.

`.github/CLAUDE.md`, "The workflows": one sentence, e.g. "The jobs that start a release build are bounded
(`timeout-minutes`, about twice their longest run), and the steps that drive the app more tightly, so that a hang fails
the step and its screen is still uploaded; raise a bound when a job's usual time grows, rather than removing it."
And "`ios-release` is left out …": the release link's "some three quarters of an hour" becomes "about an hour".

## Tests

None: a workflow change. The next `tests.yml` run on `main` passes with the bounds in place, which shows none is too
tight for a warm run; the next release's fresh run shows the same for a cold one (the table's release column is the
measure to keep under).
