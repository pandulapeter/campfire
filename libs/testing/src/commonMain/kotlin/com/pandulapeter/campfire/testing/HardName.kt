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
 * What a user may call a song, an artist, a setlist, or a file, and what a program written for `Song 1` gets wrong: one
 * entry for each thing that goes wrong on its own, named for it. Each is something a keyboard types or a page is copied
 * from; what only a file's bytes hold is [HardText]'s. A name or a script that once broke something is added here, where
 * every test drawing from this list meets it.
 *
 * Not every one can be the name of a file: [canNameFile] says which.
 */
enum class HardName(val text: String) {
    /** Letters whose accents fold away, and ő, which Latin-1 lacks. */
    HUNGARIAN("Árvíztűrő tükörfúrógép"),

    /** The same name as [HUNGARIAN], spelled as a Mac hands it back. */
    HUNGARIAN_DECOMPOSED("A\u0301rvi\u0301ztu\u030Bro\u030B tu\u0308ko\u0308rfu\u0301ro\u0301ge\u0301p"),
    ROMANIAN("Știință și țară"),
    SLOVAK("Ľúbezný ĺkot ďateľa"),
    POLISH("Zażółć gęślą jaźń"),
    FRENCH("Œuvre d’été naïve, ça"),

    /** `й`, `ё`, and `ї`, which are one letter composed and two decomposed. */
    CYRILLIC("Йод, ёж і їжак"),
    CYRILLIC_DECOMPOSED("И\u0306од, е\u0308ж і і\u0308жак"),

    /** The apostrophe Unicode has for the language, which is a letter to it. */
    UKRAINIAN("П\u02BCять хвилин"),

    /** The same name as [UKRAINIAN], as it is typed. */
    UKRAINIAN_STRAIGHT_APOSTROPHE("П'ять хвилин"),

    /** `ά`, and a final sigma, which is another letter than the one its capital gives back. */
    GREEK("Όταν ο ΟΔΥΣΣΕΥΣ γυρνά πίσω, άνεμος"),
    HEBREW("שיר ארוך"),

    /** Points in an order of their own, and a shin whose composed form NFC takes apart. */
    HEBREW_POINTED("שִׁיר \uFB2A"),

    /** `أ` and `آ` are composed; the vowels are marks. */
    ARABIC("أُغْنِيَة آخر الليل"),

    /** A zero width non-joiner inside a word. */
    PERSIAN("می\u200Cخواهم پرواز کنم"),

    /** The same name as [PERSIAN], typed with the Arabic yeh and kaf. */
    PERSIAN_ON_ARABIC_KEYS("\u0645\u064A\u200C\u062E\u0648\u0627\u0647\u0645 \u067E\u0631\u0648\u0627\u0632 \u0643\u0646\u0645"),
    KOREAN("한국의 노래"),

    /** The same name as [KOREAN], every syllable as its two or three letters. */
    KOREAN_DECOMPOSED("\u1112\u1161\u11AB\u1100\u116E\u11A8\u110B\u1174 \u1102\u1169\u1105\u1162"),

    /** Voiced kana are composed, and nothing separates the words. */
    JAPANESE("がんばれ日本語ポップ"),
    THAI("เพลงรักที่นี่"),

    /** `क़`, whose composed form NFC takes apart, and vowel signs that take room of their own. */
    HINDI("\u0958लम की कहानी"),

    /** `ொ`, one sign composed and two decomposed. */
    TAMIL("ப\u0BCAன் வானம்"),

    /** Hebrew, Latin, and a number in one line, each read its own way. */
    MIXED_DIRECTIONS("שיר (live) 2 – Bob"),
    EMOJI("Camp 🔥 fire"),

    /** One picture of several characters, held together by joiners, a skin tone, a flag, and a variation selector. */
    EMOJI_JOINED("👩\u200D👩\u200D👧\u200D👦 👍🏽 🇭🇺 ❤\uFE0F"),

    /** A letter past U+FFFF whose two cases are two code points, and an ideograph there. */
    SUPPLEMENTARY("𐐀𐐨 𠀀"),

    /** Letters one of whose cases is longer than the other, or has none. */
    CASE_CHANGES_LENGTH("İstanbul ẞ ŉ ﬁ ǰ ΐ"),
    EMPTY(""),
    SPACES("  "),

    /** Blank to a reader, and not to `isNotEmpty`: no-break, ideographic, and zero width spaces. */
    INVISIBLE("\u00A0\u3000\u200B"),
    SPACES_AROUND(" Around "),
    ONE_LETTER("a"),
    PUNCTUATION("?!"),
    DOT("."),
    PARENT_FOLDER(".."),
    DOTS("..."),

    /** The name a system hides. */
    LEADING_DOT(".hidden"),

    /** What Windows strips from a name's end. */
    TRAILING_DOT("Etc."),

    /** What Windows keeps for its devices, alone and before an extension. */
    DEVICE("CON"),
    DEVICE_WITH_EXTENSION("aux.cho"),
    SLASH("AC/DC"),
    BACKSLASH("AC\\DC"),

    /** The characters Windows refuses beside those two. */
    WINDOWS_REFUSES("What? *a* <b>: \"c\" | d"),
    QUOTES("'It’s' \"said\" „so” “too”"),

    /** What a formatter and an address each read as theirs. */
    PERCENT("100% sure %1\$s %d %2F %"),
    ADDRESS("a?b=c&d=e#f+g"),

    /** What ChordPro and markup read as theirs. */
    MARKUP("[Am] {title: x} <b>&amp;</b>"),
    DASHES("a-b - c_d -"),

    /** Already numbered, as a second file of a name is. */
    NUMBERED("Song (2)"),
    NUMBERED_BY_LIBRARY("song_2"),

    /** Near what a file system takes: 255 bytes on most, with an extension still to come. */
    LONG_WORD("a".repeat(251)),

    /** As many characters as [LONG_WORD] in three times the bytes. */
    LONG_WORD_OF_WIDE_LETTERS("가".repeat(251)),
    LONG_WORDS("Long ".repeat(60).trim()),
    ;

    /** Whether a file can have this name on every system but Windows, with [extension] behind it. */
    fun canNameFile(extension: String = ""): Boolean = fits(text + extension)

    companion object {
        private const val MAX_FILE_NAME_BYTES = 255

        /** Whether [name] is one on every system but Windows: no path, no nothing, and at most 255 bytes. */
        fun fits(name: String): Boolean = name.isNotEmpty() && name != "." && name != ".." && '/' !in name && '\\' !in name &&
            name.encodeToByteArray().size <= MAX_FILE_NAME_BYTES
    }
}
