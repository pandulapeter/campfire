/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import java.io.File
import java.time.LocalDate

/** The song the promo video's music is (`tools/promo-video/soundtrack.cho`), as the app's screens in it read it. */
private val promoSong: String by lazy {
    File(requireNotNull(System.getProperty("campfire.screenshots.promoSong")) { "Run the tool through Gradle, which sets the promo video's song." }).readText()
}

/** The song up to the end of its first grid, what the soundtrack opens with: the Backing screen's draft. */
internal val promoDraft: String by lazy { promoSong.substringBefore(GRID_END) + GRID_END + "\n" }

/** The song's own style, the one it opens with and plays its chorus in. */
internal const val PROMO_STYLE = "Sleigh ride"

internal const val PROMO_SONG = "james_lord_pierpont-jingle_bells.cho"
internal const val SILENT_NIGHT = "christmas-silent_night.cho"
internal const val CHRISTMAS_SETLIST = "christmas_eve_by_the_fire.setlist.json"
internal const val CHRISTMAS_TAG = "Christmas"

/**
 * The promo video's songs, all in the public domain, and a setlist of them, written into its shots' libraries. Jingle
 * Bells plays the soundtrack's own style over the chords of the soundtrack's chorus, written here before its key change.
 */
internal val christmasLibrary: Map<String, String> by lazy {
    songs.associate { (file, text) -> "library/songs/$file" to text } + ("library/setlists/$CHRISTMAS_SETLIST" to setlist())
}

private fun setlist() = """{
    "title": "Christmas Eve by the Fire",
    "description": "Bells for the kids, mulled wine for the band.",
    "date": "${LocalDate.now().plusDays(DAYS_TO_CHRISTMAS_EVE)}",
    "isCountdownShown": true,
    "songs": [${SETLIST.joinToString { "{\"file\": \"$it\"}" }}]
}"""

private fun christmasSong(file: String, title: String, artist: String, key: String, tempo: Int, time: String, body: String) = file to """{title: $title}
{artist: $artist}
{key: $key}
{tempo: $tempo}
{time: $time}
{duration: 2:30}
{tag: $CHRISTMAS_TAG}
{meta: language en}
""" + body.trimStart('\n') + "\n"

private val songs: List<Pair<String, String>> by lazy {
    listOf(
        christmasSong(file = PROMO_SONG, title = "Jingle Bells", artist = "James Lord Pierpont", key = "C", tempo = 160, time = "4/4", body = jingleBells()),
        christmasSong(file = SILENT_NIGHT, title = "Silent Night", artist = "Franz Xaver Gruber", key = "C", tempo = 84, time = "3/4", body = SILENT_NIGHT_BODY),
        christmasSong(file = "christmas-joy_to_the_world.cho", title = "Joy to the World", artist = "Isaac Watts", key = "D", tempo = 120, time = "4/4", body = """
[D]Joy to the world, the [A]Lord is [D]come
"""),
        christmasSong(file = "christmas-o_holy_night.cho", title = "O Holy Night", artist = "Adolphe Adam", key = "C", tempo = 66, time = "6/8", body = """
[C]O holy night, the [F]stars are brightly [C]shining
"""),
        christmasSong(file = "christmas-hark_the_herald_angels_sing.cho", title = "Hark! The Herald Angels Sing", artist = "Felix Mendelssohn", key = "F", tempo = 112, time = "4/4", body = """
[F]Hark! The herald [C]angels [F]sing
"""),
        christmasSong(file = "christmas-we_wish_you_a_merry_christmas.cho", title = "We Wish You a Merry Christmas", artist = "Traditional English", key = "G", tempo = 150, time = "3/4", body = """
We [G]wish you a merry [C]Christmas
"""),
        christmasSong(file = "christmas-o_christmas_tree.cho", title = "O Christmas Tree", artist = "Ernst Anschütz", key = "F", tempo = 100, time = "3/4", body = """
O [F]Christmas tree, O [C7]Christmas [F]tree
"""),
        christmasSong(file = "christmas-the_first_noel.cho", title = "The First Noel", artist = "Traditional English", key = "D", tempo = 96, time = "3/4", body = """
The [D]first No[A]el the [G]angel did [D]say
"""),
        christmasSong(file = "christmas-god_rest_ye_merry_gentlemen.cho", title = "God Rest Ye Merry, Gentlemen", artist = "Traditional English", key = "Em", tempo = 126, time = "4/4", body = """
God [Em]rest ye merry, [C]gentlemen, let [B7]nothing you dismay
"""),
    )
}

