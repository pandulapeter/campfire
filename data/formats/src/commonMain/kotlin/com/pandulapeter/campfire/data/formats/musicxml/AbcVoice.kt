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

import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore.Note
import kotlin.math.abs

/**
 * The notes of one voice on one staff, measure by measure without gaps or overlaps, as ABC has them: ABC keeps a voice on
 * its staff, so a line that crosses over is a voice on each.
 *
 * @param isFirstOnStaff Whether it carries its staff's rests and clefs; another voice is silent unseen.
 */
internal class AbcVoice(
    val staff: Int,
    val isFirstOnStaff: Boolean,
    val measures: List<List<Event>>,
) {

    /**
     * What fills [onset] on: [note], or silence where it is null.
     *
     * @param shapes The lengths it is written in, several tied together where no one shape lasts as long.
     * @param heldInto The pitches a tie from the event before leads into.
     * @param holds The pitches a tie leads on from into the next event.
     */
    class Event(
        val onset: Int,
        val note: Note?,
        val shapes: List<Int>,
        val isShown: Boolean,
        val graceNotes: List<Note> = emptyList(),
        val slurStarts: Int = 0,
        val slurStops: Int = 0,
        val heldInto: List<MusicXmlScore.Pitch> = emptyList(),
        val holds: List<MusicXmlScore.Pitch> = emptyList(),
    ) {
        val isSounding get() = note != null && !note.isRest
    }

    /** What one voice sings or plays, its notes by the measure they are in, before its [measures] are filled with silence. */
    class Notes(val staff: Int, val isFirstOnStaff: Boolean, val byMeasure: Map<Int, List<Note>>)

    companion object {

        /**
         * The notes of each voice of [part], staff by staff; every staff has one, if only of rests. This costs what the part
         * holds, while the voices built of them cost a list for every bar of each, so a score is bounded in between.
         */
        fun notesOf(part: MusicXmlScore.Part): List<Notes> {
            // Each measure's notes are sorted into voices once, so that a score of many voices is not walked for each.
            val byVoice = linkedMapOf<Pair<Int, String>, MutableMap<Int, MutableList<Note>>>()
            part.measures.forEachIndexed { index, measure ->
                measure.notes.forEach { note ->
                    byVoice.getOrPut(note.staff to note.voice) { mutableMapOf() }.getOrPut(index) { mutableListOf() } += note
                }
            }
            return part.staves.flatMap { staff ->
                val voices = byVoice.filterKeys { it.first == staff.number }.values
                val sounding = voices.filter { measures -> measures.values.any { notes -> notes.any { !it.isRest } } }
                sounding.ifEmpty { voices.take(1) }.ifEmpty { listOf(emptyMap<Int, List<Note>>()) }.mapIndexed { index, notes ->
                    Notes(staff = staff.number, isFirstOnStaff = index == 0, byMeasure = notes)
                }
            }
        }

        fun of(notes: Notes, bars: List<MusicXmlScore.Bar>) =
            AbcVoice(notes.staff, isFirstOnStaff = notes.isFirstOnStaff, measures = events(notes.byMeasure, bars, notes.isFirstOnStaff))

        private fun events(notes: Map<Int, List<Note>>, bars: List<MusicXmlScore.Bar>, isFirstOnStaff: Boolean): List<List<Event>> {
            val placed = bars.mapIndexed { index, bar -> placed(notes[index].orEmpty(), bar.length, isFirstOnStaff) }
            return joined(placed, bars)
        }

        /** One measure's [notes] one after the other, silence between them; a note starting inside the one before is left out. */
        private fun placed(notes: List<Note>, length: Int, isFirstOnStaff: Boolean): List<Event> {
            val events = mutableListOf<Event>()
            val graceNotes = mutableListOf<Note>()
            var position = 0
            fun silence(until: Int, isShown: Boolean) {
                if (until - position < AbcLengths.TOLERANCE) return
                events += Event(position, note = null, shapes = AbcLengths.shapesOf(until - position), isShown = isShown)
                position = until
            }
            notes.sortedBy { it.onset }.forEach { note ->
                if (note.grace != null) {
                    if (!note.isRest) graceNotes += note
                    return@forEach
                }
                if (note.onset < position - AbcLengths.TOLERANCE) return@forEach
                silence(until = note.onset, isShown = false)
                events += Event(
                    onset = note.onset,
                    note = note,
                    shapes = note.value?.takeIf(AbcLengths::isShape)?.let(::listOf) ?: AbcLengths.shapesOf(note.length),
                    isShown = !note.isHidden && (isFirstOnStaff || !note.isRest),
                    graceNotes = if (note.isRest) emptyList() else graceNotes.toList(),
                )
                graceNotes.clear()
                position = note.end
            }
            silence(until = length, isShown = isFirstOnStaff && events.isEmpty())
            // What lasts no whole 128th cannot be written at all.
            return events.filter { it.shapes.isNotEmpty() }
        }

        /** [measures] with the ties and slurs that find their other end in this voice; the others are left out, since ABC has no half of one. */
        private fun joined(measures: List<List<Event>>, bars: List<MusicXmlScore.Bar>): List<List<Event>> {
            val events = measures.flatten()
            val measureOf = measures.flatMapIndexed { index, measure -> measure.map { index } }
            val starts = IntArray(events.size)
            val stops = IntArray(events.size)
            val open = mutableMapOf<String, Int>()
            events.forEachIndexed { index, event ->
                event.note?.slurStops?.forEach { number ->
                    open.remove(number)?.let { start ->
                        starts[start]++
                        stops[index]++
                    }
                }
                if (event.isSounding) event.note?.slurStarts?.forEach { open[it] = index }
            }
            val holds = events.mapIndexed { index, event ->
                val next = events.getOrNull(index + 1)
                if (!event.isSounding || next?.isSounding != true || next.graceNotes.isNotEmpty()) return@mapIndexed emptyList()
                val end = event.note!!.end
                val isNext = if (measureOf[index] == measureOf[index + 1]) abs(next.onset - end) < AbcLengths.TOLERANCE
                else next.onset < AbcLengths.TOLERANCE && abs(bars[measureOf[index]].length - end) < AbcLengths.TOLERANCE
                if (isNext) event.note.pitches.filter { pitch -> pitch.isTied && !pitch.isPercussion && next.note!!.pitches.any(pitch::isSamePitchAs) } else emptyList()
            }
            var index = 0
            return measures.map { measure ->
                measure.map { event ->
                    Event(
                        onset = event.onset,
                        note = event.note,
                        shapes = event.shapes,
                        isShown = event.isShown,
                        graceNotes = event.graceNotes,
                        slurStarts = starts[index],
                        slurStops = stops[index],
                        heldInto = holds.getOrNull(index - 1).orEmpty(),
                        holds = holds[index],
                    ).also { index++ }
                }
            }
        }
    }
}
