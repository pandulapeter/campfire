/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import kotlin.test.Test
import kotlin.test.assertEquals

class ChordSheetHeadingsTest {

    @Test
    fun `a label opens the section its words name - in every language of the app and with any words after it`() {
        // The labels for verse, chorus, bridge, pre-chorus, intro, solo, and outro, in each language of the app.
        val labels = listOf(
            listOf("Verse", "Chorus", "Bridge", "Pre-chorus", "Intro", "Solo", "Outro"),
            listOf("\u05d1\u05d9\u05ea", "\u05e4\u05d6\u05de\u05d5\u05df", "\u05d2\u05e9\u05e8", "\u05d8\u05e8\u05d5\u05dd\u05be\u05e4\u05d6\u05de\u05d5\u05df", "\u05e4\u05ea\u05d9\u05d7\u05d4", "\u05e1\u05d5\u05dc\u05d5", "\u05e1\u05d9\u05d5\u05dd"),
            listOf("Strophe", "Refrain", "Bridge", "Pre-Chorus", "Intro", "Solo", "Outro"),
            listOf("Couplet", "Refrain", "Pont", "Pr\u00e9-refrain", "Intro", "Solo", "Outro"),
            listOf("Estrofa", "Estribillo", "Puente", "Preestribillo", "Intro", "Solo", "Outro"),
            listOf("Strofa", "Ritornello", "Bridge", "Pre-ritornello", "Intro", "Assolo", "Outro"),
            listOf("Strof\u0103", "Refren", "Bridge", "Pre-refren", "Intro", "Solo", "Outro"),
            listOf("Versszak", "Refr\u00e9n", "\u00c1tk\u00f6t\u00e9s", "Pre-refr\u00e9n", "Intro", "Sz\u00f3l\u00f3", "Outro"),
            listOf("Sloka", "Refr\u00e9n", "Bridge", "P\u0159edrefr\u00e9n", "Intro", "S\u00f3lo", "Outro"),
            listOf("Sloha", "Refr\u00e9n", "Brid\u017e", "Predrefr\u00e9n", "Intro", "S\u00f3lo", "Outro"),
            listOf("\u041a\u0443\u043f\u043b\u0435\u0442", "\u041f\u0440\u0438\u0441\u043f\u0456\u0432", "\u0411\u0440\u0438\u0434\u0436", "\u041f\u0435\u0440\u0435\u0434\u043f\u0440\u0438\u0441\u043f\u0456\u0432", "\u0412\u0441\u0442\u0443\u043f", "\u0421\u043e\u043b\u043e", "\u041a\u043e\u0434\u0430"),
            listOf("Couplet", "Refrein", "Bridge", "Pre-chorus", "Intro", "Solo", "Outro"),
            listOf("\u039a\u03bf\u03c5\u03c0\u03bb\u03ad", "\u03a1\u03b5\u03c6\u03c1\u03ad\u03bd", "\u0393\u03ad\u03c6\u03c5\u03c1\u03b1", "\u03a0\u03c1\u03bf\u03c1\u03b5\u03c6\u03c1\u03ad\u03bd", "\u0395\u03b9\u03c3\u03b1\u03b3\u03c9\u03b3\u03ae", "\u03a3\u03cc\u03bb\u03bf", "\u03a6\u03b9\u03bd\u03ac\u03bb\u03b5"),
            listOf("\u039a\u039f\u03a5\u03a0\u039b\u0395", "\u03a1\u0395\u03a6\u03a1\u0395\u039d", "\u0393\u0395\u03a6\u03a5\u03a1\u0391", "\u03a0\u03a1\u039f\u03a1\u0395\u03a6\u03a1\u0395\u039d", "\u0395\u0399\u03a3\u0391\u0393\u03a9\u0393\u0397", "\u03a3\u039f\u039b\u039f", "\u03a6\u0399\u039d\u0391\u039b\u0395"),
            listOf("\u0628\u0646\u062f", "\u062a\u0631\u062c\u06cc\u0639\u200c\u0628\u0646\u062f", "\u067e\u0644", "\u067e\u06cc\u0634\u200c\u062a\u0631\u062c\u06cc\u0639", "\u0645\u0642\u062f\u0645\u0647", "\u062a\u06a9\u200c\u0646\u0648\u0627\u0632\u06cc", "\u067e\u0627\u06cc\u0627\u0646\u200c\u0628\u0646\u062f\u06cc"),
        )
        val types = listOf("verse", "chorus", "bridge", "pre-chorus", "intro", "solo", "outro")
        labels.forEach { language ->
            assertEquals(types, language.map { ChordSheetHeadings.sectionType(it) }, language.toString())
            assertEquals(types.take(4), language.take(4).map { ChordSheetHeadings.sectionType("$it 2") }, language.toString())
        }
        assertEquals("chorus", ChordSheetHeadings.sectionType("Chorus (twice)"))
        assertEquals("bridge", ChordSheetHeadings.sectionType("Bridge \u2014 build"))
        assertEquals("verse", ChordSheetHeadings.sectionType("Riffs and more"))
        assertEquals("solo", ChordSheetHeadings.sectionType("Organ solo"))
        // The Hebrew word for a passage, which heads a bridge whether it is sung or played.
        assertEquals("bridge", ChordSheetHeadings.sectionType("\u05de\u05e2\u05d1\u05e8"))
    }

