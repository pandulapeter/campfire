/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.presentation.ui

import com.pandulapeter.campfire.presentation.ui.theme.interfaceScale
import kotlin.js.ExperimentalWasmJsInterop

/**
 * Puts the boxes of Compose's accessibility mirror, the invisible elements a screen reader or a switch lands on, over what
 * they name. The interface is drawn at [interfaceScale] by scaling the density (`ProvideInterfaceScale`), and the mirror
 * divides a node's pixels by that node's own density rather than the canvas's, so every box would be as many times too far
 * from the top left corner, and too large, as the interface is smaller. Scaling the mirror's content back from that corner
 * by the same factor undoes exactly that.
 *
 * A style rule in the shadow root Compose draws into rather than a style set on the mirror, which Compose makes only once
 * something asks for it and owns the inline style of. Nothing at all where the interface is drawn at its full size.
 */
internal fun startScalingAccessibilityMirror() {
    if (interfaceScale != 1f) addAccessibilityMirrorScale(interfaceScale.toDouble())
}

private fun addAccessibilityMirrorScale(scale: Double) {
    js(
        """(function () {
            const app = document.getElementById('app');
            const host = app && Array.from(app.querySelectorAll('*')).find(function (element) { return element.shadowRoot; });
            if (!host || host.shadowRoot.getElementById('campfire-a11y-scale')) return;
            const style = document.createElement('style');
            style.id = 'campfire-a11y-scale';
            style.textContent = '#cmp_a11y_root > div { transform: scale(' + scale + '); transform-origin: 0 0; }';
            host.shadowRoot.appendChild(style);
        })()"""
    )
}
