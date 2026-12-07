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
 * The function [PAGE_SNAPSHOT_SCRIPT] hides a modal open as the page loads with for the read (adding to the rules of the
 * `shown` style it is handed), declared inside it (so hoisted) and kept apart only for the size of the file.
 */
internal const val PAGE_MODALS_SCRIPT = """
    function hideModals(shown) {
        // A modal open over the page as it loads (a consent form, a site's onboarding with a made-up song of its own) is no
        // part of it, so it is left out of the read, unless it holds most of what the page says.
        const modals = Array.prototype.filter.call(document.querySelectorAll('[aria-modal="true"]'), (element) => !element.parentElement || !element.parentElement.closest('[aria-modal="true"]'));
        try { document.querySelectorAll(':modal').forEach((element) => { if (modals.indexOf(element) < 0) modals.push(element); }); } catch (unsupported) {}
        if (modals.length && document.body) {
            let modalText = 0;
            // `innerText` of a closed modal, which is not rendered, is all its text.
            for (const element of modals) if (element.getClientRects().length) modalText += (element.innerText || '').trim().length;
            if (modalText * 2 < document.body.innerText.trim().length) shown.textContent += ' [aria-modal="true"] { display: none !important; } :modal { display: none !important; }';
        }
    }
"""