    @Test
    fun `a label known to be one opens the section its abbreviation names - numbered or not`() {
        assertEquals(
            listOf("verse", "chorus", "chorus", "bridge", "bridge", "pre-chorus", "pre-chorus", "verse"),
            listOf("V1", "Ch1", "Ch 2", "Br", "Br.", "PC", "Pre", "Chimes").map { ChordSheetHeadings.sectionType(it) },
        )
    }

    @Test
    fun `an abbreviated verse heading is one with its colon - alone it is as likely sung`() {
        assertEquals(ChordSheetHeadings.Heading("Ver", "verse", isAmbiguous = false), ChordSheetHeadings.parse("Ver:"))
        assertEquals(true, ChordSheetHeadings.parse("Ver")?.isAmbiguous)
        assertEquals(null, ChordSheetHeadings.parse("Very"))
    }

    @Test
    fun `a Persian heading is read with either keyboard’s digits and letters and keeps its own in its label`() {
        assertEquals(ChordSheetHeadings.Heading("بند ۲", "verse", isAmbiguous = false), ChordSheetHeadings.parse("بند ۲"))
        assertEquals(ChordSheetHeadings.Heading("بند ۲", "verse", isAmbiguous = false), ChordSheetHeadings.parse("[بند ۲:]\u200f:"))
        assertEquals(ChordSheetHeadings.Heading("\u0643ورس", "chorus", isAmbiguous = false), ChordSheetHeadings.parse("\u0643ورس"))
        assertEquals("chorus", ChordSheetHeadings.sectionType("\u0643ورس ۱"))
    }

    @Test
    fun `a Persian heading of two words is read with a space between them too`() {
        val labels = listOf("تک نوازی", "پایان بندی", "میان پرده")
        assertEquals(labels.map { ChordSheetHeadings.Heading(it, null, isAmbiguous = false) }, labels.map(ChordSheetHeadings::parse))
        assertEquals(listOf("solo", "outro", "interlude"), labels.map(ChordSheetHeadings::sectionType))
    }

    @Test
    fun `a Hebrew heading keeps its type with a direction mark at its end`() {
        assertEquals(ChordSheetHeadings.Heading("פזמון", "chorus", isAmbiguous = false), ChordSheetHeadings.parse("פזמון"))
        assertEquals(ChordSheetHeadings.Heading("פזמון", "chorus", isAmbiguous = false), ChordSheetHeadings.parse("פזמון:\u200f"))
    }

    private fun types(vararg lines: String) = lines.map { line -> ChordSheetHeadings.parse(line)?.takeUnless { it.isAmbiguous }?.type }

    @Test
    fun `a heading is read whatever a sheet draws around it`() {
        assertEquals(
            List(8) { "chorus" },
            types("*** Chorus ***", "- - CHORUS - -", "# Chorus", "\ud83c\udfb8 CHORUS:", "\u266b Chorus", "|Chorus|", "{chorus]", "Refren:.."),
        )
        assertEquals("Verse 2", ChordSheetHeadings.parse("=== Verse 2 ===")?.label)
        assertEquals("Verse 1", ChordSheetHeadings.parse("Verse 1]")?.label)
    }

