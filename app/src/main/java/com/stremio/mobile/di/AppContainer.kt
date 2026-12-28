package com.stremio.mobile.di

import com.stremio.mobile.data.repository.AccountMove
import com.stremio.mobile.data.repository.AccountProfilesRepository
import com.stremio.mobile.data.repository.AccountSessions
import android.content.Context
import timber.log.Timber
import com.stremio.mobile.core.StremioCore
import com.stremio.mobile.player.PlaybackManager
import com.stremio.mobile.server.StubStreamingServerController
import com.stremio.mobile.server.StreamingServerController
import com.stremio.mobile.server.SelectableServerController
import com.stremio.mobile.server.ServerSelectionStore
import com.stremio.mobile.server.JniStreamingServerController

import com.stremio.mobile.data.repository.AddonRepository
import com.stremio.mobile.data.repository.AuthRepository
import com.stremio.mobile.data.repository.BoardRepository
import com.stremio.mobile.data.repository.CatalogRepository
import com.stremio.mobile.data.repository.PlaybackRepository
import com.stremio.mobile.update.ApkInstaller
import com.stremio.mobile.update.UpdateRepository

class AppContainer(context: Context) {
    val serverSelection = ServerSelectionStore(context.applicationContext)
    val playbackManager = PlaybackManager(context.applicationContext)
    val core: StremioCore = StremioCore(context.applicationContext)
    val accountSessions = AccountSessions(context.applicationContext, core)

    init {
        try {
            accountSessions.begin(serverSelection.selection.value.selected)
            core.initialize()
        } catch (e: Throwable) {
            Timber.e(e, "Failed to initialize stremio-core")
        }
    }

    val authRepository = AuthRepository(core, context.applicationContext)
    val accountProfilesRepository = AccountProfilesRepository(context.applicationContext)
    val accountMove = AccountMove(context.applicationContext, accountSessions)
    val boardRepository = BoardRepository(core)
    val catalogRepository = CatalogRepository(core)
    val addonRepository = AddonRepository(core)
    val playbackRepository = PlaybackRepository(core, playbackManager)
    val updateRepository = UpdateRepository(context.applicationContext)
    val apkInstaller = ApkInstaller(context.applicationContext)

    private val localServerController: StreamingServerController = try {
        JniStreamingServerController(context, useForegroundService = { authRepository.isServerInForeground() })
    } catch (e: UnsatisfiedLinkError) {
        Timber.e(e, "Failed to load stream_server JNI, falling back to Stub")
        StubStreamingServerController()
    }

    val serverController: StreamingServerController =
        SelectableServerController(localServerController, serverSelection)

}
