#!/usr/bin/env bash
# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# publish-all.yml's wait for the push run of the release's commit (its step says why and which run counts): waits,
# bounded, for the newest push run of tests.yml that tested this code to end, then writes to $GITHUB_OUTPUT what a
# release still has to test: `fresh=true` and an empty `only` where no push tested it, else `fresh=false`, the run's
# `push_run` and `push_attempt`, and `only`, the jobs it did not pass (release_push_run.py). Needs GH_TOKEN with
# actions: read and a checkout with the history push_run_commits.py walks, run from the repository's root.

# As a workflow's own `run:` step is: stopped by a failing line, and no more than that.
set -e

python3 -I .github/scripts/push_run_commits.py --workflow .github/workflows/tests.yml --most 40 > "$RUNNER_TEMP/commits"
mapfile -t COMMITS < "$RUNNER_TEMP/commits"
COMMITTED=$(git log -1 --format=%ct HEAD)
cd "$RUNNER_TEMP"
# The newest push run of the commits, newest first, into push.json (empty without one); fails where the API does.
find_run() {
  : > push.json
  for commit in "${COMMITS[@]}"; do
    gh api "repos/$GITHUB_REPOSITORY/actions/workflows/tests.yml/runs?event=push&head_sha=$commit&per_page=1" \
      --jq '.workflow_runs[0] // empty' > push.json || return 1
    [ -s push.json ] && return 0
  done
  return 0
}
# A call the API fails is asked again, never taken for "no push run": the step failing would leave no plan, and
# finish-release.yml leaves a release without one alone.
for attempt in $(seq 150); do
  if ! find_run; then
    echo "::warning::The API did not answer; asking again."
    sleep 90
    continue
  fi
  # A push run appears in the API within seconds of its push, which the release may have followed as closely:
  # for a commit made within the hour, two minutes are given to it before nothing counts as nothing.
  if [ ! -s push.json ] && [ "$attempt" -le 8 ] && [ $(($(date +%s) - COMMITTED)) -lt 3600 ]; then
    echo "No push run of $GITHUB_SHA yet; asking again."
    sleep 15
    continue
  fi
  if [ ! -s push.json ]; then
    echo "No push run tested $GITHUB_SHA or an ancestor with the same code, so everything is tested from scratch."
    { echo "fresh=true"; echo "only="; } >> "$GITHUB_OUTPUT"
    exit 0
  fi
  [ "$(jq -r .status push.json)" = completed ] && break
  echo "Waiting for the push run of $(jq -r .head_sha push.json), $(jq -r .html_url push.json)"
  sleep 90
done
ID=$(jq -r .id push.json)
ATTEMPT=$(jq -r .run_attempt push.json)
for attempt in 1 2 3 4 5; do
  gh api --paginate --jq '.jobs[]' "repos/$GITHUB_REPOSITORY/actions/runs/$ID/attempts/$ATTEMPT/jobs?per_page=100" > push-jobs.jsonl && break
  [ "$attempt" = 5 ] && exit 1
  sleep 60
done
# What the run leaves: release_push_run.py, tested (a cancelled run's skipped jobs, an ancestor's readers).
ONLY=$(python3 "$GITHUB_WORKSPACE/.github/scripts/release_push_run.py" --workflow "$GITHUB_WORKSPACE/.github/workflows/tests.yml" \
  --run push.json --jobs push-jobs.jsonl --sha "$GITHUB_SHA")
echo "The push run $(jq -r .html_url push.json) leaves to test: $ONLY"
{ echo "fresh=false"; echo "push_run=$ID"; echo "push_attempt=$ATTEMPT"; echo "only=$ONLY"; } >> "$GITHUB_OUTPUT"
