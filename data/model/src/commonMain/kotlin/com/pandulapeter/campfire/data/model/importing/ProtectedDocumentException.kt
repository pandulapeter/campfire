/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.importing

/**
 * A document encrypted by whoever made it, whether it asks for a password or opens without one, as a PDF whose author has
 * switched copying off does. Its text is not read either way, but whoever has it may get a copy without the protection.
 */
class ProtectedDocumentException : Exception("The document is protected")
