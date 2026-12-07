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
 * The function [PAGE_SNAPSHOT_SCRIPT] finds a chord a page draws as generated content with, declared inside it (so
 * hoisted) and kept apart only for the size of the file.
 *
 * A page may draw a chord's name over the letter it is sung on as that letter's `::before` (`content: attr(data-chord)`,
 * moved up by its style, as maxitabs.com does), which `innerText` leaves out, keeping only the room it takes as spaces in
 * the lyric. Such a name, capitalized, is the chord's (an annotation in brackets after it, `A(STOP)`, left out) where the
 * box is raised: relatively positioned above its line, absolutely positioned over it, or set as a superscript.
 */
internal const val PAGE_GENERATED_CHORDS_SCRIPT = """
    function generatedChordOf(element, isChordName) {
        const before = getComputedStyle(element, '::before');
        const content = before.content;
        if (!content || content[0] !== '"' || content.length > 32) return null;
        const text = content.slice(1, -1).trim();
        const name = isChordName(text) ? text : text.replace(/\s*\([^()]*\)$/, '');
        if (!/^[A-Z]/.test(name) || !isChordName(name)) return null;
        const raised = (before.position === 'relative' && parseFloat(before.top) < 0) || (before.position === 'absolute' && (parseFloat(before.top) < 0 || parseFloat(before.bottom) > 0)) || /^(super|text-top)$/.test(before.verticalAlign);
        return raised ? name : null;
    }
"""
