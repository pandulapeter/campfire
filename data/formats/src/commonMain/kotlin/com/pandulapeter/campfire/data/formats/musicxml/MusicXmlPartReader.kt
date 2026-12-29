/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.musicxml

import com.pandulapeter.campfire.data.formats.document.XmlElement
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore.Companion.TICKS_PER_QUARTER

/** Reads the measures of one part, resolving `<backup>` and `<forward>` into positions, and tells [bars] what the score shares. */
internal class MusicXmlPartReader(private val bars: MusicXmlBars) {

    private var divisions = 1
    private var transposition: Int? = null
    private var staffCount = 1
    private var key: MusicXmlKey? = null

    /** A key written after a measure's first note, which is the next measure's: ABC's accidentals are worked out bar by bar. */
    private var nextKey: MusicXmlKey? = null
    private val firstClefs = mutableMapOf<Int, String>()
    private val currentClefs = mutableMapOf<Int, String>()

    fun read(name: String?, measures: List<XmlElement>): MusicXmlScore.Part {
        val read = measures.mapIndexed(::measure)
        val used = read.flatMap { it.notes }.maxOfOrNull { it.staff } ?: 1
        val numbers = (1..maxOf(staffCount, used).coerceAtMost(MAX_STAVES)).toList()
        // A guitar's tablature repeats the staff above it note for note, so only a part with nothing else keeps it, as notes.
        val kept = numbers.filterNot { firstClefs[it] == TABLATURE }.ifEmpty { numbers.take(1) }
        return MusicXmlScore.Part(
            name = name?.takeUnless { it in UNNAMED },
            transposition = transposition ?: 0,
            staves = kept.map { MusicXmlScore.Staff(it, clef = firstClefs[it]?.takeUnless { clef -> clef == TABLATURE } ?: if (TABLATURE in firstClefs.values) GUITAR_CLEF else DEFAULT_CLEF) },
            measures = List(bars.count) { index ->
                val measure = read.getOrNull(index) ?: return@List MusicXmlScore.Measure(null, emptyList(), emptyList(), emptyList(), emptyList())
                MusicXmlScore.Measure(
                    key = measure.key,
                    clefs = measure.clefs.filter { it.staff in kept && it.clef != TABLATURE },
                    notes = measure.notes.filter { it.staff in kept },
                    chords = measure.chords.map { if (it.staff in kept) it else MusicXmlScore.ChordSymbol(it.onset, kept.first(), it.name) }.distinctBy { it.onset },
                    marks = measure.marks,
                )
            },
        )
    }

