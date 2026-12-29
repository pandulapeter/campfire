/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// The host abc2svg's core runs in, written against its documented API (new abc2svg.Abc(user), tosvg, and the user
// object's img_out, errmsg, and read_file), not taken from its command line helpers. It is evaluated before
// abc2svg-1.js, which keeps the loadjs it finds here: the engine has no DOM to load a script with, so a module a tune
// asks for (%%chordnames, %%roman) is read through the host's hostLoadModule(name), which returns its text or null.
var abc2svg = {
	loadjs: function (name, relay, onerror) {
		var source = hostLoadModule(name)
		if (source == null) {
			if (onerror) onerror()
			return
		}
		(0, eval)(source)
		if (relay) relay()
	}
}

// Renders the ABC text hostRenderInput() returns, header lines included, and returns every staff system's <svg> joined
// by NUL characters, which no SVG contains. Nothing rendered returns the messages abc2svg reported instead, prefixed
// by a NUL so that the host tells them apart from a single system. Either way, what follows the first U+0001 are the
// messages again, one record each, separated by U+0001: the line and the column abc2svg found it at (empty where it
// gave none) and its text, separated by U+0002. The host blanks those three characters out of the tune, so only these
// separators carry them.
function campfireRender() {
	var source = hostRenderInput()
	if (source.lastIndexOf(CAMPFIRE_PERFORM, 0) == 0) return campfirePerform(source)
	var systems = [], errors = [], records = [], refusals = []
	var user = {
		read_file: function () { return "" },
		errmsg: function (message, line, column) {
			errors.push(message)
			records.push(campfireRecord(line, column, message))
		},
		img_out: function (svg) { systems.push(svg) },
		// Each note drawn is boxed by an invisible rectangle naming where it is written, as abc2svg's own editor boxes
		// them, so that a note heard can be lit (CAMPFIRE_NOTE_CLASS, AbcSystem.NOTE_CLASS on the host's side).
		anno_stop: function (type, start, stop, x, y, w, h) {
			if (type != "note") return
			abc.out_svg('<rect class="' + CAMPFIRE_NOTE_CLASS + '" data-start="' + start + '" x="')
			abc.out_sxsy(x, '" y="', y)
			abc.out_svg('" width="' + w.toFixed(1) + '" height="' + abc.sh(h).toFixed(1) + '"/>\n')
		}
	}
	// loadjs is synchronous here, so every module the text asks for has been evaluated once this returns.
	abc2svg.modules.load(source, null, function (message) { errors.push(message) })
	var abc = campfireGuarded(new abc2svg.Abc(user), errors, refusals)
	campfireFretTablature(abc, campfireTablatureOf(source))
	campfireRead(abc, source, refusals)
	if (refusals.length > 0) return campfireRefusal(refusals)
	return (systems.length > 0 ? systems.join("\u0000") : "\u0000" + errors.join("\n")) + "\u0001" + records.join("\u0001")
}

