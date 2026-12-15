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
 * The function [PAGE_SNAPSHOT_SCRIPT] hides a screen reader's wording of a drawn text with for the read (persianchords.com
 * spells each chord row out before it), answering what to restore after it, declared inside it (so hoisted) and kept apart
 * only for the size of the file. A text for screen readers alone with no drawn one beside it, a page's title among them,
 * is still read.
 */
internal const val PAGE_SPOKEN_TWINS_SCRIPT = """
    function hideSpokenTwins() {
        // Text drawn on the page but kept from screen readers (`aria-hidden`) with another wording beside it for them alone,
        // in a box no larger than a dot: the reader sees only the first, and a chord of it would be glued to the second.
        const hidden = [];
        document.querySelectorAll('[aria-hidden="true"]').forEach((drawn) => {
            if (!drawn.parentElement || !drawn.textContent.trim()) return;
            const box = drawn.getBoundingClientRect();
            if (box.width <= 2 || box.height <= 2) return;
            for (const twin of Array.from(drawn.parentElement.children)) {
                if (twin === drawn || !twin.style || !twin.textContent.trim() || !/^(absolute|fixed)$/.test(getComputedStyle(twin).position)) continue;
                const dot = twin.getBoundingClientRect();
                if (dot.width > 2 || dot.height > 2 || getComputedStyle(twin).overflow === 'visible') continue;
                hidden.push({element: twin, style: twin.getAttribute('style')});
                twin.style.setProperty('display', 'none', 'important');
            }
        });
        return hidden;
    }
"""
