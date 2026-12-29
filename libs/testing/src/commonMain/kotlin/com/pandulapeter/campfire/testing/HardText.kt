/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.testing

/**
 * What the text of a file, a pasted page, or a field may hold beside the words of [HardName], and what a program written
 * for typed lines gets wrong: one entry for each thing that goes wrong on its own, named for it. None of it can be
 * promised to survive as it is (a lone surrogate has no UTF-8 form), only to be read, kept, shown, and written without
 * failing, and to leave the words around it alone.
 */
enum class HardText(val text: String) {
    EMPTY(""),
    BLANK_LINES("\n \n\t\n"),
    NUL("one\u0000two"),

    /** Characters no text needs: a bell, a backspace, an escape, and a delete. */
    CONTROLS("a\u0007b\u0008c\u001B[0md\u007Fe"),

    /** The line breaks PowerPoint and Word put on the clipboard within a paragraph, one a line. */
    SOFT_LINES("One line of the song\u000BAnother of its lines\u000BA third and a longer one\u000BThe fourth\u000BThe last of them"),

    /** Where XML has no way to write them, a vertical tab and a form feed. */
    PAGE_BREAKS("one\u000Btwo\u000Cthree"),
    BYTE_ORDER_MARK("\uFEFFone\uFEFFtwo"),
    WINDOWS_LINES("one\r\ntwo\r\n\r\nthree\r\n"),
    OLD_MAC_LINES("one\rtwo\r\rthree"),

    /** What Unicode calls the end of a line, and `lines()` does not. */
    UNICODE_LINES("one\u2028two\u2029three\u0085four"),
    LONE_HIGH_SURROGATE("one\uD83Dtwo"),
    LONE_LOW_SURROGATE("one\uDD25two"),

    /** A pair the wrong way round, and one cut by the end of the text. */
    SURROGATES_OUT_OF_ORDER("\uDD25\uD83D and \uD83D"),
    NOT_CHARACTERS("one\uFFFEtwo\uFFFFthree\uFFFD"),

    /** Direction marks opened and never closed. */
    OPEN_DIRECTIONS("one\u202Etwo\u2067three\u200F"),

    /** More marks on a letter than any script puts there. */
    STACKED_MARKS("Z\u0351\u036B\u0343\u036A\u0302".repeat(8)),
    MARK_FIRST("\u0301one"),
    OPEN_BRACKETS("[Am {title: <b [["),
    CLOSING_BRACKETS("Am] title} b> ]]"),
    DIRECTIVES_CUT("{\n{title\n{title:\n{:}\n{}"),
    LONG_LINE("la ".repeat(3_000)),

    /** A line with nowhere to break it. */
    LONG_WORD("la".repeat(4_000)),
    MANY_LINES("[Am]la\n".repeat(2_000)),
}
