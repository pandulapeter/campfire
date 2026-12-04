# Keep trying a store that is still reviewing the previous version, and do not call it done

**Kind:** bug  ·  **Severity:** high  ·  **Platforms:** release pipeline (App Store, Mac App Store, Microsoft Store)
**Files:** `.github/scripts/store_takes_version.py` (new), `.github/scripts/{app_store_submission,release_outcome}.py`, their tests, `.github/workflows/{submit-app-store,publish-windows,publish-ios,publish-macos,finish-release}.yml`, `.github/CLAUDE.md`
**Depends on:** plan 02 (`is_published`)
**Challenged:** amended — the store is asked in a step of its own before anything is built, instead of an output of the submitting scripts; only another version's submission counts as waiting

## Problem

A store takes one version at a time. When the previous one is still waiting for it:

- **Apple**: `app_store_submission.py` prints a `::warning::… stays in TestFlight without being submitted` and returns. The
  next step of `submit-app-store.yml` always runs `echo "submitted=true"`, which is all `release_outcome.is_done` goes by,
  so "Release finished" lists the App Store as done and nothing tries again. The listing, notes, and images are skipped too.
- **Microsoft**: `microsoft_store_submission.py` fails (`The app already has a submission in progress`), and `should_rerun`
  allows one more try (`run["run_attempt"] == 1 or any(never_started(job) for job in jobs)`), about an hour later.
  Certification can take days.

The warning and the green run are documented, from before a release finished itself (`.github/CLAUDE.md`, the headers of
`publish-ios.yml` and `publish-macos.yml`).

## Fix

Ask the store first, in a step whose name `finish-release.yml` can recognise, and try a release that failed there again for the
whole day, as one that got no runner is. Windows then builds nothing while it waits: a build every hour would cost a runner each
time, and any hiccup in one would end the tries, since an ordinary failure is run again only after the first attempt.

1. **`store_takes_version.py <IOS | MAC_OS | WINDOWS> <bundle identifier or package identity name> <version>`**, a small script
   like `app_store_has_build.py`, fails (`store_http.fail`) naming the version in the way and its state, and otherwise succeeds:
   - Apple: `awaiting_versions` has a version and none is this one. This version with another build (uploaded by hand under a
     new number) is not in the way.
   - Microsoft: not `is_published(app, version)`, and `pending_submission(app)` is in `SUBMITTED_STATES` or `CommitStarted`
     without this version among its `package_versions`. A draft, or a submission that failed (`CertificationFailed` and the
     like), is not waited for: the submitting script handles it as it does now.
2. **A step `Wait for the store to take another version`** runs it:
   - `submit-app-store.yml`: after "Read the version and the API key", with `ASC_KEY_ID` and `ASC_ISSUER_ID`.
   - `publish-windows.yml`: after "Check the secrets", with the two `MICROSOFT_STORE_*` secrets, `python`, and the identity and
     `<version>.0` read from `gradle.properties` as "Check the package" reads them.
3. **`app_store_submission.py`**: where the awaiting version is another one, `fail` instead of the warning, for one submitted
   since the step asked. The same version with another build keeps its warning and its success.
4. **`release_outcome.py`**: the step's name as a constant; `should_rerun` is also True where any job has a step of that name
   with the conclusion `failure` (`step.get("name")`, since the tests' steps are empty). Its docstring follows.
5. **Docs**: `.github/CLAUDE.md` ("Another version still waiting for Apple…", "one with another version stops the run", and "A
   release finishes itself"), the docstring of `app_store_submission.py`, and the headers of `publish-ios.yml`,
   `publish-macos.yml`, and `finish-release.yml` say that such a run is red and that a release is tried again for a day; after
   that, "Re-run failed jobs" on the release (for 30 days) or a hand dispatch submits it.

A store left as a draft (`submit: false`) waits the same way and is then prepared once; a job that went through is not run again
by the other stores' tries, unless one it needs (its tests, its build) failed. A hand dispatch is red at once and is not tried again. Once the store is free, an ordinary failure of
that try is left for the owner, as after a shortage of runners today.

## Tests

- `test_release_outcome.py`: a run on its third attempt whose waiting step failed is run again within the day and not after it;
  an ordinary failure still is not.
- `test_store_takes_version.py`: for Apple and for Microsoft, another version in review fails; this version in review, and
  nothing in review, do not. For Microsoft also: this version published on a release with a later one in certification, and
  `CertificationFailed`, do not. `GITHUB_EVENT_NAME` is set by the tests.
- `test_app_store_submission.py`: `main` fails where another version is awaiting, and returns where this one is, whatever its build.
- The step's name in `submit-app-store.yml` and `publish-windows.yml` is the constant's.
