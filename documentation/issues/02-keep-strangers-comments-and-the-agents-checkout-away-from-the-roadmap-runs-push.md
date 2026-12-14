<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep strangers' comments out of the roadmap run's brief, and push its commits from a checkout the agent never held

**Kind:** security (CI)  ·  **Severity:** medium  ·  **Platforms:** CI
**Files:** `.github/workflows/roadmap-item.yml`, `.github/CLAUDE.md`
**Challenged:** amended — the push moves to a job of its own on a fresh runner (a later step of the agent's job is
reachable through `$GITHUB_ENV`, `$GITHUB_PATH`, `~/.gitconfig`, passwordless `sudo`, and processes left running, so a
fresh clone in the same job protects nothing); the work job's token becomes read-only; the paths held to a branch
include the build's own files, which publishing runs with the signing secrets; the path list is read from the commits,
not from a diff against a moved `main`; and the prompt keeps refusing `.github/workflows/`, which no branch push can
carry.

## Problem

`.github/workflows/roadmap-item.yml` (new in `a5165c2375`, reviewed at `0f0287092b`) runs Claude Code unattended with
every permission and pushes what it commits straight to `main`. Its brief includes the linked issues with every
comment:

```bash
gh issue view "$number" --comments >> "$OUT"
…
claude -p "$prompt" --model claude-opus-5-5 --dangerously-skip-permissions …
…
gh auth setup-git
git fetch origin main
if git rebase origin/main && git push origin HEAD:main; then
```

The repository is public, so anybody can comment on an issue, and a comment added after the owner last read the issue
is part of the brief of the next run. Text written to steer the agent can then:

- have code pushed to `main` unreviewed, the scripts under `.github/scripts` included (the prompt only forbids
  `.github/workflows/`), which the publish workflows later run with the signing and store secrets;
- take the push token: the "Push to main and run the tests" step runs `git rebase` and `git push` inside the checkout
  the agent controlled, after `gh auth setup-git`, so a `.githooks/pre-push` or `pre-rebase` (the job sets
  `core.hooksPath .githooks`), a `core.fsmonitor`, or an alias left in `.git/config` runs there with a token that has
  `contents: write` and `actions: write`;
- send the Anthropic key out: it is in the agent's environment, and the transcript scrub only covers the artifact.

The run is dispatched by hand, which limits it to entries the owner chose, not to text the owner read.

## Fix

1. **The brief holds the issue's own text and only the comments of people who can push.** In "Find the entry and its
   issues", replace `gh issue view "$number" --comments >> "$OUT"` with:

   ```bash
   gh issue view "$number" --json title,body --jq '"# " + .title + "\n\n" + (.body // "")' >> "$OUT"
   gh api "repos/$GITHUB_REPOSITORY/issues/$number/comments" --paginate \
     --jq '.[] | select(.author_association == "OWNER" or .author_association == "MEMBER" or .author_association == "COLLABORATOR") | "\n\n### " + .user.login + "\n\n" + (.body // "")' >> "$OUT"
   ```

   (`--jq` runs on each page, so `.[]` is right with `--paginate`.) The issue's body stays: it is the request the entry
   is about, and the owner read it when writing the roadmap entry. Change the header comment's and the prompt's "with
   their comments" to "with the comments of the repository's own people".
