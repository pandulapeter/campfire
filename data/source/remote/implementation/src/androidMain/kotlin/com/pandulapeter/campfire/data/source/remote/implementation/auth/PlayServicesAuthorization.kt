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

import android.accounts.Account
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.koin.core.annotation.Provided
import org.koin.core.annotation.Single

/**
 * Google's Identity Services (`AuthorizationClient`), the only way an Android app reaches a Google Drive token: Google
 * ended custom-scheme redirects for Android clients, and matches the app by its package and signing certificate, so no
 * client id is in the build. Asked from the application `Context`, which answers a token silently once the grant stands,
 * with no activity in front (measured, S5).
 */
@Single
internal class PlayServicesAuthorization(
    // Provided rather than declared: the context is what the Android app shell hands to Koin as it starts.
    @Provided private val context: Context,
    private val logger: Logger,
) : PlatformAuthorization {

    private val client by lazy { Identity.getAuthorizationClient(context) }

    /** Without Play services (a device without Google's apps) there is no Google Drive at all; checked once. */
    override val isAvailable by lazy { GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS }

    /**
     * Null where the grant is gone: the consent is asked for again, or the account is no longer on the device. Play
     * services answer the latter with a failure of their own, `CANCELED` ("Cannot find a matching credential", measured
     * on API 30), never a consent to ask for, and without this it would read as the network failing for good. Only that
     * cause of a `CANCELED` was measured, so it is believed only when an immediate second ask answers it too; any other
     * answer of the second ask stands.
     */
    override suspend fun token(scopes: List<String>, account: String): String? {
        val answer = try {
            authorize(scopes, account)
        } catch (exception: SyncNetworkException) {
            if (!exception.isCanceled) throw exception
            try {
                authorize(scopes, account)
            } catch (again: SyncNetworkException) {
                if (!again.isCanceled) throw again
                logger.log("The Google account the connection names is no longer on this device.")
                return null
            }
        }
        return when (answer) {
            is Answer.Granted -> answer.result.accessToken
            is Answer.NeedsConsent -> null
        }
    }

    private val SyncNetworkException.isCanceled get() = (cause as? ApiException)?.statusCode == CommonStatusCodes.CANCELED

    override suspend fun clearToken(token: String) {
        try {
            client.clearToken(ClearTokenRequest.builder().setToken(token).build()).await()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logger.log("Could not clear a Google token: ${exception::class.simpleName}")
        }
    }

    /**
     * Asks for [scopes], for [account] where one is named (an email address, pinned so another account signed in on the
     * device is never used), else for whichever the user picks in Play services' own account choice ahead of the consent
     * ([forgetRememberedAccount]). Any failure of Play services itself (busy, updating, offline) is [SyncNetworkException]:
     * only an answer asking for the user's consent says the grant is gone. So is no answer within [ANSWER_TIMEOUT_MILLIS]:
     * Play services updating themselves may never answer, and a token is asked for under a lock every request of the run
     * waits on.
     */
    suspend fun authorize(scopes: List<String>, account: String?): Answer {
        if (account == null) {
            forgetRememberedAccount()
        }
        val request = AuthorizationRequest.Builder()
            .setRequestedScopes(scopes.map(::Scope))
            .apply { if (account != null) setAccount(Account(account, GOOGLE_ACCOUNT_TYPE)) }
            .build()
        val result = try {
            withTimeout(ANSWER_TIMEOUT_MILLIS) { client.authorize(request).await() }
        } catch (exception: TimeoutCancellationException) {
            throw SyncNetworkException("Google Play services did not answer the request for a token.", exception)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            throw SyncNetworkException("Google Play services could not be asked for a token: ${exception.message}", exception)
        }
        val pendingIntent = result.pendingIntent
        return if (result.hasResolution() && pendingIntent != null) Answer.NeedsConsent(pendingIntent) else Answer.Granted(result)
    }

    /**
     * Play services remember the account an app was last authorized for and, asked with none, go straight to its consent,
     * so a device with two Google accounts could never pick the other one (measured, API 30). Signing out forgets it, and
     * the authorization opens with Play services' account choice where the device has several accounts, as on a first
     * connection. Not the system's account picker (`AccountManager.newChooseAccountIntent`): it lists even a single
     * account, and no app can count the device's accounts without seeing them all. The sign-in client is deprecated in
     * favour of Credential Manager, a library this one call does not justify. A failure only costs the choice.
     */
    @Suppress("DEPRECATION")
    private suspend fun forgetRememberedAccount() {
        try {
            Identity.getSignInClient(context).signOut().await()
            logger.log("Google's remembered account was forgotten, so the sign-in asks which account to use.")
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logger.log("Could not forget Google's remembered account, so the sign-in may skip the account choice: ${exception::class.simpleName}")
        }
    }

    /** The answer the consent screen sent back to the activity; throws `ApiException` where Play services report a failure. */
    fun resultOf(data: Intent?): AuthorizationResult = client.getAuthorizationResultFromIntent(data)

    sealed interface Answer {

        class Granted(val result: AuthorizationResult) : Answer

        /** The consent the user has to see, which only an activity can show. */
        class NeedsConsent(val pendingIntent: PendingIntent) : Answer
    }

    private companion object {
        const val GOOGLE_ACCOUNT_TYPE = "com.google"

        /** As long as a token endpoint is given (`OAuthTokens.TOKEN_TIMEOUT_MILLIS`). */
        const val ANSWER_TIMEOUT_MILLIS = 30_000L
    }
}