// An Abc instance made safe for a tune, which is untrusted text (a shared link, an import, a paste). Its hooks are
// replaced per instance, since the constructor sets the prototype's methods again on every call.
//
// abc2svg evaluates a %%beginjs block's script as is, so the block is ignored.
//
// abc2svg never finishes a note whose length it cannot count in whole numbers: one divided by zero, or one so long that
// a 32-bit shift empties it. Nothing can interrupt it on the web and iOS, so such a note is never read: it is added to
// refusals, and the tune is then refused. What is a note is abc2svg's own decision, since new_note is called where it has
// found one; telling that from the text instead would mean reading quotes, decorations, fields, blocks, and macros
// exactly as abc2svg does, each difference being a tune that hangs the app.
//
// abc2svg walks each voice's symbols to their end, which a voice whose symbols loop back never reaches (an inline key
// then a %%transpose ending the voice links a copy of the key that still points back into it). Whatever made the loop,
// voice_adj, which abc2svg calls before laying out the voices, refuses the tune before any walk starts.
function campfireGuarded(abc, errors, refusals) {
	var doBeginEnd = abc.do_begin_end, newNote = abc.new_note, voiceAdj = abc.voice_adj
	abc.do_begin_end = function (type) {
		if (type == "js") {
			errors.push("%%beginjs is ignored")
			return
		}
		return doBeginEnd.apply(this, arguments)
	}
	abc.new_note = function () {
		var parse = abc.get_parse(), line = parse.line
		var end = campfireNoteEnd(line.buffer, line.index)
		var found = campfireEndlessLengths(line.buffer.slice(line.index, end))
		if (found.length == 0) return newNote.apply(this, arguments)
		found.forEach(function (length) {
			refusals.push({ message: length.message, offset: parse.istart + line.index + length.index, file: parse.file })
		})
		// Past the note, as abc2svg itself goes on after one it cannot read, so that every such length is reported.
		line.index = end
	}
	abc.voice_adj = function () {
		var looping = campfireLoopingSymbol(abc.get_voice_tb())
		if (looping == null) return voiceAdj.apply(this, arguments)
		refusals.push({ message: "Symbols abc2svg would lay out forever", offset: looping.istart, file: abc.get_parse().file })
		throw new Error("refused")
	}
	return abc
}

// The last symbol before a voice's symbols loop back to one already passed, or null where every voice ends.
function campfireLoopingSymbol(voices) {
	for (var v = 0; v < voices.length; v++) {
		var passed = new Set()
		for (var symbol = voices[v].sym; symbol; symbol = symbol.next) {
			passed.add(symbol)
			if (symbol.next && passed.has(symbol.next)) return symbol
		}
	}
	return null
}

// Reads the tune. What abc2svg throws over the gap a refused note leaves says nothing about the tune, so it is dropped.
function campfireRead(abc, source, refusals) {
	campfireRefusePatterns(source, refusals)
	if (refusals.length > 0) return
	try {
		abc.tosvg("tune", source)
	} catch (error) {
		if (refusals.length == 0) throw error
	}
}

