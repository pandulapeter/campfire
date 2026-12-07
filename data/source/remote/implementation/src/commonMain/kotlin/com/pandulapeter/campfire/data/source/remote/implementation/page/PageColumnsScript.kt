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
 * The functions [PAGE_SNAPSHOT_SCRIPT] counts a chord row's columns with, as `:libs:chordpro`'s `Graphemes` counts a
 * monospace display's, declared inside it (so hoisted, reading the `segmenter`, `wideCharacter`, and `noColumn` it builds
 * first) and kept apart only for the size of the file.
 */
internal const val PAGE_COLUMNS_SCRIPT = """
    // A text's grapheme clusters. Where a web view has no Intl.Segmenter, a cluster is a letter with the marks and joined
    // characters after it.
    function clustersOf(text) {
        if (segmenter) return Array.from(segmenter.segment(text), (part) => part.segment);
        const clusters = [];
        for (const character of text) {
            const last = clusters.length ? clusters[clusters.length - 1] : '';
            if (last && (/[\p{M}\u200C\u200D\uFE0F\u{1F3FB}-\u{1F3FF}]/u.test(character) || last.endsWith('\u200D'))) clusters[clusters.length - 1] += character; else clusters.push(character);
        }
        return clusters;
    }

    // As Graphemes counts a cluster: as wide as its letters and spacing marks (a vowel sign drawn beside its consonant one,
    // as typed chord sheets count it, and Thai and Lao's am one; a mark drawn over or under a letter, a joiner, and a
    // Hangul vowel or final jamo none, and an East Asian wide character two), an emoji two where drawn as one, and a mark
    // with no letter before it one.
    function clusterWidth(cluster) {
        if (/[\p{Extended_Pictographic}\u{1F1E6}-\u{1F1FF}]/u.test(cluster)) return /[\uFE0F\u{1F000}-\u{1FFFF}]/u.test(cluster) || wideCharacter.test(cluster) ? 2 : 1;
        let letters = 0;
        for (const character of cluster) letters += wideCharacter.test(character) ? 2 : noColumn.test(character) ? 0 : 1;
        return letters || (/^\p{M}/u.test(cluster) ? 1 : 0);
    }
"""