2. **The token that can push never shares a runner with the agent.** Every later step of the agent's job is within its
   reach (it can append to `$GITHUB_ENV` or `$GITHUB_PATH`, write `~/.gitconfig` or `/etc/gitconfig`, use `sudo`, or
   leave a process running until the job ends), so the push becomes a job of its own:
   - The workflow-level `permissions:` block is replaced by one per job: `work` gets `contents: read` and
     `issues: read` (all it uses the token for is reading the issues), the new job `contents: write` and
     `actions: write`.
   - "Bundle the commits" stays in `work` as it is (no token is in that step, so the agent's configuration running there
     gains nothing), and so does the artifact upload, which already carries `work.bundle` and `summary.md`. "Push to
     main and run the tests" is removed from `work`.
   - A new job `push` (`needs: work`, `if: ${{ always() && needs.work.result != 'skipped' }}`, `runs-on:
     ubuntu-latest`) downloads the `roadmap-item` artifact with `actions/download-artifact@v8` into
     `"$RUNNER_TEMP/item"`, checks out `main` with `actions/checkout@v7` (`ref: main`, `fetch-depth: 0`, the token
     persisted: nothing the agent touched runs here), sets the committer name and email, and runs the old step's logic
     with these changes: the summary is read from `"$RUNNER_TEMP/item/summary.md"`; "The run committed nothing" when
     `"$RUNNER_TEMP/item/work.bundle"` does not exist; then `git fetch "$RUNNER_TEMP/item/work.bundle" work`, and
     `git rebase --onto origin/main "${{ github.sha }}" FETCH_HEAD && git push origin HEAD:main`, else `git rebase
     --abort || true` and `git push origin "FETCH_HEAD:refs/heads/$branch"` (the commits as made; `START` is
     `github.sha`, the commit `work` checked out, which the bundle names as its prerequisite). No `gh auth setup-git` is
     needed: the checkout's persisted token pushes.
3. **Commits that touch what publishing runs with secrets are not pushed to `main`.** In `push`, before the rebase, list
   the paths every fetched commit touches, `git log --no-renames --name-only --format= "${{ github.sha }}..FETCH_HEAD" |
   sort -u` (from the commits themselves, not a diff against `main`, which would also count what `main` gained
   meanwhile); if any is under `.github/`, `.githooks/`, or `gradle/`, or is `gradlew`, `gradlew.bat`,
   `gradle.properties`, or a `*.gradle.kts`, push `FETCH_HEAD` to the `roadmap-item-<run id>` branch instead, with a
   `::warning::` naming the paths, and run `tests.yml` on that branch. A push the token refuses (a commit under
   `.github/workflows/`, which needs a `workflows` permission no `GITHUB_TOKEN` has) ends in an `::error::` naming the
   artifact's bundle, where the commits are kept. In the prompt, keep "Never commit anything under `.github/workflows/`,
   which this job's token cannot push" and add one line: a change to `.github/`, `.githooks/`, or the Gradle build's own
   files (`gradle/`, `*.gradle.kts`, `gradle.properties`, the wrapper) is pushed to a branch for the owner to read
   rather than onto main, so make it a commit of its own, last. An entry needing such a change still lands, on a branch,
   which is what the owner reviews; most entries touch none of them.

The Anthropic key stays in the agent's environment (the agent cannot run without it); with change 1 the text that could
ask for it is the owner's and the reporter's own issue, and the key is CI's capped one. In `.github/CLAUDE.md`, rewrite
the `roadmap-item.yml` part of "Claude Code, on the Anthropic credits" to say, a sentence each, that the issues' bodies
and only the comments of the repository's own people are read, that its commits are pushed by a job of their own from a
clean checkout of the artifact's bundle with the work job's token read-only, and that commits touching `.github/`,
`.githooks/`, or the Gradle build land on a branch; the sentence after it ("Each rebases onto main and pushes it…")
still holds for the other two workflows, and `roadmap-item.yml`'s header comment says the same as this paragraph.

**Decision for the owner (asked before execution):** whether an issue's body written by somebody outside the
repository still belongs in the brief. Recommended: yes, as above (the body is why the entry exists and was read when
the entry was written; an edit of it after that is the remaining gap, narrowed by change 3, the separate push job, and
the tests on `main`). The stricter option is to pass only the roadmap entry and its plan, never issue text.

## Tests

None can run here: the workflow only runs on GitHub. Check the YAML parses (`python3 -c "import yaml, sys;
yaml.safe_load(open('.github/workflows/roadmap-item.yml'))"`), run `.github/scripts`' own checks through the pre-commit
hook, try the two `gh` lines of change 1 against a public issue of the repository from a shell, and try change 2's and
3's git lines in a scratch clone: a bundle made of two commits after a base, one touching `gradle.properties`, fetched
into a fresh clone of the base and rebased onto a `main` that moved by a commit under `.github/`, listing only the
bundle's own paths.
