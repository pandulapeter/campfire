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

import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.dispatch_async
import platform.darwin.dispatch_queue_create

/**
 * Has [action] talk to the notification center beside the main thread, after everything asked of it before. Its calls,
 * a removal's above all, wait for a system service that may be busy for long, just after the device has started for one:
 * waited for on the main thread they keep the first frame from being drawn, and iOS ends an app that takes too long to
 * launch. One serial queue, so that a notification posted and then taken down never ends up shown.
 */
internal fun withNotificationCenter(action: (UNUserNotificationCenter) -> Unit) = dispatch_async(notificationCenterQueue) {
    action(UNUserNotificationCenter.currentNotificationCenter())
}

/** Serial, which a queue created without attributes is. */
private val notificationCenterQueue = dispatch_queue_create(label = "com.pandulapeter.campfire.notifications", attr = null)
