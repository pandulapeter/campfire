/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.page

/**
 * The function [PAGE_SNAPSHOT_SCRIPT] writes the lines of its read with, each line holding chords marked in it split into
 * a chord row over its words, declared inside it (so hoisted) and kept apart only for the size of the file.
 */
internal const val PAGE_CHORD_ROWS_SCRIPT = """
    function chordRowsOf(lines, lineMarks) {
        // A line split into a chord row and its words gives both its marks; the words follow their own chord row in the
        // same card, so they start no new block.
        const written = [];
        const marks = [];
        for (let i = 0; i < lines.length; i++) {
            const rtl = lines[i].includes('\uE004');
            const line = lines[i].replace(/\uE004/g, '');
            const mark = lineMarks[i];
            if (!/[\uE000\uE005]/.test(line)) { written.push(line); marks.push(mark); continue; }
            let words = '';
            let chords = '';
            const placed = [];
            // The words' columns as :libs:chordpro's Graphemes counts them, kept as they grow: their last cluster is segmented
            // again with each part, which may begin with a mark joining it (a chord set before a vowel sign); none before moves.
            let wordsColumn = 0;
            let lastCluster = '';
            const append = (part) => {
                const clusters = clustersOf(lastCluster + part);
                wordsColumn += clusters.reduce((sum, cluster) => sum + clusterWidth(cluster), lastCluster ? -clusterWidth(lastCluster) : 0);
                lastCluster = clusters.length ? clusters[clusters.length - 1] : '';
                words += part;
            };
            // A chord raised between two spaced words (\uE006) leaves one of the two spaces.
            let spaced = false;
            line.split(/[\uE000\uE005]([^\uE001]*)\uE001/).forEach((part, index) => {
                if (index % 2 === 0) { append(spaced && /^\s/.test(part) && (!words || /\s$/.test(words)) ? part.slice(1) : part); spaced = false; return; }
                spaced = part.includes('\uE006');
                const name = part.replace(/\uE006/g, '').trim().replace(/^\[(.+)\]$/, '$1');
                if (!name) return;
                placed.push({at: words.length, name: name});
                chords = chords.padEnd(chords.length && chords.length >= wordsColumn ? chords.length + 1 : wordsColumn) + name;
            });
            if (rtl) {
                const rows = rightToLeftRows(words, placed);
                if (rows.length === 1) { written.push(rows[0]); marks.push(mark); continue; }
                chords = rows[0];
                words = rows[1];
            }
            if (!words.trim()) { written.push(chords); marks.push(mark); continue; }
            written.push(chords, rtl ? words : words.trimEnd());
            if (!chords) { marks.push({}, mark); continue; }
            const below = {};
            for (const key in mark) if (Object.prototype.hasOwnProperty.call(mark, key)) below[key] = mark[key];
            if (below.newBlock) below.newBlock = 0;
            marks.push(mark, below);
        }
        return {text: written.join('\n').replace(/[\uE000\uE001\uE004\uE005\uE006]/g, ''), marks: marks};
    }
"""
