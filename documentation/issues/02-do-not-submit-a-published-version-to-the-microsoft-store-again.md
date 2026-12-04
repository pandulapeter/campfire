# Do not submit a published version to the Microsoft Store again when a release is run again

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** release pipeline (Windows)
**Files:** `.github/scripts/microsoft_store_submission.py`, `.github/scripts/test_microsoft_store_submission.py`, `.github/CLAUDE.md`
**Challenged:** amended — the published version is looked at before any pending submission, and the tests set the event themselves

## Problem

`main` compares this version only with a pending submission. Once Microsoft has published it nothing is pending, and:

```python
submission = pending_submission(app)
if submission is None:
    submission = request("POST", f"/applications/{app['id']}/submissions")
```

"Re-run failed jobs" also repeats the jobs depending on a failed one, so a release run again because of an unrelated test
submits a rebuilt package of a version the Store already has. Proved by running `main` over a mocked API with 5.8.1.0
published; what Partner Center answers to it is untested.

## Fix

A function of its own, which plan 03 uses too:

```python
def is_published(app, version):
    """Whether a release run again finds its version on the Store already; a hand dispatch may be meant to submit it once more."""
```

It is True where `os.environ.get("GITHUB_EVENT_NAME") == "release"` (a called workflow sees its caller's event) and
`version in package_versions(...)` of the submission that `app.get("lastPublishedApplicationSubmission")` names by its `id`.
Without that field it is False, which is today's behaviour.

`main` asks it right after `find_app`, **before** `pending_submission`: where it is True, print that the version is already
published and return. Asked only with nothing pending, a draft or a later version in Partner Center would still be amended or
fail the run, although this release is out.

A hand dispatch keeps doing what it does now, since one with `screenshots_run` may be meant to publish new images for a version
that is already out. Say so in the module's docstring and beside "A committed submission with this version is left alone" in
`.github/CLAUDE.md`.

## Tests

In `RunTest`, whose mocked app gets a `lastPublishedApplicationSubmission`. Each test sets `GITHUB_EVENT_NAME` with
`mock.patch.dict`, because a release runs these tests with the variable set to `release`:

- the version published, on a release: no `POST`, `PUT`, or upload, with nothing pending and with a draft pending;
- the same on a `workflow_dispatch`: still creates a submission;
- another version published, on a release: still creates one.
