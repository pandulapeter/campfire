/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.corpus.Corpus
import com.pandulapeter.campfire.chordpro.grid.BackingAddition
import com.pandulapeter.campfire.chordpro.grid.ChordProAddedBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockChords
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockComments
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockItems
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockLines
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockSections
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockTimings
import com.pandulapeter.campfire.chordpro.grid.ChordProGridLengths
import com.pandulapeter.campfire.chordpro.grid.ChordProGridRowBreaks
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every edit of a song's text, tried at every line of every corpus and demo song, does to a song of Windows line breaks
 * what it does to the same song of Unix ones. An edit is added here with the function that makes it.
 */
class LineBreakEditsTest {

    private val songs = run {
        val demo = File("../../presentation/resources/src/commonMain/composeResources/files/demo").listFiles { file -> file.extension == "cho" }.orEmpty()
        assertTrue(demo.isNotEmpty(), "The demo library was not found.")
        (Corpus.chordPro + demo.associate { it.name to it.readText() }).flatMap { (name, text) ->
            val unix = text.replace("\r\n", "\n").replace('\r', '\n').trimEnd('\n')
            listOf("$name without a last line break" to unix, name to unix + "\n")
        }
    }

    /** Edits of the whole song. */
    private val songEdits = mapOf<String, (String) -> String?>(
        "transposeText" to { ChordProTransposer.transposeText(it, 2) },
        "addTag" to { ChordProTags.addTag(it, "Added") },
        "setLanguages" to { ChordProLanguages.setLanguages(it, listOf("hu", "en")) },
        "setCover" to { ChordProCoverArt.set(it, "https://example.com/cover.jpg") },
        "removeCover" to { ChordProCoverArt.set(it, null) },
        "setLinks" to { ChordProLinks.setLinks(it, emptyList()) },
        "setAttachments" to { ChordProAttachments.setAttachments(it, emptyList()) },
        "setMetadata" to { text -> ChordProMetadataFields.set(text, ChordProMetadataFields.Field.entries.associateWith { "4" }) },
        "removeMetadata" to { text -> ChordProMetadataFields.set(text, ChordProMetadataFields.Field.entries.associateWith { null }) },
        "chordLinesMerged" to { ChordProChordLinesAbove.merged(it) },
        "withStyleName" to { ChordProBacking.withStyleName(it, "folk") },
        "withoutStyleName" to { ChordProBacking.withStyleName(it, null) },
        "withStylesAtTop" to { ChordProBacking.withStylesAtTop(it) },
        "withStandardRows" to { ChordProGridRowBreaks.withStandardRows(it) },
        "withBackingAddedEverywhere" to { text -> (ChordProAddedBacking.withBackingAddedEverywhere(text, { "Part $it" }, 4) as? BackingAddition.Written)?.text },
    )

    /** Edits of one written line, or of the block, section, or environment of that index. */
    private val indexedEdits = mapOf<String, (String, Int) -> String?>(
        "withChordAdded" to { text, line -> ChordProLyricChords.withChordAdded(text, line, 1, "Am") },
        "withChordRemoved" to { text, line -> ChordProLyricChords.withChordRemoved(text, line, 0) },
        "withChordMoved" to { text, line -> ChordProLyricChords.withChordMoved(text, line, 0, 2) },
        "withLyricLineAdded" to { text, line -> ChordProLyricChords.withLineAdded(text, line, "Added words") },
        "withWordsEdited" to { text, line -> ChordProLyricWords.withWordsEdited(text, line, 0, 0, "Typed") },
        "withLineBroken" to { text, line -> ChordProLyricWords.withWordsEdited(text, line, 1, 1, "\n") },
        "withLineJoined" to { text, line -> ChordProLyricWords.withLineJoined(text, line) },
        "withLineUnbroken" to { text, line -> ChordProLyricWords.withLineUnbroken(text, line) },
        "withSelectorOnLine" to { text, line -> ChordProConditionals.withSelectorOnLine(text, line, "guitar") },
        "withItemMoved" to { text, line -> ChordProBlockItems.withItemMoved(text, line..line, isUp = true)?.text },
        "withItemRemoved" to { text, line -> ChordProBlockItems.withItemRemoved(text, line..line) },
        "withTabPlayed" to { text, index -> ChordProTabBacking.withTabPlayed(text, index, isPlayed = false) },
        "withTabStyle" to { text, index -> ChordProTabBacking.withTabStyle(text, index, "folk") },
        "withTuneStyle" to { text, index -> ChordProTunes.withTuneStyle(text, index, "folk") },
        "withChordsCopied" to { text, index -> ChordProBlockChords.withChordsCopied(text, index, index + 1) },
        "withCommentAdded" to { text, index -> ChordProBlockComments.withCommentAfterBlock(text, index, "Added")?.text },
        "withLinesAdded" to { text, index -> ChordProBlockLines.withLinesAdded(text, index, before = null, listOf("One", "Two"), isChordPro = false)?.text },
        "withLineRemoved" to { text, index -> ChordProBlockLines.withLineRemoved(text, index, 0)?.text },
        "withLineMoved" to { text, index -> ChordProBlockLines.withLineMoved(text, index, 1, isUp = true)?.text },
        "withSectionInserted" to { text, index -> ChordProBlockSections.withSectionInserted(text, index, "verse", "Added")?.text },
        "withFragmentAdded" to { text, index -> ChordProBlockSections.withFragmentAdded(text, index, "{start_of_verse}\nWords\n{end_of_verse}")?.text },
        "withBlockSplit" to { text, index -> ChordProBlockSections.withBlockSplit(text, index, 1, "verse", null)?.text },
        "withBlockMerged" to { text, index -> ChordProBlockSections.withBlockMerged(text, index)?.text },
        "withBlockTempo" to { text, index -> ChordProBlockTimings.withTempo(text, index, "90", "120") },
        "withBlockMoved" to { text, index -> ChordProSongBlocks.withBlockMoved(text, index, 1) },
        "withBlockDuplicated" to { text, index -> ChordProSongBlocks.withBlockDuplicated(text, index) },
        "withChorusRecalled" to { text, index -> ChordProSongBlocks.withChorusRecalled(text, index) },
        "withBlockRemoved" to { text, index -> ChordProSongBlocks.withBlockRemoved(text, index) },
        "withBlockRenamed" to { text, index -> ChordProSongBlocks.withBlockRenamed(text, index, "bridge", "Renamed") },
        "withChordsLonger" to { text, index -> ChordProGridLengths.withChordsLonger(text, index) },
        "withGridLabel" to { text, index -> ChordProGridSections.withLabel(text, index, "Renamed") },
        "withGridDuplicated" to { text, index -> ChordProGridSections.withSectionDuplicated(text, index) },
        "withGridMoved" to { text, index -> ChordProGridSections.withSectionMoved(text, index, 1) },
        "withGridRemoved" to { text, index -> ChordProGridSections.withSectionRemoved(text, index) },
        "withSungOver" to { text, index -> ChordProSungSections.withSungOver(text, index, null, "folk", 2) },
    )

