package com.stremio.mobile.presentation.viewmodel

import com.stremio.mobile.core.AppLanguage
import com.stremio.mobile.core.tr
import java.io.IOException
import com.stremio.mobile.presentation.screens.AccountProfilesUiState
import com.stremio.mobile.data.repository.AccountMove
import com.stremio.mobile.data.repository.AccountProfilesRepository
import com.stremio.mobile.data.repository.AccountProfile
import android.content.Context
import android.widget.Toast
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stremio.core.runtime.RuntimeEvent
import com.stremio.core.runtime.msg.Event
import com.stremio.mobile.core.CoreStream
import com.stremio.mobile.core.StremioCore
import com.stremio.mobile.core.isTelevision
import com.stremio.mobile.core.utils.parseStreamDescription
import com.stremio.mobile.data.model.*
import com.stremio.mobile.data.repository.*
import com.stremio.mobile.player.PlaybackState
import com.stremio.mobile.player.ExternalSubtitle
import com.stremio.mobile.player.openWebPage
import com.stremio.mobile.player.LanguageCatalog
import com.stremio.mobile.player.PlayerEngine
import com.stremio.mobile.player.PlayerSubtitleStyle
import com.stremio.mobile.player.PlayerTrackOption
import com.stremio.mobile.player.StreamLinks
import com.stremio.mobile.core.theme.AppFont
import timber.log.Timber
import com.stremio.mobile.presentation.state.*
import com.stremio.mobile.server.CachedSource
import com.stremio.mobile.server.ServerAddons
import com.stremio.mobile.server.ServerSelection
import com.stremio.mobile.server.ServerCertificates
import com.stremio.mobile.server.ServerSelectionStore
import com.stremio.mobile.server.ServerSettingsChange
import com.stremio.mobile.server.ServerStreamUrls
import com.stremio.mobile.server.ServerAdminClient
import com.stremio.mobile.server.StreamingServerController
import com.stremio.mobile.server.StreamingServerState
import com.stremio.mobile.server.formatServerErrorMessage
import com.stremio.mobile.update.ApkInstaller
import com.stremio.mobile.update.UpdateInfo
import com.stremio.mobile.update.UpdateRepository
import com.stremio.mobile.update.UpdateState

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** How long to look for the next episode, and to wait for the source that goes on with this one. */
const val NEXT_EPISODE_TIMEOUT_MS = 30_000L
private const val NEXT_EPISODE_SOURCE_WAIT_MS = 6_000L

/** How long the details of a series may take to bring its episodes. */
const val EPISODES_TIMEOUT_MS = 15_000L

private const val LIVE_TITLE = "Live TV continue watching"
private const val GUIDE_REFRESH_MS = 10 * 60_000L
private const val GUIDE_RETRY_MS = 60_000L

