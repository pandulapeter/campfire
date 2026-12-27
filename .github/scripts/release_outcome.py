# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Whether a release reached every store, and what to dispatch where it did not.

    release_outcome.py summary --jobs jobs.jsonl --screenshots true --run-url URL    in publish-all.yml's closing job
    release_outcome.py next                                                          in finish-release.yml

`summary` judges the release run's own jobs (job_verdict.py: a store whose build got no runner and went through on a
later try is done), writes a table to $GITHUB_STEP_SUMMARY, and fails where a store did not get the release; it exits 75
while the API has a store's job running, for the caller to ask again.

`next` looks at the latest release, as long as it is a day old at most, ended, and neither done nor cancelled by hand,
and prints one JSON object: `{"next": "wait" | "finished", "dispatch": [{"workflow", "ref", "inputs"}]}`. Nothing is run
again inside the release's run, whose workflows are the tag's: what is missing is dispatched as runs of its own, so that
a fix on main reaches it, and a test that passed on a later try is never repeated.

1. The tests, judged over the push run the release relied on, the release's own, and the runs of tests.yml dispatched
   from the tag since: a real failure finishes it (no store gets a commit that failed a test); what got no runner is
   dispatched from the tag (its tests are the tag's), as the release's own ran (`fresh`), and only that.
2. Where the release asked for screenshots: the release's own store images, else a run of screenshots.yml dispatched
   for the tag that made them; without either, one is dispatched (twice at most), and the stores that show images wait
   for it (the web and Linux, which show none, do not, as in publish-all.yml).
3. Each store, by its latest attempt (the release run's jobs, then each run dispatched for the tag, found by its run
   name; one that has not ended is running, whatever jobs the API lists for it yet): not run, without a runner, or
   waiting for the store to take another version, it is dispatched from main; after any other failure once more, which
   may have been the network's. An App Store build already uploaded is not built again. The website's and the
   README's images likewise, from the run that framed them, rendered again (twice at most) where no run framed them.

The switches come from the release-plan artifact publish-all.yml's prepare job left; a run without one stopped before
any test (unreadable notes, a wrong version) and is left alone. A store whose submission the release's description has
switched off since (`submit: false`) is not submitted to: that is how one is held back after the release started.
"""

import argparse
import io
import json
import os
import subprocess
import sys
import zipfile
from datetime import datetime, timedelta, timezone

from job_verdict import FAILED, PASSED, RUNNING, expected_tests, outcome, tests_verdict, units
from release_description import SWITCH, ReleaseDescriptionError, store_switches, unreadable_instructions
from unacquired_jobs import NOT_SETTLED

GIVE_UP_AFTER = timedelta(hours=24)
MAIN = "main"
STORE_IMAGES = {"screenshots", "screenshots-apple"}
WEBSITE_IMAGES = "screenshots-website"
MOST_RENDERS = 2


class Store:
    def __init__(self, key, caller, workflow, title, label, images=False):
        self.key, self.caller, self.workflow, self.title, self.label, self.images = key, caller, workflow, title, label, images


# `images`: the store shows the release's store images, so where the release asked for new ones it waits for them.
STORES = [
    Store("android", "Android", "publish-android.yml", "Publish Android", "Google Play", images=True),
    Store("windows", "Windows", "publish-windows.yml", "Publish Windows", "Microsoft Store", images=True),
    Store("ios", "iOS", "publish-ios.yml", "Publish iOS", "App Store", images=True),
    Store("macos", "macOS", "publish-macos.yml", "Publish macOS", "Mac App Store", images=True),
    Store("web", "Web", "publish-web.yml", "Publish web", "Web"),
    Store("linux", "Linux", "publish-linux.yml", "Publish Linux", "Linux"),
]
WEBSITE = Store("website", "Website images", "website-images.yml", "Website images", "Website and README images")


def release_state(jobs, store):
    """The state of a store in the release run: None where it never ran."""
    return outcome(units(jobs, f"{store.caller} / "))


def summary(jobs, with_images, run_url):
    """The table, the stores without the release, and whether any is still running as the API has it."""
    stores = [*STORES, *([WEBSITE] if with_images else [])]
    states = {store.label: release_state(jobs, store) for store in stores}
    lines = ["## The release", "", "| | |", "|---|---|",
             *(f"| {label} | {'done' if state == PASSED else '**not done**'} |" for label, state in states.items())]
    if with_images:
        lines += ["", f"Uploaded by hand: Google Play's Chromebook and foldable screenshots, in the `screenshots` artifact of [this run]({run_url}#artifacts)."]
    missing = [label for label, state in states.items() if state != PASSED]
    if missing:
        lines += ["", f"Not done: {', '.join(missing)}. finish-release.yml dispatches what is missing; what is done stays as it is."]
    return "\n".join(lines) + "\n", missing, RUNNING in states.values()


def is_worth_finishing(run, now):
    return now - datetime.fromisoformat(run["created_at"].replace("Z", "+00:00")) <= GIVE_UP_AFTER


def dispatch(workflow, ref, inputs):
    return {"workflow": workflow, "ref": ref, "inputs": {key: str(value) for key, value in inputs.items()}}


def store_inputs(store, tag, plan, screenshots_run, attempts):
    if store is WEBSITE:
        return {"release_tag": tag, "screenshots_run": screenshots_run}
    inputs = {"release_tag": tag}
    if store.key == "android":
        inputs.update(update_priority=plan["update_priority"] or "0", submit=plan["play_store_submit"],
                      listings=plan["play_store_listings"])
    elif store.key == "windows":
        inputs.update(listings=plan["microsoft_store_listings"])
    elif store.key in {"ios", "macos"}:
        prefix = "app_store" if store.key == "ios" else "mac_app_store"
        uploaded = any(state == PASSED for attempt in attempts for unit, state in attempt.items() if unit.startswith("Build and Upload"))
        inputs.update(submit=plan[f"{prefix}_submit"], listings=plan[f"{prefix}_listings"], upload=str(not uploaded).lower())
    if store.images:
        inputs["screenshots_run"] = screenshots_run
    return inputs


def without_held_back(plan, description):
    """
    The plan without the submissions the description switches off now; it never switches one on. A description edited into
    something unreadable raises ReleaseDescriptionError, as the release itself stops on one, rather than submit a store it
    may have meant to hold back.
    """
    description = description.replace("\r\n", "\n")
    errors = unreadable_instructions(description) + store_switches(description)[1]
    if errors:
        raise ReleaseDescriptionError(errors)
    held = {f"{store.replace('-', '_')}_submit": "false" for store, switch, value in SWITCH.findall(description)
            if switch == "submit" and value.lower() == "false"}
    return {**plan, **{key: value for key, value in held.items() if key in plan}}


def images_run(repo, run, tag, wanted):
    """The run whose artifacts hold every wanted one, the release's own first; and the dispatched renders."""
    if wanted <= repo.artifacts(run["id"]):
        return run["id"], []
    renders = repo.dispatched("screenshots.yml", run["created_at"], title=f"Screenshots of {tag}")
    ready = [render for render in renders if render["status"] == "completed" and wanted <= repo.artifacts(render["id"])]
    return (ready[-1]["id"] if ready else None), renders


def next_step(repo, now):
    """What to do about the latest release: ("wait" or "finished", the dispatches to make)."""
    run = repo.latest_release()
    if run is None:
        return "finished", []
    if not is_worth_finishing(run, now):
        return "finished", []
    if run["status"] != "completed":
        return "wait", []
    if run["conclusion"] in {"success", "cancelled"}:
        return "finished", []
    plan = repo.plan(run["id"])
    if plan is None:
        return "finished", []
    tag, created = run["head_branch"], run["created_at"]
    plan = without_held_back(plan, repo.description(tag))
    release_jobs = repo.jobs(run["id"], run["run_attempt"])

    sources = []
    if plan.get("push_run"):
        sources.append(units(repo.jobs(plan["push_run"], plan["push_attempt"])))
    sources.append(units(release_jobs, "Tests / "))
    dispatched_tests = repo.dispatched("tests.yml", created, head_sha=run["head_sha"])
    for tests in dispatched_tests:
        sources.append(units(repo.jobs(tests["id"], tests["run_attempt"])))
    verdict, judged = tests_verdict(expected_tests(repo.workflow_text(tag)), sources)
    if verdict == FAILED:
        return "finished", []
    # A dispatched run not yet ended may not list its jobs yet: dispatching its tests again would run them twice.
    if verdict == RUNNING or verdict != PASSED and any(tests["status"] != "completed" for tests in dispatched_tests):
        return "wait", []
    if verdict != PASSED:
        retest = [unit for unit, state in judged.items() if state != PASSED]
        only = json.dumps(retest, separators=(",", ":"))
        return "wait", [dispatch("tests.yml", tag, {"fresh": plan["fresh"] or "false", "only": only})]

    with_images = plan["screenshots"] == "true"
    screenshots_run, actions, waiting = "", [], False
    stores = list(STORES)
    if with_images:
        found, renders = images_run(repo, run, tag, STORE_IMAGES)
        if found is None:
            # The stores that show images wait for a render; the web and Linux go ahead without one.
            stores = [store for store in STORES if not store.images]
            if any(render["status"] != "completed" for render in renders):
                waiting = True
            elif len(renders) < MOST_RENDERS:
                actions.append(dispatch("screenshots.yml", MAIN, {"ref": tag, "part": "all"}))
        else:
            screenshots_run = str(found)
            website_run, website_renders = images_run(repo, run, tag, {WEBSITE_IMAGES})
            if website_run is not None:
                stores.append(WEBSITE)
            # The website's frame failed where the stores' did not: rendered again like them, by the same bound.
            elif any(render["status"] != "completed" for render in website_renders):
                waiting = True
            elif len(website_renders) < MOST_RENDERS:
                actions.append(dispatch("screenshots.yml", MAIN, {"ref": tag, "part": "all"}))

    for store in stores:
        attempts = [found for found in [units(release_jobs, f"{store.caller} / ")] if outcome(found) is not None]
        states = [outcome(attempt) for attempt in attempts]
        for dispatched in repo.dispatched(store.workflow, created, title=f"{store.title} {tag}"):
            attempts.append(units(repo.jobs(dispatched["id"], dispatched["run_attempt"])))
            # Not ended, it may not list its jobs yet: dispatching it again would publish twice.
            states.append(outcome(attempts[-1]) if dispatched["status"] == "completed" else RUNNING)
        last = states[-1] if states else None
        if last == PASSED:
            continue
        if last == RUNNING:
            waiting = True
            continue
        if last == FAILED and states.count(FAILED) > 1:
            continue
        images = str(website_run) if store is WEBSITE else screenshots_run
        actions.append(dispatch(store.workflow, MAIN, store_inputs(store, tag, plan, images, attempts)))
    return ("wait" if actions or waiting else "finished"), actions


class GitHub:
    """What next_step asks, of the API through the gh command."""

    def __init__(self, repository):
        self.repository = repository

    def get(self, path, *options):
        result = subprocess.run(["gh", "api", *options, f"repos/{self.repository}/{path}"], check=True, capture_output=True, text=True)
        return result.stdout

    def latest_release(self):
        runs = json.loads(self.get("actions/workflows/publish-all.yml/runs?event=release&per_page=1"))["workflow_runs"]
        return runs[0] if runs else None

    def jobs(self, run_id, attempt):
        lines = self.get(f"actions/runs/{run_id}/attempts/{attempt}/jobs?per_page=100", "--paginate", "--jq", ".jobs[]")
        return [json.loads(line) for line in lines.splitlines() if line.strip()]

    def artifacts(self, run_id):
        names = self.get(f"actions/runs/{run_id}/artifacts?per_page=100", "--paginate", "--jq", ".artifacts[] | select(.expired | not) | .name")
        return set(names.split())

    def plan(self, run_id):
        found = self.get(f"actions/runs/{run_id}/artifacts?name=release-plan", "--jq", "[.artifacts[] | select(.expired | not)][0].id // empty").strip()
        if not found:
            return None
        archive = subprocess.run(["gh", "api", f"repos/{self.repository}/actions/artifacts/{found}/zip"], check=True, capture_output=True).stdout
        with zipfile.ZipFile(io.BytesIO(archive)) as file:
            return json.loads(file.read("plan.json"))

    def description(self, tag):
        return json.loads(self.get(f"releases/tags/{tag}"))["body"] or ""

    def dispatched(self, workflow, since, title=None, head_sha=None):
        lines = self.get(f"actions/workflows/{workflow}/runs?event=workflow_dispatch&created=%3E%3D{since}&per_page=100",
                         "--paginate", "--jq", ".workflow_runs[]")
        runs = [json.loads(line) for line in lines.splitlines() if line.strip()]
        runs = [run for run in runs if (title is None or run["display_title"] == title) and (head_sha is None or run["head_sha"] == head_sha)]
        return sorted(runs, key=lambda run: run["created_at"])

    def workflow_text(self, ref):
        return self.get(f"contents/.github/workflows/tests.yml?ref={ref}", "-H", "Accept: application/vnd.github.raw")


def main(arguments):
    parser = argparse.ArgumentParser()
    commands = parser.add_subparsers(dest="command", required=True)
    summarize = commands.add_parser("summary")
    summarize.add_argument("--jobs", required=True)
    summarize.add_argument("--screenshots", required=True)
    summarize.add_argument("--run-url", required=True)
    commands.add_parser("next")
    options = parser.parse_args(arguments)
    if options.command == "summary":
        with open(options.jobs, encoding="utf-8") as file:
            jobs = [json.loads(line) for line in file if line.strip()]
        text, missing, running = summary(jobs, options.screenshots == "true", options.run_url)
        if running:
            print("A store's job has not ended as the API has it.", file=sys.stderr)
            return NOT_SETTLED
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as file:
            file.write(text)
        if missing:
            print(f"::error::Not released: {', '.join(missing)}.")
        return 1 if missing else 0
    try:
        step, actions = next_step(GitHub(os.environ["GITHUB_REPOSITORY"]), datetime.now(timezone.utc))
    except ReleaseDescriptionError as error:
        for message in error.messages:
            print(f"::error::{message}", file=sys.stderr)
        return 1
    print(json.dumps({"next": step, "dispatch": actions}))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