    /** Edits made at the caret, which say what they leave selected. */
    private val caretEdits = mapOf<String, (String, Int) -> ChordProCaretWrites.Written?>(
        "valueWritten" to { text, caret -> ChordProCaretWrites.valueWritten(text, caret, "value") },
        "attributeSelected" to { text, caret -> ChordProCaretWrites.attributeSelected(text, caret, "label", "Added") },
        "hiddenSet" to { text, caret -> ChordProCaretWrites.hiddenSet(text, caret, isHidden = true) },
        "styleRemoved" to { text, caret -> ChordProCaretWrites.styleRemoved(text, caret) },
        "songStyleNamed" to { text, _ -> ChordProCaretSections.songStyleNamed(text) },
        "styleNamed" to { text, caret -> ChordProCaretSections.styleNamed(text, caret) },
        "sungOverStarted" to { text, caret -> ChordProCaretSections.sungOverStarted(text, caret) },
        "trackAdded" to { text, caret -> ChordProCaretTracks.trackAdded(text, caret, "bass") },
        "headerWritten" to { text, caret -> ChordProHeader.write(text, "tempo", caret, "{tempo: ", "}", "90").applyTo(text) },
        "definitionInserted" to { text, _ -> ChordProHeader.insertDefinition(text, "{define: Am frets x 0 2 2 1 0}").applyTo(text) },
        "fillOf" to { text, caret -> ChordProCaretTracks.fillOf(text, caret) },
    )

    @Test
    fun `an edit of a whole song keeps its Windows line breaks`() = assertNoDifferences { name, text ->
        songEdits.mapNotNull { (edit, apply) -> differenceOf("$edit in $name", apply(text)?.windows(), apply(text.windows())) }
    }

    @Test
    fun `an edit of any line or part of a song keeps its Windows line breaks`() = assertNoDifferences { name, text ->
        indexedEdits.flatMap { (edit, apply) ->
            text.lines().indices.mapNotNull { index -> differenceOf("$edit at $index in $name", apply(text, index)?.windows(), apply(text.windows(), index)) }
        }
    }

    @Test
    fun `an edit at the caret keeps a song’s Windows line breaks and selects the same words`() = assertNoDifferences { name, text ->
        val lineStarts = listOf(0) + text.indices.filter { text[it] == '\n' }.map { it + 1 }
        val carets = lineStarts.flatMap { start -> listOf(start, start + 2, (text.indexOf('\n', start).takeIf { it >= 0 } ?: text.length)) }.filter { it <= text.length }.distinct()
        caretEdits.flatMap { (edit, apply) ->
            carets.mapNotNull { caret ->
                val expected = apply(text, caret)?.run { Triple(this.text.windows(), this.text.windowsOffset(selectionStart), this.text.windowsOffset(selectionEnd)) }
                val actual = apply(text.windows(), text.windowsOffset(caret))?.run { Triple(this.text, selectionStart, selectionEnd) }
                differenceOf("$edit at $caret in $name", expected, actual)
            }
        }
    }

    private fun ChordProHeader.Insertion.applyTo(text: String) =
        ChordProCaretWrites.Written(text.replaceRange(offset, offset + replacedLength, this.text), caretOffset, selectionEnd)

    private fun assertNoDifferences(differencesIn: (name: String, text: String) -> List<String>) {
        val differences = songs.flatMap { (name, text) -> differencesIn(name, text) }
        assertEquals(0, differences.size, differences.take(5).joinToString("\n\n"))
    }

    private fun differenceOf(where: String, expected: Any?, actual: Any?) =
        if (expected == actual) null else "$where\nexpected: ${expected.visible()}\nactual:   ${actual.visible()}"

    private fun Any?.visible() = toString().replace("\r", "\\r").replace("\n", "\\n")

    private fun String.windows() = replace("\n", "\r\n")

    private fun String.windowsOffset(offset: Int) = offset + substring(0, offset).count { it == '\n' }
}
