/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.corpus

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.abc.AbcText
import com.pandulapeter.campfire.chordpro.abc.AbcToChordPro
import com.pandulapeter.campfire.chordpro.abc.AbcTunes
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.edit.ChordProAbcTunes
import com.pandulapeter.campfire.chordpro.edit.ChordProAttachments
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter
import com.pandulapeter.campfire.chordpro.edit.ChordProImages
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricMarks
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.chordpro.edit.ChordProProblems
import com.pandulapeter.campfire.chordpro.grid.ChordProBackingLength
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.svg.SvgPictureReader
import com.pandulapeter.campfire.testing.assertReadsDamaged
import kotlin.test.Test

/** Every song and tune of the corpus cut off or slipped in anywhere, as one half downloaded or half typed is: nothing that reads one throws. */
class DamagedSongTest {

    @Test
    fun `a song cut off or damaged anywhere is read by everything that reads songs`() = Corpus.chordPro.values.forEach { text ->
        assertReadsDamaged(
            text = text,
            readers = mapOf(
                "parse" to { ChordProParser.parse(it) },
                "summarize" to { ChordProParser.summarize(it) },
                "metadata" to { ChordProParser.parseMetadata(it) },
                "highlight" to { ChordProHighlighter.highlight(it) },
                "tokenize" to { ChordProHighlighter.tokenize(it) },
                "problems" to { ChordProProblems.of(it) },
                "prettify" to { ChordProPrettifier.prettify(it) },
                "transpose" to { ChordProTransposer.transposeText(it, semitones = 3) },
                "blocks" to { ChordProSongBlocks.blocksOf(it) },
                "length" to { ChordProBackingLength.of(it) },
                "tunes" to { ChordProAbcTunes.of(it) },
                "marks" to { ChordProLyricMarks.marksIn(it) },
                "pictures" to { ChordProImages.writtenSources(it) },
                "attachments" to { ChordProAttachments.referencedSources(it) },
            ),
        )
    }

    @Test
    fun `a tune cut off or damaged anywhere is converted or left out`() = Corpus.files("abc").values.forEach { text ->
        assertReadsDamaged(
            text = text,
            readers = mapOf(
                "isAbc" to { AbcText.isAbc(it) },
                "split" to { AbcTunes.split(it) },
                "among" to { AbcTunes.among(it) },
                "convert" to { AbcToChordPro.convert(it, fallbackTitle = "tune") },
            ),
        )
    }

    @Test
    fun `values with escapes and quotes cut off or damaged anywhere are read as written`() = listOf(
        "{image: src=\"a \\\"b\\\" c.png\" width='5\\'0' title=\"\\\\\"}\n{x_campfire_style: name=\"a\\\"b\" tempo=90}\n[A]One \\\nTwo <span color=\"red\">&amp; &#x1F525;</span>\n",
        "{start_of_abc: label=\"T\\\"une\"}\nX:1\nT:Caf\\'e \\\"o \\u00e9\nK:G\n\"^a\\\"b\"G \"Am\\u266d\"A|\\\nB\nw:la\\-la\n{end_of_abc}\n",
    ).forEach { text ->
        assertReadsDamaged(
            text = text,
            readers = mapOf(
                "parse" to { ChordProParser.parse(it) },
                "highlight" to { ChordProHighlighter.highlight(it) },
                "problems" to { ChordProProblems.of(it) },
                "prettify" to { ChordProPrettifier.prettify(it) },
                "pictures" to { ChordProImages.writtenSources(it) },
                "transpose" to { ChordProTransposer.transposeText(it, semitones = 3) },
                "convert" to { AbcToChordPro.convert(it) },
            ),
        )
    }

    @Test
    fun `a drawing cut off or damaged anywhere is drawn or refused`() = assertReadsDamaged(
        text = "<svg viewBox=\"0 0 10 10\"><style>.a { fill: red }</style><!-- c --><g transform=\"translate(1 2) rotate(5)\">" +
            "<path class=\"a\" d=\"M1 1 L2,-3e1 a1 1 0 01 2 2z\" stroke-dasharray=\"1 2\"/><text x=\"1\">&lt;&#65;</text></g></svg>",
        readers = mapOf("svg" to { SvgPictureReader.read(it) }),
    )
}
