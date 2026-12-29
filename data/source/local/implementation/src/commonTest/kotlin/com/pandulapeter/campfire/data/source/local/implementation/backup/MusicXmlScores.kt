/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

/** Small MusicXML scores written for the tests, the way notation programs lay one out. */
internal object MusicXmlScores {

    const val DOCTYPE = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<!DOCTYPE score-partwise PUBLIC " +
        "\"-//Recordare//DTD MusicXML 4.0 Partwise//EN\" \"http://www.musicxml.org/dtds/partwise.dtd\">\n"

    /** Each of [parts] is the XML inside its measures, one after the other; the part names are [names]. */
    fun score(vararg parts: List<String>, title: String? = "Lantern Song", composer: String? = "Anna Bell", header: String = "", names: List<String> = parts.indices.map { "Part ${'A' + it}" }) = buildString {
        append(DOCTYPE).append("<score-partwise version=\"4.0\">")
        title?.let { append("<work><work-title>$it</work-title></work>") }
        append("<identification>")
        composer?.let { append("<creator type=\"composer\">$it</creator>") }
        append("$header</identification><part-list>")
        names.forEachIndexed { index, name -> append("<score-part id=\"P${index + 1}\"><part-name>$name</part-name></score-part>") }
        append("</part-list>")
        parts.forEachIndexed { index, measures ->
            append("<part id=\"P${index + 1}\">")
            measures.forEachIndexed { number, measure -> append("<measure number=\"${number + 1}\">$measure</measure>") }
            append("</part>")
        }
        append("</score-partwise>")
    }

    /** Four divisions a quarter note, so a sixteenth is one. */
    fun attributes(fifths: Int = 0, mode: String = "major", time: String = "4/4", clef: String = "G2", more: String = "") =
        "<attributes><divisions>4</divisions><key><fifths>$fifths</fifths><mode>$mode</mode></key>" +
            "<time><beats>${time.substringBefore('/')}</beats><beat-type>${time.substringAfter('/')}</beat-type></time>$more" +
            "<clef><sign>${clef[0]}</sign><line>${clef[1]}</line></clef></attributes>"

    /** The note [pitch] names (`F#4`, `Bb3`; `r` a rest), [length] divisions long, with [more] of its elements after its shape. */
    fun note(pitch: String, length: Int, more: String = "", isChord: Boolean = false, voice: Int = 1, staff: Int = 1): String {
        val type = mapOf(1 to "16th", 2 to "eighth", 3 to "eighth", 4 to "quarter", 6 to "quarter", 8 to "half", 12 to "half", 16 to "whole")[length]
        return "<note>" + (if (isChord) "<chord/>" else "") + pitchOf(pitch) + "<duration>$length</duration>" + tieOf(more) + "<voice>$voice</voice>" +
            (type?.let { "<type>$it</type>" } ?: "") + (if (length in setOf(3, 6, 12)) "<dot/>" else "") + "<staff>$staff</staff>$more</note>"
    }

    fun pitchOf(pitch: String): String {
        if (pitch == "r") return "<rest/>"
        val alter = pitch.count { it == '#' } - pitch.count { it == 'b' }
        return "<pitch><step>${pitch[0]}</step>" + (if (alter == 0) "" else "<alter>$alter</alter>") + "<octave>${pitch.last()}</octave></pitch>"
    }

    private fun tieOf(more: String) = if ("<tied type=\"start\"/>" in more) "<tie type=\"start\"/>" else ""

    const val TIED = "<notations><tied type=\"start\"/></notations>"

    fun lyric(text: String, verse: Int = 1, syllabic: String = "single", more: String = "") =
        "<lyric number=\"$verse\"><syllabic>$syllabic</syllabic><text>$text</text>$more</lyric>"

    fun harmony(root: String, kind: String = "major", more: String = "") =
        "<harmony><root><root-step>${root[0]}</root-step>" + (if (root.length > 1) "<root-alter>${if (root[1] == '#') 1 else -1}</root-alter>" else "") +
            "</root><kind>$kind</kind>$more</harmony>"

    fun backup(length: Int) = "<backup><duration>$length</duration></backup>"

    /** Two verses with chords over a melody whose first verse runs over a word broken between two notes. */
    val LEAD_SHEET = score(
        listOf(
            attributes(fifths = 1) + "<direction><direction-type><metronome><beat-unit>quarter</beat-unit><per-minute>96</per-minute></metronome></direction-type></direction>" +
                harmony("G") + note("G4", 8, lyric("1. Lan", syllabic = "begin") + lyric("2. Eve", verse = 2, syllabic = "begin")) +
                note("A4", 4, lyric("tern", syllabic = "end") + lyric("ning", verse = 2, syllabic = "end")) + note("B4", 4, lyric("light") + lyric("falls", verse = 2)),
            harmony("D", "dominant") + note("F#4", 8, lyric("burns") + lyric("down", verse = 2)) +
                harmony("E", "minor") + note("G4", 8, lyric("low") + lyric("slow", verse = 2)) + "<barline location=\"right\"><bar-style>light-heavy</bar-style></barline>",
        ),
        header = "<creator type=\"lyricist\">Tom Gray</creator>",
    )

