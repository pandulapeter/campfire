/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.pageSong

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * The library against what the trainer's PyTorch side computed for the same lines (`tools/page-model/export.py
 * --fixtures`): the hash, the features, and a file of two tiny random models' logits and their averaged probabilities.
 */
class PageModelGoldenTest {

    @Test
    fun `every line's characters hash to the trainer's buckets`() = forEachLine { example, index, line ->
        assertEquals(
            example.codes[index].toList(),
            hashedCodesOf(line.text, buckets = APP_BUCKETS, maxCharacters = MAX_CHARACTERS).toList(),
            line.text,
        )
    }

    @Test
    fun `every line's features are the trainer's`() = forEachLine { example, index, line ->
        val features = lineFeaturesOf(line, example.source)
        example.features[index].forEachIndexed { feature, expected ->
            assertTrue(abs(features[feature] - expected) < 1e-5, "feature $feature of ${line.text.debug()}: ${features[feature]}, not $expected")
        }
    }

    @Test
    fun `each tiny model's logits are PyTorch's for a page and a document`() = runTest {
        for (example in examples) {
            val logitsByModel = pageSong.logitsOf(example.lines, example.source)
            assertEquals(example.logits.size, logitsByModel.size)
            logitsByModel.forEachIndexed { model, logits ->
                assertEquals(example.logits[model].size, logits.size)
                logits.forEachIndexed { index, row ->
                    row.forEachIndexed { label, value ->
                        val expected = example.logits[model][index][label]
                        assertTrue(abs(value - expected) < 1e-3, "model $model line $index (${example.lines[index].text.debug()}) label $label: $value, not $expected")
                    }
                }
            }
        }
    }

    @Test
    fun `a line's scores are the mean of the tiny models' probabilities as PyTorch averages them`() = runTest {
        for (example in examples) {
            val scores = pageSong.crop(example.lines, example.source).scores
            assertEquals(example.probabilities.size, scores.size)
            scores.forEachIndexed { index, lineScores ->
                PageLineLabel.entries.forEach { label ->
                    val expected = example.probabilities[index][label.ordinal]
                    assertTrue(abs(lineScores[label] - expected) < 1e-4, "line $index (${example.lines[index].text.debug()}) $label: ${lineScores[label]}, not $expected")
                }
            }
        }
    }

    private fun forEachLine(check: (Example, Int, PageLine) -> Unit) {
        for (example in examples) example.lines.forEachIndexed { index, line -> check(example, index, line) }
    }

    private fun String.debug() = map { if (it.code < 0x20 || it.code > 0x7E) "\\u%04x".format(it.code) else "$it" }.joinToString("")

    private class Example(
        val source: PageLineSource,
        val lines: List<PageLine>,
        val codes: List<IntArray>,
        val features: List<FloatArray>,
        val logits: List<List<FloatArray>>,
        val probabilities: List<FloatArray>,
    )

    private companion object {
        const val APP_BUCKETS = 4096
        const val MAX_CHARACTERS = 160

        val pageSong = PageSong(resource("tiny.bin"))

        fun resource(name: String) = requireNotNull(PageModelGoldenTest::class.java.getResource("/$name")) { name }.readBytes()

        @Suppress("UNCHECKED_CAST")
        val examples = ((GoldenJson.parse(resource("golden.json").decodeToString()) as Map<String, Any?>)["examples"] as List<Map<String, Any?>>)
            .map { example ->
                val source = if (example["source"] == "document") PageLineSource.DOCUMENT else PageLineSource.PAGE
                Example(
                    source = source,
                    lines = (example["lines"] as List<Map<String, Any?>>).map(::lineOf),
                    codes = (example["codes"] as List<List<Double>>).map { row -> IntArray(row.size) { row[it].toInt() } },
                    features = (example["features"] as List<List<Double>>).map(::floatsOf),
                    logits = (example["logits"] as List<List<List<Double>>>).map { model -> model.map(::floatsOf) },
                    probabilities = (example["probabilities"] as List<List<Double>>).map(::floatsOf),
                )
            }

        fun floatsOf(row: List<Double>) = FloatArray(row.size) { row[it].toFloat() }

        @Suppress("UNCHECKED_CAST")
        fun lineOf(line: Map<String, Any?>) = PageLine(
            text = line["text"] as String,
            layout = (line["page"] as Double?)?.let { page ->
                PageLineLayout(
                    page = page.toInt(),
                    column = (line["column"] as Double).toInt().takeIf { it >= 0 },
                    size = (line["size"] as Double).toFloat(),
                    isBold = line["bold"] as Boolean,
                    isItalic = line["italic"] as Boolean,
                    isMonospace = line["monospace"] as Boolean,
                    indent = (line["indent"] as Double).toFloat(),
                    isHeading = line["heading"] as Boolean,
                )
            },
            marks = (line["marks"] as Map<String, Any?>?)?.let(::marksOf),
        )

        /** The page read's marks as the app decodes them: none for a blank line (`{}`) or an unaligned one. */
        fun marksOf(marks: Map<String, Any?>): PageLineMarks? {
            val size = marks["size"] as Double?
            if (size == null || marks["unaligned"] == 1.0) return null
            return PageLineMarks(
                size = size.toFloat(),
                isBold = marks["bold"] == 1.0,
                isItalic = marks["italic"] == 1.0,
                isMonospace = marks["monospace"] == 1.0,
                isHeading = marks["heading"] == 1.0,
                isLink = marks["link"] == 1.0,
                isNewBlock = marks["newBlock"] == 1.0,
                isLandmark = marks["landmark"] == 1.0,
            )
        }
    }
}
