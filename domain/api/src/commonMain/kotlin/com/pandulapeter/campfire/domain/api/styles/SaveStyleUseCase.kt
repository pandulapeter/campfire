/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.styles

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.style.LibraryStyle

interface SaveStyleUseCase {

    /**
     * Writes [style], normalized, as the style block a style file holds, and returns the style it became. With
     * [fileName] it is written over that style (Save, or Replace); without one it is a new style (Save as new), its
     * file named by the style's name, normalized, and numbered beside a taken name: a new style's [style] must have a
     * name, or this throws [IllegalArgumentException]. One saved over a file may have none, since the library lists a
     * style whose style names nothing by its file's name. Written over a file holding a style of its name ([expectedText],
     * else what the file holds now), only the lines that differ change, every other line and every attribute this version
     * cannot read kept as the file holds them.
     *
     * @param expectedText With [fileName], the text the style was opened with: it is written only over a file still
     *   holding exactly that (`StyleRepository.saveStyle`), and null comes back, nothing written, where the file
     *   changed or is gone meanwhile, which [GetStyleUseCase] tells apart. Null writes over whatever is there, a file
     *   deleted meanwhile written again.
     */
    suspend operator fun invoke(style: BackingStyle, fileName: String?, expectedText: String?): LibraryStyle?
}