    /** A piano's two staves in A flat, accidentals held by a tie, cancelled, and repeated in another octave, and a clef change. */
    val PIANO = score(
        listOf(
            attributes(fifths = -4, more = "<staves>2</staves>").replace("<clef>", "<clef number=\"1\">").replace("</attributes>", "<clef number=\"2\"><sign>F</sign><line>4</line></clef></attributes>") +
                note("Ab4", 4) + note("C5", 4, isChord = true) + note("A4", 4) + note("A5", 4) + note("F#4", 4, TIED) +
                backup(16) + note("Eb5", 16, voice = 2) + backup(16) + note("Ab2", 8, voice = 5, staff = 2) + note("Eb3", 8, voice = 5, staff = 2),
            note("F#4", 4) + note("F4", 4) + note("D4", 8) + backup(16) + "<forward><duration>8</duration><voice>2</voice></forward>" + note("Bb4", 8, voice = 2) +
                backup(16) + note("Db3", 8, voice = 5, staff = 2) + "<attributes><clef number=\"2\"><sign>G</sign><line>2</line></clef></attributes>" + note("Db4", 8, voice = 5, staff = 2),
        ),
        names = listOf("Piano"),
    )

    /** Triplets of eighths and of a quarter and an eighth, a dotted figure, and a note no single shape holds. */
    val RHYTHMS = score(
        listOf(
            attributes().replace("<divisions>4</divisions>", "<divisions>12</divisions>") +
                triplet("C5", 4, "eighth", "start") + triplet("D5", 4, "eighth") + triplet("E5", 4, "eighth", "stop") +
                triplet("F5", 8, "quarter", "start") + triplet("G5", 4, "eighth", "stop") +
                "<note>${pitchOf("A5")}<duration>9</duration><type>eighth</type><dot/></note><note>${pitchOf("B5")}<duration>3</duration><type>16th</type></note>" +
                "<note><rest/><duration>12</duration><type>quarter</type></note>",
            "<note>${pitchOf("C4")}<duration>30</duration></note><note>${pitchOf("C4")}<duration>18</duration></note>",
        ),
    )

    private fun triplet(pitch: String, length: Int, type: String, mark: String? = null) =
        "<note>${pitchOf(pitch)}<duration>$length</duration><type>$type</type><time-modification><actual-notes>3</actual-notes><normal-notes>2</normal-notes></time-modification>" +
            (mark?.let { "<notations><tuplet type=\"$it\"/></notations>" } ?: "") + "</note>"

    /** A clarinet in B flat, written in D, over a tenor staff that sounds an octave under its clef and a drum. */
    val TRANSPOSED = score(
        listOf(attributes(fifths = 2, more = "").replace("</attributes>", "<transpose><diatonic>-1</diatonic><chromatic>-2</chromatic></transpose></attributes>") + harmony("D") + note("F#5", 8) + harmony("A", "dominant") + note("C5", 8)),
        listOf(attributes().replace("</clef>", "<clef-octave-change>-1</clef-octave-change></clef>") + note("E3", 16)),
        listOf(
            attributes().replace("<sign>G</sign>", "<sign>percussion</sign>") +
                "<note><unpitched><display-step>F</display-step><display-octave>4</display-octave></unpitched><duration>16</duration><type>whole</type></note>",
        ),
        names = listOf("Clarinet", "Tenor", "Drums"),
    )

    /** A score playing its opening tempo without showing it: a bar of 2/4 at another one, words played at one from inside a bar, and that one stated again. */
    val TEMPOS = tempos(metronome("quarter", 40) + note("G5", 16))

    /** That score, and the ways it can play a tempo it does not show. */
    val HIDDEN_TEMPOS = listOf(
        "<sound tempo=\"120\"/>",
        metronome("quarter", 120).replace("<metronome>", "<metronome print-object=\"no\">"),
        "<direction><direction-type><words/></direction-type><sound tempo=\"120\"/></direction>",
    ).map { hidden -> tempos(hidden + note("G5", 16)) }

    private fun tempos(lastMeasure: String) = score(
        listOf(
            attributes() + "<sound tempo=\"120\"/>" + note("C5", 16),
            "<attributes><time><beats>2</beats><beat-type>4</beat-type></time></attributes>" + metronome("half", 70) + note("D5", 8),
            "<attributes><time><beats>4</beats><beat-type>4</beat-type></time></attributes>" + note("E5", 8) +
                "<direction><direction-type><words>Slower</words></direction-type><sound tempo=\"40\"/></direction>" + note("F5", 8),
            lastMeasure,
        ),
        listOf(attributes() + note("C4", 16), note("D4", 8), note("E4", 16), note("F4", 16)),
    )

    private fun metronome(beat: String, perMinute: Number) =
        "<direction><direction-type><metronome><beat-unit>$beat</beat-unit><per-minute>$perMinute</per-minute></metronome></direction-type></direction>"

    /** A pickup, a repeated strain with two endings, and a change of key and meter. */
    val REPEATS = score(
        listOf(
            attributes(time = "3/4") + note("G4", 4),
            "<barline location=\"left\"><repeat direction=\"forward\"/></barline>" + note("C5", 12),
            "<barline location=\"left\"><ending number=\"1\" type=\"start\"/></barline>" + note("D5", 12) +
                "<barline location=\"right\"><ending number=\"1\" type=\"stop\"/><repeat direction=\"backward\"/></barline>",
            "<barline location=\"left\"><ending number=\"2\" type=\"start\"/></barline>" + note("E5", 12) + "<barline location=\"right\"><ending number=\"2\" type=\"stop\"/></barline>",
            "<attributes><key><fifths>2</fifths></key><time><beats>2</beats><beat-type>4</beat-type></time></attributes>" + note("F#5", 4) + note("F5", 4),
        ),
    )
}