    private fun measure(index: Int, measure: XmlElement): MusicXmlScore.Measure {
        val notes = mutableListOf<MusicXmlScore.Note>()
        val clefs = mutableListOf<MusicXmlScore.ClefChange>()
        val chords = mutableListOf<MusicXmlScore.ChordSymbol>()
        val marks = mutableListOf<MusicXmlScore.Mark>()
        var position = 0
        var noteStart = 0
        // Where in chords those are that the next note is written under without an offset of their own.
        val overNextNote = mutableListOf<Int>()
        var newKey = nextKey
        nextKey = null
        fun moveTo(target: Int) {
            position = target.coerceIn(0, MAX_MEASURE_LENGTH)
            bars.reachedTo(index, position)
        }
        measure.children.forEach { element ->
            when (element.localName) {
                "attributes" -> {
                    element.child("divisions")?.number()?.takeIf { it in 1..MAX_DIVISIONS }?.let { divisions = it }
                    element.child("staves")?.number()?.let { staffCount = maxOf(staffCount, it) }
                    if (transposition == null) element.child("transpose")?.let { transposition = transpositionOf(it) }
                    element.child("time")?.let { bars.time(index, it) }
                    element.child("key")?.let(::keyOf)?.let { if (position == 0) newKey = it else nextKey = it }
                    element.childrenNamed("clef").forEach { clef ->
                        val staff = clef.attribute("number")?.toIntOrNull() ?: 1
                        val name = clefOf(clef)
                        // Programs state the clef again where a system starts.
                        if ((currentClefs[staff] ?: firstClefs.getOrPut(staff) { name }) != name) clefs += MusicXmlScore.ClefChange(position, staff, name)
                        currentClefs[staff] = name
                    }
                }
                "note" -> {
                    val length = element.child("duration")?.let(::ticksOf)?.coerceAtLeast(0) ?: 0
                    val isChordNote = element.child("chord") != null
                    val isGrace = element.child("grace") != null
                    if (!isChordNote) noteStart = position
                    if (!isChordNote && !isGrace) {
                        // Several chords over one note change while it sounds, and share its time where no offset says when.
                        if (overNextNote.distinctBy { chords[it].staff }.size == 1) {
                            overNextNote.forEachIndexed { at, chord -> chords[chord] = chords[chord].at(position + length * at / overNextNote.size) }
                        }
                        overNextNote.clear()
                    }
                    // A cue shows another part's notes small: it takes its time and is not played.
                    if (element.child("cue") == null && (length > 0 || isGrace)) {
                        val note = MusicXmlNoteReader.read(element, onset = noteStart, length = if (isGrace) 0 else length)
                        val chord = notes.lastOrNull()?.takeIf { isChordNote && it.staff == note.staff && it.onset == noteStart && !it.isRest }
                        if (chord == null) notes += note else notes[notes.lastIndex] = chord.copy(pitches = chord.pitches + note.pitches)
                    }
                    if (!isChordNote && !isGrace) moveTo(position + length)
                }
                "backup", "forward" -> {
                    overNextNote.clear()
                    element.child("duration")?.let { moveTo(position + if (element.localName == "backup") -ticksOf(it) else ticksOf(it)) }
                }
                "harmony" -> {
                    val onset = (position + (element.child("offset")?.let(::ticksOf) ?: 0)).coerceAtLeast(0)
                    val sounding = newKey ?: key ?: MusicXmlKey(0, "major")
                    MusicXmlChordNames.nameOf(element, sounding.fifthsShift(transposition ?: 0))?.let { name ->
                        val chord = MusicXmlScore.ChordSymbol(onset, element.child("staff")?.number() ?: 1, name)
                        val isOverNextNote = element.child("offset") == null
                        // The same chord again over the same note is one written twice, not a change to it.
                        if (isOverNextNote && overNextNote.lastOrNull()?.let { chords[it].name == name && chords[it].staff == chord.staff } == true) return@let
                        if (isOverNextNote) overNextNote += chords.size
                        chords += chord
                    }
                }
                "direction" -> marks += MusicXmlMarks.of(element, position)
                "sound" -> {
                    MusicXmlMarks.jumpOf(element, "")?.let { marks += MusicXmlScore.Mark(position, decoration = it) }
                    MusicXmlTempos.played(element)?.let { marks += MusicXmlScore.Mark(position, tempo = it) }
                }
                "barline" -> bars.barline(index, element)
                "print" -> if (element.attribute("new-system") == "yes" || element.attribute("new-page") == "yes") bars.systemStartsAt(index)
            }
        }
        newKey?.let { key = it }
        return MusicXmlScore.Measure(key = newKey, clefs = clefs, notes = notes, chords = chords.sortedBy { it.onset }, marks = marks)
    }

    private fun ticksOf(duration: XmlElement): Int {
        val value = duration.text.trim().toDoubleOrNull()?.takeIf { it.isFinite() } ?: return 0
        return (value * TICKS_PER_QUARTER / divisions).coerceIn(-MAX_MEASURE_LENGTH.toDouble(), MAX_MEASURE_LENGTH.toDouble()).let { kotlin.math.round(it).toInt() }
    }

    private fun transpositionOf(transpose: XmlElement) =
        ((transpose.child("chromatic")?.number() ?: 0) + 12 * (transpose.child("octave-change")?.number() ?: 0)).takeIf { it in -36..36 } ?: 0

    private fun keyOf(key: XmlElement): MusicXmlKey? =
        key.child("fifths")?.number()?.takeIf { it in -7..7 }?.let { MusicXmlKey(it, key.value("mode")?.lowercase() ?: "major") }

    private fun clefOf(clef: XmlElement): String {
        val sign = clef.value("sign")?.uppercase()
        val line = clef.child("line")?.number()
        val name = when (sign) {
            "TAB" -> return TABLATURE
            "PERCUSSION" -> return "perc"
            "F" -> if (line == null || line == 4) "bass" else "F$line"
            "C" -> when (line) {
                null, 3 -> "alto"
                4 -> "tenor"
                else -> "C$line"
            }
            else -> if (line == null || line == 2 || sign != "G") DEFAULT_CLEF else "G$line"
        }
        // MusicXML's pitches are the ones heard, and so are ABC's under these: only the drawing moves by the octaves.
        return name + when (clef.child("clef-octave-change")?.number()) {
            -2 -> "_15"
            -1 -> "_8"
            1 -> "^8"
            2 -> "^15"
            else -> ""
        }
    }

    private companion object {
        const val DEFAULT_CLEF = "treble"
        const val GUITAR_CLEF = "treble_8"
        const val TABLATURE = "tab"
        const val MAX_STAVES = 8
        const val MAX_DIVISIONS = 1_000_000

        /** Sixteen whole notes: past any measure, and short enough that no position ever overflows. */
        const val MAX_MEASURE_LENGTH = 16 * MusicXmlScore.TICKS_PER_WHOLE_NOTE

        /** What programs call a part nobody named. */
        val UNNAMED = setOf("MusicXML Part", "Music", "Part", "Part 1", "Unnamed", "Untitled")
    }
}
