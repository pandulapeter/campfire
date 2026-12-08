/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.api.sync

import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.source.remote.api.sync.model.OAuthRedirectConfiguration

/**
 * How a platform gets the user through the service's consent page and back.
 *
 * The four platforms do this in genuinely different ways, and one of them cannot return a value at all: the web
 * navigates away from the running app, so the answer arrives at the *next* start. That is why the result is an
 * outcome rather than a URL, and why [consumePendingRedirect] exists - modelling the awkward case in the interface
 * keeps it from becoming a special case in the sync engine.
 */
interface SyncAuthenticator {

    /**
     * Opens whatever this platform needs in order to be redirected to, and returns the URI the service has to send
     * the user back to. Null where the platform cannot receive a redirect at all, which asks the provider for its
     * copy-a-code flow instead.
     *
     * Separate from [authorize] because the redirect URI has to be part of the authorization URL, and on the desktop
     * it is not known until a socket has been opened to receive it: on the port [redirect] names, or on one the
     * operating system picks where that is 0, and the URI answered names the port actually listened on.
     *
     * @param redirect The redirect of the provider being connected ([SyncConnection.redirect]), the same one
     *   [authorize] is handed next.
     */
    suspend fun prepareRedirectUri(redirect: OAuthRedirectConfiguration): String?

    /**
     * Opens [authorizationUrl] and waits for the service to send the user back, where the platform can wait.
     *
     * @param redirect The provider's redirect, the one [prepareRedirectUri] was handed.
     * @param completionPage What to tell the user once the service has redirected. Only the desktop shows anything:
     *   it answers the browser itself and has to put words on that page. Everywhere else the browser closes.
     */
    suspend fun authorize(
        authorizationUrl: String,
        redirect: OAuthRedirectConfiguration,
        completionPage: AuthorizationCompletionPage,
    ): AuthorizationOutcome

    /**
     * Asks the platform's own accounts for [scopes], for a provider that signs in without a browser
     * ([SyncConnection.redirect] null; Google's Identity Services on Android): silently where the grant stands, else
     * through the platform's own consent, which the user may back out of. Answers [AuthorizationOutcome.Granted], or
     * [AuthorizationOutcome.Cancelled] as [authorize] does. Nothing survives the process: killed during the consent,
     * the user connects again, silently where the grant was given meanwhile. A platform without such accounts says why,
     * and one whose accounts cannot be asked right now throws [SyncNetworkException].
     */
    suspend fun authorizeNatively(scopes: List<String>): AuthorizationOutcome =
        AuthorizationOutcome.Cancelled("This platform has no accounts of its own to sign in with.")

    /**
     * A redirect this platform received while the app was not running, consumed exactly once. The web's ordinary case,
     * and Android's when the process was killed behind the browser and the redirect started a new one; the other two
     * platforms answer null. May hand out a redirect that nothing is waiting for any more, which the caller has to tell
     * from one that is.
     */
    suspend fun consumePendingRedirect(): String?

    sealed interface AuthorizationOutcome {

        /** The browser came back, and this is the redirect URI it came back with. */
        data class Received(val redirectUri: String) : AuthorizationOutcome

        /** The app navigated away. Whatever happens next happens after a restart, see [consumePendingRedirect]. */
        data object Redirected : AuthorizationOutcome

        /**
         * The platform granted a native sign-in ([authorizeNatively]): a token, and the scopes it carries, for the
         * provider to ask the account with. Not a data class, so that no log line built from it can print the token.
         */
        class Granted(val accessToken: String, val grantedScopes: List<String>) : AuthorizationOutcome

        /**
         * The authorization ended without a redirect. [message] is null when the user backed out - closed the browser,
         * dismissed the sheet - which the app answers by going back to where it was, and says what went wrong otherwise,
         * which the app reports as a failed connection. An implementation that cannot tell the two apart says why.
         */
        data class Cancelled(val message: String? = null) : AuthorizationOutcome
    }
}
