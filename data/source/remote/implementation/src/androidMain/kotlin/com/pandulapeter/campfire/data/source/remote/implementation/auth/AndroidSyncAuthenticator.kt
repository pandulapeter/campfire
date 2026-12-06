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
import android.net.Uri
import android.os.Bundle
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthenticator
import com.pandulapeter.campfire.data.source.remote.api.sync.model.OAuthRedirectConfiguration
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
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
 */
@Single
internal class AndroidSyncAuthenticator(
    // Provided rather than declared: the context is what the Android app shell hands to Koin as it starts, which no
    // shared module can see.
    @Provided private val context: Context,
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
            callbacks?.let { application.unregisterActivityLifecycleCallbacks(it) }
        }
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
