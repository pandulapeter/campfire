/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.auth

import android.content.Intent
import android.content.IntentSender
import kotlinx.coroutines.flow.Flow

/**
 * The way in for the redirect Android delivers as an intent. Public because the activity that receives it lives in
 * `:app:android`, which is the composition root and the only place that knows about intents at all.
 *
 * @param uri The full redirect URI, `<scheme>://<host>?code=...`.
 */
fun onSyncRedirectReceived(uri: String) = AndroidSyncAuthenticator.onRedirectReceived(uri)

/**
 * The consent screens Google Drive's sign-in asks to show, which the activity launches for a result
 * (`StartIntentSenderForResult`) while it exists, handing each result to [onSyncConsentResult]. Public for the same
 * reason as [onSyncRedirectReceived]: only the shell has an activity.
 */
val syncConsentRequests: Flow<IntentSender> get() = AndroidSyncAuthenticator.pendingConsents

/** The way in for the result of a consent screen launched from [syncConsentRequests]. */
fun onSyncConsentResult(resultCode: Int, data: Intent?) = AndroidSyncAuthenticator.onConsentResult(resultCode, data)