// abc2svg runs the words of %%select, %%tune, and %%voice as regular expressions, and builds one from the names
// %%chordnames and %%jazzchord replace, over text as long as the tune: a quantifier there can backtrack for longer than
// the app lives (`(a+)+$` over a title of forty a's), and nothing can interrupt it on the web and iOS. Where such a line
// may be is not worth telling apart from abc2svg's reading (a comment, a lyric, an inline field), so any line naming one
// of them with a quantifier after it is refused, which a tune drawn on one page has no use for.
var CAMPFIRE_PATTERN_LINE = /(%%|I:)[ \t]*(select|tune|voice|chordnames|jazzchord)[^\n]*?[*+?{]/g

function campfireRefusePatterns(source, refusals) {
	var match
	CAMPFIRE_PATTERN_LINE.lastIndex = 0
	while ((match = CAMPFIRE_PATTERN_LINE.exec(source)) != null) {
		refusals.push({ message: "A pattern abc2svg could search forever", offset: match.index, file: source })
	}
}

// An index of the text that no part of the note starting at start reaches past. It may well be past the note's own end,
// over notes that follow it and are read next: only text that is no music (a chord symbol, a lyric) must not be in it.
function campfireNoteEnd(text, start) {
	var end = start
	if (text[start] == "[") {
		end = text.indexOf("]", start) + 1
		// A bracket inside a decoration does not end the chord, so where one may be, the chord may reach anywhere.
		if (end == 0 || text.slice(start, end).split("!").length % 2 == 0) return text.length
	}
	var rest = /^[\^_=A-Ga-gxz',\/0-9]*/.exec(text.slice(end))[0]
	return Math.max(end + rest.length, start + 1)
}

// The lengths among a note's characters that abc2svg would not finish. A chord's length multiplies its notes', and both
// multiply a unit of at most a whole note, so this bound on each keeps the product far below 32 bits.
var CAMPFIRE_MAX_NOTE_LENGTH = 1000

function campfireEndlessLengths(note) {
	var found = [], pattern = /(\d*)(\/*)(\d*)/g, match
	while (pattern.lastIndex < note.length) {
		match = pattern.exec(note)
		if (match[0] == "") {
			pattern.lastIndex++
			continue
		}
		if (match[3] && Number(match[3]) == 0) {
			found.push({ index: match.index + match[1].length, message: "A note length divided by zero" })
		} else if (Number(match[1]) / (Number(match[3]) || 1) > CAMPFIRE_MAX_NOTE_LENGTH) {
			found.push({ index: match.index, message: "A note length of more than " + CAMPFIRE_MAX_NOTE_LENGTH + " units" })
		}
	}
	return found
}

// What is returned for a tune with notes that were refused: no systems, and those notes alone as the messages.
function campfireRefusal(refusals) {
	return "\u0000" + refusals[0].message + refusals.map(function (refusal) {
		var before = refusal.file.slice(0, refusal.offset).split("\n")
		return "\u0001" + campfireRecord(before.length - 1, before[before.length - 1].length, refusal.message)
	}).join("")
}

// One message as the host reads it (campfireRender).
function campfireRecord(line, column, message) {
	return campfireMessagePosition(line) + "\u0002" + campfireMessagePosition(column) + "\u0002" + String(message).replace(/[\u0000-\u0002]/g, " ")
}

// The class of a note's box in a rendering, which the host reads apart from what is drawn.
var CAMPFIRE_NOTE_CLASS = "campfire-note"

// The first line of a source that is to be performed rather than drawn: one call serves both, so no engine changes.
var CAMPFIRE_PERFORM = "%campfire-perform\n"

// The most events (notes and rests heard) a performance collects before it is given up as a runaway.
var CAMPFIRE_MAX_EVENTS = 50000

// Reads the tune as abc2svg plays it, with its playback generator (sndgen-1.js), and returns what it heard as lines
// AbcPerformances reads, then U+0001 and the messages as campfireRender returns them. Nothing is drawn (the user object
// has no img_out) and nothing sounds: the walk is run at once, every time it reports taken down. The tempo symbols are
// emptied, so every time is a position in the tune (768 units of 1,536 a whole note heard per second). Each tune
// is a "X" line followed by its meters ("M", from when, top, bottom, and a measure's units),
// its tempos in quarter notes a minute, each from a time ("Q"), its bar lines ("L", a time each), every note and rest heard ("E":
// when heard, its time in the tune, its length, its voice, its offset in the source, and its chord symbol, if any), and
// every pitch heard ("N": when, how long, the voice, the offset, and the MIDI note), a percussion voice's left out.
function campfirePerform(source) {
	var errors = [], records = [], refusals = [], lines = [], overflow = false
	// Asked of this abc2svg rather than of ToAudio, which is a global of its own: a page's second engine starts with a new
	// abc2svg object, which the generator read for the first one has given nothing.
	if (typeof abc2svg.play_next != "function") abc2svg.loadjs("sndgen-1.js")
	var user = {
		read_file: function () { return "" },
		errmsg: function (message, line, column) {
			errors.push(message)
			records.push(campfireRecord(line, column, message))
		},
		get_abcmodel: function (first, voices) {
			if (!overflow) overflow = !campfirePerformTune(first, voices, lines)
		}
	}
	abc2svg.modules.load(source, null, function (message) { errors.push(message) })
	var abc = campfireGuarded(new abc2svg.Abc(user), errors, refusals)
	campfireRead(abc, source, refusals)
	if (refusals.length > 0) return campfireRefusal(refusals)
	return (overflow ? "!" : lines.join("\n")) + "\u0001" + records.join("\u0001")
}

// One tune's lines, false where it heard more than CAMPFIRE_MAX_EVENTS. setTimeout is the walk's only way of reporting a
// note or a rest heard, so it is replaced while the walk runs, which is synchronous, and put back after it.
function campfirePerformTune(first, voices, lines) {
	var C = abc2svg.C, s, meter = voices[0].meter, top = meter.a_meter && meter.a_meter[0], events = 0
	var unitsPerSecond = C.BLEN / 2, start = 0.3, symbols = {}
	function units(seconds) { return Math.round(seconds * unitsPerSecond) }
	lines.push("X")
	lines.push("M 0 " + (top ? top.top : "") + " " + (top && top.bot ? top.bot : "") + " " + meter.wmeasure)
	for (s = first; s; s = s.ts_next) {
		if (s.type == C.TEMPO) {
			if (s.tempo && s.tempo_notes) lines.push("Q " + s.time + " " + s.tempo_notes.reduce(function (sum, d) { return sum + d }, 0) / (C.BLEN / 4) * s.tempo)
			// Taken out rather than marked unplayed, which would leave the walk's first time unset.
			s.tempo = s.new_beat = s.tempo_str1 = s.tempo_str2 = undefined
		} else if (s.type == C.METER && s.time > 0) {
			// Of whichever voice: an M: between two voices' lines is the last one's alone, while the bars are everyone's.
			top = s.a_meter && s.a_meter[0]
			lines.push("M " + s.time + " " + (top ? top.top : "") + " " + (top && top.bot ? top.bot : "") + " " + s.wmeasure)
		} else if (s.type == C.BAR) {
			lines.push("L " + s.time)
		}
		if (s.istart) symbols[s.istart] = s
	}
	var transpositions = voices.map(function (voice) { return abc2svg.b40m((voice.tr_sco | 0) + 122) - 36 })
	function isHeard(v) { return !(voices[v].clef && voices[v].clef.clef_type == "p") && !voices[v].perc }
	var po = {
		conf: { speed: 1 }, s_cur: first, s_end: null, tgen: 1e9, stop: false, v_c: [], c_i: [],
		get_time: function () { return 0 },
		midi_ctrl: function () {},
		midi_prog: function () {},
		note_run: function (po, symbol, midi, time, duration) {
			if (++events > CAMPFIRE_MAX_EVENTS) po.stop = true
			if (isHeard(symbol.v)) lines.push("N " + units(time - start) + " " + units(duration) + " " + symbol.v + " " + (symbol.istart | 0) + " " + (midi + transpositions[symbol.v]))
		},
		onnote: function () {}
	}
	var setTimeoutBefore = globalThis.setTimeout
	globalThis.setTimeout = function (callback, delay, istart, isStart) {
		var symbol = symbols[istart]
		if (callback === po.onnote && isStart === true && symbol) {
			if (++events > CAMPFIRE_MAX_EVENTS) po.stop = true
			lines.push("E " + units(delay / 1000 - start) + " " + symbol.time + " " + symbol.dur + " " + symbol.v + " " + istart + " " + campfireChordSymbolOf(symbol))
		}
		return 0
	}
	try {
		new ToAudio().add(first, voices, {})
		abc2svg.play_next(po)
	} finally {
		if (setTimeoutBefore === undefined) delete globalThis.setTimeout
		else globalThis.setTimeout = setTimeoutBefore
	}
	return events <= CAMPFIRE_MAX_EVENTS
}

// The chord symbol over a note or a rest, on one line, or nothing (an annotation is not one).
function campfireChordSymbolOf(symbol) {
	var chord = (symbol.a_gch || []).filter(function (gch) { return gch.type == "g" })[0]
	return chord ? String(chord.text).replace(/\s+/g, " ") : ""
}

// A position abc2svg passed, or nothing where it passed none (a message about the tune as a whole).
function campfireMessagePosition(value) {
	return typeof value == "number" && isFinite(value) ? String(value) : ""
}

// How the tune's tab voices are fretted for the reader (AbcTablature), from the header line AbcRendererImpl writes, or
// null, which leaves them to abc2svg.
function campfireTablatureOf(source) {
	var match = /^%campfire-tablature (.*)$/m.exec(source)
	if (!match) return null
	try {
		return JSON.parse(match[1])
	} catch (e) {
		return null
	}
}

// abc2svg's string tablature module works a tab voice's frets out from its notes' pitches in its set_stems hook, after
// calling the one it wraps. This is installed before the module's hooks are (abc2svg installs them as the tune is read),
// so it is the one wrapped: it runs once every note has its pitch and before any fret is worked out, and moves each tab
// voice to the reader's strings and capo there. The module adds the voice's capo to its strings on every call, so the
// strings are set again on every call, from the ones the voice first had.
function campfireFretTablature(abc, tablature) {
	var glyphs = abc.get_glyphs()
	// The TAB clefs are kept by abc2svg between tunes, and a tune of this rendering names its strings in them.
	delete glyphs.tab3
	delete glyphs.tab4
	delete glyphs.tab5
	delete glyphs.tab6
	var setStems = abc.set_stems
	abc.set_stems = function () {
		setStems.apply(this, arguments)
		var voices = abc.get_voice_tb(), tunings = {}, v, id
		for (v = 0; v < voices.length; v++) {
			if (!voices[v].tab) continue
			campfirePlaceTuplets(voices[v])
			if (!tablature) continue
			campfireRetune(voices[v], tablature)
			id = campfireClefOf(voices[v].tab.length)
			if (id) tunings[id] = tunings[id] === undefined || tunings[id] == String(voices[v].tab) ? String(voices[v].tab) : null
		}
		// One clef is drawn for every staff of as many strings, so the strings are named only where they agree.
		for (id in tunings) {
			if (tunings[id] != null) glyphs[id] = campfireStringNames(id, tunings[id].split(",").map(Number), tablature.noteNames)
		}
	}
}

// abc2svg sets a tab staff's tuplet number among its frets, on the strings, whatever its stems. Over a staff with no
// stems, which shows no rhythm, it says nothing and is left out; over one with stems, which hang below it, it goes above.
// The settings of a tuplet are shared with the voice's others and the tune's format, so each gets a copy of its own.
function campfirePlaceTuplets(voice) {
	var isStemless = voice.pos.stm == abc2svg.C.SL_HIDDEN
	for (var s = voice.sym; s; s = s.next) {
		if (!s.tp) continue
		s.tp.forEach(function (tuplet) {
			tuplet.f = tuplet.f.slice()
			if (isStemless) tuplet.f[0] = 1
			else tuplet.f[3] = abc2svg.C.SL_ABOVE
		})
	}
}

// The clef abc2svg draws in front of a tab staff of so many strings: a staff of more than six strings takes the six's,
// and one of three is a dulcimer's, whose diatonic frets are left to abc2svg.
function campfireClefOf(count) {
	return count >= 4 ? "tab" + Math.min(count, 6) : null
}

// Sets the open strings and the capo of a tab voice, and moves its notes by the score's transposition, which abc2svg
// leaves out of the pitches it frets (its %%transpose moves only what is drawn), and by whole octaves where that keeps
// them on the neck: onto the reader's strings where every note fits on them, else onto the voice's own. A staff's lines
// are drawn before this runs, so strings of another number than the voice's are never taken.
function campfireRetune(voice, tablature) {
	if (!voice.campfireStrings) {
		// abc2svg has already added the voice's own capo to the strings it names, and adds it again after this.
		voice.campfireCapo = voice.capo || 0
		voice.campfireStrings = voice.tab.map(function (string) { return string - voice.campfireCapo })
	}
	var notes = campfireNotesOf(voice), capo = voice.campfireCapo + tablature.capo
	var transposition = abc2svg.b40m((voice.tr_sco | 0) + 122) - 36
	notes.forEach(function (played) { played.note.midi += transposition })
	var strings = tablature.tuning && tablature.tuning.length == voice.campfireStrings.length ? tablature.tuning : null
	var shift = strings ? campfireOctaveShift(notes, strings, capo, tablature.maxFret) : null
	if (shift == null) {
		strings = voice.campfireStrings
		shift = campfireOctaveShift(notes, strings, capo, tablature.maxFret) || 0
	}
	notes.forEach(function (played) {
		played.note.midi += shift
		campfireKeepStringWhereFretted(played, strings, capo, tablature.maxFret)
	})
	voice.tab = strings.slice()
	voice.capo = capo
}

// Every note of a voice's symbols, grace notes included, with the symbol whose decorations may name its string.
function campfireNotesOf(voice) {
	var C = abc2svg.C, notes = [], s, g
	function add(symbol) {
		for (var m = 0; m <= symbol.nhd; m++) notes.push({ symbol: symbol, note: symbol.notes[m] })
	}
	for (s = voice.sym; s; s = s.next) {
		if (s.type == C.NOTE) add(s)
		else if (s.type == C.GRACE) for (g = s.extra; g; g = g.next) add(g)
	}
	return notes
}

// The fewest semitones, in whole octaves, that put every note on some string between the capo and the last fret, or
// null where none does.
function campfireOctaveShift(notes, strings, capo, maxFret) {
	var shifts = [0, 12, -12, 24, -24, 36, -36]
	for (var i = 0; i < shifts.length; i++) {
		if (notes.every(function (played) { return campfireFitsOn(played.note.midi + shifts[i], strings, capo, maxFret) })) return shifts[i]
	}
	return null
}

function campfireFitsOn(midi, strings, capo, maxFret) {
	return strings.some(function (string) { return campfireIsFret(midi - string - capo, maxFret) })
}

function campfireIsFret(fret, maxFret) {
	return fret >= 0 && fret <= maxFret
}

// A note written on a string (!3s!, or !3! in a tab voice) stays on it where it still fits there; elsewhere abc2svg picks
// the string, as it does for any other note.
function campfireKeepStringWhereFretted(played, strings, capo, maxFret) {
	function keeps(decoration) {
		var number = /^([1-9])s?$/.exec(decoration.name)
		if (!number) return true
		var string = strings.length - Number(number[1])
		return string >= 0 && campfireIsFret(played.note.midi - strings[string] - capo, maxFret)
	}
	if (played.note.a_dd) played.note.a_dd = played.note.a_dd.filter(keeps)
	if (!played.symbol.nhd && played.symbol.a_dd) played.symbol.a_dd = played.symbol.a_dd.filter(keeps)
}

// Where abc2svg puts the origin of a tab staff's clef, in the staff's units (six a string): how far above its lowest
// string, and how far right of where its strings start.
var CAMPFIRE_CLEF_ORIGIN = 6
var CAMPFIRE_CLEF_INDENT = 7.5

// The clef naming a staff's open strings, each at the start of its string, as a tab written as text names them, and
// centred on it as the frets are, in the frets' size and the regular weight, over a box of the page's colour that cuts
// the string as a fret does.
function campfireStringNames(id, strings, noteNames) {
	var names = strings.map(function (string) { return noteNames[((string % 12) + 12) % 12] })
	// The highest of the strings of one name is named in lowercase, as e B G D A E tells its two Es apart.
	names.forEach(function (name, index) {
		var highest = -1
		names.forEach(function (other, j) {
			if (other.toLowerCase() == name.toLowerCase() && (highest < 0 || strings[j] > strings[highest])) highest = j
		})
		if (highest == index && names.filter(function (other) { return other.toLowerCase() == name.toLowerCase() }).length > 1) names[index] = name.toLowerCase()
	})
	var texts = names.map(function (name, index) {
		var y = -6 * index + CAMPFIRE_CLEF_ORIGIN + 2.5
		return '<text class="bg1" x="' + -CAMPFIRE_CLEF_INDENT + '" y="' + y + '" style="font:7px sans-serif">' + campfireEscapeXml(name) + '</text>'
	})
	return '<g id="' + id + '">\n' + texts.join("\n") + '\n</g>'
}

function campfireEscapeXml(text) {
	return String(text).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;")
}