class MainViewModel(
    private val authRepository: AuthRepository,
    private val accountSessions: AccountSessions,
    private val accountProfilesRepository: AccountProfilesRepository,
    private val accountMove: AccountMove,
    private val boardRepository: BoardRepository,
    private val catalogRepository: CatalogRepository,
    private val addonRepository: AddonRepository,
    private val playbackRepository: PlaybackRepository,
    private val updateRepository: UpdateRepository,
    private val apkInstaller: ApkInstaller,
    private val serverController: StreamingServerController,
    private val serverSelectionStore: ServerSelectionStore,
    private val core: StremioCore,
    appContext: Context,
) : ViewModel() {
    private val appContext = appContext.applicationContext
    private val latestIntentUri = MutableStateFlow<String?>(null)
    private val account = MutableStateFlow(authRepository.accountFromCore())
    private val mutableAccountProfiles = MutableStateFlow(AccountProfilesUiState())
    val accountProfiles: StateFlow<AccountProfilesUiState> = mutableAccountProfiles
    private val mutableProfilePickerOpen = MutableStateFlow(false)
    val isProfilePickerOpen: StateFlow<Boolean> = mutableProfilePickerOpen
    private var authInFlight = false
    private val mutableAccountOffer = MutableStateFlow(AccountOfferUiState())
    val accountOffer: StateFlow<AccountOfferUiState> = mutableAccountOffer
    private var offerCheckedFor: String? = null

    /** Null until the server in use says if it has any account. */
    private val hasAccounts = MutableStateFlow<Boolean?>(null)
    private val selectedSection = MutableStateFlow(MainSection.Home)
    private val searchQuery = MutableStateFlow("")
    private val searchResults = MutableStateFlow(CatalogShelf(title = "Search", isLoading = false))
    private val searchShelves = MutableStateFlow<List<CatalogShelf>>(emptyList())
    private val isSearchOpen = MutableStateFlow(false)
    private val library = MutableStateFlow(CatalogShelf(title = "Library", isLoading = false))
    private val addons = MutableStateFlow(AddonsUiState())
    private val selectedAddonDetails = MutableStateFlow<AddonDetailsUiState?>(null)
    private val nextVideo = MutableStateFlow<com.stremio.core.types.resource.Video?>(null)
    private val showNextVideoPopup = MutableStateFlow(false)
    private val showNoSeedsBanner = MutableStateFlow(false)
    private val noSeedsReason = MutableStateFlow<String?>(null)
    private val selectedDetails = MutableStateFlow<MetaDetails?>(null)
    private val continueWatching = MutableStateFlow(CatalogShelf(title = "Continue Watching"))
    private val continueWatchingLive = MutableStateFlow(CatalogShelf(title = LIVE_TITLE, isLoading = false))
    private val liveChannels = LiveChannels()
    private var knownChannels = emptyList<CatalogItem>()
    private var liveChannelsJob: Job? = null
    private val boardShelves = MutableStateFlow<List<CatalogShelf>>(emptyList())
    private val requestedRequests = RecentRequests()
    /** The rows of the board on the screen, as far as known: the last ones shown. */
    private val shownShelves = ArrayDeque<Int>()

    /** Position in the core's board of each row on the screen: some rows are left out. */
    @Volatile
    private var shelfPositions = emptyList<Int>()

    @Volatile
    private var cachedBoard: com.stremio.core.models.CatalogsWithExtra? = null

    private val discoverCatalogRequest = MutableStateFlow<com.stremio.core.types.addon.ResourceRequest?>(null)
    private val discoverCatalogTitle = MutableStateFlow<String?>(null)
    private val discoverCatalog = MutableStateFlow(CatalogShelf(title = "Discover", isLoading = false))
    private val discoverCatalogWithFilters = MutableStateFlow<com.stremio.core.models.CatalogWithFilters?>(null)
    private val libraryWithFilters = MutableStateFlow<com.stremio.core.models.LibraryWithFilters?>(null)
    private val isDiscoverSeeAll = MutableStateFlow(false)
    private val profileSettings = MutableStateFlow<com.stremio.core.types.profile.Profile.Settings?>(null)
    private val serverSettings = MutableStateFlow<com.stremio.core.models.StreamingServer.Settings?>(null)
    private val isAutoStartOnBoot = MutableStateFlow(authRepository.isAutoStartOnBoot())
    private val isServerInForeground = MutableStateFlow(authRepository.isServerInForeground())
    private val isMobileDataWarning = MutableStateFlow(authRepository.isMobileDataWarning())
    private val isKeepScreenOn = MutableStateFlow(authRepository.isKeepScreenOn())
    private val isAnalyticsEnabled = MutableStateFlow(authRepository.isAnalyticsEnabled())
    private val showAnalyticsDisclosure = MutableStateFlow(false)
    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState
    private var isAppVisible = false
    private var installOnReturn = false

    /** Asked once, on the first start, so that the first update finds it settled. */
    private val _askInstallPermission =
        MutableStateFlow(!apkInstaller.canInstall() && !authRepository.isInstallPermissionAsked())
    val askInstallPermission: StateFlow<Boolean> = _askInstallPermission
    private val isAutoUpdateEnabled = MutableStateFlow(authRepository.isAutoUpdateEnabled())
    private val isSeedingEnabled = MutableStateFlow(true)
    private val minSeedsThreshold = MutableStateFlow(authRepository.getMinSeedsThreshold())
    private val minDownloadSpeedBps = MutableStateFlow(authRepository.getMinDownloadSpeedBps())
    private val preferredQuality = MutableStateFlow(authRepository.getPreferredQuality())
    private val globalUiStyle = MutableStateFlow(authRepository.getGlobalUiStyle())
    private val playerUiStyle = MutableStateFlow(authRepository.getPlayerUiStyle())
    private val glassEffectsMode = MutableStateFlow(authRepository.getGlassEffectsMode())
    private val isAutoSwitchOnDeadStream = MutableStateFlow(authRepository.isAutoSwitchOnDeadStream())
    private val globalGlassAlpha = MutableStateFlow(authRepository.getGlobalGlassAlpha())
    private val adaptiveGlassContrast = MutableStateFlow(authRepository.isAdaptiveGlassContrastEnabled())
    private val glassHapticsEnabled = MutableStateFlow(authRepository.getGlassHapticsEnabled())
    private val hapticsIntensity = MutableStateFlow(authRepository.getHapticsIntensity())
    private val liquidGlassTuning = MutableStateFlow(authRepository.getLiquidGlassTuning())
    private val selectedFont = MutableStateFlow(authRepository.getSelectedFont())
    private val pendingMobileDataStream = MutableStateFlow<StreamOption?>(null)

    private var lastServerActivityMs: Long = System.currentTimeMillis()
    private val IDLE_TIMEOUT_MS = 5 * 60 * 1000L // 5 minutes
        private val PROFILES_ON_START_MS = 30_000L
        private val PROFILE_SWITCH_MS = 20_000L
        private val LIBRARY_EVERY_MS = 20_000L
        private val SESSION_RESTORE_MS = 8_000L
        private val MAX_SHOWN_SHELVES = 6
    /** One change at a time: each one saves the whole list. */
    private val addonChanges = Mutex()
    private val UPDATE_CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L

    private val serverPingStatus = MutableStateFlow("Not checked")
    private val isPingLoading = MutableStateFlow(false)

    private val configPath = File(this.appContext.filesDir, "stream-server").absolutePath
    private val cachePath = File(this.appContext.cacheDir, "stream-server").absolutePath

    private val streams = MutableStateFlow(StreamsUiState())
    val streamsState: StateFlow<StreamsUiState> = streams

    /** Only while the account kept for the server in use is not in the core yet. */
    private val isRestoringSession = MutableStateFlow(
        !authRepository.isAuthenticated() && accountSessions.savedKey(serverSelectionStore.selection.value.selected) != null,
    )
    val sessionRestoring: StateFlow<Boolean> = isRestoringSession

    val playbackState: StateFlow<PlaybackState> = playbackRepository.state

    private val playerOpen = MutableStateFlow(false)
    val isPlayerOpen: StateFlow<Boolean> = playerOpen

    private var streamsJob: Job? = null
    private var playJob: Job? = null
    private var searchJob: Job? = null
    private var detailsJob: Job? = null
    private var addonDetailsJob: Job? = null
    private var nextVideoJob: Job? = null
    private var subtitleObserverJob: Job? = null
    private var lastPlayedOption: StreamOption? = null
    private var channelGuideJob: Job? = null
    private val mutableChannelGuide = MutableStateFlow(ChannelGuideState())

    /** The schedule of the channel in the player. */
    val channelGuide: StateFlow<ChannelGuideState> = mutableChannelGuide
    private var dismissedNextVideoId: String? = null
    private var lastTimeReportMs = 0L
    private var noSeedsPollJob: Job? = null
    private var unhealthySinceMs: Long? = null

    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<MainUiState> = combine(
        listOf(
            serverController.state,
            serverPingStatus,
            isPingLoading,
            latestIntentUri,
            account,
            selectedSection,
            searchQuery,
            searchResults,
            library,
            addons,
            selectedDetails,
            continueWatching,
            boardShelves,
            discoverCatalogRequest,
            discoverCatalogTitle,
            discoverCatalog,
            discoverCatalogWithFilters,
            libraryWithFilters,
            isDiscoverSeeAll,
            searchShelves,
            profileSettings,
            serverSettings,
            isAutoStartOnBoot,
            isServerInForeground,
            isMobileDataWarning,
            isKeepScreenOn,
            hasAccounts,
            isSeedingEnabled,
            isSearchOpen,
            selectedAddonDetails,
            nextVideo,
            showNextVideoPopup,
            minSeedsThreshold,
            minDownloadSpeedBps,
            preferredQuality,
            globalUiStyle,
            glassEffectsMode,
            isAutoSwitchOnDeadStream,
            showNoSeedsBanner,
            noSeedsReason,
            globalGlassAlpha,
            adaptiveGlassContrast,
            glassHapticsEnabled,
            hapticsIntensity,
            liquidGlassTuning,
            selectedFont,
            pendingMobileDataStream,
            isAnalyticsEnabled,
            showAnalyticsDisclosure,
            _updateState,
            isAutoUpdateEnabled,
            playerUiStyle,
            continueWatchingLive,
        )
    ) { values ->
        MainUiState(
            server = values[0] as StreamingServerState,
            selectedFont = values[45] as AppFont,
            showMobileDataWarning = values[46] != null,
            isAnalyticsEnabled = values[47] as Boolean,
            showAnalyticsDisclosure = values[48] as Boolean,
            updateState = values[49] as UpdateState,
            isAutoUpdateEnabled = values[50] as Boolean,
            serverPingStatus = values[1] as String,
            isPingLoading = values[2] as Boolean,
            serverVersion = (values[21] as com.stremio.core.models.StreamingServer.Settings?)?.serverVersion.orEmpty(),
            serverConfigPath = configPath,
            serverCachePath = cachePath,
            latestIntentUri = values[3] as String?,
            account = values[4] as AccountUiState,
            selectedSection = values[5] as MainSection,
            searchQuery = values[6] as String,
            searchResults = values[7] as CatalogShelf,
            searchShelves = values[19] as List<CatalogShelf>,
            library = values[8] as CatalogShelf,
            addons = values[9] as AddonsUiState,
            selectedDetails = values[10] as MetaDetails?,
            continueWatching = values[11] as CatalogShelf,
            boardShelves = values[12] as List<CatalogShelf>,
            discoverCatalogRequest = values[13] as com.stremio.core.types.addon.ResourceRequest?,
            discoverCatalogTitle = values[14] as String?,
            discoverCatalog = values[15] as CatalogShelf,
            discoverCatalogWithFilters = values[16] as com.stremio.core.models.CatalogWithFilters?,
            libraryWithFilters = values[17] as com.stremio.core.models.LibraryWithFilters?,
            isDiscoverSeeAll = values[18] as Boolean,
            profileSettings = values[20] as com.stremio.core.types.profile.Profile.Settings?,
            serverSettings = values[21] as com.stremio.core.models.StreamingServer.Settings?,
            isAutoStartOnBoot = values[22] as Boolean,
            isServerInForeground = values[23] as Boolean,
            isMobileDataWarning = values[24] as Boolean,
            isKeepScreenOn = values[25] as Boolean,
            hasAccounts = values[26] as Boolean?,
            isSeedingEnabled = values[27] as Boolean,
            isSearchOpen = values[28] as Boolean,
            selectedAddonDetails = values[29] as AddonDetailsUiState?,
            nextVideo = values[30] as com.stremio.core.types.resource.Video?,
            showNextVideoPopup = values[31] as Boolean,
            minSeedsThreshold = values[32] as Int,
            minDownloadSpeedBps = values[33] as Long,
            preferredQuality = values[34] as String,
            globalUiStyle = values[35] as String,
            playerUiStyle = values[51] as String,
            continueWatchingLive = values[52] as CatalogShelf,
            glassEffectsMode = values[36] as String,
            isAutoSwitchOnDeadStream = values[37] as Boolean,
            showNoSeedsBanner = values[38] as Boolean,
            noSeedsReason = values[39] as String?,
            globalGlassAlpha = values[40] as Float,
            adaptiveGlassContrast = values[41] as Boolean,
            glassHapticsEnabled = values[42] as Boolean,
            hapticsIntensity = values[43] as String,
            liquidGlassTuning = values[44] as LiquidGlassTuning,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(),
    )

    init {
        observeBoard()
        observeContinueWatching()
        observeDiscover()
        observeLibrary()
        observeAddons()
        refreshLibrary()
        observeCoreAuth()
        observeStreamingServer()
        observeServerSelection()
        observeAccountServer()
        pickProfileOnStart()
        checkForUpdates(manual = true)

        startServer() // Always start the streaming server on app startup

        viewModelScope.launch {
            while (true) {
                delay(60_000L)
                stopServerIfIdle()
            }
        }
    }

    private fun observeCoreAuth() {
        viewModelScope.launch {
            authRepository.getAccountStateFlow().collect { accountState ->
                account.value = account.value.updatedByCore(accountState, isLoggingIn = authInFlight)
                if (accountState.isAuthenticated && accountState.authKey != null) {
                    isRestoringSession.value = false
                    authInFlight = false
                    accountSessions.save()
                    refreshLibrary()
                    checkAccountOffer(accountState.authKey)
                    val email = accountState.email
                    if (!email.isNullOrBlank()) {
                        val hashedEmail = sha256(email)
                        com.posthog.PostHog.identify(hashedEmail)
                    }
                }
            }
        }
        viewModelScope.launch {
            authRepository.getProfileSettingsFlow().collect { settings ->
                profileSettings.value = settings
                AppLanguage.fromSettings(appContext, settings?.interfaceLanguage)
            }
        }
        viewModelScope.launch {
            core.events.collect { runtimeEvent ->
                val inner = runtimeEvent.event
                if (inner is RuntimeEvent.Event.CoreEvent && inner.value.type is Event.Type.Error && authInFlight) {
                    authInFlight = false
                    isRestoringSession.value = false
                    val message = (inner.value.type as Event.Type.Error).value.error
                    account.value = account.value.copy(isLoading = false, error = message)
                }
            }
        }
    }

    val serverSelection: StateFlow<ServerSelection> get() = serverSelectionStore.selection

    fun useServer(url: String) {
        val previous = serverSelection.value.selected
        if (url == previous) return
        serverSelectionStore.use(url)
        accountMove.leaving(previous)
        onServerSelected()
    }

    /** Returns false when [url] is not a valid address. */
    fun addServer(url: String): Boolean {
        val previous = serverSelection.value.selected
        if (!serverSelectionStore.add(url)) return false
        if (serverSelection.value.selected != previous) accountMove.leaving(previous)
        onServerSelected()
        return true
    }

    fun removeServer(url: String) = serverSelectionStore.remove(url)

    private fun onServerSelected() {
        serverSettings.value = null
        hasAccounts.value = null
        authInFlight = false
        closeProfilePicker()
        mutableAccountProfiles.value = AccountProfilesUiState()
        mutableAccountOffer.value = AccountOfferUiState()
        val selected = serverSelection.value.selected
        isRestoringSession.value = accountSessions.savedKey(selected) != null
        viewModelScope.launch {
            // The films and the account on the screen are of the server that is left.
            runCatching { accountSessions.leave(selected) }.onFailure { Timber.w(it, "Could not leave the server") }
            startServer()
        }
    }

    /** The main account of a server can receive what the person had on the one used before. */
    private fun checkAccountOffer(key: String) {
        if (offerCheckedFor == key) return
        offerCheckedFor = key
        viewModelScope.launch {
            val server = serverSelection.value.selected
            val offer = runCatching {
                if (!accountProfilesRepository.isMaster(key)) return@launch
                withContext(Dispatchers.IO) { accountMove.offer(server) }
            }.getOrElse {
                // Asked again the next time.
                offerCheckedFor = null
                null
            } ?: return@launch
            if (serverSelection.value.selected == server) mutableAccountOffer.value = AccountOfferUiState(offer)
        }
    }

    fun bringAccount() {
        val offer = accountOffer.value.offer ?: return
        val server = serverSelection.value.selected
        mutableAccountOffer.value = AccountOfferUiState(offer, isBringing = true)
        viewModelScope.launch {
            runCatching { accountProfilesRepository.bring(offer.people) }.onSuccess {
                accountMove.answered(server, offer, isBrought = true)
                mutableAccountOffer.value = AccountOfferUiState()
                refreshLibrary()
                addonChanges.withLock { core.pullAddons() }
                loadAccountProfiles()
            }.onFailure {
                mutableAccountOffer.value = AccountOfferUiState(offer, error = it.message?.let { text -> tr(text) } ?: tr("The server did not answer"))
            }
        }
    }

    fun leaveAccountBehind() {
        accountOffer.value.offer?.let { accountMove.answered(serverSelection.value.selected, it, isBrought = false) }
        mutableAccountOffer.value = AccountOfferUiState()
    }

    /** The person accepts that the server in use has another certificate. */
    fun acceptServerCertificate() {
        val selected = serverSelection.value.selected
        ServerCertificates.forget(selected)
        startServer()
    }

    /** Each server has its own accounts: this follows the one in use. */
    private fun observeAccountServer() {
        viewModelScope.launch {
            serverController.state.collectLatest { state ->
                if (state !is StreamingServerState.Ready) {
                    if (state is StreamingServerState.Failed) isRestoringSession.value = false
                    return@collectLatest
                }
                val key = runCatching { accountSessions.enter(state.baseUrl) }.getOrElse {
                    Timber.w(it, "Could not enter the server")
                    isRestoringSession.value = false
                    return@collectLatest
                }
                if (key == null) {
                    isRestoringSession.value = false
                    if (authRepository.isAuthenticated()) refreshLibrary()
                } else {
                    authInFlight = true
                    authRepository.loginWithToken(key)
                }
                val answer = runCatching { withContext(Dispatchers.IO) { AccountApi.hasAccounts(state.baseUrl) } }
                hasAccounts.value = answer.getOrNull()
                answer.exceptionOrNull()?.let { if (!authRepository.isAuthenticated()) setAccountError(it.message?.let { text -> tr(text) } ?: tr("The server did not answer")) }
                if (key != null) {
                    delay(SESSION_RESTORE_MS)
                    isRestoringSession.value = false
                }
            }
        }
    }

    /** The core keeps a copy of the server options and would send the old values back. */
    fun reloadServerSettings() = core.reloadStreamingServer()

    fun loadAccountProfiles() = updateAccountProfiles { }

    fun openProfilePicker() {
        mutableProfilePickerOpen.value = true
        loadAccountProfiles()
    }

    fun closeProfilePicker() {
        mutableProfilePickerOpen.value = false
    }

    /** As in the Windows app, an account with several profiles starts on "Who's watching?". */
    private fun pickProfileOnStart() {
        if (accountSessions.savedKey(serverSelection.value.selected) == null) return
        viewModelScope.launch {
            val loaded = withTimeoutOrNull(PROFILES_ON_START_MS) {
                accountProfiles.first { it.profiles.isNotEmpty() || it.error != null }
            }
            if (loaded != null && loaded.profiles.size > 1 && !isPlayerOpen.value) mutableProfilePickerOpen.value = true
        }
    }

    fun saveAccountProfile(profile: AccountProfile?, name: String, avatar: Int?, pin: String) = updateAccountProfiles {
        if (profile == null) {
            accountProfilesRepository.create(name, avatar, pin)
        } else {
            val gravatar = profile.gravatar.takeIf { avatar == null }
            accountProfilesRepository.update(profile.id, name, avatar, pin, gravatar)
        }
    }

    fun deleteAccountProfile(profile: AccountProfile) = updateAccountProfiles {
        accountProfilesRepository.delete(profile.id)
    }

    /** The selected server and its cache stay the same: they do not depend on the profile. */
    fun switchAccountProfile(profile: AccountProfile, pin: String) {
        mutableAccountProfiles.value = mutableAccountProfiles.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            runCatching {
                val key = accountProfilesRepository.authenticate(profile, pin)
                closePlayer()
                authRepository.loginWithToken(key)
                // Not by the key: the server may answer the login with a new one.
                withTimeoutOrNull(PROFILE_SWITCH_MS) {
                    while (authRepository.currentUserId() != profile.id) delay(200)
                } ?: throw IOException(tr("The server did not answer"))
            }.onSuccess {
                mutableAccountProfiles.value = mutableAccountProfiles.value.let { state ->
                    state.copy(profiles = state.profiles.map { it.copy(isCurrent = it.id == profile.id) })
                }
                closeProfilePicker()
                loadAccountProfiles()
            }.onFailure { error ->
                mutableAccountProfiles.value =
                    mutableAccountProfiles.value.copy(isLoading = false, error = error.message?.let { text -> tr(text) } ?: tr("Could not switch profile"))
            }
        }
    }

    /** Runs [change] and reads the profiles again, whatever its result. */
    private fun updateAccountProfiles(change: suspend () -> Unit) {
        val key = account.value.authKey ?: return
        mutableAccountProfiles.value = mutableAccountProfiles.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            val changeError = runCatching { change() }.exceptionOrNull()
            val result = runCatching { accountProfilesRepository.list(key) }
            val profiles = result.getOrDefault(mutableAccountProfiles.value.profiles)
            mutableAccountProfiles.value = AccountProfilesUiState(
                profiles = profiles,
                error = (changeError ?: result.exceptionOrNull())?.let { it.message?.let { text -> tr(text) } ?: tr("The profiles could not be read") },
            )
            if (result.isSuccess) accountProfilesRepository.allowAddons(profiles)
        }
    }

    private fun observeServerSelection() {
        // The core converts streams and reads statistics with the address in the profile settings,
        // and a new account or profile brings the default one.
        viewModelScope.launch {
            combine(serverSelection, authRepository.getProfileSettingsFlow()) { selection, settings ->
                selection.selected to settings
            }.collect { (selected, settings) ->
                if (settings.streamingServerUrl.trimEnd('/') != selected) {
                    core.updateSettings(settings.copy(streamingServerUrl = "$selected/"))
                }
            }
        }
        viewModelScope.launch {
            combine(serverController.state, account) { server, account ->
                // Each server has its own accounts, so the one of this device can also have its add-ons at 127.0.0.1.
                val baseUrl = (server as? StreamingServerState.Ready)?.baseUrl
                account.authKey?.let { it to baseUrl }
            }.distinctUntilChanged().collectLatest { opened ->
                val (key, baseUrl) = opened ?: return@collectLatest
                addonChanges.withLock {
                    accountProfilesRepository.syncAddons(key, baseUrl)
                    core.pullAddons()
                }
            }
        }
    }

    private fun observeStreamingServer() {
        viewModelScope.launch {
            core.streamingServerFlow().collect { server ->
                val content = server.settings.content
                if (content is com.stremio.core.models.LoadableSettings.Content.Ready) {
                    serverSettings.value = content.value
                }
            }
        }
        viewModelScope.launch {
            serverController.state.collect { state ->
                val stateName = when (state) {
                    is StreamingServerState.Ready -> "Ready"
                    is StreamingServerState.Failed -> "Failed"
                    StreamingServerState.Starting -> "Starting"
                    StreamingServerState.Stopped -> "Stopped"
                }
                com.posthog.PostHog.capture(
                    event = "Streaming Server State Changed",
                    properties = mapOf("new_state" to stateName)
                )

                if (state is StreamingServerState.Ready) {
                    fetchStreamingServerSettingsDirectly()
                }
            }
        }
    }

    private suspend fun startServerInternal() {
        lastServerActivityMs = System.currentTimeMillis()
        serverController.start()
        when (val state = serverController.state.value) {
            is StreamingServerState.Ready -> Unit
            is StreamingServerState.Failed -> error(state.message)
            StreamingServerState.Starting -> error("Streaming server is still starting")
            StreamingServerState.Stopped -> error("Streaming server did not start")
        }
    }

    private suspend fun stopServerIfIdle() {
        // No-op: Server should run continuously as long as the app is running
    }

    fun fetchStreamingServerSettingsDirectly() {
        viewModelScope.launch {
            val currentState = serverController.state.value
            if (currentState is StreamingServerState.Ready) {
                val url = "${currentState.baseUrl}/settings"
                val settingsObj = withContext(Dispatchers.IO) {
                    try {
                        val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                        connection.requestMethod = "GET"
                        connection.connectTimeout = 3000
                        connection.readTimeout = 3000
                        connection.setRequestProperty("Accept", "application/json")
                        if (connection.responseCode == 200) {
                            val body = connection.inputStream.bufferedReader().use { it.readText() }
                            JSONObject(body).optJSONObject("values")
                        } else {
                            null
                        }
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to fetch settings directly from server")
                        null
                    }
                }
                if (settingsObj != null) {
                    val current = serverSettings.value
                    val newSettings = com.stremio.core.models.StreamingServer.Settings(
                        appPath = settingsObj.optString("appPath", current?.appPath ?: ""),
                        cacheRoot = settingsObj.optString("cacheRoot", current?.cacheRoot ?: ""),
                        serverVersion = settingsObj.optString("serverVersion", current?.serverVersion ?: ""),
                        remoteHttps = if (settingsObj.has("remoteHttps") && !settingsObj.isNull("remoteHttps")) settingsObj.optString("remoteHttps") else null,
                        transcodeProfile = if (settingsObj.has("transcodeProfile") && !settingsObj.isNull("transcodeProfile")) settingsObj.optString("transcodeProfile") else null,
                        cacheSize = if (settingsObj.has("cacheSize") && !settingsObj.isNull("cacheSize")) settingsObj.optDouble("cacheSize") else null,
                        proxyStreamsEnabled = settingsObj.optBoolean("proxyStreamsEnabled", current?.proxyStreamsEnabled ?: true),
                        btMaxConnections = settingsObj.optLong("btMaxConnections", current?.btMaxConnections ?: 200L),
                        btHandshakeTimeout = settingsObj.optLong("btHandshakeTimeout", current?.btHandshakeTimeout ?: 200L),
                        btRequestTimeout = settingsObj.optLong("btRequestTimeout", current?.btRequestTimeout ?: 10L),
                        btDownloadSpeedSoftLimit = settingsObj.optDouble("btDownloadSpeedSoftLimit", current?.btDownloadSpeedSoftLimit ?: 1.0),
                        btDownloadSpeedHardLimit = settingsObj.optDouble("btDownloadSpeedHardLimit", current?.btDownloadSpeedHardLimit ?: 2.0),
                        btMinPeersForStable = settingsObj.optLong("btMinPeersForStable", current?.btMinPeersForStable ?: 10L)
                    )
                    serverSettings.value = newSettings
                    isSeedingEnabled.value = settingsObj.optBoolean("seedingEnabled", true)
                    // Only read again, never written back: the core sends settings to the address it has
                    // at that moment, which during a change of server is still the other one.
                    core.reloadStreamingServer()
                }
            }
        }
    }

    fun updateProfileSettings(newSettings: com.stremio.core.types.profile.Profile.Settings) {
        val oldSettings = profileSettings.value
        if (oldSettings != null) {
            val changes = mutableMapOf<String, Any>()
            if (oldSettings.playerType != newSettings.playerType) {
                changes["playerType"] = newSettings.playerType ?: ""
            }
            if (oldSettings.subtitlesAutoSelect != newSettings.subtitlesAutoSelect) {
                changes["subtitlesAutoSelect"] = newSettings.subtitlesAutoSelect
            }
            if (oldSettings.subtitlesLanguage != newSettings.subtitlesLanguage) {
                changes["subtitlesLanguage"] = newSettings.subtitlesLanguage ?: ""
            }
            if (oldSettings.subtitlesSize != newSettings.subtitlesSize) {
                changes["subtitlesSize"] = newSettings.subtitlesSize
            }
            if (oldSettings.subtitlesTextColor != newSettings.subtitlesTextColor) {
                changes["subtitlesTextColor"] = newSettings.subtitlesTextColor
            }
            if (oldSettings.subtitlesBackgroundColor != newSettings.subtitlesBackgroundColor) {
                changes["subtitlesBackgroundColor"] = newSettings.subtitlesBackgroundColor
            }
            if (oldSettings.subtitlesOutlineColor != newSettings.subtitlesOutlineColor) {
                changes["subtitlesOutlineColor"] = newSettings.subtitlesOutlineColor
            }
            if (oldSettings.assSubtitlesStyling != newSettings.assSubtitlesStyling) {
                changes["assSubtitlesStyling"] = newSettings.assSubtitlesStyling
            }
            if (oldSettings.audioLanguage != newSettings.audioLanguage) {
                changes["audioLanguage"] = newSettings.audioLanguage ?: ""
            }
            if (oldSettings.audioPassthrough != newSettings.audioPassthrough) {
                changes["audioPassthrough"] = newSettings.audioPassthrough
            }
            if (oldSettings.surroundSound != newSettings.surroundSound) {
                changes["surroundSound"] = newSettings.surroundSound
            }
            if (oldSettings.playInBackground != newSettings.playInBackground) {
                changes["playInBackground"] = newSettings.playInBackground
            }
            if (oldSettings.hardwareDecoding != newSettings.hardwareDecoding) {
                changes["hardwareDecoding"] = newSettings.hardwareDecoding
            }
            if (oldSettings.frameRateMatchingStrategy != newSettings.frameRateMatchingStrategy) {
                changes["frameRateMatchingStrategy"] = newSettings.frameRateMatchingStrategy.name ?: ""
            }
            if (oldSettings.seekTimeDuration != newSettings.seekTimeDuration) {
                changes["seekTimeDuration"] = newSettings.seekTimeDuration
            }
            if (oldSettings.bingeWatching != newSettings.bingeWatching) {
                changes["bingeWatching"] = newSettings.bingeWatching
            }
            if (oldSettings.nextVideoNotificationDuration != newSettings.nextVideoNotificationDuration) {
                changes["nextVideoNotificationDuration"] = newSettings.nextVideoNotificationDuration
            }

            for ((key, value) in changes) {
                com.posthog.PostHog.capture(
                    event = "Setting Changed",
                    properties = mapOf(
                        "setting_name" to key,
                        "new_value" to value
                    )
                )
            }
        }
        viewModelScope.launch {
            authRepository.updateSettings(newSettings)
        }
    }

    /**
     * Changes options of the server inside this device. Only what changed is sent, and straight to
     * this device: a whole set of settings could be the one of another server.
     */
    fun updateStreamingServerSettings(newSettings: com.stremio.core.models.StreamingServer.Settings) {
        val old = serverSettings.value ?: return
        val changes = ServerSettingsChange.between(old, newSettings)
        if (changes.isEmpty()) return
        serverSettings.value = newSettings
        saveLocalServerSettings(changes)
    }

    private fun saveLocalServerSettings(changes: Map<String, Any?>) {
        if (!serverSelection.value.isLocal) return
        viewModelScope.launch {
            val client = ServerAdminClient(ServerSelectionStore.LOCAL_URL)
            changes.forEach { (key, value) ->
                runCatching { client.saveSetting(key, value) }
                    .onFailure { Timber.e(it, "The server option %s was not saved", key) }
            }
            core.reloadStreamingServer()
        }
    }

    fun setSeedingEnabled(enabled: Boolean) {
        isSeedingEnabled.value = enabled
        saveLocalServerSettings(mapOf("seedingEnabled" to enabled))
    }

    fun isAutoStartOnBoot(): Boolean = authRepository.isAutoStartOnBoot()
    fun setAutoStartOnBoot(enabled: Boolean) {
        authRepository.setAutoStartOnBoot(enabled)
        isAutoStartOnBoot.value = enabled
    }

    fun isServerInForeground(): Boolean = authRepository.isServerInForeground()
    fun setServerInForeground(enabled: Boolean) {
        val current = authRepository.isServerInForeground()
        if (current != enabled) {
            authRepository.setServerInForeground(enabled)
            isServerInForeground.value = enabled
            
            val packageManager = appContext.packageManager
            val intent = packageManager.getLaunchIntentForPackage(appContext.packageName)
            if (intent != null) {
                val componentName = intent.component
                val mainIntent = Intent.makeRestartActivityTask(componentName)
                appContext.startActivity(mainIntent)
                Runtime.getRuntime().exit(0)
            }
        }
    }

    fun isMobileDataWarning(): Boolean = authRepository.isMobileDataWarning()
    fun setMobileDataWarning(enabled: Boolean) {
        authRepository.setMobileDataWarning(enabled)
        isMobileDataWarning.value = enabled
    }

    fun getSelectedFont(): AppFont = authRepository.getSelectedFont()
    fun setSelectedFont(font: AppFont) {
        authRepository.setSelectedFont(font)
        selectedFont.value = font
    }

    fun isKeepScreenOn(): Boolean = authRepository.isKeepScreenOn()
    fun setKeepScreenOn(enabled: Boolean) {
        authRepository.setKeepScreenOn(enabled)
        isKeepScreenOn.value = enabled
    }

    fun isAnalyticsEnabled(): Boolean = authRepository.isAnalyticsEnabled()
    fun setAnalyticsEnabled(enabled: Boolean) {
        authRepository.setAnalyticsEnabled(enabled)
        isAnalyticsEnabled.value = enabled
        
        if (enabled) {
            com.posthog.PostHog.optIn()
        } else {
            com.posthog.PostHog.optOut()
        }
            }

    fun setAutoUpdateEnabled(enabled: Boolean) {
        authRepository.setAutoUpdateEnabled(enabled)
        isAutoUpdateEnabled.value = enabled
        if (enabled) {
            maybeAutoCheckForUpdates()
        }
    }

    private fun maybeAutoCheckForUpdates() {
        if (!isAutoUpdateEnabled.value) return
        val lastCheckMs = authRepository.getLastUpdateCheckMs()
        if (System.currentTimeMillis() - lastCheckMs < UPDATE_CHECK_INTERVAL_MS) return
        checkForUpdates(manual = false)
    }

    fun checkForUpdates(manual: Boolean) {
        viewModelScope.launch {
            if (!manual) {
                if (!isAutoUpdateEnabled.value) return@launch
                val lastCheckMs = authRepository.getLastUpdateCheckMs()
                if (System.currentTimeMillis() - lastCheckMs < UPDATE_CHECK_INTERVAL_MS) return@launch
            }

            com.posthog.PostHog.capture(
                event = "Update Check Started",
                properties = mapOf("manual" to manual)
            )

            _updateState.value = UpdateState.Checking
            when (val result = runCatching { updateRepository.check() }.getOrElse { error ->
                UpdateState.Error(error.message?.let { text -> tr(text) } ?: tr("Update check failed."))
            }) {
                is UpdateState.Available -> {
                    authRepository.setLastUpdateCheckMs(System.currentTimeMillis())
                    com.posthog.PostHog.capture(
                        event = "Update Check Finished",
                        properties = mapOf(
                            "status" to "Available",
                            "version" to result.info.tagName,
                            "manual" to manual
                        )
                    )
                    val wasPending = authRepository.getPendingUpdateVersion() == result.info.tagName
                    authRepository.setPendingUpdateVersion(null)
                    if ((wasPending || updateRepository.isDownloading(result.info)) && apkInstaller.canInstall()) {
                        // Android closed the app when the permission was given, or only its screen was closed.
                        downloadAndInstallUpdate(result.info)
                    } else if (!manual && authRepository.getIgnoredUpdateVersion() == result.info.tagName) {
                        _updateState.value = UpdateState.Idle
                    } else {
                        _updateState.value = result
                    }
                }
                is UpdateState.UpToDate -> {
                    authRepository.setLastUpdateCheckMs(System.currentTimeMillis())
                    com.posthog.PostHog.capture(
                        event = "Update Check Finished",
                        properties = mapOf(
                            "status" to "UpToDate",
                            "manual" to manual
                        )
                    )
                    _updateState.value = result
                }
                is UpdateState.Error -> {
                    com.posthog.PostHog.capture(
                        event = "Update Check Finished",
                        properties = mapOf(
                            "status" to "Error",
                            "error_message" to result.message,
                            "manual" to manual
                        )
                    )
                    if (manual) {
                        _updateState.value = result
                    } else {
                        Timber.e("Auto update check failed: ${result.message}")
                        _updateState.value = UpdateState.Idle
                    }
                }
                else -> {
                    _updateState.value = result
                }
            }
        }
    }

    fun downloadAndInstallUpdate(info: UpdateInfo) {
        if (!apkInstaller.canInstall()) {
            _updateState.value = UpdateState.NeedsInstallPermission(info)
            return
        }
        _updateState.value = UpdateState.Downloading(bytesRead = 0L, totalBytes = null, progress = null)
        viewModelScope.launch {
            val progress = launch {
                updateRepository.downloadProgress.collect { (bytesRead, totalBytes) ->
                    _updateState.value = UpdateState.Downloading(
                        bytesRead = bytesRead,
                        totalBytes = totalBytes,
                        progress = totalBytes?.takeIf { it > 0L }?.let { bytesRead.toFloat() / it.toFloat() },
                    )
                }
            }
            val result = runCatching { updateRepository.download(info) }
            progress.cancel()
            result.onSuccess { file ->
                val ready = UpdateState.ReadyToInstall(info, file)
                _updateState.value = ready
                // Android does not open the installer over a locked screen: it opens on the way back.
                if (isAppVisible) installDownloadedUpdate(ready) else installOnReturn = true
            }.onFailure { error ->
                Timber.e(error, "Failed to download update")
                _updateState.value = UpdateState.Error(error.message?.let { text -> tr(text) } ?: tr("Update download failed."), duringInstall = true)
            }
        }
    }

    fun installDownloadedUpdate(ready: UpdateState.ReadyToInstall) {
        installOnReturn = false
        if (!apkInstaller.canInstall()) {
            _updateState.value = UpdateState.NeedsInstallPermission(ready.info)
            return
        }
        runCatching { apkInstaller.install(ready.file) }.onFailure { error ->
            Timber.e(error, "Failed to launch APK installer")
            _updateState.value = UpdateState.Error(error.message?.let { text -> tr(text) } ?: tr("Could not open the system installer."), duringInstall = true)
        }
    }

    /** Opens the Android screen of the permission. The update goes on when the person comes back. */
    fun allowInstalls() {
        dismissInstallPermissionPrompt()
        authRepository.setPendingUpdateVersion((_updateState.value as? UpdateState.NeedsInstallPermission)?.info?.tagName)
        runCatching { apkInstaller.openPermissionSettings() }.onFailure { error ->
            Timber.e(error, "Failed to open the install permission")
            _updateState.value = UpdateState.Error(error.message?.let { text -> tr(text) } ?: tr("Could not open the Android settings."), duringInstall = true)
        }
    }

    fun dismissInstallPermissionPrompt() {
        if (!_askInstallPermission.value) return
        authRepository.setInstallPermissionAsked()
        _askInstallPermission.value = false
    }

    /** Back from the Android settings, from the installer or from a locked screen. */
    fun onAppResumed() {
        if (_askInstallPermission.value && apkInstaller.canInstall()) dismissInstallPermissionPrompt()
        val update = _updateState.value
        when {
            update is UpdateState.NeedsInstallPermission && apkInstaller.canInstall() -> {
                authRepository.setPendingUpdateVersion(null)
                downloadAndInstallUpdate(update.info)
            }
            update is UpdateState.ReadyToInstall && installOnReturn -> installDownloadedUpdate(update)
        }
    }

    fun ignoreUpdate(tagName: String) {
        authRepository.setIgnoredUpdateVersion(tagName)
        _updateState.value = UpdateState.Idle
    }

    fun dismissUpdateDialog() {
        _updateState.value = UpdateState.Idle
    }

    fun acknowledgeAnalyticsDisclosure(enableAnalytics: Boolean) {
        authRepository.setAnalyticsDisclosureAcknowledged(true)
        showAnalyticsDisclosure.value = false
        setAnalyticsEnabled(enableAnalytics)
    }

    fun showAnalyticsDisclosure() {
        showAnalyticsDisclosure.value = true
    }

    fun setMinSeedsThreshold(value: Int) {
        authRepository.setMinSeedsThreshold(value)
        minSeedsThreshold.value = value
    }

    fun setMinDownloadSpeedBps(value: Long) {
        authRepository.setMinDownloadSpeedBps(value)
        minDownloadSpeedBps.value = value
    }

    fun setPreferredQuality(value: String) {
        authRepository.setPreferredQuality(value)
        preferredQuality.value = value
    }

    fun setGlobalUiStyle(value: String) {
        authRepository.setGlobalUiStyle(value)
        globalUiStyle.value = authRepository.getGlobalUiStyle()
    }

    fun setPlayerUiStyle(value: String) {
        authRepository.setPlayerUiStyle(value)
        playerUiStyle.value = when (value) {
            "classic" -> "classic"
            "modern" -> "modern"
            else -> "global"
        }
    }

    fun setGlassEffectsMode(value: String) {
        val resolved = when (value) {
            "full" -> "full"
            "static" -> "static"
            else -> "balanced"
        }
        authRepository.setGlassEffectsMode(resolved)
        glassEffectsMode.value = resolved
    }

    fun setGlobalGlassAlpha(value: Float) {
        authRepository.setGlobalGlassAlpha(value)
        globalGlassAlpha.value = value
    }

    fun setAdaptiveGlassContrastEnabled(enabled: Boolean) {
        authRepository.setAdaptiveGlassContrastEnabled(enabled)
        adaptiveGlassContrast.value = enabled
    }

    fun setGlassHapticsEnabled(enabled: Boolean) {
        authRepository.setGlassHapticsEnabled(enabled)
        glassHapticsEnabled.value = enabled
    }

    fun setHapticsIntensity(value: String) {
        authRepository.setHapticsIntensity(value)
        hapticsIntensity.value = value
    }

    fun setLiquidGlassTuning(value: LiquidGlassTuning) {
        val tuning = value.clamped()
        authRepository.setLiquidGlassTuning(tuning)
        liquidGlassTuning.value = tuning
    }

    fun resetLiquidGlassTuning() {
        setLiquidGlassTuning(LiquidGlassTuning())
    }

    fun setAutoSwitchOnDeadStream(enabled: Boolean) {
        authRepository.setAutoSwitchOnDeadStream(enabled)
        isAutoSwitchOnDeadStream.value = enabled
    }

    private fun observeBoard() {
        viewModelScope.launch {
            combine(boardRepository.getBoardFlow(), serverSelection) { board, server ->
                val shelves = boardRepository.extractBoardShelves(board).withIndex()
                    .filterNot { ServerAddons.isOfAnotherServer(it.value.seeAllRequest?.base, server.selected) }
                board to shelves
            }
                .flowOn(Dispatchers.Default)
                .collect { (board, shelves) ->
                    cachedBoard = board
                    shelfPositions = shelves.map { it.index }
                    boardShelves.value = shelves.map { it.value }
                    if (board.catalogs.isNotEmpty()) {
                        val toPreload = board.catalogs.take(5)
                            .flatMap { catalog -> catalog.pages.filter { it.content == null } }
                            .map { it.request.toString() }
                            .filter { it !in requestedRequests }
                        if (toPreload.isNotEmpty()) {
                            requestedRequests.addAll(toPreload)
                            boardRepository.loadBoardRange(0, minOf(board.catalogs.size - 1, 4))
                        }
                        // Another account or add-on makes the board again, with every row empty.
                        shownShelves.forEach(::loadShelf)
                    }
                }
        }
    }

    fun onShelfVisible(rowIndex: Int) {
        val shelfIndex = shelfPositions.getOrNull(rowIndex) ?: return
        shownShelves.remove(shelfIndex)
        shownShelves.addLast(shelfIndex)
        if (shownShelves.size > MAX_SHOWN_SHELVES) shownShelves.removeFirst()
        loadShelf(shelfIndex)
    }

    private fun loadShelf(shelfIndex: Int) {
        val board = cachedBoard ?: return
        var currentShelfIdx = 0
        var foundCatalogIdx = -1
        for (cIdx in board.catalogs.indices) {
            val catalog = board.catalogs[cIdx]
            val pageCount = catalog.pages.size
            if (shelfIndex >= currentShelfIdx && shelfIndex < currentShelfIdx + pageCount) {
                foundCatalogIdx = cIdx
                break
            }
            currentShelfIdx += pageCount
        }
        if (foundCatalogIdx != -1) {
            val start = foundCatalogIdx
            val end = minOf(foundCatalogIdx + 2, board.catalogs.size - 1)
            var needLoad = false
            for (i in start..end) {
                if (i in board.catalogs.indices) {
                    val catalog = board.catalogs[i]
                    for (page in catalog.pages) {
                        if (page.content == null) {
                            val reqStr = page.request.toString()
                            if (!requestedRequests.contains(reqStr)) {
                                requestedRequests.add(reqStr)
                                needLoad = true
                            }
                        }
                    }
                }
            }
            if (needLoad) {
                Timber.d("onShelfVisible(%d): catalogIndex=%d. Loading range %d..%d", shelfIndex, foundCatalogIdx, start, end)
                boardRepository.loadBoardRange(start, end)
            }
        }
    }

    private fun observeContinueWatching() {
        viewModelScope.launch {
            boardRepository.getContinueWatchingFlow().collect { cwShelf ->
                val (channels, titles) = cwShelf.items.partition { it.isChannel }
                continueWatching.value = cwShelf.copy(items = titles)
                knownChannels = channels
                refreshLiveChannels()
            }
        }
    }

    /** The channels have a row of their own, with what is on now in each one. */
    private fun refreshLiveChannels() {
        fun show() {
            continueWatchingLive.value = CatalogShelf(title = LIVE_TITLE, items = liveChannels.cards(System.currentTimeMillis()), isLoading = false)
        }
        liveChannelsJob?.cancel()
        liveChannelsJob = viewModelScope.launch(Dispatchers.Default) {
            // The second time is for what this device was still sending to the account.
            for (waitMs in listOf(300L, 4_000L)) {
                delay(waitMs)
                liveChannels.load(account.value.authKey, knownChannels)
                show()
                liveChannels.loadGuides(System.currentTimeMillis())
                show()
            }
            while (true) {
                delay(60_000)
                if (continueWatchingLive.subscriptionCount.value == 0) continue
                liveChannels.loadGuides(System.currentTimeMillis())
                show()
            }
        }
    }

    private fun observeDiscover() {
        viewModelScope.launch {
            combine(catalogRepository.getDiscoverFlow(), serverSelection) { discover, server ->
                discover to server.selected
            }.collect { (discover, server) ->
                discoverCatalogWithFilters.value = discover.copy(
                    selectable = discover.selectable.copy(
                        catalogs = discover.selectable.catalogs
                            .filterNot { ServerAddons.isOfAnotherServer(it.request.base, server) },
                    ),
                )
                if (ServerAddons.isOfAnotherServer(discoverCatalogRequest.value?.base, server)) {
                    discoverCatalogRequest.value = null
                }
                var req = discoverCatalogRequest.value
                if (req == null) {
                    val movieType = discover.selectable.types.find { it.type.lowercase() == "movie" }
                    if (movieType != null) {
                        req = movieType.request
                    } else {
                        req = discover.selected?.request
                    }
                    if (req == null && discover.selectable.types.isNotEmpty()) {
                        req = discover.selectable.types.first().request
                    }
                    if (req != null) {
                        discoverCatalogRequest.value = req
                        discoverCatalogTitle.value = "Discover"
                        catalogRepository.loadDiscover(req)
                    }
                }

                val currentReq = discoverCatalogRequest.value
                if (currentReq != null && (discover.selected?.request == currentReq)) {
                    val items = catalogRepository.extractDiscoverItems(discover)
                    val isLoading = discover.catalog.pages.any { it.content is com.stremio.core.models.LoadablePage.Content.Loading || it.content == null }
                    discoverCatalog.value = CatalogShelf(
                        title = discoverCatalogTitle.value ?: "Discover",
                        items = items,
                        isLoading = isLoading,
                        seeAllRequest = currentReq
                    )
                }
            }
        }
    }

    private fun observeLibrary() {
        viewModelScope.launch {
            catalogRepository.getLibraryFlow().collect { libraryWithFiltersVal ->
                libraryWithFilters.value = libraryWithFiltersVal
            }
        }
        viewModelScope.launch {
            catalogRepository.getLibraryShelfFlow().collect { shelf ->
                library.value = shelf
            }
        }
    }

    fun openDiscoverCatalog(request: com.stremio.core.types.addon.ResourceRequest, title: String) {
        isDiscoverSeeAll.value = true
        discoverCatalogRequest.value = request
        discoverCatalogTitle.value = title
        discoverCatalog.value = CatalogShelf(title = title, isLoading = true, seeAllRequest = request)
        selectedSection.value = MainSection.Discover
        catalogRepository.loadDiscover(request)
    }

    fun closeDiscoverCatalog() {
        isDiscoverSeeAll.value = false
        discoverCatalogRequest.value = null
        discoverCatalogTitle.value = null
        discoverCatalog.value = CatalogShelf(title = "Discover", isLoading = false)
        selectedSection.value = MainSection.Home
    }

    /**
     * On a phone, Continue Watching goes straight to the last source: the one the account keeps, from
     * any device, the one used on this device, or the one the server has in its cache.
     */
    fun openContinueWatching(item: CatalogItem) {
        refreshLibrary()
        streamsJob?.cancel()
        streamsJob = viewModelScope.launch {
            val selection = lastStreamSelection(item) ?: CachedSource.startedElsewhere(item.type, continueWatchingVideoKey(item))
            if (selection != null) openRememberedContinueWatchingStream(item, selection) else openDetails(item)
        }
    }

    fun openStreams(item: CatalogItem) {
        streamsJob?.cancel()
        val rememberedSelection = localContinueWatchingStreamSelection(item)
        if (rememberedSelection != null) {
            openRememberedContinueWatchingStream(item, rememberedSelection)
            return
        }

        streamsJob = launchStreamsMenuJob(item)
    }

    private fun openRememberedContinueWatchingStream(item: CatalogItem, rememberedSelection: LocalStreamSelection) {
        val isSeries = item.type == "series"
        streams.value = StreamsUiState(
            forItem = item,
            isOpen = false,
            isLoading = true,
            isResuming = true,
            isSeries = isSeries,
            selectedVideoId = if (isSeries) item.continueWatchingVideoId else null,
        )

        streamsJob = viewModelScope.launch {
            runCatching { startServerInternal() }

            val videoId = if (isSeries) item.continueWatchingVideoId else null
            val selection = CachedSource.prefer(rememberedSelection, item.type, videoId ?: item.id)
            val matchedOption = runCatching {
                withTimeoutOrNull(20_000) {
                    catalogRepository.getMetaDetailsFlow(
                        type = item.type,
                        id = item.id,
                        videoId = videoId,
                        guessStreamPath = !isSeries,
                    )
                        .map { details ->
                            if (isSeries && videoId != null) {
                                episodeDisplayInfo(details, videoId)?.let { episode ->
                                    streams.value = streams.value.copy(
                                        selectedEpisodeLabel = episode.label,
                                        releaseDateLabel = episode.releaseDate,
                                    )
                                }
                            }
                            val options = catalogRepository.extractStreams(details)
                                .mapIndexed { index, coreStream -> buildStreamOption(index, coreStream) }
                            streams.value = streams.value.copy(streams = options)
                            options.firstOrNull { selection.matches(it, core.sourceId(it.core.stream)) }
                        }
                        .first { it != null }
                }
            }.getOrNull()

            if (matchedOption != null) {
                playStream(matchedOption)
            } else {
                streams.value = StreamsUiState()
                streamsJob = launchStreamsMenuJob(item)
            }
        }
    }

    /** The source played last with this account, on any device. This device remembers its own for when the server does not say. */
    private suspend fun lastStreamSelection(item: CatalogItem): LocalStreamSelection? =
        accountStreamSelection(item.type, continueWatchingVideoKey(item)) ?: localContinueWatchingStreamSelection(item)

    private suspend fun accountStreamSelection(type: String, videoId: String): LocalStreamSelection? {
        val key = account.value.authKey?.takeIf { type != "tv" } ?: return null
        return withContext(Dispatchers.IO) { runCatching { AccountApi.lastSource(key, videoId) }.getOrNull() }
    }

    private fun localContinueWatchingStreamSelection(item: CatalogItem): LocalStreamSelection? {
        if (!item.isContinueWatching) return null
        val videoId = continueWatchingVideoKey(item)
        return authRepository.getLocalStreamSelection(item.type, item.id, videoId)
    }

    private fun continueWatchingVideoKey(item: CatalogItem): String {
        return item.continueWatchingVideoId?.takeIf { it.isNotBlank() } ?: item.id
    }

    private fun launchStreamsMenuJob(item: CatalogItem): Job {
        val isSeries = item.type == "series"
        streams.value = StreamsUiState(forItem = item, isOpen = true, isLoading = true, isSeries = isSeries)

        return viewModelScope.launch {
            runCatching { startServerInternal() }

            if (isSeries) {
                val collector = launch {
                    catalogRepository.getMetaDetailsFlow(type = item.type, id = item.id, videoId = null, guessStreamPath = false)
                        .collect { details ->
                            val videos = catalogRepository.extractVideos(details)
                            if (videos.isNotEmpty()) {
                                val seasons = videos.mapNotNull { it.seriesInfo?.season?.toInt() }.distinct().sorted()
                                val defaultSeason = defaultSeasonForVideos(videos)
                                    ?: seasons.firstOrNull { it > 0 }
                                    ?: seasons.firstOrNull()
                                val episodes = videos.map(::episodeOption)
                                if (streams.value.isOpen) {
                                    streams.value = streams.value.copy(
                                        isLoading = false,
                                        episodes = episodes,
                                        seasons = seasons,
                                        selectedSeason = defaultSeason,
                                    )
                                }
                            }
                        }
                }
                withTimeoutOrNull(15_000) { collector.join() }
                if (streams.value.isOpen && streams.value.isLoading) {
                    streams.value = streams.value.copy(
                        isLoading = false,
                        error = if (streams.value.episodes.isEmpty()) tr("No episodes found.") else null,
                    )
                }
            } else {
                val collector = launch {
                    catalogRepository.getMetaDetailsFlow(type = item.type, id = item.id, videoId = null, guessStreamPath = true)
                        .collect { details ->
                            val options = catalogRepository.extractStreams(details).mapIndexed { index, coreStream ->
                                buildStreamOption(index, coreStream)
                            }
                            if (streams.value.isOpen) {
                                streams.value = streams.value.copy(
                                    streams = options,
                                    releaseDateLabel = movieReleaseDate(details),
                                    isLoading = options.isEmpty(),
                                )
                            }
                        }
                }
                withTimeoutOrNull(30_000) { collector.join() }
                if (streams.value.isOpen && streams.value.isLoading) {
                    streams.value = streams.value.copy(
                        isLoading = false,
                        error = if (streams.value.streams.isEmpty()) tr("No streams found. Install a stream addon to watch.") else null,
                    )
                }
            }
        }
    }

    fun selectEpisode(episode: EpisodeOption) {
        cancelResume()
        showEpisode(episode)
    }

    private fun showEpisode(episode: EpisodeOption) {
        val item = streams.value.forItem ?: return
        streamsJob?.cancel()
        streams.value = streams.value.copy(
            selectedVideoId = episode.videoId,
            selectedEpisodeLabel = episodeDisplayLabel(episode.season, episode.episode, episode.title),
            releaseDateLabel = episode.releaseDate,
            isLoading = true,
            streams = emptyList(),
            error = null,
        )
        streamsJob = viewModelScope.launch {
            runCatching { startServerInternal() }
            val collector = launch {
                catalogRepository.getMetaDetailsFlow(type = item.type, id = item.id, videoId = episode.videoId, guessStreamPath = false)
                    .collect { details ->
                        val options = catalogRepository.extractStreams(details).mapIndexed { index, coreStream ->
                            buildStreamOption(index, coreStream)
                        }
                        if (streams.value.isOpen) {
                            streams.value = streams.value.copy(
                                streams = options,
                                isLoading = options.isEmpty(),
                            )
                        }
                    }
            }
            withTimeoutOrNull(30_000) { collector.join() }
            if (streams.value.isOpen && streams.value.isLoading) {
                streams.value = streams.value.copy(
                    isLoading = false,
                    error = if (streams.value.streams.isEmpty()) tr("No streams found. Install a stream addon to watch.") else null,
                )
            }
        }
    }

    fun selectSeason(season: Int) {
        streams.value = streams.value.copy(selectedSeason = season)
    }

    fun selectStreamProvider(provider: String?) {
        streams.value = streams.value.copy(selectedProvider = provider)
    }

    fun selectStreamSortCriterion(criterion: StreamSortCriterion) {
        streams.value = streams.value.copy(sortCriterion = criterion)
    }

    fun backToEpisodes() {
        cancelResume()
        if (!playerOpen.value) playJob?.cancel()
        streams.value = streams.value.copy(
            selectedVideoId = null,
            selectedEpisodeLabel = null,
            releaseDateLabel = null,
            streams = emptyList(),
            error = null,
        )
    }

    private fun episodeOption(video: com.stremio.core.types.resource.Video) = EpisodeOption(
        videoId = video.id,
        season = video.seriesInfo?.season?.toInt() ?: 0,
        episode = video.seriesInfo?.episode?.toInt() ?: 0,
        title = video.title,
        thumbnail = video.thumbnail,
        releaseDate = formatReleaseDate(video.released),
        watched = video.watched,
        isCurrent = video.currentVideo,
        overview = video.overview?.takeIf { it.isNotBlank() },
    )

    private fun defaultSeasonForVideos(videos: List<com.stremio.core.types.resource.Video>): Int? {
        val currentVideo = videos.firstOrNull { it.currentVideo }
        val lastProgressedVideo = videos
            .filter { it.watched || (it.progress ?: 0.0) > 0.0 }
            .maxWithOrNull(
                compareBy<com.stremio.core.types.resource.Video> { it.seriesInfo?.season ?: 0L }
                    .thenBy { it.seriesInfo?.episode ?: 0L }
            )
        return (currentVideo ?: lastProgressedVideo)?.seriesInfo?.season?.toInt()
    }

    private fun movieReleaseDate(details: com.stremio.core.models.MetaDetails): String? {
        val content = details.metaItem?.content
        return if (content is com.stremio.core.models.LoadableMetaItem.Content.Ready) {
            formatReleaseDate(content.value.released) ?: content.value.releaseInfo
        } else {
            streams.value.forItem?.releaseInfo
        }
    }

    private data class EpisodeDisplayInfo(
        val label: String,
        val releaseDate: String?,
    )

    private fun episodeDisplayInfo(
        details: com.stremio.core.models.MetaDetails,
        videoId: String,
    ): EpisodeDisplayInfo? {
        return catalogRepository.extractVideos(details)
            .firstOrNull { it.id == videoId }
            ?.let { video ->
                EpisodeDisplayInfo(
                    label = episodeDisplayLabel(
                        season = video.seriesInfo?.season?.toInt(),
                        episode = video.seriesInfo?.episode?.toInt(),
                        title = video.title,
                    ) ?: video.title,
                    releaseDate = formatReleaseDate(video.released),
                )
            }
    }

    private fun episodeDisplayLabel(season: Int?, episode: Int?, title: String?): String? {
        val cleanTitle = title?.takeIf { it.isNotBlank() }
        val number = if ((season ?: 0) > 0 && (episode ?: 0) > 0) {
            "S${season}E${episode}"
        } else {
            null
        }
        return listOfNotNull(cleanTitle, number)
            .joinToString(" · ")
            .takeIf { it.isNotBlank() }
    }

    private fun playbackDisplayTitle(): String? {
        val current = streams.value
        val item = current.forItem ?: return null
        return if (current.isSeries) {
            current.selectedEpisodeLabel?.takeIf { it.isNotBlank() } ?: item.name
        } else {
            item.name
        }
    }

    private fun formatReleaseDate(timestamp: pbandk.wkt.Timestamp?): String? {
        val seconds = timestamp?.seconds ?: return null
        if (seconds <= 0L) return null
        return DateFormat.getDateInstance(DateFormat.MEDIUM, AppLanguage.locale).apply {
            timeZone = TimeZone.getDefault()
        }.format(Date(seconds * 1000L))
    }

    private fun buildStreamOption(index: Int, coreStream: CoreStream): StreamOption {
        val rawDescription = coreStream.stream.description?.takeIf { it.isNotBlank() }
            ?: coreStream.stream.thumbnail
        val parsed = parseStreamDescription(rawDescription)
        val quality = coreStream.stream.name?.let { name ->
            val resolutions = listOf("2160p", "4k", "1080p", "720p", "480p")
            resolutions.firstOrNull { name.contains(it, ignoreCase = true) }
        }
        return StreamOption(
            key = "$index-${coreStream.addonTitle}-${coreStream.stream.name ?: ""}-${rawDescription ?: ""}",
            name = coreStream.stream.name?.takeIf { it.isNotBlank() } ?: coreStream.addonTitle,
            description = rawDescription,
            addonTitle = coreStream.addonTitle,
            quality = quality,
            core = coreStream,
            seeds = parsed.seeds,
            size = parsed.size,
            origin = parsed.origin,
            cleanDescription = parsed.cleanDescription,
        )
    }

    fun closeStreams() {
        streamsJob?.cancel()
        streamsJob = null
        streams.value = StreamsUiState()
    }

    fun playStream(option: StreamOption) {
        val page = option.page
        if (page != null) {
            if (!appContext.openWebPage(page)) {
                Toast.makeText(appContext, tr("No app on this device opens this source."), Toast.LENGTH_LONG).show()
            }
            return
        }
        if (isMobileDataWarning.value && isUsingMobileData()) {
            pendingMobileDataStream.value = option
        } else {
            proceedWithPlayback(option)
        }
    }

    fun confirmMobileDataPlayback() {
        val option = pendingMobileDataStream.value ?: return
        pendingMobileDataStream.value = null
        proceedWithPlayback(option)
    }

    fun cancelMobileDataPlayback() {
        pendingMobileDataStream.value = null
        if (streams.value.isOpen) cancelResume() else cancelContinueWatching()
    }

    fun cancelContinueWatching() {
        playJob?.cancel()
        closeStreams()
    }

    private fun isUsingMobileData(): Boolean {
        val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return false
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)
    }

    private fun proceedWithPlayback(option: StreamOption) {
        playJob?.cancel()
        subtitleObserverJob?.cancel()
        streams.value = streams.value.copy(isResolving = true, error = null)
        playJob = viewModelScope.launch {
            val engine = PlayerEngine.fromProfileValue(profileSettings.value?.playerType)
            if (streamRequiresLocalServer(option)) {
                runCatching { startServerInternal() }
                    .onFailure { error ->
                        val errorMsg = tr("Streaming server failed to start: %s", error.message?.let { text -> tr(text) } ?: tr("Unknown error"))
                        com.posthog.PostHog.capture(
                            event = "Stream Playback Failed",
                            properties = mapOf(
                                "player_engine" to engine.name,
                                "error_message" to errorMsg
                            )
                        )
                        streams.value = streams.value.copy(
                            isResolving = false, isResuming = false, isLoading = false,
                            isOpen = streams.value.isOpen || streams.value.isResuming,
                            error = errorMsg,
                        )
                        return@launch
                    }
            }
            val loaded = playbackRepository.resolveAndLoadStream(
                option = option,
                engine = engine,
                displayTitle = playbackDisplayTitle(),
            )
            if (!loaded) {
                com.posthog.PostHog.capture(
                    event = "Stream Playback Failed",
                    properties = mapOf(
                        "player_engine" to engine.name,
                        "error_message" to tr("Could not resolve a playable stream.")
                    )
                )
                streams.value = streams.value.copy(
                    isResolving = false, isResuming = false, isLoading = false,
                    isOpen = streams.value.isOpen || streams.value.isResuming,
                    error = tr("Could not resolve a playable stream."),
                )
                return@launch
            }
            com.posthog.PostHog.capture(
                event = "Stream Playback Started",
                properties = mapOf(
                    "stream_type" to option.addonTitle,
                    "player_engine" to engine.name,
                    "is_resolving" to streamRequiresLocalServer(option)
                )
            )
            rememberLocalStreamSelection(option)
            lastPlayedOption = option
            watchChannelGuide(option)
            nextVideo.value = null
            showNextVideoPopup.value = false
            dismissedNextVideoId = null
            lastTimeReportMs = 0L
            showNoSeedsBanner.value = false
            noSeedsReason.value = null
            unhealthySinceMs = null
            streams.value = streams.value.copy(isResolving = false, isResuming = false, isOpen = false)
            playerOpen.value = true
            observeAddonSubtitlesForPlayback()
            startHealthWatch(option)
        }
    }

    private fun streamRequiresLocalServer(option: StreamOption): Boolean {
        if (option.core.stream.source is com.stremio.core.types.resource.Stream.Source.Tramvai) {
            return true
        }
        val directUrl = runCatching { core.directUrl(option.core.stream) }.getOrNull()
        return directUrl?.startsWith(ServerSelectionStore.current) == true
    }

    private fun rememberLocalStreamSelection(option: StreamOption) {
        val currentStreams = streams.value
        val item = currentStreams.forItem ?: return
        val videoId = currentStreams.selectedVideoId
            ?: item.continueWatchingVideoId
            ?: item.id
        val sourceId = core.sourceId(option.core.stream)
        authRepository.rememberLocalStreamSelection(item.type, item.id, videoId, option, sourceId)
        val key = account.value.authKey?.takeIf { item.type != "tv" } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { AccountApi.saveLastSource(key, videoId, option, sourceId) }
                .onFailure { Timber.w("The last source was not saved in the account: %s", it.javaClass.simpleName) }
        }
    }

    fun closePlayer() {
        playJob?.cancel()
        playJob = null
        nextVideoJob?.cancel()
        nextVideoJob = null
        playerEpisodesJob?.cancel()
        playerEpisodesJob = null
        channelGuideJob?.cancel()
        channelGuideJob = null
        subtitleObserverJob?.cancel()
        subtitleObserverJob = null
        noSeedsPollJob?.cancel()
        noSeedsPollJob = null
        playbackRepository.reportCurrentPosition()
        playbackRepository.reportClosed()
        playbackRepository.release()
        playerOpen.value = false
        if (isTvDetailsOpen && streams.value.forItem != null) {
            streams.value = streams.value.copy(isOpen = true)
            if (hasPlayedNextVideo) backToEpisodes()
        }
        hasPlayedNextVideo = false
        nextVideo.value = null
        showNextVideoPopup.value = false
        showNoSeedsBanner.value = false
        noSeedsReason.value = null

        lastServerActivityMs = 0L
        viewModelScope.launch {
            stopServerIfIdle()
        }
    }

    /** Loads the schedule of a channel, and again from time to time while it is being watched. */
    private fun watchChannelGuide(option: StreamOption) {
        channelGuideJob?.cancel()
        mutableChannelGuide.value = ChannelGuideState(isChannel = option.isChannel, isLoading = option.isChannel)
        if (!option.isChannel) return
        val request = option.core.metaRequest ?: option.core.streamRequest
        channelGuideJob = viewModelScope.launch {
            while (true) {
                val loaded = try {
                    ChannelGuideSource.load(request)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Timber.w(error, "Could not load the schedule of the channel")
                    null
                }
                val current = mutableChannelGuide.value
                mutableChannelGuide.value = current.copy(guide = loaded ?: current.guide, isLoading = false)
                delay(if (loaded != null) GUIDE_REFRESH_MS else GUIDE_RETRY_MS)
            }
        }
    }

    /** What the person can do with the stream in the player outside of it. */
    fun getStreamLinks(): StreamLinks? {
        val option = lastPlayedOption ?: return null
        val url = playbackState.value.activeUri ?: return null
        val title = playbackState.value.title ?: option.name
        val torrent = option.core.stream.source as? com.stremio.core.types.resource.Stream.Source.Tramvai
        return StreamLinks(
            url = ServerStreamUrls.forOtherApps(url),
            magnet = torrent?.let { StreamLinks.magnet(it.value.infoHash, title, it.value.announce) },
            fileName = StreamLinks.fileName(title, option.core.stream.behaviorHints.filename ?: url, "mp4"),
            isLive = option.isChannel,
        )
    }

    /** Polls live torrent health for a torrent stream and surfaces a fallback when it's dead/too slow. */
    private fun startHealthWatch(option: StreamOption) {
        noSeedsPollJob?.cancel()
        unhealthySinceMs = null
        val source = option.core.stream.source
        if (source !is com.stremio.core.types.resource.Stream.Source.Tramvai) return
        val infoHash = source.value.infoHash
        val fileIndex = source.value.fileIdx ?: StremioCore.STREAMING_SERVER_AUTO_FILE_INDEX

        noSeedsPollJob = viewModelScope.launch {
            while (true) {
                playbackRepository.requestStreamStatistics(infoHash, fileIndex)
                // Local JNI/HTTP roundtrip to the on-device streaming server; comfortably finishes well under this.
                delay(800)
                val stats = playbackRepository.getStreamStatistics()
                if (stats != null && stats.infoHash == infoHash) {
                    val tooFewSeeds = stats.peers < minSeedsThreshold.value
                    val tooSlow = minDownloadSpeedBps.value > 0 && stats.downloadSpeed < minDownloadSpeedBps.value
                    val isNearComplete = stats.streamProgress >= 0.95
                    if ((tooFewSeeds || tooSlow) && !isNearComplete) {
                        val since = unhealthySinceMs ?: System.currentTimeMillis().also { unhealthySinceMs = it }
                        if (System.currentTimeMillis() - since >= 20_000) {
                            val reason = if (tooFewSeeds) tr("No seeds found for this stream.") else tr("This stream is downloading too slowly.")
                            if (isAutoSwitchOnDeadStream.value && playNextBestStream()) {
                                return@launch
                            }
                            noSeedsReason.value = reason
                            showNoSeedsBanner.value = true
                        }
                    } else {
                        unhealthySinceMs = null
                        showNoSeedsBanner.value = false
                    }
                }
                delay(2_200)
            }
        }
    }

    /** Switches to the best remaining candidate stream, ranked by seeds then closeness to the preferred quality. Returns false if there was nothing else to try. */
    fun playNextBestStream(): Boolean {
        val current = lastPlayedOption
        val candidates = streams.value.streams.filter { it.key != current?.key && it.page == null }
        val best = candidates.sortedWith(
            compareByDescending<StreamOption> { parseSeedCount(it.seeds) }
                .thenByDescending { qualityScore(it.quality, preferredQuality.value) }
        ).firstOrNull() ?: return false
        showNoSeedsBanner.value = false
        playStream(best)
        return true
    }

    /** Called every ~500ms by [PlayerScreen]'s position tracker. */
    fun onPlayerTick(positionMs: Long, durationMs: Long) {
        lastServerActivityMs = System.currentTimeMillis()
        if (durationMs <= 0) return

        if (positionMs - lastTimeReportMs >= 5_000 || lastTimeReportMs == 0L) {
            lastTimeReportMs = positionMs
            playbackRepository.reportTimeChanged(positionMs, durationMs)
        }

        val next = nextVideo.value ?: playbackRepository.getNextVideo()?.also { nextVideo.value = it }
        if (next == null) {
            showNextVideoPopup.value = false
            return
        }

        val notificationDurationMs = profileSettings.value?.nextVideoNotificationDuration ?: return
        val remainingMs = durationMs - positionMs
        showNextVideoPopup.value = remainingMs in 0..notificationDurationMs && dismissedNextVideoId != next.id
    }

    fun onPlayerSeek(positionMs: Long, durationMs: Long) {
        lastTimeReportMs = positionMs
        playbackRepository.reportSeek(positionMs, durationMs)
    }

    fun onPlayerPausedChanged(paused: Boolean) {
        playbackRepository.reportPausedChanged(paused)
    }

    fun dismissNextVideoPopup() {
        dismissedNextVideoId = nextVideo.value?.id
        showNextVideoPopup.value = false
    }

    /** Called when ExoPlayer reaches the end of the current stream. */
    fun onPlaybackEnded() {
        playbackRepository.reportEnded()
        val next = nextVideo.value
        if (profileSettings.value?.bingeWatching == true && next != null) {
            playNextVideo(next)
        } else {
            closePlayer()
        }
    }

    /** Plays [video] next: re-resolves its streams and auto-picks one, skipping the streams sheet. */
    fun playNextVideo(video: com.stremio.core.types.resource.Video) = playEpisode(episodeOption(video))

    /** The episodes for the list in the player: not known yet when the player opened from Continue Watching. */
    fun loadPlayerEpisodes() {
        val current = streams.value
        val item = current.forItem ?: return
        if (!current.isSeries || current.episodes.isNotEmpty() || playerEpisodesJob?.isActive == true) return
        playerEpisodesJob = viewModelScope.launch {
            val videos = withTimeoutOrNull(EPISODES_TIMEOUT_MS) {
                catalogRepository.getMetaDetailsFlow(
                    type = item.type,
                    id = item.id,
                    videoId = current.selectedVideoId ?: item.continueWatchingVideoId,
                    guessStreamPath = false,
                ).map { catalogRepository.extractVideos(it) }.first { it.isNotEmpty() }
            } ?: return@launch
            if (streams.value.forItem?.id != item.id) return@launch
            val episodes = videos.map(::episodeOption)
            streams.value = streams.value.copy(
                episodes = episodes,
                seasons = episodes.map { it.season }.distinct().sorted(),
                selectedSeason = streams.value.selectedSeason ?: defaultSeasonForVideos(videos),
            )
        }
    }

    /** Plays [episode] in the open player, with the source used before for it or the one that goes on. */
    fun playEpisode(episode: EpisodeOption) {
        val item = streams.value.forItem ?: return
        val isNext = nextVideo.value?.id == episode.videoId
        showNextVideoPopup.value = false
        nextVideoJob?.cancel()
        nextVideoJob = viewModelScope.launch {
            runCatching { startServerInternal() }
            val current = lastPlayedOption
            val currentVideoId = current?.core?.streamRequest?.path?.id
            val remembered = (accountStreamSelection(item.type, episode.videoId)
                ?: authRepository.getLocalStreamSelection(item.type, item.id, episode.videoId))
                ?.let { CachedSource.prefer(it, item.type, episode.videoId) }
            val options = MutableStateFlow(emptyList<StreamOption>())
            val collector = launch {
                catalogRepository.getMetaDetailsFlow(type = item.type, id = item.id, videoId = episode.videoId, guessStreamPath = false)
                    .collect { details ->
                        options.value = catalogRepository.extractStreams(details)
                            .mapIndexed { index, coreStream -> buildStreamOption(index, coreStream) }
                            // The first details may still be those of the episode being left.
                            .filter { it.core.streamRequest.path.id != currentVideoId }
                    }
            }
            // The add-ons answer one by one: the source that goes on with this one is worth a wait.
            val option = withTimeoutOrNull(NEXT_EPISODE_TIMEOUT_MS) {
                withTimeoutOrNull(NEXT_EPISODE_SOURCE_WAIT_MS) {
                    options.mapNotNull { nextEpisodeOption(it, remembered, current) }.first()
                } ?: options.mapNotNull { found ->
                    found.firstOrNull { it.addonTitle == current?.addonTitle } ?: found.firstOrNull()
                }.first()
            }
            collector.cancel()
            if (option == null) return@launch
            // Only now: without a source the episode on the screen is still the one being watched.
            hasPlayedNextVideo = true
            if (isNext) playbackRepository.reportNextVideo()
            streams.value = streams.value.copy(
                selectedVideoId = episode.videoId,
                selectedEpisodeLabel = episodeDisplayLabel(episode.season, episode.episode, episode.title),
                releaseDateLabel = episode.releaseDate,
                selectedSeason = episode.season,
            )
            playStream(option)
        }
    }

    /** The source used before for that episode, or else the one that goes on with [current]. */
    private fun nextEpisodeOption(
        options: List<StreamOption>,
        remembered: LocalStreamSelection?,
        current: StreamOption?,
    ): StreamOption? {
        options.firstOrNull { remembered?.matches(it, core.sourceId(it.core.stream)) == true }?.let { return it }
        return options.map(::episodeSource).indexContinuing(episodeSource(current ?: return null))?.let(options::get)
    }

    private fun episodeSource(option: StreamOption) = EpisodeSource(
        sourceId = core.sourceId(option.core.stream),
        bingeGroup = option.core.stream.behaviorHints.bingeGroup,
        addonTitle = option.addonTitle,
    )

    fun attachPlayerView(view: android.view.View) = playbackRepository.attachView(view)

    fun detachPlayerView() = playbackRepository.detachView()

    fun getSubtitlePrefs(): Pair<Int, Int> = playbackRepository.getSubtitlePrefs()

    fun updateSubtitlePrefs(sizePercent: Int, offsetPercent: Int) {
        playbackRepository.updateSubtitlePrefs(sizePercent, offsetPercent)
    }

    fun getPlayerStreamState(): com.stremio.core.models.Player.StreamState? =
        playbackRepository.getPlayerStreamState()

    fun rememberAudioTrack(track: PlayerTrackOption) {
        playbackRepository.rememberAudioTrack(track)
    }

    fun rememberSubtitleTrack(track: PlayerTrackOption) {
        playbackRepository.rememberSubtitleTrack(track)
    }

    fun rememberSubtitlesDisabled() {
        playbackRepository.rememberSubtitlesDisabled()
    }

    fun rememberSubtitleStyle(style: PlayerSubtitleStyle) {
        playbackRepository.rememberSubtitleStyle(style)
    }

    fun importLocalSubtitle(uri: Uri) {
        viewModelScope.launch {
            val track = withContext(Dispatchers.IO) { copyLocalSubtitle(uri) } ?: return@launch
            playbackRepository.addLocalSubtitle(track)
        }
    }

    fun getPlayer(): com.stremio.mobile.player.Player? = playbackRepository.getPlayer()

    fun acceptIntent(intent: Intent?) {
        latestIntentUri.value = intent?.dataString
    }

    fun startServer() {
        viewModelScope.launch {
            runCatching { startServerInternal() }
        }
    }

    fun stopServer() {
        viewModelScope.launch {
            serverController.stop()
        }
    }

    fun onAppForegrounded() {
        isAppVisible = true
        // Another device may have changed the add-ons meanwhile.
        viewModelScope.launch { addonChanges.withLock { core.pullAddons() } }
        // And what was seen on it: Continue Watching has the same positions everywhere, as in the web player.
        libraryJob?.cancel()
        libraryJob = viewModelScope.launch {
            while (true) {
                if (!playerOpen.value && account.value.authKey != null) refreshLibrary()
                delay(LIBRARY_EVERY_MS)
            }
        }
    }

    fun onAppBackgrounded() {
        isAppVisible = false
        libraryJob?.cancel()
        // A television may be turned off from here, without leaving the player.
        if (playerOpen.value) {
            val keepsPlaying = profileSettings.value?.playInBackground == true && !appContext.isTelevision()
            playbackRepository.reportCurrentPosition()
            // Whatever its value, this also writes the position to the library.
            playbackRepository.reportPausedChanged(!keepsPlaying)
        }
        viewModelScope.launch {
            stopServerIfIdle()
        }
    }

    fun checkServerWorking() {
        viewModelScope.launch {
            isPingLoading.value = true
            serverPingStatus.value = tr("Checking...")
            val currentState = serverController.state.value
            if (currentState is StreamingServerState.Ready) {
                val url = "${currentState.baseUrl}/heartbeat"
                val ok = withContext(Dispatchers.IO) {
                    try {
                        val connection = URL(url).openConnection() as HttpURLConnection
                        connection.requestMethod = "GET"
                        connection.connectTimeout = 3000
                        connection.readTimeout = 3000
                        val responseCode = connection.responseCode
                        if (responseCode == 200) {
                            val text = connection.inputStream.bufferedReader().use { it.readText() }
                            text.contains("success")
                        } else {
                            false
                        }
                    } catch (e: Exception) {
                        false
                    }
                }
                if (ok) {
                    serverPingStatus.value = tr("Online")
                } else {
                    serverPingStatus.value = tr("Offline (no response)")
                }
            } else {
                serverPingStatus.value = tr("Server is not started")
            }
            isPingLoading.value = false
        }
    }

    fun refreshCatalogs() {
        requestedRequests.clear()
        boardRepository.loadBoard()
    }

    fun selectSection(section: MainSection) {
        selectedSection.value = section
        isDiscoverSeeAll.value = false
        if (section == MainSection.Settings) {
            fetchStreamingServerSettingsDirectly()
        }
        if (section == MainSection.Library) {
            refreshLibrary()
        }
        if (section == MainSection.Discover) {
            val discover = catalogRepository.getDiscover()
            var req = discoverCatalogRequest.value
            if (req == null) {
                val movieType = discover.selectable.types.find { it.type.lowercase() == "movie" }
                if (movieType != null) {
                    req = movieType.request
                } else {
                    req = discover.selected?.request
                }
                if (req == null && discover.selectable.types.isNotEmpty()) {
                    req = discover.selectable.types.first().request
                }
            }
            if (req != null) {
                discoverCatalogRequest.value = req
                discoverCatalogTitle.value = "Discover"
                catalogRepository.loadDiscover(req)
            }
        }
    }

    fun search(query: String) {
        searchQuery.value = query
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            searchResults.value = CatalogShelf(title = "Search", isLoading = false)
            return
        }
        searchResults.value = CatalogShelf(title = "Search", isLoading = true)
        searchShelves.value = emptyList()
        searchJob = viewModelScope.launch {
            delay(300)
            val collector = launch {
                catalogRepository.search(trimmed)
                    .map { board -> board to boardRepository.extractBoardShelves(board).filter {
                        it.items.isNotEmpty() && !ServerAddons.isOfAnotherServer(it.seeAllRequest?.base)
                    } }
                    .flowOn(Dispatchers.Default)
                    .collect { (board, shelves) ->
                        val toPreload = board.catalogs
                            .flatMap { catalog -> catalog.pages.filter { it.content == null } }
                            .map { it.request.toString() }
                            .filter { it !in requestedRequests }
                        if (board.catalogs.isNotEmpty() && toPreload.isNotEmpty()) {
                            requestedRequests.addAll(toPreload)
                            catalogRepository.loadSearchRange(0, minOf(board.catalogs.size - 1, 14))
                        }
                        searchShelves.value = shelves
                        val items = shelves.flatMap { it.items }.distinctBy { "${it.type}-${it.id}" }
                        searchResults.value = CatalogShelf(
                            title = "Search",
                            items = items,
                            isLoading = false
                        )
                    }
            }
            withTimeoutOrNull(15_000) { collector.join() }
            if (searchResults.value.isLoading) {
                searchResults.value = searchResults.value.copy(
                    isLoading = false,
                    error = if (searchShelves.value.isEmpty()) tr("No results for \"%s\".", trimmed) else null,
                )
            }
            com.posthog.PostHog.capture(
                event = "Content Searched",
                properties = mapOf(
                    "query_length" to trimmed.length,
                    "has_results" to searchResults.value.items.isNotEmpty()
                )
            )
        }
    }

    fun openSearch() {
        isSearchOpen.value = true
    }

    fun clearSearch() {
        searchJob?.cancel()
        searchJob = null
        isSearchOpen.value = false
        searchQuery.value = ""
        searchResults.value = CatalogShelf(title = "Search", isLoading = false)
        searchShelves.value = emptyList()
    }

    fun openDetails(item: CatalogItem) {
        detailsJob?.cancel()
        selectedDetails.value = MetaDetails(item = item, isLoading = true)
        detailsJob = viewModelScope.launch {
            catalogRepository.getMetaDetailsFlow(type = item.type, id = item.id, videoId = null, guessStreamPath = false)
                .collect { details ->
                    val metaItem = details.metaItem
                    if (metaItem == null) {
                        selectedDetails.value = MetaDetails(item = item, isLoading = true)
                        return@collect
                    }
                    when (val content = metaItem.content) {
                        is com.stremio.core.models.LoadableMetaItem.Content.Loading -> {
                            selectedDetails.value = MetaDetails(item = item, isLoading = true)
                        }
                        is com.stremio.core.models.LoadableMetaItem.Content.Error -> {
                            selectedDetails.value = MetaDetails(
                                item = item,
                                isLoading = false,
                                error = content.value.message,
                            )
                        }
                        is com.stremio.core.models.LoadableMetaItem.Content.Ready -> {
                            val meta = content.value
                            val detailsItem = CatalogItem(
                                id = meta.id,
                                type = meta.type,
                                name = meta.name,
                                poster = meta.poster ?: item.poster,
                                background = meta.background ?: item.background,
                                releaseInfo = meta.releaseInfo ?: item.releaseInfo,
                                imdbRating = item.imdbRating,
                                inCinema = item.inCinema,
                                watched = meta.watched
                            )
                            val genres = meta.links.filter {
                                it.category.equals("genre", ignoreCase = true) || it.category.equals("genres", ignoreCase = true)
                            }.map { it.name }
                            val cast = meta.links.filter {
                                it.category.equals("cast", ignoreCase = true) || it.category.equals("actor", ignoreCase = true)
                            }.map { it.name }.take(8)
                            val director = meta.links.filter {
                                it.category.equals("director", ignoreCase = true) || it.category.equals("directors", ignoreCase = true)
                            }.map { it.name }.take(4)
                            val trailer = meta.trailerStreams.firstOrNull()?.let { catalogRepository.directUrl(it) }
                            val trailerYoutubeIds = meta.trailerStreams.mapNotNull {
                                (it.source as? com.stremio.core.types.resource.Stream.Source.YouTube)?.value?.ytId
                            }.distinct()
                            val ratingInfo = details.ratingInfo?.content
                            updateWatchedEpisodes(meta.id, meta.videos)

                            selectedDetails.value = MetaDetails(
                                item = detailsItem,
                                description = meta.description,
                                genres = genres,
                                cast = cast,
                                director = director,
                                runtime = meta.runtime,
                                year = meta.releaseInfo ?: detailsItem.releaseInfo,
                                trailer = trailer,
                                trailerYoutubeIds = trailerYoutubeIds,
                                inLibrary = meta.inLibrary,
                                rating = (ratingInfo as? com.stremio.core.models.LoadableRatingInfo.Content.Ready)?.value?.status,
                                isLoading = false,
                            )
                        }
                        else -> {
                            selectedDetails.value = MetaDetails(item = item, isLoading = true)
                        }
                    }
                }
        }
    }

    /** On a television the details and the streams are the same screen. */
    /** On a television the player goes back to the details it was opened from. */
    private var isTvDetailsOpen = false
    private var hasPlayedNextVideo = false
    private var playerEpisodesJob: Job? = null
    private var resumeJob: Job? = null
    private var libraryJob: Job? = null

    fun openTvDetails(item: CatalogItem) {
        isTvDetailsOpen = true
        openDetails(item)
        streamsJob?.cancel()
        streamsJob = launchStreamsMenuJob(item)
        if (item.isContinueWatching) {
            refreshLibrary()
            resumeJob?.cancel()
            resumeJob = viewModelScope.launch {
                // Started on a device that did not say its source: the server may have it.
                (lastStreamSelection(item) ?: CachedSource.startedElsewhere(item.type, continueWatchingVideoKey(item)))
                    ?.let { resumeLastStream(item, it) }
            }
        }
    }

    /** Continue Watching goes straight to the last source, with the details behind the player. */
    private fun resumeLastStream(item: CatalogItem, remembered: LocalStreamSelection) {
        streams.value = streams.value.copy(isResuming = true)
        resumeJob?.cancel()
        resumeJob = viewModelScope.launch {
            runCatching { startServerInternal() }
            val selection = CachedSource.prefer(remembered, item.type, continueWatchingVideoKey(item))
            val option = withTimeoutOrNull(20_000) {
                if (item.type == "series") {
                    showEpisode(streams.mapNotNull { state ->
                        state.episodes.firstOrNull { it.videoId == item.continueWatchingVideoId }
                    }.first())
                }
                streams.mapNotNull { state ->
                    state.streams.firstOrNull { selection.matches(it, core.sourceId(it.core.stream)) }
                }.first()
            }
            resumeJob = null
            if (option != null) playStream(option) else cancelResume()
        }
    }

    private fun cancelResume() {
        resumeJob?.cancel()
        resumeJob = null
        if (streams.value.isResuming) streams.value = streams.value.copy(isResuming = false)
    }

    fun closeTvDetails() {
        isTvDetailsOpen = false
        cancelResume()
        playJob?.cancel()
        closeStreams()
        closeDetails()
    }

    fun loadMoreDiscover() = catalogRepository.loadDiscoverNextPage()

    fun closeDetails() {
        detailsJob?.cancel()
        detailsJob = null
        selectedDetails.value = null
    }

    private fun updateWatchedEpisodes(seriesId: String, videos: List<com.stremio.core.types.resource.Video>) {
        val current = streams.value
        if (current.forItem?.id != seriesId || current.episodes.isEmpty()) return
        val watched = videos.filter { it.watched }.map { it.id }.toSet()
        streams.value = current.copy(episodes = current.episodes.map { it.copy(watched = it.videoId in watched) })
    }

    /** Marks what the details show as watched or not: the chosen episode, or the whole film or series. */
    fun toggleWatched() {
        val videoId = streams.value.selectedVideoId
        val isWatched = if (videoId != null) {
            streams.value.episodes.any { it.videoId == videoId && it.watched }
        } else {
            selectedDetails.value?.item?.watched == true
        }
        catalogRepository.markAsWatched(videoId, !isWatched)
    }

    /** Rates what the details show. The same rating again takes it back. */
    fun toggleRating(rating: stremio.core.types.Rating) {
        catalogRepository.rate(rating.takeIf { it != selectedDetails.value?.rating })
    }

    /** Takes a title or channel out of Continue Watching, on every device of the account. */
    fun dismissFromContinueWatching(item: CatalogItem) {
        val key = account.value.authKey?.takeIf { item.isChannel }
        if (key != null) {
            liveChannels.hide(item.id)
            continueWatchingLive.value = continueWatchingLive.value.let { shelf -> shelf.copy(items = shelf.items.filterNot { it.id == item.id }) }
        }
        catalogRepository.dismissFromContinueWatching(item.id)
        if (key == null) return
        viewModelScope.launch {
            runCatching { liveChannels.dismiss(key, item.id) }
                .onFailure { Timber.w("The channel was not taken out of the account: %s", it.javaClass.simpleName) }
            refreshLibrary()
        }
    }

    fun toggleLibrary(
        item: CatalogItem,
        inLibrary: Boolean = library.value.items.any { it.id == item.id && it.type == item.type },
    ) {
        if (inLibrary) {
            catalogRepository.removeFromLibrary(item.id)
            com.posthog.PostHog.capture(
                event = "Library Item Removed",
                properties = mapOf(
                    "item_type" to item.type,
                    "hashed_item_id" to sha256(item.id)
                )
            )
        } else {
            catalogRepository.addToLibrary(item)
            com.posthog.PostHog.capture(
                event = "Library Item Added",
                properties = mapOf(
                    "item_type" to item.type,
                    "hashed_item_id" to sha256(item.id)
                )
            )
        }
    }

    private fun observeAddons() {
        viewModelScope.launch {
            combine(addonRepository.getAddonsFlow(), serverSelection) { raw, server ->
                val state = addonRepository.extractAddonsUiState(raw)
                state.copy(items = state.items.filterNot { ServerAddons.isOfAnotherServer(it.transportUrl, server.selected) })
            }.collect { addons.value = it }
        }
    }

    fun loadInstalledAddons(type: String? = null) {
        addonRepository.loadInstalledAddons(type)
    }

    /** Applies a filter taken from `state.addons.selectableTypes`/`selectableCatalogs`. */
    fun selectAddonsFilter(request: com.stremio.core.types.addon.ResourceRequest) {
        addonRepository.selectFilter(request)
    }

    /** [change] is made on the list the account has now, and not at all when it cannot be read. */
    private fun changeAddons(change: () -> Unit) {
        viewModelScope.launch {
            addonChanges.withLock {
                if (core.pullAddons()) {
                    change()
                } else {
                    Toast.makeText(appContext, tr("The add-ons of the account could not be read. Try again."), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun installAddon(item: AddonItem) {
        changeAddons { addonRepository.installAddon(item) }
        com.posthog.PostHog.capture(
            event = "Addon Installed",
            properties = mapOf(
                "addon_id" to sha256(item.id),
                "addon_name" to item.name,
                "addon_version" to (item.version ?: "unknown"),
                "official" to item.official
            )
        )
    }

    fun uninstallAddon(item: AddonItem) {
        changeAddons { addonRepository.uninstallAddon(item) }
        com.posthog.PostHog.capture(
            event = "Addon Uninstalled",
            properties = mapOf(
                "addon_id" to sha256(item.id),
                "addon_name" to item.name,
                "addon_version" to (item.version ?: "unknown"),
                "official" to item.official
            )
        )
    }

    fun upgradeAddon(item: AddonItem) {
        changeAddons { addonRepository.upgradeAddon(item) }
        com.posthog.PostHog.capture(
            event = "Addon Upgraded",
            properties = mapOf(
                "addon_id" to sha256(item.id),
                "addon_name" to item.name,
                "addon_version" to (item.version ?: "unknown"),
                "official" to item.official
            )
        )
    }

    fun openAddonDetails(transportUrl: String) {
        addonDetailsJob?.cancel()
        selectedAddonDetails.value = AddonDetailsUiState(transportUrl = transportUrl)
        addonDetailsJob = viewModelScope.launch {
            addonRepository.getAddonDetailsFlow(transportUrl).collect { details ->
                addonRepository.extractAddonDetailsUiState(details)?.let { selectedAddonDetails.value = it }
            }
        }
    }

    fun closeAddonDetails() {
        addonDetailsJob?.cancel()
        addonDetailsJob = null
        selectedAddonDetails.value = null
    }

    fun installAddonByUrl(rawUrl: String): Boolean {
        val url = rawUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) return false
        val isUrl = runCatching { URL(url) }.isSuccess
        if (isUrl) {
            com.posthog.PostHog.capture(
                event = "Custom Addon Detail Opened",
                properties = mapOf(
                    "hashed_url" to sha256(url)
                )
            )
            openAddonDetails(url)
        }
        return isUrl
    }

    fun login(email: String, password: String) {
        authInFlight = true
        account.value = account.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            runCatching { authRepository.login(email, password) }.onFailure {
                authInFlight = false
                account.value = account.value.copy(isLoading = false, error = it.message?.let { text -> tr(text) } ?: tr("Login failed"))
            }
        }
    }

    /**
     * Asks the server for a code to choose a new password. [onAsked] gets the code itself when the
     * server is the one of this device, and otherwise the file of the server where it was written.
     */
    fun askPasswordReset(email: String, onAsked: (code: String?, file: String) -> Unit) = accountRequest {
        val server = ServerSelectionStore.current
        val file = withContext(Dispatchers.IO) { AccountApi.askReset(email, server) }
        val code = if (serverSelection.value.isLocal) {
            withContext(Dispatchers.IO) {
                runCatching { File(file).readText().substringAfterLast(' ').trim() }.getOrNull()
            }
        } else {
            null
        }
        onAsked(code, file)
    }

    fun resetPassword(email: String, code: String, newPassword: String, onDone: () -> Unit) = accountRequest {
        val server = ServerSelectionStore.current
        withContext(Dispatchers.IO) { AccountApi.reset(email, code, newPassword, server) }
        onDone()
        login(email, newPassword)
    }

    private fun accountRequest(block: suspend () -> Unit) {
        account.value = account.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            runCatching {
                block()
                if (!authInFlight) account.value = account.value.copy(isLoading = false)
            }.onFailure { setAccountError(it.message?.let { text -> tr(text) } ?: tr("The server did not answer")) }
        }
    }

    fun signup(email: String, password: String, marketingConsent: Boolean = false) {
        authInFlight = true
        account.value = account.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            runCatching { authRepository.register(email, password, marketingConsent) }.onFailure {
                authInFlight = false
                account.value = account.value.copy(isLoading = false, error = it.message?.let { text -> tr(text) } ?: tr("Sign up failed"))
            }
        }
    }

    fun logout() {
        viewModelScope.launch { runCatching { authRepository.logout() } }
        accountSessions.forget()
        accountProfilesRepository.forgetMasterKey()
        mutableAccountProfiles.value = AccountProfilesUiState()
        closeProfilePicker()
        account.value = AccountUiState()
        refreshLibrary()
        com.posthog.PostHog.reset()
    }

    fun clearAccountError() {
        account.value = account.value.copy(error = null)
    }

    fun setAccountError(message: String) {
        authInFlight = false
        account.value = account.value.copy(isLoading = false, error = message)
    }

    fun refreshLibrary() {
        refreshLiveChannels()
        viewModelScope.launch {
            try {
                catalogRepository.syncLibrary()
            } catch (e: Exception) {
                Timber.e(e, "Failed to sync library")
            }
        }
    }

    fun selectLibraryFilter(request: com.stremio.core.models.LibraryWithFilters.LibraryRequest) {
        viewModelScope.launch {
            try {
                catalogRepository.loadLibrary(request)
            } catch (e: Exception) {
                Timber.e(e, "Failed to load library request")
            }
        }
    }

    fun selectDiscoverFilter(request: com.stremio.core.types.addon.ResourceRequest) {
        discoverCatalogRequest.value = request
        discoverCatalog.value = discoverCatalog.value.copy(isLoading = true, seeAllRequest = request)
        viewModelScope.launch {
            try {
                catalogRepository.loadDiscover(request)
            } catch (e: Exception) {
                Timber.e(e, "Failed to load discover request")
            }
        }
    }

    private fun observeAddonSubtitlesForPlayback() {
        subtitleObserverJob?.cancel()
        val seen = mutableSetOf<String>()
        subtitleObserverJob = viewModelScope.launch {
            playbackRepository.playerFlow().collect { player ->
                val newTracks = playbackRepository.extractAddonSubtitles(player)
                    .filter { seen.add(it.id) }
                if (newTracks.isNotEmpty()) {
                    playbackRepository.addExternalSubtitleTracks(newTracks)
                }
            }
        }
    }

    private fun copyLocalSubtitle(uri: Uri): ExternalSubtitle? {
        val displayName = queryDisplayName(uri) ?: "subtitle-${System.currentTimeMillis()}.srt"
        val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val outDir = File(appContext.cacheDir, "local-subtitles").apply { mkdirs() }
        val outFile = File(outDir, "${System.currentTimeMillis()}-$safeName")
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            outFile.outputStream().use { output -> input.copyTo(output) }
        } ?: return null

        return ExternalSubtitle(
            id = "local:${outFile.name}",
            lang = LanguageCatalog.LOCAL_SUBTITLES_LANGUAGE,
            url = Uri.fromFile(outFile).toString(),
            label = displayName,
            source = "Local",
            origin = "LOCAL",
            embedded = false,
            local = true,
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        return appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)
                } else {
                    null
                }
            }
    }

    private fun sha256(input: String): String {
        val bytes = input.lowercase().trim().toByteArray(Charsets.UTF_8)
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
