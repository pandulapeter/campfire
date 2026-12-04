/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCClass
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.staticCFunction
import platform.UIKit.UITextSmartDashesType
import platform.UIKit.UITextSmartQuotesType
import platform.darwin.NSInteger
import platform.objc.class_addMethod
import platform.objc.objc_getClass
import platform.objc.sel_registerName

/**
 * Keeps the keyboard from typing `--` as a long dash and `"` as a curly quote, which would break the tabs and the directives
 * typed in the editor. Compose's text fields have no option for it: their view leaves out the two optional methods UIKit
 * asks, so they are added to the class it is made of, for every field of the app.
 */
@OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)
internal fun turnOffSmartPunctuation() {
    val textInputView = objc_getClass(TEXT_INPUT_VIEW_CLASS) as? ObjCClass
    if (textInputView == null) {
        println("Smart punctuation stays on: Compose has no $TEXT_INPUT_VIEW_CLASS")
        return
    }
    val smartDashesType = staticCFunction<COpaquePointer?, COpaquePointer?, NSInteger> { _, _ -> UITextSmartDashesType.UITextSmartDashesTypeNo.value }
    val smartQuotesType = staticCFunction<COpaquePointer?, COpaquePointer?, NSInteger> { _, _ -> UITextSmartQuotesType.UITextSmartQuotesTypeNo.value }
    class_addMethod(textInputView, sel_registerName("smartDashesType"), smartDashesType.reinterpret(), RETURNS_NS_INTEGER)
    class_addMethod(textInputView, sel_registerName("smartQuotesType"), smartQuotesType.reinterpret(), RETURNS_NS_INTEGER)
}

/** What Compose's `ComposeTextInputView` extends. */
private const val TEXT_INPUT_VIEW_CLASS = "CMPEditMenuView"
private const val RETURNS_NS_INTEGER = "q@:"
