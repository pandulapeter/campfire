/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.library

/**
 * The 8-bit code pages a file that is not UTF-8 is read through.
 *
 * @param script What a code page of another script than the Latin one is told by, null for the Latin ones.
 */
internal enum class CodePage(val script: ScriptLetters? = null) {
    WINDOWS_1252,
    WINDOWS_1250,
    ISO_8859_2,

    /** Ukrainian and Russian. */
    WINDOWS_1251(
        ScriptLetters(
            characters =
                "ЂЃ‚ѓ„…†‡€‰Љ‹ЊЌЋЏ" +
                    "ђ‘’“”•–—\uFFFD™љ›њќћџ" +
                    "\u00A0ЎўЈ¤Ґ¦§Ё©Є«¬\u00AD®Ї" +
                    "°±Ііґµ¶·ё№є»јЅѕї" +
                    "АБВГДЕЖЗИЙКЛМНОП" +
                    "РСТУФХЦЧШЩЪЫЬЭЮЯ" +
                    "абвгдежзийклмноп" +
                    "рстуфхцчшщъыьэюя",
            rarities =
                "9969666666969999966666669696999969996966969666696665996696869998" +
                    "5757658657666546565688888998798646465475465554354545777778976975",
        ),
    ),

    /** Greek, and ISO-8859-7 but for its `Ά`. */
    WINDOWS_1253(
        ScriptLetters(
            characters =
                "€\uFFFD‚ƒ„…†‡\uFFFD‰\uFFFD‹\uFFFD\uFFFD\uFFFD\uFFFD" +
                    "\uFFFD‘’“”•–—\uFFFD™\uFFFD›\uFFFD\uFFFD\uFFFD\uFFFD" +
                    "\u00A0΅Ά£¤¥¦§¨©\uFFFD«¬\u00AD®―" +
                    "°±²³΄µ¶·ΈΉΊ»Ό½ΎΏ" +
                    "ΐΑΒΓΔΕΖΗΘΙΚΛΜΝΞΟ" +
                    "ΠΡ\uFFFDΣΤΥΦΧΨΩΪΫάέήί" +
                    "ΰαβγδεζηθικλμνξο" +
                    "πρςστυφχψωϊϋόύώ\uFFFD",
            rarities =
                "6969666696969999966666669696999966766666669666666666696677667689" +
                    "9496759675666595659556879799666593856495645554845454457696996789",
        ),
    ),

    /** Hebrew, and ISO-8859-8. */
    WINDOWS_1255(
        ScriptLetters(
            characters =
                "€\uFFFD‚ƒ„…†‡ˆ‰\uFFFD‹\uFFFD\uFFFD\uFFFD\uFFFD" +
                    "\uFFFD‘’“”•–—˜™\uFFFD›\uFFFD\uFFFD\uFFFD\uFFFD" +
                    "\u00A0¡¢£₪¥¦§¨©×«¬\u00AD®¯" +
                    "°±²³´µ¶·¸¹÷»¼½¾¿" +
                    "\u05B0\u05B1\u05B2\u05B3\u05B4\u05B5\u05B6\u05B7\u05B8\u05B9\uFFFD\u05BB\u05BC\u05BD\u05BE\u05BF" +
                    "\u05C0\u05C1\u05C2\u05C3\u05F0\u05F1\u05F2\u05F3\u05F4\uFFFD\uFFFD\uFFFD\uFFFD\uFFFD\uFFFD\uFFFD" +
                    "\u05D0\u05D1\u05D2\u05D3\u05D4\u05D5\u05D6\u05D7\u05D8\u05D9\u05DA\u05DB\u05DC\u05DD\u05DE\u05DF" +
                    "\u05E0\u05E1\u05E2\u05E3\u05E4\u05E5\u05E6\u05E7\u05E8\u05E9\u05EA\uFFFD\uFFFD\u200E\u200F\uFFFD",
            rarities =
                "6969666696969999966666666696999966666666666666666666696666666666" +
                    "7777777777977777777799999999999945654375636545465658596644499669",
        ),
    ),

    /** Persian and Arabic. It has no `ی` of its own: Persian typed in it has the Arabic `ي`. */
    WINDOWS_1256(
        ScriptLetters(
            characters =
                "€\u067E‚ƒ„…†‡ˆ‰\u0679‹Œ\u0686\u0698\u0688" +
                    "\u06AF‘’“”•–—\u06A9™\u0691›œ\u200C\u200D\u06BA" +
                    "\u00A0\u060C¢£¤¥¦§¨©\u06BE«¬\u00AD®¯" +
                    "°±²³´µ¶·¸¹\u061B»¼½¾\u061F" +
                    "\u06C1\u0621\u0622\u0623\u0624\u0625\u0626\u0627\u0628\u0629\u062A\u062B\u062C\u062D\u062E\u062F" +
                    "\u0630\u0631\u0632\u0633\u0634\u0635\u0636×\u0637\u0638\u0639\u063A\u0640\u0641\u0642\u0643" +
                    "à\u0644â\u0645\u0646\u0647\u0648çèéêë\u0649\u064Aîï" +
                    "\u064B\u064C\u064D\u064Eô\u064F\u0650÷\u0651ù\u0652ûü\u200E\u200F\u06D2",
            rarities =
                "6769666696969899666666665696966966666666669666666666696666666666" +
                    "9978989357497764846557997968966794944449999983997777977979799669",
        ),
    ),
}

/**
 * The upper half of the code page of a script that shares no letter with ASCII.
 *
 * @param characters What the bytes from 0x80 on are, the replacement character for those the code page leaves undefined.
 * @param rarities How rare each of those bytes is in the languages written in it, a digit each: about the bits it takes to
 *   tell a letter among the others (3 for one letter in eight), 6 for a sign any text may hold, and 9 for what they never write.
 *   Counted over the texts of a whole operating system in each language, and of the app itself in Persian.
 */
internal class ScriptLetters(
    val characters: String,
    private val rarities: String,
) {
    fun rarityOf(value: Int) = rarities[value - 0x80] - '0'
}
