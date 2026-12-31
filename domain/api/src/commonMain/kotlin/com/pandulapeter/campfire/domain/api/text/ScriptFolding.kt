/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.text

/**
 * What one script writes optionally on top of its letters, which sorting and searching look through: the marks a text
 * may or may not carry (vowel points, cantillation, short vowels), the letters with a form of their own at the end
 * of a word, which are the same letter to someone looking for a word they may have typed only the start of, and the letters,
 * digits, and apostrophes one keyboard types as another character than the next.
 *
 * Only the sort and search keys are folded this way, never a file name (`LibraryFiles.normalizedName` keeps its own
 * rules): a name is never migrated, so a changed rule would file one title under two names over time.
 *
 * @param marks The code points whose marks are dropped. Only a nonspacing mark (Mn) among them is: a block mixes its
 *   marks with punctuation and letters (a hyphen or a verse end between the points), which stay.
 * @param letterForms The other forms of characters, each folded to the letter at the same index of [baseLetters].
 * @param fillers What is drawn only to stretch a word (Arabic's tatweel, `سـلام`), dropped as the marks are.
 */
internal class ScriptFolding(
    val marks: List<CharRange>,
    val letterForms: String,
    val baseLetters: String,
    val fillers: String,
)

/**
 * One row per script, Hebrew first: its points and cantillation, and its five final letters. Arabic's harakat, the
 * superscript alef, and the small marks Quranic and religious texts carry follow, and its tatweel; its letters'
 * contextual forms are separate code points only in the presentation forms blocks, which text typed today does not use.
 * Persian shares the row: its yeh and kaf are other characters than Arabic's (`ي` and `ى`, `ك`), which older keyboards and
 * Windows-1256 have in their place, its `ۀ` is also a `ه` with a mark, and both scripts' digits are the ASCII ones. The alefs
 * with a hamza or a madda (`أ`, `آ`) are letters of their own and stay.
 * Greek has its final sigma alone, its accents being `withoutAccent`'s.
 * Ukrainian's apostrophe is a letter to Unicode (U+02BC), and nearly everyone types a straight or a curly one, which every
 * language's apostrophes are folded to as well.
 */
private val SCRIPT_FOLDINGS = listOf(
    ScriptFolding(
        marks = listOf('֑'..'ׇ'),
        letterForms = "ךםןףץ",
        baseLetters = "כמנפצ",
        fillers = "",
    ),
    ScriptFolding(
        marks = listOf('\u0610'..'\u061A', 'ً'..'ٟ', 'ٰ'..'ٰ', '\u06D6'..'\u06ED'),
        letterForms = "\u064A\u0649\u0643\u06C0" + "\u06F0\u06F1\u06F2\u06F3\u06F4\u06F5\u06F6\u06F7\u06F8\u06F9" + "\u0660\u0661\u0662\u0663\u0664\u0665\u0666\u0667\u0668\u0669",
        baseLetters = "\u06CC\u06CC\u06A9\u0647" + "0123456789" + "0123456789",
        fillers = "\u0640",
    ),
    ScriptFolding(
        marks = emptyList(),
        letterForms = "ς",
        baseLetters = "σ",
        fillers = "",
    ),
    ScriptFolding(
        marks = emptyList(),
        letterForms = "\u02BC\u2018\u2019",
        baseLetters = "'''",
        fillers = "",
    ),
)

/** Below the first character of [SCRIPT_FOLDINGS] nothing is folded, which is every letter of a Latin text. */
private val FIRST_FOLDED = SCRIPT_FOLDINGS.minOf { folding ->
    minOf(folding.marks.minOfOrNull { it.first } ?: Char.MAX_VALUE, folding.letterForms.minOrNull() ?: Char.MAX_VALUE)
}

/** A mark of one of [SCRIPT_FOLDINGS]' rows, which sorting and searching drop. */
internal fun Char.isFoldableMark() = this >= FIRST_FOLDED &&
    category == CharCategory.NON_SPACING_MARK &&
    SCRIPT_FOLDINGS.any { folding -> folding.marks.any { this in it } }

/** A filler of one of [SCRIPT_FOLDINGS]' rows, which sorting and searching drop with the marks. */
internal fun Char.isFoldableFiller() = this >= FIRST_FOLDED && SCRIPT_FOLDINGS.any { folding -> this in folding.fillers }

/** The character behind another form of it in one of [SCRIPT_FOLDINGS]' rows, or the character itself. */
internal fun Char.withBaseLetterForm(): Char {
    // The acute accent and the backtick are apostrophes too, but as a row's they would send every letter through the table.
    if (this == '`' || this == '\u00B4') return '\''
    if (this < FIRST_FOLDED) return this
    SCRIPT_FOLDINGS.forEach { folding ->
        val index = folding.letterForms.indexOf(this)
        if (index >= 0) return folding.baseLetters[index]
    }
    return this
}