    @Test
    fun `a heading says which part it is before its word or after it`() {
        assertEquals(
            List(10) { "verse" },
            types("2nd Verse", "1er couplet:", "First verse:", "Verse II", "Verse #3", "[Verse A]", "V1", "Zwr. 2", "Primeira Parte 1", "[Second Part]"),
        )
        assertEquals(List(4) { "chorus" }, types("Final chorus:", "[Refr\u00e3o Final]", "[End-Chorus]", "Ref. 1."))
        assertEquals(List(3) { "bridge" }, types("BRIDGE/OUTRO", "[Pre-Chorus B]", "Przed refrenem:"))
        assertEquals("verse", types("Verse/Pre-chorus:").single())
    }

    @Test
    fun `a heading of what is played alone opens no verse or chorus`() {
        listOf("Verse riff", "[Chorus riff]", "Guitar solo:", "Main riff 2", "[Intro and solo]", "Part 1 of 2").forEach { line ->
            assertEquals(ChordSheetHeadings.Heading(line.trim('[', ']', ':'), null, isAmbiguous = false), ChordSheetHeadings.parse(line), line)
        }
    }

    @Test
    fun `a remark after a heading stays in its label`() {
        assertEquals(ChordSheetHeadings.Heading("Verse (play softly)", "verse", isAmbiguous = false), ChordSheetHeadings.parse("[Verse] (play softly)"))
        assertEquals(ChordSheetHeadings.Heading("Verse 2 (same as verse 1)", "verse", isAmbiguous = false), ChordSheetHeadings.parse("Verse 2 (same as verse 1)"))
        assertEquals(true, ChordSheetHeadings.parse("Chorus (softly)")?.isAmbiguous)
        assertEquals(true, ChordSheetHeadings.parse("Repeat chorus")?.isRepeat)
    }

    @Test
    fun `a line that sings a heading’s word is none`() {
        listOf(
            "Chorus of angels sing", "Turn turn turn", "Final final", "A ver", "y solo t\u00fa", "I solo", "Low bridge", "Verse 1: I went away", "Chords:", "[Chords]",
            "(chorus) (verse) (chorus)", "Verses  D  G  D  A", "D C G riff", "V7", "Chorus and end on Bm", "Intro: G D Em",
        ).forEach { line -> assertEquals(null, ChordSheetHeadings.parse(line), line) }
        listOf("Finale", "Last break", "Part", "Fade out", "Parte final").forEach { line -> assertEquals(true, ChordSheetHeadings.parse(line)?.isAmbiguous, line) }
    }

    @Test
    fun `counts before the word and numbers against it and dots after it are read`() {
        assertEquals("chorus", ChordSheetHeadings.parse("2x Chorus:")?.type)
        assertEquals("verse", ChordSheetHeadings.parse("2.Verse")?.type)
        assertEquals("verse", ChordSheetHeadings.parse("2.Strophe")?.type)
        assertEquals(listOf("verse", "verse", "verse"), types("[V1]", "V1:", "[2ND VERSE]"))
        assertEquals("Chorus 4×", ChordSheetHeadings.parse("Chorus 4×")?.label)
        assertEquals(true, ChordSheetHeadings.parse("Chorus. . .")?.trailsOff)
        assertEquals(false, ChordSheetHeadings.parse("Ref.")?.trailsOff)
        assertEquals("chorus", ChordSheetHeadings.parse("[Повтор приспіву]")?.type)
        assertEquals(false, ChordSheetHeadings.parse("Chorus (same as the first chorus)")?.isAmbiguous)
    }

    @Test
    fun `the other Ukrainian words for a verse and a chorus head one and a tag is a part named after it`() {
        assertEquals(listOf("verse", "chorus"), types("Заспів", "Припів:"))
        assertEquals("tag", ChordSheetHeadings.playedType("Тег"))
        assertEquals(true, ChordSheetHeadings.parse("Тег")?.isAmbiguous)
    }
}
