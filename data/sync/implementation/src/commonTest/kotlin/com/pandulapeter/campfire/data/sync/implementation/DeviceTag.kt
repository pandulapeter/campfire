/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import io.ktor.client.HttpClient
import io.ktor.client.plugins.api.createClientPlugin

/** The query parameter a device's client adds to each of its requests, which the services' stand-ins ignore. */
internal const val DEVICE_PARAMETER = "testDevice"

/** This client naming [device] in each of its requests, so that what happens to one device's network happens to it alone. */
internal fun HttpClient.taggedAs(device: String) = config {
    install(createClientPlugin("TestDevice") { onRequest { request, _ -> request.url.parameters.append(DEVICE_PARAMETER, device) } })
}
