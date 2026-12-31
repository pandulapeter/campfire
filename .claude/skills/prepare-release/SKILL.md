---
name: prepare-release
description: Prepare a Campfire release by writing a paste-ready GitHub release-notes draft (with the stores' "what's new" blurb and Play's update priority embedded in it), updating the localized in-app update message, keeping the store listings in documentation/store-listings current, and regenerating Android baseline profiles. Invoke this skill WHENEVER the task involves Campfire release preparation or release notes — cutting a release, bumping `campfire.versionName`, or any request to draft, write, summarize or update release notes / a changelog / "what's new" / "what changed since the last version". This is the ONLY correct way to produce these notes; never summarize the changes by hand instead. Not triggered by ordinary code edits — only by release work.
---

# Campfire release preparation

Produce **one** throwaway markdown file whose whole contents the user pastes into the description of a
new GitHub release: the notes people read, followed by the hidden block `publish-all.yml` reads. Publishing
that release is the entire release process, so the file has to be complete as it is — nothing to fill
in, nothing to cut before pasting. Match the style of the existing notes at
https://github.com/pandulapeter/campfire/releases.

Also update the tracked in-app message resources and the store listings where the release changed what they say, and
regenerate the tracked Android profiles before the release is tagged. These are part of preparing every release, including a small release with empty notes.

**Campfire is an app, not a library.** The notes are for the people who use it — musicians — not for
developers reading the source. Nothing about modules, classes, Gradle, Koin or the build belongs in
them. If a change has no effect a user could notice, it is not in the notes.

## Process

1. **Determine the version.** The release version is `campfire.versionName` in `gradle.properties`
   (`campfire.buildNumber`, which every platform shares, moves with it). The
   GitHub tag is that number without the `v` prefix (`4.0.1`), even though the bump commit spells it
   with one.

2. **Find the previous release boundary** — the last release **tag**, never a version bump commit (a bump can
   land for a version that was never published, and a release is what the tag marks):
   ```bash
   grep -n 'campfire.versionName' gradle.properties
   git fetch --tags origin
   gh release list --limit 3
   git describe --tags --abbrev=0 --match '[0-9]*.[0-9]*.[0-9]*' --exclude "$(sed -n 's/^campfire\.versionName=//p' gradle.properties)"
   git tag --list '[0-9]*.[0-9]*.[0-9]*' --sort=-v:refname | head -3
   ```
   The `git describe` line prints `<last tag>`: release tags are bare version numbers, so older `v`-prefixed tags
   (`v1.0.0`) are never a boundary, and the version being prepared is excluded so that a run after that version was
   already tagged (on HEAD or on a commit before it) still finds the release before it. The range is `<last tag>..HEAD`, for the GitHub notes, the stores' blurb and the in-app message alike: every
   change since the last published release is in scope, whatever else was prepared or reverted in between.
   **Fetch the tags first**: a release is published on GitHub, which creates its tag there and nowhere else, so a clone
   that has not fetched since misses the newest one and would put a release that already shipped into these notes.
   The `<last tag>` must be the newest non-pre-release that `gh release list` shows (other than the version being
   prepared); if the two disagree, stop and find out why before writing anything.

3. **List the commits in the range and group them by feature.** Many commits usually build one feature (a PDF
   export is dozens), so cluster them by the user-visible capability before judging importance:
   ```bash
   git log <last tag>..HEAD --format='%H %s'
   git diff <last tag>..HEAD --stat -- presentation domain data libs app | tail -40
   ```
   Do not stop at the strings diff: a feature that rebuilds an existing screen (a new reading layout, new ways to
   page through a song) adds few strings and is easy to miss. Check which screens and `CLAUDE.md` sections
   changed most, and read those diffs.

   **A cluster is an area of the app a user would describe in one breath, not a commit or a feature flag.**
   Write the clusters down as a table (cluster, the commits in it, what a user sees, who meets it) before
   ranking anything, then merge again: two candidate bullets about the same thing — how chords are named and
   what their diagrams show, two new ways into the import, three PDF export options, a fix to tabs and a new
   way of drawing them — are one cluster and one bullet. A fix of something released goes into its area's
   cluster, not into a cluster of fixes. Getting songs in (every importer, the preview, the review) is one
   area; reading a song (chords, diagrams, tabs, grids) is at most two.

4. **Read the actual diffs — never summarize from commit subjects.** Subjects are lossy and often name
   the mechanism rather than the effect. For each commit:
   ```bash
   git show <hash>                                   # the change itself
   git show --name-only --format='' <hash>           # which areas it touched
   ```
   Pay particular attention to two files, because they say what a user will *see*:
   ```bash
   git diff -M <last tag>..HEAD -- presentation/src/commonMain/composeResources/values/strings.xml presentation/resources/src/commonMain/composeResources/values/strings.xml
   git diff <last tag>..HEAD --stat -- presentation domain data libs app
   ```
   New or changed strings are almost always a new feature, a new setting or a new message worth a bullet.

5. **Judge every change against the last release tag, not against the previous commit.** A user only knows what
   was in the last published release. A fix for a bug introduced after that tag, for a feature or dialog that did
   not exist in it, or for a rough edge of something still unreleased, is part of that new work and never gets a
   bullet of its own: the feature's bullet already describes it as it now is. Test each candidate fix by asking
   whether somebody running the last release could have hit the problem. Never pad the list with recent small
   commits; if no fix qualifies, there is no fixes bullet. The same goes for polish of new features (layout
   tweaks, accessibility labels, performance of code that is new): it belongs inside the feature's description or
   nowhere.

   Then sort what you found into user-facing and not. Keep: new features, new settings, changed behavior
   somebody relied on, fixed bugs a user could hit, visible design changes, new or improved platform
   support, new languages, performance a user can feel (loading, scrolling, sync speed). Drop: refactors,
   dependency bumps, Lint and warning cleanups, test changes, CI and build configuration, documentation
   and `CLAUDE.md` edits — unless the build change is itself the user-visible thing (a smaller download,
   a fixed release build, a new distributable).

6. **Note which platforms each surviving change affects.** Campfire ships four builds from one codebase, and every one
   shows the same in-app message and store notes, which name no platform (Writing the changelog). A change in
   `commonMain` is everywhere; one under `app/<platform>` or in a `<platform>Main` source set usually is not, so its
   bullet is worded to stay true everywhere (a fix said by what now works, a feature by the thing it adds, home screen
   widgets) or left out, and the GitHub notes may add where it applies.

7. **Draft the changelog in English and have the user approve it in the conversation.** Write the bullets by
   **Writing the changelog** below: at most six, each a bold headline and one to three short sentences, sorted by
   importance. Before writing, take the cluster table from step 3, rank it by **Writing the changelog**'s three
   questions, and check that the six (or fewer) that made it are the ones a user would miss most, that no two of them
   are about the same area, and that none claims more than the app does.

   **Then have it read by somebody who has not seen the release**: a fresh agent, given only the bullets and the stores'
   block, and told that it is a musician who uses the last version and knows nothing of what is new. It says in its own
   words what each bullet means and what they would look for in the app, and which words made them read twice. Whatever
   it gets wrong or has to guess is rewritten, and read again by another one, before the user sees it.

   Show the user, in the reply itself (not in a file):
   - the bullets as the dialog shows them, ranked, each `**Headline**` and its description, with its word count;
   - the cluster table, marking which clusters made it and why the rest did not;
   - the stores' `whats-new en` block (**Style — the store "what's new"**) with its character count, and which
     bullets it dropped;
   - the highlighted card, if the release has one (step 8).

   Then **stop and wait for the user's answer**. Revise by their feedback and show the whole changelog again, as
   many rounds as it takes. Only an explicit approval ("approved", "looks good", "go ahead") ends the review; until
   then write nothing to any `strings.xml`, translate nothing, and do not write the draft file. The approved English
   wording is final: the translations, the GitHub notes, and the stores' block all follow it. A user who wants no
   notes approves an empty changelog the same way.

8. **Once the changelog is approved, update the in-app message.** Follow `.claude/skills/code-style/SKILL.md` before
   editing resources. Set `whats_new_message` in every supported language's `strings.xml`: English in `values/`, and
   one more for each `values-*` folder beside it. List them rather than assuming which exist, since languages are
   added over time:
   ```bash
   ls -d presentation/resources/src/commonMain/composeResources/values*/strings.xml
   ```

   Store each bullet on one line as `• **Headline** Description` (the literal `• `, the headline between `**`
   pairs, then a space and the description), and separate bullets with `\n` in the XML string (for example,
   `• **Print in up to four columns** Fit more of a song on each page.\n• **...** ...`). The dialog draws the
   headline bold on its own line with the description under it, as spaced rows in a scrollable area with fades at
   the top and bottom; its title and **Get started** button stay visible. No other Markdown,
   links, emoji, introductory paragraph or version number in the body.
   Translate the approved bullets naturally into each of those languages, and escape XML correctly. Keep
   `whats_new_title` as the localized title with its `%1$s` version placeholder. Replace the previous message rather than
   appending history.
   **Empty notes are valid:** when the user wants no notes for a very small release, or there is no user-facing
   change to announce, explicitly set `<string name="whats_new_message"></string>` in **every one** of those files. Never leave
   the previous release's text behind. Blank or whitespace-only messages suppress the dialog; the app still records
   the version as handled. The first installed version is always skipped, whatever its message contains.

   **The highlighted card** above the bullets is for one thing a release sets apart, such as something to get from the
   website. It is **only there when the user asks for one**: never propose or add one unasked. It is `whats_new_card_title`,
   `whats_new_card_message`, and `whats_new_card_button` in every `strings.xml`, and the page its button opens,
   `WHATS_NEW_CARD_URL` in `WhatsNewCard.kt` (a page of campfire-songbook.com, or a `/s/#2.site…` link to a
   zip it offers, which the app imports without leaving it; live before the release), with `WHATS_NEW_CARD_PAINTING`
   beside it (a drawable the card stands on, or null for the plain card; emptied with the texts).
   - **Asked for one:** a title of a few words, one sentence, and a button of two or three words saying what it leads to;
     an empty button text leaves the button out. Show the English texts and the address with the changelog of step 7, and
     once approved translate them into every language as the bullets are. Naming no platform applies to it too.
   - **Not asked for one:** a card belongs to one release. If its English texts are the same at the last tag
     (`git show <last tag>:presentation/resources/src/commonMain/composeResources/values/strings.xml`), it is the last
     release's: empty all three strings in **every** file. If they were written since that tag, it was made for this
     release: keep it, and show it with the changelog of step 7.
   - The card is not a change: it is in neither the GitHub notes nor the stores' blocks unless the user asks.
     With an empty changelog the dialog shows for the card alone.

   Once every `strings.xml` holds its final message, start the baseline profile recording (step 10) in the
   background, so it runs while the store listings are updated.

9. **Update the store listings, only where the release changed what they say.** `documentation/store-listings/` holds
   a folder per store (`google-play/`, `app-store/`, `mac-app-store/`, `microsoft-store/`) with a file per language of
   the app (`en.md`, `de.md`, …): the source of truth for every field of that store's listing, one fenced block per
   field, which the release itself writes into every store's console (`.github/scripts/store_listings.py` reads them,
   each store's workflow writes them). Work out the English files (`<store>/en.md`) first: read each whole, rules note
   first, and check every claim against the feature clusters of step 3:
   - **Edit only what the release made untrue or incomplete**: a new feature worth a line, a removed or renamed one, a
     changed count (instruments, sounds, colors, languages), a new platform behavior. A release that changes nothing a
     listing describes leaves the file untouched; never reword for its own sake.
   - **Anything new that reaches the network** (root `CLAUDE.md`, "Privacy: what reaches the network") updates the
     description's privacy paragraph in every file, the App Review notes' network paragraph, and the Mac file's
     `network.client` justification. A new entitlement in `app/desktop/app-store.entitlements` gets its own App Sandbox
     Information entry; a new permission or background mode gets a review-notes paragraph like the microphone's.
   - **The App Review notes' "New in <version>" section** (`app-store/en.md`, `mac-app-store/en.md`) lists the release's new
     features and where to find them. Rewrite it for a release with new features; remove it for one without. **Trace
     every location in the code** (the label's string, the composable that shows it, how that screen or sheet opens),
     never from a string's name, and use the platform's verbs (tap on iOS, click on the Mac).
   - **The promotional text** (`app-store/<language>.md`, `mac-app-store/<language>.md`) names the newest release's headline features;
     rewrite it when the release has new ones, leave it for a patch.
   - **Each store's rules** (the note at the top of its file): its field limits, Apple's no links and no other
     platforms, wording that belongs to that platform only. **Never name a competing app**, even where the code does
     (an importer's name): "other songbook apps". Count every edited field with a real interpreter (Python's `len()`,
     bytes for Apple's keywords) against the limit in its heading (`.github/scripts/check_store_listings.py` checks
     every field with a limit in its heading, in every language).
   - **Every other language follows in the same step** (`<store>/<code>.md`, holding only the fields that store keeps
     per language; the App Review notes, the Mac's sandbox information, and the URLs stay English only): each English
     field the step changed is changed in every language's file of that store, in the app's own words for that
     language (its `values-<code>/strings.xml`), keywords researched for the language rather than translated, and the
     Play title, the App Store name, and the Microsoft title kept equal to the website's title in that language
     (`i18n/<code>.json` of the CampfireWebsite repository, key `Campfire: Songbook &amp; Chords`). One subagent per
     language, all in one message, each handed the English diff of this step and its language's four files; then run
     `.github/scripts/check_store_listings.py` and fix every failure.

   Keep the four descriptions saying the same thing in each platform's words. Apple's fields other than the
   promotional text change only with a version submitted for review. What the files say is what ships: the release
   overwrites every listing's text in the consoles, so an edit made in a console is lost unless it is in the files
   too. The images are the release's too, when its description says `screenshots: true` (below); the ones
   `.github/scripts/store_images.py` lists as `MANUAL` and the fields `store_listings.py` lists as `MANUAL` (the Mac's
   App Sandbox Information) stay by hand. A new language's Microsoft title is reserved in Partner Center before the
   release that first writes its listing. Run
   `.github/scripts/store_listings.py --check` too.

10. **Always regenerate Android baseline profiles, started at the end of step 8**, never before the changelog is
   approved and the in-app message is written in every language, so the recording builds the app as it ships. Every
   code change made while preparing the release must be in place by then; if anything under `presentation`, `app` or
   the shared modules changes after a recording (a fix the listings review turns up, a new string key), record it
   again. Run it with
   `run_in_background` and keep reviewing; check its result when it reports back. Follow `tools/baseline-profile/CLAUDE.md`'s recording procedure:
   use an English emulator (boot `Resizable_Experimental` if needed), wait for it to finish booting, and select it
   explicitly with `ANDROID_SERIAL` when several devices are connected. Uninstall `com.pandulapeter.campfire` only
   from that recording emulator if present, to start with a fresh library and avoid signing conflicts; never
   uninstall the `.debug` app or touch a user's physical device. Run:
   ```bash
   ./gradlew :app:android:generateBaselineProfile
   ```
   Verify that both `baseline-prof.txt` and `startup-prof.txt` in
   `app/android/src/main/generated/baselineProfiles` are nonempty and include app rules; the baseline profile must
   also contain `androidx/navigation3` and `org/koin` rules. Leave both generated files in the working tree for
   review with the localized messages. Run this even for empty notes and releases without startup changes; never
   move generation into publishing CI. If recording is blocked, finish the resources and draft, report the exact
   blocker and command still needed, and do not claim the release preparation is complete.

11. **Write the draft** to `.release-notes/<version>.md` (create the directory; `/.release-notes/` is
   gitignored, so these scratch files stay untracked). The file's contents are the release body and
   nothing else — no preamble, no headings above the bullets, no "generated by", no meta commentary —
   then the store badges and the hidden store block described below, with a `whats-new` block for every language of the
   app. For empty notes omit the visible bullets and leave every `whats-new` block empty; still include the store badges
   and every store-control comment. Never write a second draft file.
   The tracked resources and generated profiles above are required changes, not extra drafts. Then tell the
   user, briefly:
   - whether the in-app message and its card were updated or cleared, and whether both Android profiles were regenerated;
   - each `whats-new` block's character count;
   - which store listing files changed (each edited field, with its count), or that none needed a change, and that
     the release writes them into every store; that `<!-- <store> listings: false -->` leaves a store's listing as it
     is in its console (only the notes are written then), for a listing being reworked there;
   - the path, and that the file is a throwaway to delete after pasting;
   - to paste **all of it** into the description of a new release tagged `<version>` on the commit
     that carries that `campfire.versionName` (`publish-all.yml` refuses a tag that disagrees with it), with
     "Set as a pre-release" left off, since a pre-release ships nothing;
   - that **publishing the release is what ships it**: `publish-all.yml` sends the builds to Play and the
     website, submits the iOS and macOS builds for App Review and the Windows build for Microsoft Store
     certification (each published as soon as it passes), and attaches the Linux packages to the release
     itself — so the notes list no downloads beyond the fixed store badges at their bottom.

12. **Where the draft says `screenshots: true`, have every image rendered before the release exists.** A push renders the
    scenes in English on Linux alone (`tests.yml`), which shows neither a label only one language breaks, nor Apple's
    chrome, nor the framing. Once the version's commit is pushed, tell the user to run it (or run it if they ask), and
    not to publish before it has passed:
    ```bash
    gh workflow run screenshots.yml --ref main -f part=all
    ```
    It takes about an hour, three of the account's five macOS runners, and publishes nothing.

13. **Do not create the tag or the release, and never commit the release-notes draft** (it is pasted into GitHub,
    not kept). The resources, listings, and generated profiles are committed and landed as the `commit-messages`
    skill says; the version's tag must include them before publishing.

## Writing the changelog

The in-app message, the GitHub notes and the stores' block are one changelog in three formats: the same
bullets, in the same order, with the same wording (the stores' block drops bullets and second sentences to fit, and
never rewords them longer). These rules apply to all three, but for the GitHub notes' licence to name platforms (Style — the GitHub
release body).

**Six bullets at most**, however big the release. A patch has one to three. When there are more than six
candidates, merge the related ones (one bullet per area, not per commit) and drop the least important rather than
squeezing them in; a fix that is not worth its own bullet goes into the bullet of the feature it touches, or
nowhere. Never pad a small release up to six: six is a ceiling, not a budget to fill. A minor convenience (one
more Settings row, a sharing option) or a change only one platform's few users meet (a Linux package format) gets no
bullet, even with room left; four strong bullets beat six where the last two dilute them.

**Each bullet is a headline and one to three short sentences.** The test of every one is that a musician who has not
seen the change understands it at the first reading, for even the owner, who knows the release, could not decipher notes
written as keywords set side by side.
- The **headline** names the change in at most six words, the way the app names it (a Settings row, a menu
  entry, a screen): `Export a setlist as a zip`, not `Better sharing`. A change to how something looks is
  named by the thing in words any user knows (`Improved tab appearance`), and the description says what it looks
  like now (`Tabs are drawn like sheet music, with ruled strings and bold fret numbers.`), not by a craft term
  (`engraved`) or a comparison the user must decode (`Tabs drawn like sheet music`).
- **Lead with what most users notice.** When a cluster holds several changes, the headline and the start of the
  description are the one an average user meets (chords numbered from the key a song's chords suggest), never a
  side detail (a preference's new default). A changed default that existing users will not notice (a minor
  switch, off for those who never asked for it) is left out entirely rather than headlined.
- **An area that improved in many small ways is named as the area** (`PDF import improvements`), and its
  description names what now comes through, without words that promise completeness (`whole`, `intact`,
  `exactly`, `as it was`): a round trip that is better but not lossless must not read as lossless.
- The **description** is made of **whole sentences, each with a subject and a verb and each about one change**: what is
  different now, then what that lets the user do or spares them — the concrete benefit, not an adjective. None is
  longer than 25 words, and a bullet has 45 at most. Never a list of nouns after a colon, a clause hung on with "and",
  or a sentence that needs another one to make sense. Say what a new thing is before saying how it behaves, and use no
  name the app gives it (`the Automatic layout`) without saying what it does.
- **Changes that belong together share a bullet under a plain name for what they have in common, with a sentence for
  each.** Two that only happen to be on the same screen are two bullets, or one of them is left out: a headline that
  needs an "and" between two different features is the sign. The owner's own pair:
  - Wrong: `Closer columns and an automatic layout: Columns and sections stay close together, and the new Automatic
    layout picks pages or one scrolling column by the window's width.`
  - Right: `Song layout improvements: A new option lets the app switch between pages and continuous scrolling by itself,
    depending on the size of the window. The gaps between sections and columns are smaller, so more of the song fits
    on the screen.`

**Say what changed and why it is better — no more, no less.**
- Describe the change as a fact a user can check in the app: `Songs now open where you left off.` A claim
  about quality (`faster`, `smoother`, `more reliable`) is allowed only when the diff gives it a concrete
  meaning, and then states it: `Large libraries open without the long pause on the launch screen.`
- **No marketing words**: never `powerful`, `seamless`, `effortless`, `amazing`, `brand-new`, `exciting`,
  `revamped`, `supercharged`, `game-changing`, `beautiful`, `stunning`, `lightning-fast`, `enhanced experience`,
  `take … to the next level`, `we're thrilled`, `you'll love`. No exclamation marks, no emoji.
- **No vague bullets either**: never `various improvements`, `bug fixes and performance improvements`,
  `minor tweaks`, `polish`. A fix is described by what used to go wrong and no longer does:
  `Imported Word documents no longer lose their last page.` If that cannot be said in one sentence, the fix
  is left out.
- **Don't undersell**: a change that alters how people use the app every day is said plainly at the top,
  with its real benefit, not buried as `small improvements to the editor`. A new capability is called new.
- Address the user as `you` where it reads naturally; no `we`, no developer vocabulary, no version numbers.
- **No bullet of the in-app message or the stores' blocks names a platform** (Android, iOS, macOS, Windows, Linux, the web, or a system version such as
  `Android 12`): every platform's store and app shows the same message, so a platform's name reads as noise or as a
  promise to everyone else. Say what changed without it (`Shuffle works reliably`, not `Shuffle works on Android`),
  or leave out a change only one platform meets when it cannot be said that way. The GitHub notes are the exception.

**Never claim more than the app does — say a feature's limits.** Read each headline as a user who has not
seen the diff: if it makes them expect something the app does not do, the description says what it does not do
yet, in a clause (`ABC tunes are imported as chord grids with the tune kept as text; sheet music is not drawn
yet.`). Check every claim against the code, not the commit subject: an importer that keeps a block as text does
not "support" that notation, a setting only on some platforms is not promised to everyone, an option that only hides does not
delete. A limit worth stating is one a user would otherwise run into and think a bug.

**Sort by importance from the user's perspective**, never by commit count, diff size, or chronology. Rank
each cluster by three questions, in order: how many users meet it (everyone who opens a song, or only those
who use one importer), whether they notice it without looking for it (what every song page shows, versus a
new switch in Settings), and how much it changes what they do (a different way of working, versus one tap
saved). What changes how people read and play songs every day comes first, then getting songs in and out,
then new capabilities, then conveniences. A new button, menu entry, or option ranks below any change to what
people see on every song, and goes inside its area's bullet rather than taking one of its own; a niche
format or a narrow option is last, even when it took the most work. Before writing, read the list top to
bottom and check that no bullet below is one more users would miss than a bullet above it.

Examples of the tone:

| Too much | Too little | Right |
|---|---|---|
| **A stunning new reading experience**: Enjoy your songs like never before with our completely revamped song view! | **Song view changes**: Various improvements. | **Columns on wide screens**: Long songs are set in several columns, so a tablet shows a whole song without scrolling. |
| **Lightning-fast sync**: Sync is now blazing fast and super reliable. | **Sync fixes**: Fixed some issues. | **Faster first sync**: Connecting a large library uploads several files at once instead of one by one. |

## Style — the GitHub release body

Mirror the existing releases:

- **A flat list of `-` bullets.** No sections, no grouping by type, no "Bug fixes" / "Features"
  headings.
- **The bullets of Writing the changelog**, at most six, in the same order and words as the in-app message,
  each `- **Headline**: Description.` — the headline with no trailing period, the description in whole sentences.
- **They may say more than the in-app message**: the GitHub notes alone may name the platforms a change is limited
  to (`Shuffle works on Android, and deleted songs no longer linger on Android 12 and older.`) and add a detail the
  message has no room for, the headline and the rest of the sentence staying the message's.
- **Plain language, the user's vocabulary.** "Sync your library through your own Dropbox folder", not
  "Implement `SyncEngine` batching". Name features the way the app names them in Settings.
- **Link where a link helps** — the web build (`[here](https://campfire-songbook.com/app/)`), the
  ChordPro site, a contributor's profile — in the markdown style the existing notes use.
- **Thank outside contributors inline.** Find them with `git log <last tag>..HEAD --format='%an' | sort -u`
  and credit anyone who is not the maintainer (Pandula Péter).
- **Say so plainly when something was removed or now works differently**, so nobody is surprised — e.g.
  the editor's auto save being taken out.
- **Always end the visible notes with the store badges**, after the bullets and a blank line, exactly as the README's
  "Get Campfire" section has them but with each image's address made absolute (a release body does not resolve the
  README's relative paths), all on one line, separated by single spaces, so they render side by side rather than one
  under another. Copy them from `README.md` when writing the draft, so a store added or moved there is carried over;
  as of this writing they are:

  ```html
  <a href="https://play.google.com/store/apps/details?id=com.pandulapeter.campfire"><img src="https://raw.githubusercontent.com/pandulapeter/campfire/main/documentation/images/badge_android.png" alt="Campfire for Android" height="32px" /></a> <a href="https://apps.apple.com/app/id6815160850"><img src="https://raw.githubusercontent.com/pandulapeter/campfire/main/documentation/images/badge_ios.png" alt="Campfire for iOS and iPadOS" height="32px" /></a> <a href="https://apps.apple.com/app/id6815160850"><img src="https://raw.githubusercontent.com/pandulapeter/campfire/main/documentation/images/badge_macos.png" alt="Campfire for macOS" height="32px" /></a> <a href="https://apps.microsoft.com/detail/9MSR62F288M1"><img src="https://raw.githubusercontent.com/pandulapeter/campfire/main/documentation/images/badge_windows.png" alt="Campfire for Windows" height="32px" /></a> <a href="https://github.com/pandulapeter/campfire/releases/latest"><img src="https://raw.githubusercontent.com/pandulapeter/campfire/main/documentation/images/badge_linux.png" alt="Campfire for Linux" height="32px" /></a> <a href="https://campfire-songbook.com/app/"><img src="https://raw.githubusercontent.com/pandulapeter/campfire/main/documentation/images/badge_web.png" alt="Campfire in the browser" height="32px" /></a>
  ```

## Style — the store "what's new"

`publish-all.yml` reads the stores' "what's new" text out of the release body itself, from HTML comments that
the rendered release page does not show. They go at the very end of the draft, after a blank line, and
all of them are always written:

```
<!-- whats-new en
- bullet one
- bullet two
-->
<!-- whats-new de
- erster Punkt
- zweiter Punkt
-->
…one block for each other language, then:
<!-- play-store update-priority: 0 -->
<!-- play-store submit: true -->
<!-- app-store submit: true -->
<!-- mac-app-store submit: true -->
<!-- play-store listings: true -->
<!-- app-store listings: true -->
<!-- mac-app-store listings: true -->
<!-- microsoft-store listings: true -->
<!-- screenshots: false -->
```

- **`whats-new en`** is the changelog every store gets, not Play's alone — the App Store and the Mac App
  Store read the same block as the "What's New" of the version submitted for review, and the Microsoft Store
  as the "What's new in this version" of its submission — so nothing in it may
  be about one store, assume one platform, or name one (Writing the changelog). The
  release's bullets, only the ones a store visitor would care about most, in the same voice as the GitHub notes, one
  per line as `- Headline: Description.` (without the bold). **Each keeps whole sentences**: what does not fit is the
  least important bullet, which is dropped, or a bullet's second sentence, never the verbs. Three bullets that are
  understood beat six that are not. Keep the English under about 400 characters, since every translation is longer.
- **A `whats-new` block for every other language of the app**, right after the English one, in the order of the
  `values-*` folders by code (list them as step 8 does, never from memory), each named by its folder's code. **A block is named by the language alone, never with a country** (`fr`, not `fr-FR`):
  `release_description.py` stops a release whose tag names one, and each store's script fills in every locale of that
  language the store has (Play's `fr-FR` and `fr-CA`, Apple's plain `ro`). Each is that language's store notes,
  passed to the stores exactly as the English block is: the same bullets as the English block, in the same order,
  each one's headline the in-app message's headline in that language (step 8's `whats_new_message`) and its
  description the same sentences as the English block keeps, in the
  language's own punctuation (French puts a space before the colon). Every rule of this section holds for each block,
  the 500 characters and the whole sentences included: where a language does not fit, the English block is shortened by a
  bullet or a sentence and every other with it, so that all say the same; count each block with a real interpreter. The blocks are shown with their counts in step
  11's report. `release_description.py` stops a release with a block in a language the app does not have, and a
  language without a block gets the English.
- **500 characters at most**, newlines included — Play's limit, the tightest of the stores. Check it with
  a real interpreter (e.g. Python's `len()` on the text between the comment's first line and its `-->`),
  not by eyeballing it, and report the count back. Over the limit, drop a bullet or a sentence (in every language alike)
  rather than squeeze the wording into keywords.
- **An empty block is allowed** for a small release with no notes, but then every store gets the visible release notes
  with their markdown and HTML (the store badges) stripped, or "Bug fixes and improvements." where there are none (`release_description.py`'s
  fallback); say so when reporting back.
- **No markdown**: no links, no bold, no backticks. Plain `-` bullets and plain text only. Nothing in the
  block may contain `-->`.
- **`play-store update-priority`** is Play's in-app update priority. Always write it, with **0** unless the user asked for something else, so the user can see
  it and change it before publishing; what each number does is in `:presentation:feature-settings`' `ui/update/CLAUDE.md`.
  Never pick a number above 0 on your own; mention the line when reporting back, so a release that fixes
  something serious can be raised before it is published.
- **`<store> submit`** says, per store, whether the release is sent for review (`true`) or only uploaded and left
  as a draft there (`false`), to be looked over and sent from the store's console. The Microsoft Store has no such
  switch: it is always submitted, and a `microsoft-store submit` line stops the release. Always write all three, **`true`**
  unless the user asked otherwise, so they can see them and flip one before publishing; anything but
  `true` or `false` stops the release. Mention them when reporting back.
- **`screenshots`** renders every store image, the website's screenshots, and the README banners from the tag and
  publishes them (`.github/CLAUDE.md`). Write **`true`** when a language was added since the last release (a
  `values-*` folder the previous tag lacks: `git ls-tree -d --name-only <previous tag>:presentation/resources/src/commonMain/composeResources`, or
  `presentation/src/commonMain/composeResources` for a tag from before `:presentation` was split)
  — **`false` then stops the release before any build** — or when the release changes what any shot shows (a screen,
  a string on one, the library in `tools/screenshots/library/`, `ListingShots.kt`, `Website.kt`, `Banners.kt`,
  `Compositions.kt`, or the `screenshot-texts`); else **`false`**. Say which and why when reporting back. With a new
  language, every store's `listings` must stay `true` too, or the release stops.
- **Nothing misspelt is taken as absent** (see `.github/CLAUDE.md`): a misspelt store name or comment stops
  the release, so write the four store names exactly as above.

Where `publish-android.yml` is dispatched by hand instead, its `release_notes` input is a single-line
field that takes the same text with a literal `\n` for every line break.
