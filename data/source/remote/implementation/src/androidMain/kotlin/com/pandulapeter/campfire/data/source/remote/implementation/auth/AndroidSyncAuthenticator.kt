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

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Bundle
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthenticator
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.OAuthRedirectConfiguration
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.selects.select
import org.koin.core.annotation.Provided
import org.koin.core.annotation.Single

/**
 * The consent page is opened in the user's own browser, and the redirect comes back as an intent on the custom
 * scheme, which the launcher activity forwards here.
 *
 * The browser rather than a WebView on purpose: a page that asks for a password must be somewhere the user can see
 * the address bar and their own saved credentials, and an embedded WebView is exactly what a phishing page would use.
 *
 * Nothing tells an app that the user backed out of a browser it launched, so waiting for the redirect alone would
 * leave a cancelled authorization waiting forever with no way back. What is observable is the app itself coming
 * forward again, which is what [awaitAbandoned] watches for.
 *
 * A provider without a redirect (Google Drive) signs in through [playServices] instead ([authorizeNatively]): its consent
 * is a screen of Play services' own, which only an activity can show, so it is handed to the shell's activity
 * ([consentRequests]) and its answer handed back as an activity result ([onConsentResult]).
 */
@Single
internal class AndroidSyncAuthenticator(
    // Provided rather than declared: the context is what the Android app shell hands to Koin as it starts, which no
    // shared module can see.
    @Provided private val context: Context,
    private val playServices: PlayServicesAuthorization,
    private val logger: Logger,
) : SyncAuthenticator {

    override suspend fun prepareRedirectUri(redirect: OAuthRedirectConfiguration) = redirect.uri

    /**
     * The redirect and the page are ignored: the answer comes back through the activity whatever its scheme, and the
     * browser closes itself, so nothing of the app's is ever rendered in it.
     */
    override suspend fun authorize(
        authorizationUrl: String,
        redirect: OAuthRedirectConfiguration,
        completionPage: AuthorizationCompletionPage,
    ): SyncAuthenticator.AuthorizationOutcome = coroutineScope {
        discardStaleRedirects()
        val application = context as? Application
        val hasReturned = CompletableDeferred<Unit>()
        // Registered before the browser is launched, or the app could be backgrounded before anything is watching.
        val callbacks = application?.watchForReturnToForeground(hasReturned)
        // Set before the browser is launched, which stops the activity: that stop must already know it is no way out.
        isAwaitingRedirect = true
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(authorizationUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            val received = async { redirects.receive() }
            val abandoned = async { if (application == null) awaitCancellation() else awaitAbandoned(hasReturned) }
            try {
                select {
                    received.onAwait { SyncAuthenticator.AuthorizationOutcome.Received(it) }
                    abandoned.onAwait {
                        logger.log("The browser was closed before the service answered.")
                        // The user backing out, which is not a failure to explain, see Cancelled.
                        SyncAuthenticator.AuthorizationOutcome.Cancelled()
                    }
                }
            } finally {
                received.cancel()
                abandoned.cancel()
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            SyncAuthenticator.AuthorizationOutcome.Cancelled(exception.toString())
        } finally {
            isAwaitingRedirect = false
            callbacks?.let { application.unregisterActivityLifecycleCallbacks(it) }
        }
    }

    /**
     * Play services' account choice (where the device has several Google accounts) and consent go to the activity as one
     * screen, and its answer comes back through [onConsentResult]; silent where neither is needed. The user backing out of
     * either is a cancelled result; a failure Play services report says why, and their not answering at all is the network's.
     */
    override suspend fun authorizeNatively(scopes: List<String>): SyncAuthenticator.AuthorizationOutcome = try {
        when (val answer = playServices.authorize(scopes, account = null)) {
            is PlayServicesAuthorization.Answer.Granted -> answer.result.toOutcome()
            is PlayServicesAuthorization.Answer.NeedsConsent -> {
                discardStaleConsentResults()
                consentRequests.send(answer.pendingIntent.intentSender)
                val (resultCode, data) = consentResults.receive()
                if (resultCode == Activity.RESULT_OK) {
                    playServices.resultOf(data).toOutcome()
                } else {
                    logger.log("The Google consent was closed before it answered.")
                    SyncAuthenticator.AuthorizationOutcome.Cancelled()
                }
            }
        }
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: SyncNetworkException) {
        // Play services busy, updating, or offline: thrown on, so that the failure names the network.
        throw exception
    } catch (exception: Exception) {
        SyncAuthenticator.AuthorizationOutcome.Cancelled(exception.toString())
    }

    private fun AuthorizationResult.toOutcome(): SyncAuthenticator.AuthorizationOutcome {
        val token = accessToken ?: return SyncAuthenticator.AuthorizationOutcome.Cancelled("Google Play services granted no token.")
        return SyncAuthenticator.AuthorizationOutcome.Granted(accessToken = token, grantedScopes = grantedScopes)
    }

    /** An answer left from an attempt the process gave up on, which must not answer this one. */
    private fun discardStaleConsentResults() {
        do {
            val isStale = consentResults.tryReceive().isSuccess || consentRequests.tryReceive().isSuccess
        } while (isStale)
    }

    /**
     * The redirect that arrived with nobody waiting for it. The browser the consent page opens in pushes the app into
     * the background, and on a device short of memory the process is gone by the time the service answers: the
     * redirect then starts a new one, in which [authorize] is not running. The activity has put it into [redirects]
     * by the time start up asks, and the pending authorization was written down before the browser opened, which is
     * all that finishing it takes.
     */
    override suspend fun consumePendingRedirect(): String? = redirects.tryReceive().getOrNull()

    /**
     * The redirect intent brings the activity forward too, so coming back is not by itself proof that the user gave
     * up - it is only that once the redirect has had a moment to arrive and has not.
     */
    private suspend fun awaitAbandoned(hasReturned: CompletableDeferred<Unit>) {
        hasReturned.await()
        delay(REDIRECT_GRACE_MILLIS)
    }

    private fun Application.watchForReturnToForeground(hasReturned: CompletableDeferred<Unit>) =
        object : Application.ActivityLifecycleCallbacks {

            // The app has to have gone away first: the pause caused by launching the browser is what starts this.
            private var hasBeenBackgrounded = false

            override fun onActivityPaused(activity: Activity) {
                hasBeenBackgrounded = true
            }

            override fun onActivityResumed(activity: Activity) {
                if (hasBeenBackgrounded) {
                    hasReturned.complete(Unit)
                }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        }.also(::registerActivityLifecycleCallbacks)

    /**
     * Anything still waiting belongs to an attempt the user abandoned, and would answer this one with a stale
     * redirect, so only the authorization that is about to start can complete.
     */
    private fun discardStaleRedirects() {
        var result = redirects.tryReceive()
        while (result.isSuccess) {
            result = redirects.tryReceive()
        }
    }

    companion object {

        private val redirects = Channel<String>(Channel.CONFLATED)

        /** The consent screens Play services asks to show, for the activity to launch for a result. */
        private val consentRequests = Channel<IntentSender>(Channel.CONFLATED)

        /** The activity results of those screens: the result code and the data. */
        private val consentResults = Channel<Pair<Int, Intent?>>(Channel.CONFLATED)

        val pendingConsents = consentRequests.receiveAsFlow()

        /**
         * Whether [authorize] has sent the user to the consent page and is waiting for its redirect. The browser opens
         * in a task of its own, so the activity is stopped as if the user had left the app; read on the main thread by
         * the activity's stop, written by [authorize] on whichever thread it runs on.
         */
        @Volatile
        var isAwaitingRedirect = false
            private set

        /** Called by the activity with the result of a consent screen it launched from [pendingConsents]. */
        fun onConsentResult(resultCode: Int, data: Intent?) {
            consentResults.trySend(resultCode to data)
        }

        /**
         * Called by the activity that receives the redirect intent. Conflated rather than buffered: only the most
         * recent redirect can possibly be the answer to the authorization that is waiting.
         */
        fun onRedirectReceived(uri: String) {
            redirects.trySend(uri)
        }
    }
}

/** How long the redirect has to arrive after the app comes forward before the attempt counts as abandoned. */
private const val REDIRECT_GRACE_MILLIS = 750L