private fun jingleBells() = promoDraft.substringAfter(HEADER_END).substringBefore(GRID_START).trim().let { style -> "{x_campfire_style: $PROMO_STYLE}\n$style\n" } + """
{start_of_grid: Chorus}
{x_campfire_hidden}
| C | Am | C . G . | C |
| F | C | D7 | G7 |
| C | Am | C . G . | C . C7 . |
| F | C | G7 | C |
{end_of_grid}

{start_of_chorus}
[C]Jingle bells, [Am]jingle bells,
[C]Jingle [G]all the [C]way!
[F]Oh, what fun it [C]is to ride
In a [D7]one-horse open [G7]sleigh, hey!
[C]Jingle bells, [Am]jingle bells,
[C]Jingle [G]all the [C]way! [C7]
[F]Oh, what fun it [C]is to ride
In a [G7]one-horse open [C]sleigh!
{end_of_chorus}

{start_of_verse: Verse 1}
[C]Dashing through the snow
In a one-horse open [F]sleigh,
[Dm]O'er the fields we [G7]go,
Laughing all the [C]way.
Bells on bobtails ring,
Making spirits [F]bright,
What [Dm]fun it is to [G7]ride and sing
A sleighing song to[C]night! [G7]
{end_of_verse}

{start_of_verse: Verse 2}
A [C]day or two ago
I thought I'd take a [F]ride,
And [Dm]soon Miss Fanny [G7]Bright
Was seated by my [C]side.
The horse was lean and lank,
Misfortune seemed his [F]lot,
He [Dm]got into a [G7]drifted bank
And we, we got up[C]sot. [G7]
{end_of_verse}
"""

private const val SILENT_NIGHT_BODY = """
{start_of_verse: Verse 1}
[C]Silent night, holy night,
[G7]All is calm, [C]all is bright
[F]Round yon Virgin [C]Mother and Child.
[F]Holy Infant so [C]tender and mild,
[G7]Sleep in heavenly [C]peace,
Sleep in [G7]heavenly [C]peace.
{end_of_verse}

{start_of_verse: Verse 2}
[C]Silent night, holy night,
[G7]Shepherds quake [C]at the sight.
[F]Glories stream from [C]heaven afar,
[F]Heavenly hosts sing [C]Alleluia;
[G7]Christ the Savior is [C]born,
Christ the [G7]Savior is [C]born.
{end_of_verse}

{start_of_verse: Verse 3}
[C]Silent night, holy night,
[G7]Son of God, [C]love's pure light
[F]Radiant beams from [C]Thy holy face,
[F]With the dawn of re[C]deeming grace,
[G7]Jesus, Lord, at Thy [C]birth,
Jesus, [G7]Lord, at Thy [C]birth.
{end_of_verse}
"""

/** The setlist's songs, the fifth of them the one the video's clip drags to third place. */
private val SETLIST = listOf(
    "christmas-joy_to_the_world.cho",
    "christmas-hark_the_herald_angels_sing.cho",
    "christmas-we_wish_you_a_merry_christmas.cho",
    "christmas-o_holy_night.cho",
    PROMO_SONG,
    SILENT_NIGHT,
)

/** The day the video is published, which its screens show whatever day they are recorded on, and the days left then to its setlist. */
internal const val PUBLISHED_DAY = "Fri Dec 18"
private const val DAYS_TO_CHRISTMAS_EVE = 6L

private const val HEADER_END = "{x_campfire_style: $PROMO_STYLE}\n"
private const val GRID_START = "{start_of_grid"
private const val GRID_END = "{end_of_grid}"
