/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.corpus

import com.pandulapeter.campfire.chordpro.convert.ChordSheet
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.chordpro.convert.ChordSheetHtml
import com.pandulapeter.campfire.chordpro.convert.ChordSheetStructure
import com.pandulapeter.campfire.testing.assertReadsDamaged
import java.io.File
import kotlin.test.Test

/** Every text of the song corpus cut off or slipped in anywhere and then pasted: the converter reads each one as something. */
class DamagedSheetTest {

    @Test
    fun `a sheet cut off or damaged anywhere is converted`() = File(requireNotNull(javaClass.getResource("/corpus")).toURI()).listFiles().orEmpty().sortedBy { it.name }.forEach { file ->
        assertReadsDamaged(
            text = file.readText(),
            readers = mapOf(
                "convert" to { ChordSheetConverter.convert(ChordSheet.ofPlainText(it)) },
                "fragment" to { ChordSheetConverter.convertFragment(it) },
                "structure" to { ChordSheetStructure.hasSongStructure(it) },
            ),
            step = 7,
        )
    }

    @Test
    fun `a page’s HTML cut off or damaged anywhere is read or left alone`() = assertReadsDamaged(
        text = "<!--StartFragment--><pre class='tab'><b data-chord=\"G\">G</b>     <span>D7</span>\nDown &amp; by &#x74;he river<br/></pre><script>var a = \"\\\"\";</script>",
        readers = mapOf("html" to { ChordSheetHtml.chordSheetText(it) }),
    )
}
