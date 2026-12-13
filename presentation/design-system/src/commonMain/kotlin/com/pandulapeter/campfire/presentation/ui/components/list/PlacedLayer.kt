/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Density

/**
 * A graphics layer for values worked out from a derived state: [read] while the node is placed, and only handed to
 * [block], which reads no state itself.
 *
 * Compose fills in every layer through one shared [GraphicsLayerScope], reset before a layer's block runs. A derived
 * state calculated inside a block sends the pending state changes out at once, and the layers those invalidate run
 * their own blocks on that same scope before the first one goes on: whatever they set and it does not (the
 * translation of a list item sliding to its place) is then applied to its layer too, and stays until one of its own
 * reads changes. Read while placing, the derived state does that outside every block, and a change of it places the
 * node again without measuring or recomposing it.
 */
fun <T> Modifier.placedLayer(read: Density.() -> T, block: GraphicsLayerScope.(T) -> Unit) = layout { measurable, constraints ->
    val density: Density = this
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
        val value = density.read()
        placeable.placeWithLayer(0, 0) { block(value) }
    }
}
