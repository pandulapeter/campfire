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

import android.app.Application
import android.os.Process
import androidx.work.Configuration
import com.pandulapeter.campfire.di.startCampfireDependencyGraph
import com.pandulapeter.campfire.importing.CampfireImportService
import com.pandulapeter.campfire.metronome.CampfireMetronomeService
import com.pandulapeter.campfire.presentation.ui.platform.exits.takeExitRecordsOfAndroid
import com.pandulapeter.campfire.presentation.ui.platform.installProcessLog
import com.pandulapeter.campfire.sync.CampfireSyncService
import org.koin.android.ext.koin.androidContext

class CampfireAndroidApplication : Application(), Configuration.Provider {

    /**
     * For WorkManager, which runs the widgets' drawings (Glance) and nothing else here: it starts with the first of them, its
     * own start at every launch taken out of the manifest. On a device with no free space it cannot open its database, which
     * without a handler ends the process.
     */
    override val workManagerConfiguration
        get() = Configuration.Builder()
            .setInitializationExceptionHandler { println("WorkManager could not start: ${it.message}") }
            .build()

    override fun onCreate() {
        super.onCreate()
        // Never backed up, unlike filesDir, and before anything else of the app's, so that the log has the start of the
        // process too.
        installProcessLog(noBackupFilesDir, processId = Process.myPid().toLong())
        takeExitRecordsOfAndroid(this)
        startCampfireDependencyGraph(syncRedirectScheme = BuildConfig.SYNC_REDIRECT_SCHEME) {
            androidContext(this@CampfireAndroidApplication)
        }
        // A run, an import, or a paused backing whose process never came back left its notification behind, and this is the
        // first moment anything of Campfire's is running again to take it down. See CampfireSyncService.clearStaleNotification.
        CampfireSyncService.clearStaleNotification(this)
        CampfireImportService.clearStaleNotification(this)
        CampfireMetronomeService.clearStaleNotification(this)
    }
}
