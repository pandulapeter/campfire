#!/usr/bin/env bash
# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# Judges tests.yml's jobs in one run attempt or more (job_verdict.py), for tests.yml's own verdict and publish-all.yml's
# gate: each argument is "<run id> <attempt> <prefix>", three words, oldest run first, the prefix where the run's
# tests sit under a caller ('' for a run of tests.yml itself). Writes `verdict` and `retest` to $GITHUB_OUTPUT where it
# is set and fails unless every test passed. The API lags a job's end by seconds, so a verdict of `running` is asked
# again for two minutes before it stands. Needs GH_TOKEN with actions: read, run from the repository's root.

set -euo pipefail

if [ $(($# % 3)) -ne 0 ]; then
  echo "Usage: judge_tests.sh <run id> <attempt> <prefix> [<run id> <attempt> <prefix>]..." >&2
  exit 2
fi
FOLDER=$(mktemp -d)
ANSWER="$FOLDER/answer"
ARGUMENTS=("$@")
# A cancelled run's skipped jobs may be ones the cancel kept from starting, which tested nothing (job_verdict.py). A run
# still going (the release judging itself) has no conclusion yet.
CANCELLED=()
for ((index = 0; index < ${#ARGUMENTS[@]}; index += 3)); do
  conclusion=$(gh api "repos/$GITHUB_REPOSITORY/actions/runs/${ARGUMENTS[index]}/attempts/${ARGUMENTS[index + 1]}" --jq .conclusion)
  [ "$conclusion" = cancelled ] && CANCELLED+=(--cancelled "$FOLDER/jobs-$index.jsonl")
done
for attempt in $(seq 12); do
  SOURCES=()
  for ((index = 0; index < ${#ARGUMENTS[@]}; index += 3)); do
    file="$FOLDER/jobs-$index.jsonl"
    gh api --paginate --jq '.jobs[]' \
      "repos/$GITHUB_REPOSITORY/actions/runs/${ARGUMENTS[index]}/attempts/${ARGUMENTS[index + 1]}/jobs?per_page=100" > "$file"
    SOURCES+=(--jobs "$file=${ARGUMENTS[index + 2]}")
  done
  SOURCES+=("${CANCELLED[@]}")
  status=0
  python3 .github/scripts/job_verdict.py tests --workflow .github/workflows/tests.yml --settled "${SOURCES[@]}" > "$ANSWER" || status=$?
  [ "$status" -ne 75 ] && break
  sleep 10
done
if [ "$status" -eq 75 ]; then
  python3 .github/scripts/job_verdict.py tests --workflow .github/workflows/tests.yml "${SOURCES[@]}" > "$ANSWER"
elif [ "$status" -ne 0 ]; then
  exit "$status"
fi
cat "$ANSWER"
[ -n "${GITHUB_OUTPUT:-}" ] && cat "$ANSWER" >> "$GITHUB_OUTPUT"
VERDICT=$(sed -n 's/^verdict=//p' "$ANSWER")
if [ "$VERDICT" != passed ]; then
  NOTE=""
  if [ "$VERDICT" = unacquired ]; then
    NOTE=" No test failed, but a job never ran, most likely for want of a runner."
    # finish-release.yml looks after releases, whose runs are their tag's, and finish-tests.yml after main.
    if [ "${GITHUB_REF_TYPE:-}" = tag ]; then
      NOTE+=" finish-release.yml runs it again."
    elif [ "${GITHUB_REF:-}" = refs/heads/main ]; then
      NOTE+=" finish-tests.yml runs it again, unless a newer commit is tested by then."
    else
      NOTE+=" Nothing runs it again by itself: the next push does, or a run of tests.yml started by hand."
    fi
  fi
  echo "::error::Not every test passed ($VERDICT): the table in the summary names them.$NOTE"
  exit 1
fi
