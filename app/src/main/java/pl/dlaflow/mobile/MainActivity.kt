package pl.dlaflow.mobile

import android.Manifest
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.doOnPreDraw
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import com.google.zxing.integration.android.IntentIntegrator
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import pl.dlaflow.mobile.app.navigation.MobileAssistantOverlayScreen
import pl.dlaflow.mobile.app.navigation.MobileAssistantTab
import pl.dlaflow.mobile.core.network.MobileApiException
import pl.dlaflow.mobile.core.text.displayOrderNumber
import pl.dlaflow.mobile.feature.dashboard.DashboardAction
import pl.dlaflow.mobile.feature.dashboard.DashboardCoordinator
import pl.dlaflow.mobile.feature.dashboard.DashboardFeedback
import pl.dlaflow.mobile.feature.dashboard.DashboardGateway
import pl.dlaflow.mobile.feature.dashboard.DashboardStateHolder
import pl.dlaflow.mobile.feature.dashboard.contentOrNull
import pl.dlaflow.mobile.feature.orders.MobileApiOrdersGateway
import pl.dlaflow.mobile.feature.orders.OrdersAction
import pl.dlaflow.mobile.feature.orders.OrdersCoordinator
import pl.dlaflow.mobile.feature.orders.OrdersFeedback
import pl.dlaflow.mobile.feature.orders.OrdersLoadOperation
import pl.dlaflow.mobile.feature.orders.OrdersQuery
import pl.dlaflow.mobile.feature.orders.OrdersRoute
import pl.dlaflow.mobile.feature.orders.OrdersStateHolder
import pl.dlaflow.mobile.feature.orders.OrdersFilter
import pl.dlaflow.mobile.feature.orders.listContentOrNull
import pl.dlaflow.mobile.feature.products.MobileApiPhotoTasksGateway
import pl.dlaflow.mobile.feature.products.MobileApiProductsGateway
import pl.dlaflow.mobile.feature.products.PhotoTasksAction
import pl.dlaflow.mobile.feature.products.PhotoTasksCoordinator
import pl.dlaflow.mobile.feature.products.PhotoTasksEffect
import pl.dlaflow.mobile.feature.products.PhotoTasksStateHolder
import pl.dlaflow.mobile.feature.products.PhotoTaskStatus
import pl.dlaflow.mobile.feature.products.ProductPhotoTask
import pl.dlaflow.mobile.feature.products.ProductsAction
import pl.dlaflow.mobile.feature.products.ProductsCoordinator
import pl.dlaflow.mobile.feature.products.ProductsFeedback
import pl.dlaflow.mobile.feature.products.ProductsOperation
import pl.dlaflow.mobile.feature.products.ProductsScheduledTask
import pl.dlaflow.mobile.feature.products.ProductsSearchScheduler
import pl.dlaflow.mobile.feature.products.ProductsStateHolder
import pl.dlaflow.mobile.feature.products.choosePhotoTaskFocus
import pl.dlaflow.mobile.feature.pairing.PairingCoordinator
import pl.dlaflow.mobile.feature.pairing.PairingGateway
import pl.dlaflow.mobile.feature.pairing.PairingStateHolder
import pl.dlaflow.mobile.feature.pairing.pairingSmokeSeed
import pl.dlaflow.mobile.feature.products.PhotoCaptureKind
import pl.dlaflow.mobile.feature.products.PhotoCaptureStateHolder
import pl.dlaflow.mobile.feature.products.PhotoGalleryBatchUploadCoordinator
import pl.dlaflow.mobile.feature.products.PHOTO_GALLERY_UPLOAD_MAX_CONCURRENCY
import pl.dlaflow.mobile.feature.products.createGalleryIntent
import pl.dlaflow.mobile.feature.products.galleryUrisFromIntent
import pl.dlaflow.mobile.feature.products.limitGalleryUris
import pl.dlaflow.mobile.feature.products.orderedTasks
import pl.dlaflow.mobile.feature.notifications.MobileApiNotificationsGateway
import pl.dlaflow.mobile.feature.notifications.NotificationDestination
import pl.dlaflow.mobile.feature.notifications.NotificationFilter
import pl.dlaflow.mobile.feature.notifications.NotificationItem
import pl.dlaflow.mobile.feature.notifications.NotificationTone
import pl.dlaflow.mobile.feature.notifications.NotificationsCoordinator
import pl.dlaflow.mobile.feature.notifications.NotificationsEffect
import pl.dlaflow.mobile.feature.notifications.NotificationsStateHolder
import pl.dlaflow.mobile.feature.notifications.canonicalContentOrNull
import pl.dlaflow.mobile.feature.notifications.notificationEffectFor
import pl.dlaflow.mobile.core.state.DlaFlowUiState
import pl.dlaflow.mobile.core.state.mobileErrorToUiMessage
import pl.dlaflow.mobile.feature.messages.MessagesAction
import pl.dlaflow.mobile.feature.messages.MessagesCoordinator
import pl.dlaflow.mobile.feature.messages.MessagesOperation
import pl.dlaflow.mobile.feature.messages.MessagesStateHolder
import pl.dlaflow.mobile.feature.messages.MessagesRoute
import pl.dlaflow.mobile.feature.messages.MobileApiMessagesGateway
import pl.dlaflow.mobile.feature.messages.listContentOrNull
import pl.dlaflow.mobile.feature.messages.detailContentOrNull
import pl.dlaflow.mobile.feature.scanner.MobileApiScannerGateway
import pl.dlaflow.mobile.feature.scanner.ScannerAction
import pl.dlaflow.mobile.feature.scanner.ScannerCoordinator
import pl.dlaflow.mobile.feature.scanner.ScannerFeedback
import pl.dlaflow.mobile.feature.scanner.ScannerStateHolder
import pl.dlaflow.mobile.feature.settings.SettingsAction
import pl.dlaflow.mobile.feature.settings.SettingsKind
import pl.dlaflow.mobile.app.navigation.MobileKpiDestination
import pl.dlaflow.mobile.app.navigation.toOrdersFilterOrNull
import pl.dlaflow.mobile.feature.settings.SettingsCallerIdLookupRequest
import pl.dlaflow.mobile.feature.settings.SettingsCallerIdOrder
import pl.dlaflow.mobile.feature.settings.SettingsCallerIdPreview
import pl.dlaflow.mobile.feature.settings.SettingsCoordinator
import pl.dlaflow.mobile.feature.settings.SettingsDisconnectRequest
import pl.dlaflow.mobile.feature.settings.SettingsEffect
import pl.dlaflow.mobile.feature.settings.SettingsInput
import pl.dlaflow.mobile.feature.settings.SettingsNotificationPreference
import pl.dlaflow.mobile.feature.settings.SettingsStateHolder
import pl.dlaflow.mobile.feature.settings.SettingsTextResolver
import pl.dlaflow.mobile.feature.settings.SettingsUpdateInfo
import pl.dlaflow.mobile.feature.settings.SettingsUpdateOperation
import pl.dlaflow.mobile.feature.settings.buildSettingsContent
import pl.dlaflow.mobile.feature.settings.launchFirstResolvedSettingsTarget
import pl.dlaflow.mobile.feature.settings.normalizeSettingsCallerIdPhone
import pl.dlaflow.mobile.feature.settings.settingsSignerSetsMatch

class MainActivity : ComponentActivity() {
    private val cameraPermissionRequestCode = 4103
    private val callerIdRoleRequestCode = 4104
    private val notificationPermissionRequestCode = 4105
    private val phoneStatePermissionRequestCode = 4106
    private val executor = Executors.newSingleThreadExecutor()
    private val photoGalleryUploadExecutor = Executors.newFixedThreadPool(PHOTO_GALLERY_UPLOAD_MAX_CONCURRENCY)
    private val dispatchHandler = Handler(Looper.getMainLooper())
    private val dispatchRunnable = object : Runnable {
        override fun run() {
            checkPhotoTaskDispatch()
            dispatchHandler.postDelayed(this, dispatchPollIntervalMs)
        }
    }
    private val savedSessionRetryRunnable = Runnable { verifySavedSession() }
    private lateinit var sessionStore: MobileSessionStore
    private val settingsStateHolder = SettingsStateHolder()
    private val settingsCoordinator by lazy {
        SettingsCoordinator(settingsStateHolder, ::handleSettingsEffect)
    }
    private var settingsSessionEpoch = 0L
    private var nextCallerIdLookupRequestId = 0L
    private var activeCallerIdLookupRequest: SettingsCallerIdLookupRequest? = null
    private val settingsLifecycleId = System.nanoTime()
    private var nextSettingsUpdateOperationId = 0L
    private var activeSettingsUpdateOperation: SettingsUpdateOperation? = null
    private val scannerStateHolder = ScannerStateHolder()
    private val scannerCoordinator by lazy {
        ScannerCoordinator(
            stateHolder = scannerStateHolder,
            gateway = MobileApiScannerGateway { mobileApiClientForSession(sessionStore) },
            executor = executor,
            postToMain = { action -> runOnUiThread(action) },
            onFeedback = ::handleScannerFeedback,
            onRequestCapture = ::scanPackageCode,
            onOpenOrder = { orderNumber ->
                selectedTab = MobileAssistantTab.ORDERS
                handleOrdersAction(OrdersAction.OpenOrder(orderNumber))
            },
            onUnauthorized = ::handleScannerUnauthorized,
        )
    }
    private val dashboardStateHolder = DashboardStateHolder()
    private val dashboardCoordinator by lazy {
        DashboardCoordinator(
            stateHolder = dashboardStateHolder,
            gateway = DashboardGateway { token ->
                mobileApiClientForSession(sessionStore).getAssistantDashboard(token)
            },
            executor = executor,
            postToMain = { action -> runOnUiThread(action) },
            onFeedback = ::handleDashboardFeedback,
            onUnauthorized = ::handleDashboardUnauthorized,
            onLoadFinished = ::finishDashboardStartup,
        )
    }
    private val ordersStateHolder = OrdersStateHolder()
    private val ordersCoordinator by lazy {
        OrdersCoordinator(
            stateHolder = ordersStateHolder,
            gateway = MobileApiOrdersGateway {
                mobileApiClientForSession(sessionStore)
            },
            executor = executor,
            postToMain = { action -> runOnUiThread(action) },
            onFeedback = ::handleOrdersFeedback,
            onFolderChanged = ::refreshDashboardIfIdle,
            onFolderChangeUnauthorized = { error ->
                confirmRevokedSession(
                    error = error,
                    fallbackMessage = getString(R.string.orders_folder_change_failed_title),
                    showNonAuthStatus = false,
                )
            },
            onUnauthorized = ::handleOrdersUnauthorized,
        )
    }
    private val pairingStateHolder = PairingStateHolder()
    private val photoCaptureStateHolder = PhotoCaptureStateHolder()
    private val notificationsStateHolder = NotificationsStateHolder()
    private val notificationsCoordinator by lazy {
        NotificationsCoordinator(
            stateHolder = notificationsStateHolder,
            gateway = MobileApiNotificationsGateway { mobileApiClientForSession(sessionStore) },
            executor = executor,
            postToMain = { action -> runOnUiThread(action) },
            onEffect = ::handleNotificationsEffect,
            onReadStateChanged = {
                session?.token?.let { token -> dashboardCoordinator.refresh(token, showFeedback = false) }
            },
            onUnauthorized = ::handleNotificationsUnauthorized,
            onStateChanged = {
                syncNotificationsUiState()
                render()
                if (markNotificationsReadOnOpen && notificationsStateHolder.state.canonicalContentOrNull() != null) {
                    markNotificationsReadOnOpen = false
                    markVisibleNotificationsRead()
                }
            },
        )
    }
    private val messagesStateHolder = MessagesStateHolder()
    private val messagesCoordinator by lazy {
        MessagesCoordinator(
            stateHolder = messagesStateHolder,
            gateway = MobileApiMessagesGateway { mobileApiClientForSession(sessionStore) },
            executor = executor,
            postToMain = { action -> runOnUiThread(action) },
            onUnauthorized = ::handleMessagesUnauthorized,
            onStateChanged = { render() },
            scheduleReadAllPoll = { action -> dispatchHandler.postDelayed({ action() }, 1_500L) },
            canPollReadAll = { appInForeground },
            isVisible = { appInForeground && selectedTab == MobileAssistantTab.MESSAGES && mobileOverlayScreen == MobileAssistantOverlayScreen.NONE && sessionUiState == MobileSessionUiState.CONNECTED },
        )
    }
    private val pairingCoordinator by lazy {
        PairingCoordinator(
            stateHolder = pairingStateHolder,
            gateway = PairingGateway { baseUrl, submission ->
                mobileApiClientForBaseUrl(baseUrl).completePairing(submission.code, submission.deviceName)
            },
            executor = executor,
            postToMain = { action -> runOnUiThread(action) },
            onStarted = { sessionTransitionOverlay?.show(SessionTransitionStage.CHECKING_CONNECTION) },
            onSuccess = ::handlePairingSuccess,
            onFailure = { hideSessionTransition() },
        )
    }
    private lateinit var root: LinearLayout
    private lateinit var scrollView: ScrollView
    private lateinit var contentView: View
    private lateinit var screenView: FrameLayout
    private lateinit var statusView: TextView
    private lateinit var callerIdTestPhoneInput: EditText
    private var sessionTransitionOverlay: DlaFlowSessionTransitionOverlay? = null
    private var callerIdPreview by mutableStateOf<MobileCallerIdLookup?>(null)
    private var focusedPhotoTaskId: String? = null
    private var focusedPhotoTaskView: View? = null
    private var photoTasks by mutableStateOf<List<MobilePhotoTask>>(emptyList())
    private var apiUrlValue by mutableStateOf("")
    private var callerIdTestPhoneValue by mutableStateOf("")
    private var statusMessage by mutableStateOf("")
    private var selectedTab by mutableStateOf(MobileAssistantTab.DASHBOARD)
    private var pendingMessageThreadId: String? = null
    private var pendingOrderNumber: String? = null
    private var pendingOrdersFilter: OrdersFilter? = null
    private var mobileProducts by mutableStateOf<List<MobileProduct>>(emptyList())
    private var mobileProductsNextCursor by mutableStateOf<String?>(null)
    private var mobileProductsTotal by mutableStateOf(0)
    private var mobileProductsLoading by mutableStateOf(false)
    private var mobileProductsLoadingMore by mutableStateOf(false)
    private var mobileProductsSearch by mutableStateOf("")
    private var mobileProductsFilter by mutableStateOf(MobileProductFilter.ALL)
    private var mobileProductsSort by mutableStateOf(MobileProductSort.DEFAULT)
    private var mobileProductVariants by mutableStateOf<Map<String, List<MobileProductVariant>>>(emptyMap())
    private var mobileProductVariantsLoading by mutableStateOf<Set<String>>(emptySet())
    private var mobileProductsReadOnly by mutableStateOf(false)
    private var mobileProductsNoAccess by mutableStateOf(false)
    private var mobileOverlayScreen by mutableStateOf(MobileAssistantOverlayScreen.NONE)
    private var mobileNotifications by mutableStateOf<List<MobileAssistantNotification>>(emptyList())
    private var mobileNotificationsLoading by mutableStateOf(false)
    private var mobileNotificationFilter by mutableStateOf(MobileNotificationFilter.ALL)
    private var markNotificationsReadOnOpen = false
    private var notificationPreferences by mutableStateOf(MobileNotificationPreferences.defaults())
    private var hostRenderVersion by mutableStateOf(0)
    private var appUpdate by mutableStateOf<MobileAppUpdate?>(null)
    private var appUpdateDismissalState by mutableStateOf(MobileAppUpdateDismissalState())
    private var appUpdateDialogVisible by mutableStateOf(false)
    private var appUpdateChecking by mutableStateOf(false)
    private var appUpdateDownloading by mutableStateOf(false)
    private var appUpdateDownloadProgress by mutableStateOf(0)
    private var appUpdateError by mutableStateOf("")
    private var dismissedAppUpdateVersionInRuntime: Int? = null
    private var pendingInstallApkFile: File? = null
    private var pendingInstallUpdate: MobileAppUpdate? = null
    private var mobileProductsRequestVersion = 0
    private var mobileProductsStateVersion = 0
    private var pendingQrScanMode = QrScanMode.PAIRING
    private var pendingCameraPhotoFile: File? = null
    private var pendingCameraPhotoUri: Uri? = null
    private var pendingPhotoTaskId: String? = null
    private var pendingPhotoResultRequestCode: Int? = null
    private var pendingPhotoResultSourceId: String? = null
    private var pendingGalleryTaskId: String? = null
    private var pendingGalleryBatch: PhotoGalleryBatchUploadCoordinator<Uri, ProductPhotoTask>? = null
    private var nextPhotoResultRequestCode = photoResultRequestCodeMin
    private var pendingSmokeApiUrl: String? = null
    private var pendingSmokePairingCode: String? = null
    private var pendingSmokePairingDeviceName: String? = null
    private var contentReadyForDisplay = false
    private var startupLoadingStarted = false
    private var playStartupLogo = false
    private var dashboardStartupCompletion: (() -> Unit)? = null
    private var appInForeground = false
    private var refreshAfterBackground = false
    private var startupHasSavedSession = false
    private var savedSessionVerificationInFlight = false
    private var settingsAccountRefreshToken: String? = null
    private var savedSessionRetryAttempt = 0
    private var sessionUiState by mutableStateOf(MobileSessionUiState.PAIRING)
    private var session by mutableStateOf<MobileSession?>(null)

    private val beginStartupLoading = Runnable {
        if (startupLoadingStarted || isFinishing || isDestroyed) return@Runnable
        startupLoadingStarted = true
        sessionTransitionOverlay?.show(
            SessionTransitionStage.STARTING,
            animateIn = false,
            fadeStartupDetails = playStartupLogo,
        )
        startInitialContent()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setOnExitAnimationListener { splash ->
            splash.remove()
            // Present the in-app logo after the system splash surface has been removed.
            if (playStartupLogo && !startupLoadingStarted) {
                dispatchHandler.removeCallbacks(startupLogoHandoff)
                dispatchHandler.postDelayed(startupLogoHandoff, startupLogoRevealDelayMs)
            }
        }
        super.onCreate(savedInstanceState)
        showSessionTransitionShell()

        val firstLaunchInProcess = (application as DlaFlowMobileApplication).consumeFirstMainActivityLaunch()
        playStartupLogo = firstLaunchInProcess && savedInstanceState == null
        if (!playStartupLogo) {
            beginStartupLoading.run()
            return
        }

        sessionTransitionOverlay?.showStartupLogo()
        screenView.doOnPreDraw {
            // Some launches can draw without a system splash exit callback.
            dispatchHandler.postDelayed(startupLogoHandoff, startupLogoHandoffDelayMs)
        }
    }

    private val startupLogoHandoff = Runnable { startStartupLogoTransition() }

    private fun startStartupLogoTransition() {
        dispatchHandler.removeCallbacks(startupLogoHandoff)
        if (!playStartupLogo || isFinishing || isDestroyed) return
        val overlay = sessionTransitionOverlay ?: return
        overlay.animateStartupLogo { dispatchHandler.post(beginStartupLoading) }
    }

    private fun startInitialContent() {
        if (!::sessionStore.isInitialized) {
            sessionStore = MobileSessionStore(this)
            apiUrlValue = sessionStore.readBaseUrl()
            notificationPreferences = sessionStore.readNotificationPreferences()
            DlaFlowNotifications.ensureChannels(this)
            handleLaunchIntent(intent)
            val savedSession = sessionStore.readSavedSessionOrNull()
            startupHasSavedSession = savedSession != null
            session = savedSession
            sessionUiState = if (savedSession == null) MobileSessionUiState.PAIRING else MobileSessionUiState.CHECKING
        }
        render()
        if (consumeSmokePairingIntent()) {
            return
        } else if (startupHasSavedSession) {
            sessionTransitionOverlay?.advance(SessionTransitionStage.CHECKING_CONNECTION)
            verifySavedSession()
        } else {
            sessionTransitionOverlay?.advance(SessionTransitionStage.PREPARING_SCREEN)
            setStatus("Przygotowujemy aplikację...")
            completeSessionTransition { setStatus("") }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
        render()
        if (consumeSmokePairingIntent()) {
            return
        }
        if (sessionUiState != MobileSessionUiState.CONNECTED) {
            return
        }
        openPendingOrderIfReady()
        if (!refreshAfterBackground) {
            session?.token?.let(photoTasksCoordinator::refresh)
            ensureSelectedTabLoaded()
        }
        if (intent.getBooleanExtra(DlaFlowDeepLinks.extraOpenAppUpdate, false)) {
            selectedTab = MobileAssistantTab.MORE
            settingsStateHolder.select(SettingsKind.APP)
            refreshAppUpdate(showStatus = false)
            intent.removeExtra(DlaFlowDeepLinks.extraOpenAppUpdate)
        }
        openPendingMessageThreadIfReady()
    }

    override fun onDestroy() {
        dashboardStartupCompletion = null
        dispatchHandler.removeCallbacks(startupLogoHandoff)
        dispatchHandler.removeCallbacks(beginStartupLoading)
        sessionTransitionOverlay?.cancelAnimations()
        dispatchHandler.removeCallbacks(savedSessionRetryRunnable)
        stopPhotoTaskDispatchPolling()
        clearGalleryUploadQueue()
        photoTasksCoordinator.reset()
        productsCoordinator.reset()
        notificationsCoordinator.reset()
        messagesCoordinator.reset()
        settingsCoordinator.reset()
        activeCallerIdLookupRequest = null
        activeSettingsUpdateOperation = null
        executor.shutdownNow()
        photoGalleryUploadExecutor.shutdownNow()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        appInForeground = true
        val shouldRefresh = refreshAfterBackground
        refreshAfterBackground = false
        if (!::sessionStore.isInitialized) {
            if (!playStartupLogo) beginStartupLoading.run()
            return
        }
        render()
        if (sessionUiState == MobileSessionUiState.CONNECTED) {
            val activeToken = session?.token.orEmpty()
            val storedToken = sessionStore.readToken()
            if (!isSameMobileSessionToken(storedToken, activeToken)) {
                if (storedToken.isBlank()) {
                    clearRevokedSession()
                }
                return
            }
            if (shouldRefresh) session?.let(::refreshAfterReturningToApp)
        } else if (session != null) {
            retrySavedSessionVerification()
        }
        val pendingFile = pendingInstallApkFile
        val pendingUpdate = pendingInstallUpdate
        if (pendingFile != null && pendingUpdate != null && canInstallMobileUpdates()) {
            pendingInstallApkFile = null
            pendingInstallUpdate = null
            openMobileUpdateInstaller(pendingFile, pendingUpdate)
        }
    }

    override fun onPause() {
        appInForeground = false
        dispatchHandler.removeCallbacks(savedSessionRetryRunnable)
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        if (playStartupLogo && !startupLoadingStarted) {
            playStartupLogo = false
            dispatchHandler.removeCallbacks(startupLogoHandoff)
            dispatchHandler.removeCallbacks(beginStartupLoading)
            sessionTransitionOverlay?.cancelAnimations()
        }
        refreshAfterBackground = !isChangingConfigurations && sessionUiState == MobileSessionUiState.CONNECTED
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        val pairingScan = IntentIntegrator.parseActivityResult(requestCode, resultCode, data)
        if (pairingScan != null) {
            refreshAfterBackground = false
            if (pendingQrScanMode == QrScanMode.PACKAGE) {
                handlePackageScanCapture(pairingScan.contents)
            } else {
                handlePairingQrResult(pairingScan.contents)
            }
            pendingQrScanMode = QrScanMode.PAIRING
            return
        }

        if (requestCode == callerIdRoleRequestCode) {
            render()
            setStatus(
                when {
                    isCallerIdOperational() -> "Caller ID włączony."
                    isCallerIdRoleHeld() -> callerIdMissingPermissionMessage(
                        needsPhoneState = !hasPhoneStatePermission(),
                        needsContacts = !hasContactsPermission(),
                    )
                    else -> "Caller ID nie jest jeszcze włączony w systemie."
                },
            )
            return
        }

        if (requestCode != pendingPhotoResultRequestCode) {
            return
        }

        val capture = photoCaptureStateHolder.pending
        if (
            capture == null ||
            capture.sourceId != pendingPhotoResultSourceId ||
            capture.sessionKey != session?.token ||
            capture.taskId != pendingPhotoTaskId
        ) {
            clearPendingCameraPhoto()
            photoTasksCoordinator.mediaSelectionCancelled()
            setStatus("Sesja telefonu zmieniła się. Wybierz zdjęcie ponownie.")
            return
        }

        if (resultCode != RESULT_OK) {
            setStatus("Nie wybrano zdjęcia.")
            clearPendingCameraPhoto()
            photoTasksCoordinator.mediaSelectionCancelled()
            return
        }

        val taskId = pendingPhotoTaskId ?: return
        when (capture.kind) {
            PhotoCaptureKind.CAMERA -> uploadCameraResult(taskId)
            PhotoCaptureKind.GALLERY -> uploadGalleryResult(taskId, galleryUrisFromIntent(data))
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == cameraPermissionRequestCode && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            pendingPhotoTaskId?.let { openCamera(it) }
        } else if (requestCode == cameraPermissionRequestCode) {
            clearPendingCameraPhoto()
            photoTasksCoordinator.mediaSelectionCancelled()
            setStatus("Aparat nie ma zgody. Możesz wybrać zdjęcie z telefonu.")
        } else if (requestCode == notificationPermissionRequestCode) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                setStatus("Powiadomienia DlaFlow włączone.")
                refreshAppUpdate(showStatus = false)
            } else {
                setStatus("Bez powiadomień otwórz aplikację, żeby zobaczyć zadania.")
            }
        } else if (requestCode == phoneStatePermissionRequestCode) {
            if (hasCallerIdRuntimePermissions()) {
                requestCallerIdRole()
            } else {
                setStatus(
                    callerIdMissingPermissionMessage(
                        needsPhoneState = !hasPhoneStatePermission(),
                        needsContacts = !hasContactsPermission(),
                    ),
                )
                render()
            }
        }
    }
    private val productsStateHolder = ProductsStateHolder()
    private val productsSearchScheduler = ProductsSearchScheduler { delayMillis, action ->
        val runnable = Runnable(action)
        dispatchHandler.postDelayed(runnable, delayMillis)
        ProductsScheduledTask { dispatchHandler.removeCallbacks(runnable) }
    }
    private val productsCoordinator by lazy {
        ProductsCoordinator(
            stateHolder = productsStateHolder,
            gateway = MobileApiProductsGateway { mobileApiClientForSession(sessionStore) },
            executor = executor,
            postToMain = { action -> runOnUiThread(action) },
            searchScheduler = productsSearchScheduler,
            onFeedback = ::handleProductsFeedback,
            onUnauthorized = ::handleProductsUnauthorized,
            onForegroundStateChanged = ::syncProductsUiState,
        )
    }
    private val photoTasksStateHolder = PhotoTasksStateHolder()
    private val photoTasksCoordinator by lazy {
        PhotoTasksCoordinator(
            stateHolder = photoTasksStateHolder,
            gateway = MobileApiPhotoTasksGateway { mobileApiClientForSession(sessionStore) },
            executor = executor,
            postToMain = { action -> runOnUiThread(action) },
            pollScheduler = productsSearchScheduler,
            onEffect = ::handlePhotoTasksEffect,
            onUnauthorized = ::handlePhotoTasksUnauthorized,
            onTasksChanged = {
                syncPhotoTasksUiState()
                render()
            },
        )
    }

    private fun replaceSettingsSession() {
        settingsSessionEpoch += 1L
        settingsCoordinator.replaceSession(settingsSessionEpoch)
        activeCallerIdLookupRequest = null
        callerIdPreview = null
        clearGalleryUploadQueue()
        clearPendingCameraPhoto()
        clearAppUpdateState()
    }

    private fun settingsContent() = buildSettingsContent(
        SettingsInput(
            displayName = dashboardStateHolder.state.contentOrNull()?.userName.orEmpty(),
            userEmail = session?.userEmail.orEmpty(),
            avatarUrl = session?.avatarUrl.orEmpty(),
            tenantName = dashboardStateHolder.state.contentOrNull()?.tenantName ?: session?.tenantName.orEmpty(),
            deviceName = session?.deviceName.orEmpty(),
            phoneStatusMessage = statusMessage,
            callerIdLabel = dashboardStateHolder.state.contentOrNull()?.callerIdStatus?.label
                ?: getString(if (isCallerIdOperational()) R.string.settings_value_enabled else R.string.settings_caller_id_fallback),
            callerIdPreview = callerIdPreview?.let { preview ->
                SettingsCallerIdPreview(
                    displayName = preview.displayName,
                    phone = preview.phone,
                    primaryOrder = preview.primaryOrder?.let { order -> SettingsCallerIdOrder(order.orderNumber, order.status) },
                )
            },
            callerIdAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isCallerIdRoleAvailable(),
            callerIdOperational = isCallerIdOperational(),
            canAutoOpenTasks = canDrawOverOtherApps(),
            notificationAllowed = areNotificationsAllowed(),
            appVersionName = currentAppVersionName(),
            update = appUpdate?.let { SettingsUpdateInfo(it.releaseTitle, it.latestVersionName, it.sizeBytes.toLong()) },
            updateChecking = appUpdateChecking,
            updateDownloading = appUpdateDownloading,
            updateDownloadProgress = appUpdateDownloadProgress,
            updateError = appUpdateError,
            textResolver = SettingsTextResolver { resourceId, arguments -> getString(resourceId, *arguments) },
            notificationPreferenceSummary = mobileNotificationPreferenceSummary(notificationPreferences),
            notificationPreferences = MobileNotificationCategory.entries.map { category ->
                SettingsNotificationPreference(category.key, category.label, category.description, notificationPreferences.isEnabled(category))
            },
        ),
    ).also {
        // Keep lifecycle refreshes on the existing Compose root instead of replacing the view.
        hostRenderVersion.let { }
    }

    private fun handleSettingsAction(action: SettingsAction) {
        settingsCoordinator.onAction(action, settingsContent())
    }

    private fun handleSettingsEffect(effect: SettingsEffect) {
        when (effect) {
            is SettingsEffect.CallerIdPhoneChanged -> {
                activeCallerIdLookupRequest = null
                callerIdPreview = null
            }
            SettingsEffect.EnableCallerId -> requestCallerIdRole()
            is SettingsEffect.TestCallerId -> testCallerIdLookup(effect.phone)
            SettingsEffect.ShowCallerIdPreview -> callerIdPreview?.let { preview ->
                runCatching { startActivity(CallerIdActivity.createIntent(this, preview)) }
                    .onFailure { setStatus(getString(R.string.settings_host_caller_card_open_failed)) }
            }
            SettingsEffect.CheckAppUpdate -> refreshAppUpdate(showStatus = true)
            SettingsEffect.InstallAppUpdate -> installAppUpdate()
            SettingsEffect.OpenNotificationSettings -> openNotificationSettings()
            SettingsEffect.OpenOverlaySettings -> requestOverlayPermission()
            SettingsEffect.OpenAppSystemSettings -> openAppSystemSettings()
            is SettingsEffect.NotificationPreferenceChanged -> {
                val category = MobileNotificationCategory.entries.firstOrNull { it.key == effect.key } ?: return
                notificationPreferences = notificationPreferences.withEnabled(category, effect.enabled)
                sessionStore.saveNotificationPreferences(notificationPreferences)
            }
            is SettingsEffect.Rename -> renameConnectedPhone(effect)
            is SettingsEffect.Disconnect -> disconnectLocalPhone(effect.request)
        }
    }

    private fun render() {
        val theme = mobileTheme()
        window.statusBarColor = theme.appBg
        window.navigationBarColor = theme.appBg
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            window.decorView.systemUiVisibility = if (theme.dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        if (::contentView.isInitialized) {
            hostRenderVersion += 1
            return
        }
        focusedPhotoTaskView = null
        val composeView = ComposeView(this).apply {
            alpha = if (contentReadyForDisplay) 1f else 0f
            fitsSystemWindows = true
            setBackgroundColor(theme.appBg)
            setContent {
                MobileAssistantScreen(
                    session = session,
                    sessionUiState = sessionUiState,
                    dashboardState = dashboardStateHolder.state,
                    photoTasks = orderedPhotoTasks(),
                    photoTasksRefreshing = photoTasksStateHolder.state.isRefreshing,
                    scannerState = scannerStateHolder.state,
                    statusMessage = statusMessage,
                    selectedTab = selectedTab,
                    apiUrl = apiUrlValue.ifBlank { sessionStore.readBaseUrl() },
                    pairingState = pairingStateHolder.state,
                    settingsState = settingsStateHolder.state,
                    settingsContent = settingsContent(),
                    appVersionName = currentAppVersionName(),
                    appUpdate = appUpdate,
                    appUpdateDialogVisible = appUpdateDialogVisible,
                    appUpdateBlocking = mobileAppUpdateIsBlocking(
                        appUpdate,
                        appUpdateDismissalState,
                        bypassRequiredUpdate = BuildConfig.BYPASS_REQUIRED_APP_UPDATE,
                    ),
                    appUpdateDismissalsRemaining = mobileAppUpdateDismissalsRemaining(
                        appUpdate,
                        appUpdateDismissalState,
                        bypassRequiredUpdate = BuildConfig.BYPASS_REQUIRED_APP_UPDATE,
                    ),
                    appUpdateChecking = appUpdateChecking,
                    appUpdateDownloading = appUpdateDownloading,
                    appUpdateDownloadProgress = appUpdateDownloadProgress,
                    appUpdateError = appUpdateError,
                    ordersState = ordersStateHolder.state,
                    mobileProducts = mobileProducts,
                    mobileProductsNextCursor = mobileProductsNextCursor,
                    mobileProductsTotal = mobileProductsTotal,
                    mobileProductsLoading = mobileProductsLoading,
                    mobileProductsLoadingMore = mobileProductsLoadingMore,
                    mobileProductsSearch = mobileProductsSearch,
                    mobileProductsFilter = mobileProductsFilter,
                    mobileProductsSort = mobileProductsSort,
                    mobileProductVariants = mobileProductVariants,
                    mobileProductVariantsLoading = mobileProductVariantsLoading,
                    mobileProductsReadOnly = mobileProductsReadOnly,
                    mobileProductsNoAccess = mobileProductsNoAccess,
                    mobileOverlayScreen = mobileOverlayScreen,
                    mobileNotifications = mobileNotifications,
                    mobileNotificationsLoading = mobileNotificationsLoading,
                    notificationsNextOffset = notificationsStateHolder.state.canonicalContentOrNull()?.nextOffset,
                    notificationsPaginationBusy = notificationsStateHolder.state.activeLoadRequestId != null ||
                        notificationsStateHolder.state.isMarkingRead,
                    notificationsLoadingMore = notificationsStateHolder.state.isLoadingMore,
                    notificationsHistoryMessage = notificationsStateHolder.state.transientMessage,
                    mobileNotificationFilter = mobileNotificationFilter,
                    messagesState = messagesStateHolder.state,
                    onPairingCodeChange = pairingStateHolder::updateCode,
                    onContinuePairing = { pairingStateHolder.continueToName() },
                    onScanPairingQr = { scanPairingQr() },
                    onPairingDeviceNameChange = pairingStateHolder::updateDeviceName,
                    onSubmitPairing = { submitPairing() },
                    onShowPairingHelp = pairingStateHolder::showHelp,
                    onPairingBack = { pairingStateHolder.back() },
                    onRetrySession = { retrySavedSessionVerification() },
                    onSettingsAction = ::handleSettingsAction,
                    onDashboardAction = ::handleDashboardAction,
                    onRefreshCurrentTab = ::refreshCurrentTab,
                    onSelectTab = {
                        val openingSettings = it == MobileAssistantTab.MORE && selectedTab != it
                        mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
                        selectedTab = it
                        if (openingSettings) {
                            session?.let(::refreshConnectedAccount)
                        }
                        if (it == MobileAssistantTab.ORDERS) {
                            ensureOrdersLoaded(showFeedback = false, refreshExisting = false)
                        }
                        if (it == MobileAssistantTab.PRODUCTS) {
                            ensureProductsLoaded()
                        }
                        if (it == MobileAssistantTab.MESSAGES) {
                            ensureMessagesLoaded()
                        }
                    },
                    onOrdersAction = ::handleOrdersAction,
                    onProductsSearchChange = {
                        if (mobileProductsSearch != it) {
                            mobileProductsSearch = it
                            handleProductsAction(ProductsAction.SearchChanged(it))
                        }
                    },
                    onProductsFilterChange = {
                        if (mobileProductsFilter != it) {
                            mobileProductsFilter = it
                            handleProductsAction(ProductsAction.FilterChanged(it.toFeatureProductsFilter()))
                        }
                    },
                    onProductsSortChange = { handleProductsAction(ProductsAction.SortChanged(it)) },
                    onLoadMoreProducts = { handleProductsAction(ProductsAction.LoadMore) },
                    onToggleProductVariants = { productId -> handleProductsAction(ProductsAction.ToggleVariants(productId)) },
                    onQuickEditProduct = { product, field, value ->
                        session?.token?.let { token -> productsCoordinator.quickEditProduct(token, product.id, field.toFeatureField(), value, true) }
                    },
                    onQuickEditVariant = { variant, field, value ->
                        session?.token?.let { token -> productsCoordinator.quickEditVariant(token, variant.productId, variant.id, field.toFeatureField(), value, true) }
                    },
                    onOpenPhotoTasks = ::openProductPhotoTasks,
                    onCloseOverlay = { mobileOverlayScreen = MobileAssistantOverlayScreen.NONE },
                    onNotificationFilterChange = ::selectMobileNotificationFilter,
                    onMarkNotificationsRead = { markVisibleNotificationsRead() },
                    onLoadMoreNotifications = { session?.token?.let(notificationsCoordinator::loadMore) },
                    onOpenNotification = ::handleNotificationTap,
                    onMessagesAction = ::handleMessagesAction,
                    onInstallAppUpdate = { installAppUpdate() },
                    onDismissAppUpdate = { dismissAppUpdate() },
                )
            }
        }
        contentView = composeView
        screenView.addView(composeView, 0,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
        )
    }

    private fun showSessionTransitionShell() {
        screenView = FrameLayout(this).apply {
            setBackgroundColor(mobileTheme().appBg)
            sessionTransitionOverlay = DlaFlowSessionTransitionOverlay(this@MainActivity).also { overlay ->
                addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            }
        }
        setContentView(screenView)
    }

    private fun renderHeader() {
        val theme = mobileTheme()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        header.addView(ImageView(this).apply {
            setImageResource(resources.getIdentifier("dlaflow_app_icon", "drawable", packageName))
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = rounded(theme.surface, dp(10), theme.borderSubtle, dp(1))
            setPadding(dp(7), dp(7), dp(7), dp(7))
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
        })
        header.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).withLeft(10)
            addView(label("DlaFlow", size = 20f, color = theme.strong, bold = true))
            addView(label("Mobile Assistant", size = 11f, color = theme.muted, bold = true, top = 2))
        })
        header.addView(pill(if (session == null) "Do sparowania" else "Połączono", if (session == null) theme.warningText else theme.successText, if (session == null) theme.warningBg else theme.surface))
        root.addView(header)
    }

    private fun renderConnectedCard() {
        val theme = mobileTheme()
        val card = card()
        card.addView(label("Telefon DlaFlow", size = 15f, color = theme.strong, bold = true))
        val currentSession = session

        if (currentSession == null) {
            card.addView(label("Telefon nie jest jeszcze sparowany.", size = 12f, color = theme.muted, top = 6))
        } else {
            card.addView(label(currentSession.deviceName, size = 13f, color = theme.successText, bold = true, top = 6))
            card.addView(label(currentSession.tenantName.ifBlank { "Konto firmowe" }, size = 12f, color = theme.muted, top = 4))
            card.addView(label(currentSession.userEmail, size = 12f, color = theme.muted, top = 2))
            card.addView(secondaryButton("Odłącz ten telefon") { disconnectLocalPhone() })
        }

        root.addView(card)
    }

    private fun renderPhotoTaskHero() {
        val theme = mobileTheme()
        val activeTask = orderedPhotoTasks().firstOrNull()
        val title = if (activeTask == null) "Zadania produktu gotowe do wykonania" else "Zdjęcia produktu gotowe do wykonania"
        val count = activeTask?.let { "${it.mediaCount}/${it.maxPhotos}" } ?: "0/0"
        val hero = card()
        hero.addView(sectionLabel("ZADANIE Z PANELU"))
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).withTop(8)
        }
        row.addView(label(title, size = 17f, color = theme.strong, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            maxLines = 2
        })
        row.addView(label(count, size = 17f, color = theme.primaryDark, bold = true).apply {
            gravity = Gravity.CENTER
            background = rounded(theme.primarySoft, dp(8))
            layoutParams = LinearLayout.LayoutParams(dp(58), dp(42)).withLeft(10)
        })
        hero.addView(row)
        root.addView(hero)
    }

    private fun renderQuickStatusGrid() {
        val theme = mobileTheme()
        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).withTop(10)
        }
        grid.addView(statusTile("Telefon DlaFlow", session?.tenantName?.ifBlank { "DlaYou" } ?: "DlaYou", theme).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).withRight(5)
        })
        grid.addView(statusTile("Auto-otwieranie", if (canDrawOverOtherApps()) "Włączone" else "Powiadomienie", theme).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).withLeft(5)
        })
        root.addView(grid)
    }

    private fun renderPhotoTasksCard() {
        val theme = mobileTheme()
        val card = card(prominent = true)
        card.addView(pill("Aparat telefonu", theme.primaryDark, theme.primarySoft))

        if (session == null) {
            card.addView(label("Sparuj telefon, żeby odbierać zadania zdjęciowe z panelu.", size = 12f, color = theme.muted, top = 10))
            root.addView(card)
            return
        }

        if (!canDrawOverOtherApps()) {
            card.addView(secondaryButton("Pozwól pokazywać zadania od razu") { requestOverlayPermission() })
        }

        if (photoTasks.isEmpty()) {
            card.addView(label("Brak aktywnych zadań.", size = 18f, color = theme.strong, bold = true, top = 12))
            card.addView(label("Gdy klikniesz w panelu Wyślij z telefonu, zadanie pojawi się tutaj automatycznie.", size = 13f, color = theme.muted, top = 8))
            card.addView(secondaryButton("Odśwież zadania") { session?.token?.let(photoTasksCoordinator::refresh) })
        } else {
            orderedPhotoTasks().forEach { task ->
                val taskCard = innerCard(focused = task.id == focusedPhotoTaskId)
                val focused = task.id == focusedPhotoTaskId
                if (focused) {
                    focusedPhotoTaskView = taskCard
                }
                taskCard.addView(label(task.productName, size = 19f, color = theme.strong, bold = true, top = 8).apply {
                    maxLines = 3
                })
                if (task.productSku.isNotBlank()) {
                    taskCard.addView(twoColumnText("SKU: ${task.productSku}", "${task.mediaCount} z ${task.maxPhotos} zdjęć", theme, top = 10))
                } else {
                    taskCard.addView(twoColumnText("Produkt z panelu", "${task.mediaCount} z ${task.maxPhotos} zdjęć", theme, top = 10))
                }
                taskCard.addView(progressTrack(task.mediaCount, task.maxPhotos, theme))
                taskCard.addView(primaryButton("Zrób zdjęcie") { handlePhotoTasksAction(PhotoTasksAction.RequestCamera(task.id)) })
                taskCard.addView(secondaryButton("Wybierz zdjęcia") { handlePhotoTasksAction(PhotoTasksAction.RequestGallery(task.id)) })
                taskCard.addView(secondaryButton("Zakończ zadanie") { handlePhotoTasksAction(PhotoTasksAction.Complete(task.id)) })
                card.addView(taskCard)
            }
        }

        root.addView(card)
    }

    private fun renderCallerIdCard() {
        val theme = mobileTheme()
        val card = card()
        card.addView(label("Caller ID", size = 16f, color = theme.strong, bold = true))
        card.addView(label("Włączone. Karta klienta pojawi się przy zwykłym połączeniu.", size = 12f, color = theme.muted, bold = true, top = 6))

        if (session == null) {
            card.addView(label("Sparuj telefon, żeby włączyć Caller ID.", size = 12f, color = theme.muted, top = 10))
            root.addView(card)
            return
        }

        val roleStatus = when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q -> "Na tym Androidzie włącz Caller ID w domyślnych aplikacjach systemu."
            isCallerIdOperational() -> "Caller ID jest włączony dla DlaFlow."
            isCallerIdRoleHeld() -> callerIdMissingPermissionMessage(
                needsPhoneState = !hasPhoneStatePermission(),
                needsContacts = !hasContactsPermission(),
            )
            isCallerIdRoleAvailable() -> "Telefon wymaga zgody systemowej dla DlaFlow Caller ID."
            else -> "Ten telefon nie udostępnia roli Caller ID dla aplikacji."
        }

        card.addView(label(roleStatus, size = 12f, color = theme.text, top = 10))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isCallerIdRoleAvailable() && !isCallerIdOperational()) {
            card.addView(primaryButton("Włącz Caller ID") { requestCallerIdRole() })
        }

        callerIdTestPhoneInput = input("Numer do testu Caller ID", "")
        card.addView(callerIdTestPhoneInput)
        card.addView(secondaryButton("Testuj numer") { testCallerIdLookup() })

        val preview = callerIdPreview
        if (preview != null) {
            val order = preview.primaryOrder
            val text = if (order == null) {
                "Brak zamówienia dla ${preview.phone}."
            } else {
                "${preview.displayName.ifBlank { preview.phone }}\n#${displayOrderNumber(order.orderNumber)} | ${order.status} | ${order.productSummary}"
            }
            card.addView(label(text, size = 12f, color = theme.strong, bold = order != null, top = 10))
            if (order != null) {
                card.addView(primaryButton("Pokaż kartę połączenia") {
                    startActivity(CallerIdActivity.createIntent(this, preview))
                })
            }
        }

        root.addView(card)
    }

    private fun verifySavedSession() {
        val savedSession = session ?: sessionStore.readSavedSessionOrNull() ?: return
        val token = savedSession.token.trim()
        val baseUrl = sessionStore.readBaseUrl()

        if (token.isBlank() || savedSessionVerificationInFlight) {
            return
        }

        savedSessionVerificationInFlight = true
        session = savedSession
        sessionUiState = MobileSessionUiState.CHECKING
        render()
        setStatus("Sprawdzam zapisane połączenie...")
        executor.execute {
            runCatching {
                mobileApiClientForBaseUrl(baseUrl, sessionStore).verifySession(token)
            }.onSuccess { verifiedSession ->
                runOnUiThread {
                    if (!isCurrentSessionToken(token) || !isStoredSessionToken(token)) {
                        savedSessionVerificationInFlight = false
                        if (sessionStore.readToken().isBlank()) {
                            clearRevokedSession()
                        }
                        return@runOnUiThread
                    }
                    finishSavedSessionVerification(verifiedSession)
                }
            }.onFailure { error ->
                runOnUiThread {
                    if (!isCurrentSessionToken(token) || !isStoredSessionToken(token)) {
                        savedSessionVerificationInFlight = false
                        if (sessionStore.readToken().isBlank()) {
                            clearRevokedSession()
                        }
                        return@runOnUiThread
                    }
                    if (isConfirmedMobileSessionUnauthorized(error)) {
                        confirmRevokedSession(
                            error = error,
                            fallbackMessage = "Zapisane połączenie wygasło. Sparuj telefon ponownie.",
                            showNonAuthStatus = false,
                            onSessionValid = {
                                if (isCurrentSessionToken(token)) {
                                    finishSavedSessionVerification(session ?: savedSession)
                                }
                            },
                            onSessionUnconfirmed = {},
                            onSessionUnconfirmedWithError = ::markSavedSessionVerificationOffline,
                        )
                    } else {
                        markSavedSessionVerificationOffline(error)
                    }
                }
            }
        }
    }

    private fun retrySavedSessionVerification() {
        if (session == null || savedSessionVerificationInFlight) {
            return
        }

        dispatchHandler.removeCallbacks(savedSessionRetryRunnable)
        savedSessionRetryAttempt = 0
        sessionUiState = MobileSessionUiState.CHECKING
        render()
        verifySavedSession()
    }

    private fun scheduleSavedSessionRetry() {
        dispatchHandler.removeCallbacks(savedSessionRetryRunnable)
        if (!appInForeground) {
            return
        }
        val delayMs = mobileSessionRetryDelayMs(savedSessionRetryAttempt)
        savedSessionRetryAttempt = (savedSessionRetryAttempt + 1).coerceAtMost(4)
        dispatchHandler.postDelayed(savedSessionRetryRunnable, delayMs)
    }

    private fun markSavedSessionVerificationOffline(error: Throwable) {
        savedSessionVerificationInFlight = false
        sessionUiState = MobileSessionUiState.OFFLINE
        setStatus(mobileApiBusinessMessage(error, "Połączenie z panelem jest chwilowo niedostępne."))
        scannerCoordinator.failPendingLaunch()
        hideSessionTransition()
        render()
        if (isRetryableSavedSessionFailure(error)) {
            scheduleSavedSessionRetry()
        }
    }

    private fun finishSavedSessionVerification(verifiedSession: MobileSession) {
        sessionTransitionOverlay?.advance(SessionTransitionStage.PREPARING_SCREEN)
        savedSessionVerificationInFlight = false
        savedSessionRetryAttempt = 0
        dispatchHandler.removeCallbacks(savedSessionRetryRunnable)
        if (session?.token != verifiedSession.token) {
            notificationPreferences = sessionStore.readNotificationPreferences()
            replaceSettingsSession()
            dashboardCoordinator.reset()
            ordersCoordinator.reset()
            scannerCoordinator.reset()
            productsCoordinator.reset()
            photoTasksCoordinator.reset()
            notificationsCoordinator.reset()
            messagesCoordinator.reset()
            clearMobileProductsState()
            clearMobileNotificationsState()
        }
        session = verifiedSession
        sessionUiState = MobileSessionUiState.CONNECTED
        scannerCoordinator.resumePendingLaunch(verifiedSession.token)
        render()
        setStatus("Telefon jest połączony.")
        val afterTransition = {
            requestNotificationPermissionIfNeeded()
            DlaFlowBackgroundSyncService.start(this)
            startPhotoTaskDispatchPolling()
            notificationsCoordinator.refresh(verifiedSession.token, allowUnauthorizedRetry = false)
            messagesCoordinator.refresh(verifiedSession.token, allowUnauthorizedRetry = false)
            photoTasksCoordinator.refresh(verifiedSession.token)
            refreshAppUpdate(showStatus = false)
            openPendingOrderIfReady()
            ensureSelectedTabLoaded()
            openPendingMessageThreadIfReady()
        }
        val waitForDashboard = playStartupLogo && !contentReadyForDisplay &&
            selectedTab == MobileAssistantTab.DASHBOARD && mobileOverlayScreen == MobileAssistantOverlayScreen.NONE
        if (waitForDashboard) dashboardStartupCompletion = afterTransition
        refreshDashboardIfIdle()
        syncPushInstallation(verifiedSession)
        if (!waitForDashboard) completeSessionTransition(afterTransition)
    }

    private fun syncPushInstallation(activeSession: MobileSession) {
        DlaFlowPushInstallation.refreshAndReceive(this) { registrationToken ->
            executor.execute {
                runCatching {
                    mobileApiClientForSession(sessionStore).updatePushInstallation(
                        token = activeSession.token,
                        deviceId = activeSession.deviceId,
                        installationId = registrationToken,
                    )
                }
            }
        }
    }

    private fun submitPairing() {
        val baseUrl = apiUrlValue.trim().ifBlank { sessionStore.readBaseUrl() }
        apiUrlValue = baseUrl
        pairingCoordinator.submit(baseUrl)
    }

    private fun handlePairingSuccess(baseUrl: String, nextSession: MobileSession) {
        sessionTransitionOverlay?.advance(SessionTransitionStage.PREPARING_SCREEN)
        sessionStore.saveSession(baseUrl, nextSession)
        notificationPreferences = sessionStore.readNotificationPreferences()
        replaceSettingsSession()
        dashboardCoordinator.reset()
        ordersCoordinator.reset()
        scannerCoordinator.reset()
        productsCoordinator.reset()
        photoTasksCoordinator.reset()
        notificationsCoordinator.reset()
        messagesCoordinator.reset()
        clearMobileProductsState()
        clearMobileNotificationsState()
        session = nextSession
        startupHasSavedSession = true
        savedSessionVerificationInFlight = false
        savedSessionRetryAttempt = 0
        sessionUiState = MobileSessionUiState.CONNECTED
        dispatchHandler.removeCallbacks(savedSessionRetryRunnable)
        syncPushInstallation(nextSession)
        pairingStateHolder.reset()
        render()
        setStatus("Telefon połączony z panelem.")
        completeSessionTransition {
            requestNotificationPermissionIfNeeded()
            DlaFlowBackgroundSyncService.start(this)
            startPhotoTaskDispatchPolling()
            refreshDashboardIfIdle()
            notificationsCoordinator.refresh(nextSession.token, allowUnauthorizedRetry = false)
            messagesCoordinator.refresh(nextSession.token, allowUnauthorizedRetry = false)
            photoTasksCoordinator.refresh(nextSession.token)
            refreshAppUpdate(showStatus = false)
            openPendingOrderIfReady()
            ensureSelectedTabLoaded()
            openPendingMessageThreadIfReady()
        }
    }

    private fun scanPairingQr() {
        pendingQrScanMode = QrScanMode.PAIRING
        IntentIntegrator(this).apply {
            setCaptureActivity(DlaFlowQrScanActivity::class.java)
            setDesiredBarcodeFormats(IntentIntegrator.QR_CODE)
            setPrompt("Zeskanuj kod QR z panelu DlaFlow")
            setBeepEnabled(false)
            setOrientationLocked(true)
            initiateScan()
        }
    }

    private fun scanPackageCode() {
        pendingQrScanMode = QrScanMode.PACKAGE
        IntentIntegrator(this).apply {
            setCaptureActivity(DlaFlowQrScanActivity::class.java)
            setDesiredBarcodeFormats(IntentIntegrator.ALL_CODE_TYPES)
            setPrompt("Zeskanuj kod paczki")
            setBeepEnabled(false)
            setOrientationLocked(true)
            initiateScan()
        }
    }

    private fun handlePackageScanCapture(rawValue: String?) {
        selectedTab = MobileAssistantTab.ORDERS
        scannerCoordinator.acceptCapture(
            rawCode = rawValue,
            token = session?.token,
            hasSavedSession = sessionStore.readToken().isNotBlank(),
        )
    }

    private fun handleScannerAction(action: ScannerAction) {
        scannerCoordinator.handleAction(action)
    }

    private fun handleScannerFeedback(feedback: ScannerFeedback) {
        setStatus(
            when (feedback) {
                ScannerFeedback.CAPTURE_EMPTY -> "Nie odczytano kodu paczki."
                ScannerFeedback.WAITING_FOR_SESSION,
                ScannerFeedback.LOOKUP_LOADING -> "Sprawdzam paczkę w DlaFlow."
                ScannerFeedback.MATCHED -> "Paczka znaleziona w DlaFlow."
                ScannerFeedback.AMBIGUOUS -> "Znaleziono kilka możliwych paczek w DlaFlow."
                ScannerFeedback.NO_MATCH -> "Nie znaleziono paczki w DlaFlow."
                ScannerFeedback.LOAD_FAILED -> "Nie udało się sprawdzić paczki."
            },
        )
        render()
    }

    private fun handleScannerUnauthorized(
        error: Throwable,
        allowRetry: Boolean,
        retryConfirmedRequest: () -> Unit,
        finishUnconfirmedRequest: () -> Unit,
    ) {
        confirmRevokedSession(
            error = error,
            fallbackMessage = "Nie udało się sprawdzić paczki.",
            showNonAuthStatus = false,
            onSessionValid = { if (allowRetry) retryConfirmedRequest() },
            onSessionUnconfirmed = finishUnconfirmedRequest,
        )
    }

    private fun handleDashboardAction(action: DashboardAction) {
        when (action) {
            DashboardAction.Refresh -> {
                val currentSession = session ?: return
                dashboardCoordinator.refresh(currentSession.token, showFeedback = true)
                photoTasksCoordinator.refresh(currentSession.token)
                if (selectedTab == MobileAssistantTab.ORDERS) {
                    ordersCoordinator.refreshList(currentSession.token, showFeedback = false)
                }
                if (selectedTab == MobileAssistantTab.MESSAGES) {
                    messagesCoordinator.refresh(currentSession.token, allowUnauthorizedRetry = false)
                }
                refreshAppUpdate(showStatus = false)
            }
            DashboardAction.ScanPackage -> handleScannerAction(ScannerAction.RequestCapture)
            DashboardAction.OpenStatistics -> {
                mobileOverlayScreen = MobileAssistantOverlayScreen.REPORTS
            }
            DashboardAction.OpenNotifications -> openMobileNotifications()
            is DashboardAction.OpenOrdersFilter -> openOrdersDestination(action.destination)
            is DashboardAction.TakePhoto -> handlePhotoTasksAction(PhotoTasksAction.RequestCamera(action.taskId))
            is DashboardAction.PickPhoto -> handlePhotoTasksAction(PhotoTasksAction.RequestGallery(action.taskId))
            is DashboardAction.CompletePhotoTask -> handlePhotoTasksAction(PhotoTasksAction.Complete(action.taskId))
        }
    }

    private fun openProductPhotoTasks() {
        val decision = choosePhotoTaskFocus(
            activeTaskIds = photoTasksStateHolder.state.orderedTasks().map { it.id },
            dashboardActiveTaskId = dashboardStateHolder.state.contentOrNull()?.activePhotoTask?.id,
        )
        photoTasksCoordinator.focus(decision.focusedTaskId)
        focusedPhotoTaskId = decision.focusedTaskId
        openPhotoTasks()
    }

    private fun openPhotoTasks() {
        selectedTab = MobileAssistantTab.PRODUCTS
        mobileOverlayScreen = MobileAssistantOverlayScreen.PHOTO_TASKS
        ensureProductsLoaded()
        session?.token?.let(photoTasksCoordinator::refresh)
    }

    private fun refreshAfterReturningToApp(activeSession: MobileSession) {
        val token = activeSession.token
        refreshDashboardIfIdle()
        ordersCoordinator.refreshOnForeground(token)
        productsCoordinator.refreshOnForeground(token)
        messagesCoordinator.refreshOnForeground(token)
        notificationsCoordinator.refresh(token, onForegroundReturn = true)
        if (photoTasksStateHolder.state.activeRefreshRequestId == null) photoTasksCoordinator.refresh(token)
        refreshConnectedAccount(activeSession)
        refreshAppUpdate(showStatus = false)
    }

    private fun refreshCurrentTab() {
        val currentSession = session ?: return
        when {
            mobileOverlayScreen == MobileAssistantOverlayScreen.REPORTS -> {
                dashboardCoordinator.refresh(currentSession.token, showFeedback = true)
            }
            mobileOverlayScreen == MobileAssistantOverlayScreen.NOTIFICATIONS -> {
                notificationsCoordinator.refresh(currentSession.token)
            }
            mobileOverlayScreen == MobileAssistantOverlayScreen.PHOTO_TASKS -> {
                if (photoTasksCoordinator.refresh(currentSession.token)) render()
            }
            selectedTab == MobileAssistantTab.MORE -> refreshConnectedAccount(currentSession)
            selectedTab == MobileAssistantTab.DASHBOARD -> {
                dashboardCoordinator.refresh(currentSession.token, showFeedback = true)
                photoTasksCoordinator.refresh(currentSession.token)
            }
            selectedTab == MobileAssistantTab.MESSAGES -> {
                if (messagesStateHolder.state.route is MessagesRoute.Detail) {
                    messagesCoordinator.refreshThread(currentSession.token)
                } else {
                    messagesCoordinator.refresh(currentSession.token)
                }
            }
            selectedTab == MobileAssistantTab.ORDERS -> {
                ordersCoordinator.refreshList(currentSession.token, showFeedback = true)
            }
            selectedTab == MobileAssistantTab.PRODUCTS -> {
                productsCoordinator.handleAction(currentSession.token, ProductsAction.Refresh, showFeedback = true)
                photoTasksCoordinator.refresh(currentSession.token)
            }
        }
    }

    private fun refreshConnectedAccount(activeSession: MobileSession) {
        val token = activeSession.token
        if (settingsAccountRefreshToken == token) return
        settingsAccountRefreshToken = token
        val api = mobileApiClientForSession(sessionStore)
        executor.execute {
            val verified = runCatching { api.verifySession(token) }.getOrNull()
            runOnUiThread {
                if (settingsAccountRefreshToken == token) settingsAccountRefreshToken = null
                if (verified != null && isCurrentSessionToken(token) && isStoredSessionToken(token)) {
                    session = verified
                }
            }
        }
    }

    private fun handleDashboardFeedback(feedback: DashboardFeedback) {
        setStatus(feedback.toAssistantStatusMessage())
    }

    private fun handleDashboardUnauthorized(error: Throwable, allowRetry: Boolean) {
        confirmRevokedSession(
            error = error,
            fallbackMessage = "Nie udało się odświeżyć pulpitu.",
            showNonAuthStatus = true,
            onSessionValid = {
                if (allowRetry) {
                    retryDashboardAfterConfirmedSession()
                } else {
                    failDashboardStartup(error)
                }
            },
            onSessionUnconfirmedWithError = ::failDashboardStartup,
        )
    }

    private fun retryDashboardAfterConfirmedSession() {
        val currentSession = session ?: return
        dashboardCoordinator.refresh(
            token = currentSession.token,
            showFeedback = true,
            allowUnauthorizedRetry = false,
        )
    }

    private fun failDashboardStartup(error: Throwable) {
        if (dashboardStartupCompletion == null || dashboardStateHolder.state.activeRequestId != null) return
        val message = mobileErrorToUiMessage(error).copy(retryable = true)
        dashboardStateHolder.showInitialLoadFailure(message)
        finishDashboardStartup()
    }

    private fun finishDashboardStartup() {
        val onHidden = dashboardStartupCompletion ?: return
        dashboardStartupCompletion = null
        if (!isFinishing && !isDestroyed) completeSessionTransition(onHidden)
    }

    private fun handleOrdersFeedback(feedback: OrdersFeedback) {
        setStatus(feedback.toAssistantStatusMessage())
    }

    private fun handleOrdersUnauthorized(
        error: Throwable,
        operation: OrdersLoadOperation,
        allowRetry: Boolean,
        onSessionUnconfirmed: () -> Unit,
    ) {
        confirmRevokedSession(
            error = error,
            fallbackMessage = "Nie udało się pobrać zamówień.",
            showNonAuthStatus = operation != OrdersLoadOperation.ForegroundListRefresh &&
                (operation !is OrdersLoadOperation.Detail || !operation.retainContent),
            onSessionValid = {
                if (allowRetry) {
                    session?.token?.let { token ->
                        ordersCoordinator.retry(token, operation, showFeedback = true)
                    }
                }
            },
            onSessionUnconfirmed = onSessionUnconfirmed,
        )
    }

    private fun handlePairingQrResult(rawValue: String?) {
        pairingStateHolder.acceptQrResult(rawValue)
    }

    private fun ensureOrdersLoaded(showFeedback: Boolean = true, refreshExisting: Boolean = true) {
        val currentSession = session ?: return
        val state = ordersStateHolder.state
        if (state.activeListRequestId != null || state.activeDetailRequestId != null) {
            return
        }
        when (val route = state.route) {
            OrdersRoute.List -> {
                if (state.listState == pl.dlaflow.mobile.core.state.DlaFlowUiState.Loading && state.listContentOrNull() == null) {
                    ordersCoordinator.resetList(
                        token = currentSession.token,
                        query = state.query,
                        showFeedback = showFeedback,
                    )
                } else if (refreshExisting) {
                    ordersCoordinator.refreshList(currentSession.token, showFeedback = showFeedback)
                }
            }

            is OrdersRoute.Detail -> {
                if (state.detailState !is pl.dlaflow.mobile.core.state.DlaFlowUiState.NoAccess) {
                    ordersCoordinator.loadDetail(
                        token = currentSession.token,
                        orderNumber = route.orderNumber,
                        showFeedback = showFeedback,
                    )
                }
            }
        }
    }

    private fun refreshDashboardIfIdle() {
        val currentSession = session ?: return
        if (dashboardStateHolder.state.activeRequestId == null) {
            dashboardCoordinator.refresh(currentSession.token, showFeedback = false)
        }
    }

    private fun ensureMessagesLoaded(refreshExisting: Boolean = true) {
        val currentSession = session ?: return
        val state = messagesStateHolder.state
        if (state.activeListRequestId != null) return
        if (state.route is MessagesRoute.Detail) {
            if (state.activeDetailRequestId == null && state.detailContentOrNull() != null && refreshExisting) {
                messagesCoordinator.syncVisible(currentSession.token)
            }
            return
        }
        if (state.listContentOrNull() == null && state.listState != DlaFlowUiState.Empty) {
            messagesCoordinator.open(currentSession.token, state.query)
        } else if (refreshExisting) {
            messagesCoordinator.syncVisible(currentSession.token)
        }
    }

    private fun ensureSelectedTabLoaded() {
        when {
            selectedTab == MobileAssistantTab.ORDERS -> ensureOrdersLoaded()
            selectedTab == MobileAssistantTab.PRODUCTS -> ensureProductsLoaded()
            selectedTab == MobileAssistantTab.MESSAGES -> ensureMessagesLoaded()
        }
    }

    private fun handleMessagesAction(action: MessagesAction) {
        val currentSession = session ?: return
        when (action) {
            is MessagesAction.SearchChanged -> {
                val query = messagesStateHolder.state.query.copy(search = action.search)
                messagesCoordinator.open(currentSession.token, query)
            }
            is MessagesAction.FilterChanged -> {
                val query = messagesStateHolder.state.query.copy(filter = action.filter)
                messagesCoordinator.open(currentSession.token, query)
            }
            is MessagesAction.ChannelChanged -> {
                val query = messagesStateHolder.state.query.copy(channel = action.channel)
                messagesCoordinator.open(currentSession.token, query)
            }
            MessagesAction.Refresh -> messagesCoordinator.refresh(currentSession.token)
            MessagesAction.LoadMore -> messagesCoordinator.loadMore(currentSession.token)
            MessagesAction.LoadMoreDetail -> messagesCoordinator.loadMoreDetail(currentSession.token)
            is MessagesAction.OpenThread -> messagesCoordinator.openThread(currentSession.token, action.threadId)
            MessagesAction.CloseDetail -> messagesCoordinator.closeDetail()
            MessagesAction.SyncVisible -> if (appInForeground && selectedTab == MobileAssistantTab.MESSAGES && mobileOverlayScreen == MobileAssistantOverlayScreen.NONE) messagesCoordinator.syncVisible(currentSession.token)
            MessagesAction.MarkAllRead -> messagesCoordinator.markAllRead(currentSession.token)
            MessagesAction.MarkThreadRead -> messagesCoordinator.markThreadRead(currentSession.token)
            MessagesAction.RefreshThread -> messagesCoordinator.refreshThread(currentSession.token)
            is MessagesAction.SendReply -> messagesCoordinator.reply(currentSession.token, messagesStateHolder.state.detailContentOrNull()?.id.orEmpty(), action.body, action.requestId)
            is MessagesAction.OpenRelatedOrder -> {
                selectedTab = MobileAssistantTab.ORDERS
                ordersCoordinator.loadDetail(currentSession.token, action.orderNumber, showFeedback = false)
            }
            MessagesAction.Retry -> {
                messagesStateHolder.state.retryOperation?.let { operation ->
                    messagesCoordinator.retry(currentSession.token, operation)
                } ?: ensureMessagesLoaded(refreshExisting = false)
            }
        }
    }

    private fun handleOrdersAction(action: OrdersAction) {
        val currentSession = session ?: return
        when (action) {
            is OrdersAction.SearchChanged -> {
                if (action.search != ordersStateHolder.state.query.search) {
                    ordersCoordinator.resetList(
                        token = currentSession.token,
                        query = ordersStateHolder.state.query.copy(search = action.search),
                        showFeedback = true,
                    )
                }
            }

            is OrdersAction.FilterChanged -> {
                if (action.filter != ordersStateHolder.state.query.filter) {
                    ordersCoordinator.resetList(
                        token = currentSession.token,
                        query = ordersStateHolder.state.query.copy(filter = action.filter),
                        showFeedback = true,
                    )
                }
            }

            OrdersAction.Refresh -> ordersCoordinator.refreshList(currentSession.token, showFeedback = true)
            OrdersAction.LoadMore -> ordersCoordinator.loadMore(currentSession.token, showFeedback = true)
            is OrdersAction.OpenOrder -> ordersCoordinator.loadDetail(
                token = currentSession.token,
                orderNumber = action.orderNumber,
                showFeedback = true,
            )

            OrdersAction.CloseDetail -> ordersCoordinator.closeDetail()
            is OrdersAction.ChangeFolder -> ordersCoordinator.changeFolder(
                token = currentSession.token,
                orderId = action.orderId,
                inTrash = action.inTrash,
            )
            OrdersAction.Retry -> when (val route = ordersStateHolder.state.route) {
                OrdersRoute.List -> ordersCoordinator.refreshList(currentSession.token, showFeedback = true)
                is OrdersRoute.Detail -> ordersCoordinator.loadDetail(
                    token = currentSession.token,
                    orderNumber = route.orderNumber,
                    showFeedback = true,
                )
            }
        }
    }

    private fun openMobileNotifications() {
        mobileOverlayScreen = MobileAssistantOverlayScreen.NOTIFICATIONS
        markNotificationsReadOnOpen = true
        session?.token?.let(notificationsCoordinator::refresh)
    }

    private fun selectMobileNotificationFilter(filter: MobileNotificationFilter) {
        mobileNotificationFilter = filter
        notificationsCoordinator.selectFilter(filter.toFeatureNotificationFilter())
    }

    private fun markVisibleNotificationsRead() {
        session?.token?.let(notificationsCoordinator::markVisibleRead)
    }

    private fun handleNotificationsEffect(effect: NotificationsEffect) {
        when (effect) {
            is NotificationsEffect.OpenDashboard -> {
                mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
                selectedTab = MobileAssistantTab.DASHBOARD
                session?.token?.let { dashboardCoordinator.refresh(it, showFeedback = false) }
                if (effect.explainFallback) {
                    setStatus("Nie ma dokładniejszego celu dla tego powiadomienia.")
                }
            }
            NotificationsEffect.OpenOrders -> {
                mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
                selectedTab = MobileAssistantTab.ORDERS
                ensureOrdersLoaded()
            }
            is NotificationsEffect.OpenOrder -> {
                mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
                selectedTab = MobileAssistantTab.ORDERS
                handleOrdersAction(OrdersAction.OpenOrder(effect.orderNumber))
            }
            NotificationsEffect.OpenOverdueOrders -> {
                mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
                selectedTab = MobileAssistantTab.ORDERS
                handleOrdersAction(OrdersAction.FilterChanged(OrdersFilter.OVERDUE))
                ensureOrdersLoaded()
            }
            NotificationsEffect.OpenProducts -> {
                mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
                selectedTab = MobileAssistantTab.PRODUCTS
                ensureProductsLoaded()
            }
            NotificationsEffect.OpenPhotoTasks -> openPhotoTasks()
            NotificationsEffect.OpenMessages -> {
                mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
                selectedTab = MobileAssistantTab.MESSAGES
                ensureMessagesLoaded()
            }
            NotificationsEffect.OpenTeamSettings -> {
                mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
                selectedTab = MobileAssistantTab.MORE
                settingsCoordinator.onAction(SettingsAction.Select(SettingsKind.TEAM), settingsContent())
                setStatus("Ta sprawa wymaga działania w panelu.")
            }
            is NotificationsEffect.ShowSafeExplanation -> setStatus("Ta sprawa wymaga działania w panelu.")
        }
        render()
    }

    private fun handleNotificationTap(notification: pl.dlaflow.mobile.feature.dashboard.DashboardNotification) {
        handleNotificationsEffect(
            notificationEffectFor(
                actionType = notification.actionType,
                title = notification.title,
                description = notification.description,
                orderNumber = notification.orderNumber,
                filter = notification.filter,
            ),
        )
    }

    private fun handleNotificationsUnauthorized(
        error: Throwable,
        allowRetry: Boolean,
        retryConfirmedRequest: () -> Unit,
        finishUnconfirmedRequest: () -> Unit,
    ) {
        confirmRevokedSession(
            error = error,
            fallbackMessage = "Nie udało się pobrać powiadomień.",
            showNonAuthStatus = false,
            onSessionValid = { if (allowRetry) retryConfirmedRequest() },
            onSessionUnconfirmed = finishUnconfirmedRequest,
        )
    }

    private fun handleMessagesUnauthorized(
        error: Throwable,
        operation: MessagesOperation,
        allowRetry: Boolean,
        retryConfirmedRequest: () -> Unit,
        finishUnconfirmedRequest: () -> Unit,
    ) {
        confirmRevokedSession(
            error = error,
            fallbackMessage = "Nie udało się pobrać wiadomości.",
            showNonAuthStatus = false,
            onSessionValid = { if (allowRetry) retryConfirmedRequest() },
            onSessionUnconfirmed = finishUnconfirmedRequest,
        )
    }

    private fun syncNotificationsUiState() {
        val state = notificationsStateHolder.state
        mobileNotificationsLoading = state.isRefreshing || state.notificationsState is pl.dlaflow.mobile.core.state.DlaFlowUiState.Loading
        mobileNotifications = state.canonicalContentOrNull()?.items.orEmpty().map(NotificationItem::toMobileAssistantNotification)
    }

    private fun refreshAppUpdate(showStatus: Boolean = false) {
        val currentSession = session ?: return
        if (appUpdateChecking) {
            return
        }
        appUpdateChecking = true
        appUpdateError = ""
        if (showStatus) {
            setStatus("Sprawdzam aktualizację aplikacji...")
        }

        executor.execute {
            runCatching {
                mobileApiClientForSession(sessionStore).checkAppUpdate(
                    token = currentSession.token,
                    currentVersionCode = currentAppVersionCode(),
                    currentVersionName = currentAppVersionName(),
                )
            }.onSuccess { update ->
                runOnUiThread {
                    if (!isCurrentSessionToken(currentSession.token)) {
                        return@runOnUiThread
                    }
                    appUpdateChecking = false
                    appUpdate = update
                    appUpdateDismissalState = sessionStore.readUpdateDismissalState()
                    appUpdateDialogVisible = shouldShowAppUpdateDialog(update)
                    maybeShowAppUpdateNotification(update)
                    if (showStatus) {
                        setStatus(if (update == null) "Masz aktualną wersję aplikacji." else "Dostępna jest nowa wersja aplikacji.")
                    }
                }
            }.onFailure { error ->
                runOnUiThread {
                    if (!isCurrentSessionToken(currentSession.token)) {
                        return@runOnUiThread
                    }
                    appUpdateChecking = false
                    if (!handleMobileApiFailure(error, "Nie udało się sprawdzić aktualizacji.", showNonAuthStatus = showStatus)) {
                        appUpdateError = mobileApiBusinessMessage(error, "Nie udało się sprawdzić aktualizacji.")
                    }
                }
            }
        }
    }

    private fun maybeShowAppUpdateNotification(update: MobileAppUpdate?) {
        if (update == null || !DlaFlowNotifications.canPostNotifications(this)) {
            return
        }

        if (sessionStore.claimUpdateNotification(update)) {
            DlaFlowNotifications.showAppUpdateNotification(this, update)
        }
    }

    private fun shouldShowAppUpdateDialog(update: MobileAppUpdate?): Boolean {
        if (update == null) {
            return false
        }

        return mobileAppUpdateIsBlocking(
            update,
            appUpdateDismissalState,
            bypassRequiredUpdate = BuildConfig.BYPASS_REQUIRED_APP_UPDATE,
        ) || dismissedAppUpdateVersionInRuntime != update.latestVersionCode
    }

    private fun dismissAppUpdate() {
        val update = appUpdate ?: return
        if (appUpdateDownloading) {
            return
        }
        if (mobileAppUpdateIsBlocking(
                update,
                appUpdateDismissalState,
                bypassRequiredUpdate = BuildConfig.BYPASS_REQUIRED_APP_UPDATE,
            )
        ) {
            appUpdateDialogVisible = true
            return
        }

        val nextState = nextMobileAppUpdateDismissalState(update, appUpdateDismissalState)
        sessionStore.saveUpdateDismissalState(nextState)
        appUpdateDismissalState = nextState
        if (mobileAppUpdateIsBlocking(
                update,
                nextState,
                bypassRequiredUpdate = BuildConfig.BYPASS_REQUIRED_APP_UPDATE,
            )
        ) {
            appUpdateDialogVisible = true
            setStatus("Aktualizacja jest teraz wymagana do dalszej pracy.")
        } else {
            dismissedAppUpdateVersionInRuntime = update.latestVersionCode
            appUpdateDialogVisible = false
            setStatus("Przypomnimy o aktualizacji przy kolejnym uruchomieniu aplikacji.")
        }
    }

    private fun installAppUpdate() {
        val update = appUpdate ?: return
        if (appUpdateDownloading) {
            return
        }
        if (update.downloadUrl.isBlank()) {
            appUpdateError = "Brak linku pobrania. Sprawdź aktualizację ponownie."
            return
        }

        appUpdateDialogVisible = true
        appUpdateDownloading = true
        appUpdateDownloadProgress = 0
        appUpdateError = ""
        setStatus("Pobieram aktualizację aplikacji...")

        executor.execute {
            runCatching {
                downloadMobileAppUpdateApk(update) { progress ->
                    runOnUiThread {
                        appUpdateDownloadProgress = progress.coerceIn(0, 99)
                    }
                }
            }.onSuccess { apkFile ->
                runOnUiThread {
                    appUpdateDownloading = false
                    appUpdateDownloadProgress = 100
                    openMobileUpdateInstaller(apkFile, update)
                }
            }.onFailure { error ->
                runOnUiThread {
                    appUpdateDownloading = false
                    appUpdateError = "Nie udało się pobrać aktualizacji."
                    setStatus(appUpdateError)
                }
            }
        }
    }

    private fun downloadMobileAppUpdateApk(update: MobileAppUpdate, onProgress: (Int) -> Unit): File {
        val updatesDir = File(cacheDir, "mobile-updates").apply {
            mkdirs()
        }
        updatesDir.listFiles()?.forEach { file ->
            if (file.isFile) {
                file.delete()
            }
        }
        val apkFile = File(updatesDir, "dlaflow-mobile-assistant-${update.latestVersionCode}.apk")
        val digest = MessageDigest.getInstance("SHA-256")
        val connection = URL(update.downloadUrl).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 45_000
        connection.setRequestProperty("Accept", "application/vnd.android.package-archive")

        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                throw IllegalStateException("Nie udało się pobrać aktualizacji.")
            }

            val expectedBytes = update.sizeBytes.takeIf { it > 0 }?.toLong()
                ?: connection.contentLengthLong.takeIf { it > 0 }
                ?: 0L
            var downloadedBytes = 0L
            connection.inputStream.use { input ->
                FileOutputStream(apkFile).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) {
                            break
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        downloadedBytes += read.toLong()
                        if (expectedBytes > 0L) {
                            onProgress(((downloadedBytes * 100L) / expectedBytes).toInt())
                        }
                    }
                }
            }

            val actualSha256 = digest.digest().joinToString("") { byte -> "%02x".format(byte) }
            if (!actualSha256.equals(update.sha256, ignoreCase = true)) {
                apkFile.delete()
                throw IllegalStateException("Pobrany plik nie przeszedł kontroli bezpieczeństwa.")
            }

            return apkFile
        } finally {
            connection.disconnect()
        }
    }

    private fun canInstallMobileUpdates(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || packageManager.canRequestPackageInstalls()
    }

    private fun currentAppVersionCode(): Int {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0)
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode
        }
    }

    private fun currentAppVersionName(): String {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0)
        }

        return packageInfo.versionName ?: ""
    }

    private fun openMobileUpdateInstaller(apkFile: File, update: MobileAppUpdate) {
        if (!apkFile.isFile) {
            appUpdateError = "Pobrany plik aktualizacji jest niedostępny."
            return
        }

        val apkIdentityError = verifyMobileUpdateApkIdentity(apkFile, update)
        if (apkIdentityError != null) {
            appUpdateError = apkIdentityError
            apkFile.delete()
            setStatus(apkIdentityError)
            return
        }

        if (!canInstallMobileUpdates()) {
            pendingInstallApkFile = apkFile
            pendingInstallUpdate = update
            setStatus("Włącz zgodę na instalację aplikacji DlaFlow, a potem wróć do aplikacji.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            }
            return
        }

        pendingInstallApkFile = null
        pendingInstallUpdate = null
        val apkUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(apkUri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)

        try {
            startActivity(installIntent)
            setStatus("Otworzyłem instalator aktualizacji.")
        } catch (_: ActivityNotFoundException) {
            appUpdateError = "Nie udało się otworzyć instalatora Androida."
            setStatus(appUpdateError)
        }
    }

    private fun verifyMobileUpdateApkIdentity(apkFile: File, update: MobileAppUpdate): String? {
        val archiveInfo = archivePackageInfo(apkFile)
            ?: return "Pobrana aplikacja nie wygląda jak poprawna paczka DlaFlow."

        if (archiveInfo.packageName != packageName) {
            return "Pobrana aplikacja ma niezgodny identyfikator pakietu."
        }

        if (packageVersionCode(archiveInfo) < update.latestVersionCode) {
            return "Pobrana aplikacja ma starszą wersję niż opublikowana aktualizacja."
        }

        val currentFingerprints = signingFingerprints(currentPackageInfoWithSignatures())
        val archiveFingerprints = signingFingerprints(archiveInfo)
        if (currentFingerprints.isNotEmpty() && archiveFingerprints.isNotEmpty() && currentFingerprints.intersect(archiveFingerprints).isEmpty()) {
            return "Pobrana aplikacja ma inny podpis bezpieczeństwa niż obecna instalacja."
        }

        return null
    }

    private fun archivePackageInfo(apkFile: File): PackageInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
        }
    }

    private fun currentPackageInfoWithSignatures(): PackageInfo {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        }
    }

    private fun packageVersionCode(packageInfo: PackageInfo): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode
        }
    }

    private fun signingFingerprints(packageInfo: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            packageInfo.signatures
        } ?: return emptySet()

        return signatures
            .map { signature ->
                MessageDigest.getInstance("SHA-256")
                    .digest(signature.toByteArray())
                    .joinToString("") { byte -> "%02x".format(byte) }
            }
            .toSet()
    }

    private fun startPhotoTaskDispatchPolling() {
        dispatchHandler.removeCallbacks(dispatchRunnable)
        dispatchHandler.post(dispatchRunnable)
    }

    private fun stopPhotoTaskDispatchPolling() {
        dispatchHandler.removeCallbacks(dispatchRunnable)
    }

    private fun checkPhotoTaskDispatch() {
        session?.token?.let(photoTasksCoordinator::pollDispatch)
    }

    private fun openPhotoTaskIfAllowed(task: MobilePhotoTask) {
        if (!hasWindowFocus() && !canDrawOverOtherApps()) {
            setStatus("Zadanie czeka w powiadomieniu telefonu.")
            return
        }

        val intent = createPhotoTaskIntent(task.id)
        startActivity(intent)
        setStatus("Otwieram zadanie z panelu.")
    }

    private fun showPhotoTaskNotification(task: MobilePhotoTask) {
        if (sessionStore.readLastBackgroundPhotoTaskId() == task.id) {
            return
        }

        sessionStore.saveLastBackgroundPhotoTaskId(task.id)
        if (shouldShowNativePhotoTaskNotification(notificationPreferences)) {
            DlaFlowNotifications.showPhotoTaskNotification(this, task)
        }
    }

    private fun createPhotoTaskIntent(taskId: String): Intent {
        return DlaFlowDeepLinks.photoTaskIntent(this, taskId)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(DlaFlowDeepLinks.extraOpenDashboard, false) == true) {
            mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
            selectedTab = MobileAssistantTab.DASHBOARD
            statusMessage = "Otwieram pulpit z powiadomienia."
        }
        if (intent?.getBooleanExtra(DlaFlowDeepLinks.extraOpenOrders, false) == true) {
            mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
            selectedTab = MobileAssistantTab.ORDERS
            statusMessage = "Otwieram zamówienia z powiadomienia."
            pendingOrderNumber = intent.getStringExtra(DlaFlowDeepLinks.extraOpenOrderNumber)
                ?.trim()?.take(200)?.takeIf { it.isNotBlank() }
            pendingOrdersFilter = when (intent.getStringExtra(DlaFlowDeepLinks.extraOrdersFilter)?.trim()?.uppercase(Locale.ROOT)) {
                "OVERDUE" -> OrdersFilter.OVERDUE
                else -> null
            }
            intent.removeExtra(DlaFlowDeepLinks.extraOpenOrderNumber)
            intent.removeExtra(DlaFlowDeepLinks.extraOrdersFilter)
        }
        if (intent?.getBooleanExtra(DlaFlowDeepLinks.extraOpenProducts, false) == true) {
            mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
            selectedTab = MobileAssistantTab.PRODUCTS
            statusMessage = "Otwieram produkty z powiadomienia."
        }
        if (intent?.getBooleanExtra(DlaFlowDeepLinks.extraOpenSettings, false) == true) {
            mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
            selectedTab = MobileAssistantTab.MORE
            settingsCoordinator.onAction(SettingsAction.Select(SettingsKind.TEAM), settingsContent())
            statusMessage = "Otwieram ustawienia z powiadomienia."
        }
        if (intent?.getBooleanExtra(DlaFlowDeepLinks.extraOpenMessages, false) == true) {
            mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
            selectedTab = MobileAssistantTab.MESSAGES
            statusMessage = "Otwieram wiadomości z powiadomienia."
            pendingMessageThreadId = intent.getStringExtra(DlaFlowDeepLinks.extraMessageThreadId)
                ?.trim()
                ?.take(200)
                ?.takeIf { it.isNotBlank() }
            intent.removeExtra(DlaFlowDeepLinks.extraMessageThreadId)
        }
        if (intent?.getBooleanExtra(DlaFlowDeepLinks.extraOpenAppUpdate, false) == true) {
            mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
            selectedTab = MobileAssistantTab.MORE
            settingsStateHolder.select(SettingsKind.APP)
            statusMessage = "Sprawdzam dostępną aktualizację."
        }
        val taskId = intent?.getStringExtra(DlaFlowDeepLinks.extraFocusPhotoTaskId).orEmpty()
        if (taskId.isNotBlank()) {
            photoTasksStateHolder.consumeExternalFocus(taskId)
            focusedPhotoTaskId = taskId
            statusMessage = "Otwieram zadanie zdjęciowe z panelu."
        }
        if (taskId.isNotBlank() || intent?.getBooleanExtra(DlaFlowDeepLinks.extraOpenPhotoTasks, false) == true) {
            selectedTab = MobileAssistantTab.PRODUCTS
            mobileOverlayScreen = MobileAssistantOverlayScreen.PHOTO_TASKS
        }
        val smokePackageCode = if (BuildConfig.DEBUG) {
            intent?.getStringExtra(DlaFlowDeepLinks.extraSmokePackageCode).orEmpty()
        } else {
            ""
        }
        if (smokePackageCode.isNotBlank()) {
            intent?.removeExtra(DlaFlowDeepLinks.extraSmokePackageCode)
            selectedTab = MobileAssistantTab.ORDERS
            scannerCoordinator.acceptLaunch(
                rawCode = smokePackageCode,
                activeToken = session?.token,
                hasSavedSession = sessionStore.readToken().isNotBlank(),
            )
        }
        val smokeApiUrl = intent?.getStringExtra(extraSmokeApiUrl).orEmpty()
        val smokePairingCode = intent?.getStringExtra(extraSmokePairingCode).orEmpty()
        val smokePairingDeviceName = intent?.getStringExtra(extraSmokePairingDeviceName)
        if (smokeApiUrl.isNotBlank() && smokePairingCode.isNotBlank()) {
            pendingSmokeApiUrl = smokeApiUrl
            pendingSmokePairingCode = smokePairingCode
            pendingSmokePairingDeviceName = smokePairingDeviceName
        }
    }

    private fun openPendingMessageThreadIfReady() {
        val threadId = pendingMessageThreadId ?: return
        val currentSession = session ?: return
        pendingMessageThreadId = null
        selectedTab = MobileAssistantTab.MESSAGES
        messagesCoordinator.openThread(currentSession.token, threadId)
    }

    private fun openPendingOrderIfReady() {
        val currentSession = session ?: return
        val orderNumber = pendingOrderNumber
        val filter = pendingOrdersFilter
        if (orderNumber == null && filter == null) return
        pendingOrderNumber = null
        pendingOrdersFilter = null
        selectedTab = MobileAssistantTab.ORDERS
        if (orderNumber != null) {
            ordersCoordinator.loadDetail(currentSession.token, orderNumber, showFeedback = false)
        } else {
            ordersCoordinator.resetList(
                token = currentSession.token,
                query = ordersStateHolder.state.query.copy(filter = requireNotNull(filter)),
                showFeedback = false,
            )
        }
    }

    private fun consumeSmokePairingIntent(): Boolean {
        val seed = pairingSmokeSeed(
            apiUrl = pendingSmokeApiUrl,
            pairingCode = pendingSmokePairingCode,
            deviceName = pendingSmokePairingDeviceName,
        ) ?: return false

        pendingSmokeApiUrl = null
        pendingSmokePairingCode = null
        pendingSmokePairingDeviceName = null
        apiUrlValue = seed.baseUrl
        pairingStateHolder.updateCode(seed.pairingCode)
        pairingStateHolder.continueToName()
        if (seed.shouldAutoSubmit) {
            pairingStateHolder.updateDeviceName(seed.deviceName.orEmpty())
            submitPairing()
        } else {
            completeSessionTransition()
        }
        return true
    }

    private fun orderedPhotoTasks(): List<MobilePhotoTask> {
        val focus = focusedPhotoTaskId

        return if (focus.isNullOrBlank()) {
            photoTasks
        } else {
            photoTasks.sortedBy { if (it.id == focus) 0 else 1 }
        }
    }

    private fun scrollFocusedPhotoTaskIntoView() {
        val view = focusedPhotoTaskView ?: return
        scrollView.post {
            val taskTop = topRelativeToRoot(view)
            val targetY = (taskTop - ((scrollView.height - view.height) / 2)).coerceAtLeast(0)
            scrollView.scrollTo(0, targetY)
        }
    }

    private fun topRelativeToRoot(view: View): Int {
        var top = 0
        var current: View? = view

        while (current != null && current != root) {
            top += current.top
            current = current.parent as? View
        }

        return top
    }

    private fun requestCamera(taskId: String) {
        if (!beginPendingPhoto(taskId, PhotoCaptureKind.CAMERA)) return
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            openCamera(taskId)
        } else {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), cameraPermissionRequestCode)
        }
    }

    private fun openCamera(taskId: String) {
        val photoFile = runCatching { createCameraPhotoFile() }.getOrNull()
        if (photoFile == null) {
            clearPendingCameraPhoto()
            photoTasksCoordinator.mediaSelectionCancelled()
            setStatus("Nie udało się przygotować pliku zdjęcia.")
            return
        }

        val photoUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", photoFile)
        pendingCameraPhotoFile = photoFile
        pendingCameraPhotoUri = photoUri

        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, photoUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        if (intent.resolveActivity(packageManager) == null) {
            clearPendingCameraPhoto()
            photoTasksCoordinator.mediaSelectionCancelled()
            setStatus("Nie znaleziono aplikacji aparatu.")
            return
        }
        startActivityForResult(intent, pendingPhotoResultRequestCode ?: return)
    }

    private fun openGallery(taskId: String) {
        if (!beginPendingPhoto(taskId, PhotoCaptureKind.GALLERY)) return
        val intent = createGalleryIntent()
        startActivityForResult(intent, pendingPhotoResultRequestCode ?: return)
    }

    private fun uploadCameraResult(taskId: String) {
        val uri = pendingCameraPhotoUri
        val file = pendingCameraPhotoFile
        val input = when {
            uri != null -> contentResolver.openInputStream(uri)
            file != null && file.exists() -> file.inputStream()
            else -> null
        }
        if (input == null) {
            clearPendingCameraPhoto()
            photoTasksCoordinator.mediaSelectionCancelled()
            setStatus("Aparat nie zapisał pełnego zdjęcia.")
            return
        }
        uploadPhoto(taskId, input, file?.name ?: "zdjecie-z-telefonu.jpg", "image/jpeg")
    }

    private fun uploadGalleryResult(taskId: String, selectedUris: List<Uri>) {
        val task = photoTasksStateHolder.state.orderedTasks().firstOrNull { it.id == taskId }
        val remainingSlots = task?.let { (it.maxPhotos - it.mediaCount).coerceAtLeast(0) } ?: 0
        val uris = limitGalleryUris(selectedUris, remainingSlots)
        if (uris.isEmpty()) {
            clearPendingCameraPhoto()
            photoTasksCoordinator.mediaSelectionCancelled()
            setStatus(
                when {
                    selectedUris.isEmpty() -> "Nie wybrano zdjęcia."
                    task == null -> "Odśwież zadania przed wybraniem zdjęć."
                    else -> "Zadanie ma już komplet zdjęć."
                },
            )
            return
        }

        pendingGalleryTaskId = taskId
        if (uris.size < selectedUris.size) {
            setStatus("Dodaję ${uris.size} z ${selectedUris.size} wybranych zdjęć (limit zadania).")
        }
        clearPendingCameraPhoto()
        val sessionToken = session?.token
        if (sessionToken.isNullOrBlank()) {
            abortGalleryBatch("Sesja telefonu wygasła. Wybierz zdjęcia ponownie.")
            return
        }

        lateinit var batch: PhotoGalleryBatchUploadCoordinator<Uri, ProductPhotoTask>
        val gateway = MobileApiPhotoTasksGateway { mobileApiClientForSession(sessionStore) }
        batch = PhotoGalleryBatchUploadCoordinator(
            items = uris,
            executor = photoGalleryUploadExecutor,
            postToMain = { action -> runOnUiThread(action) },
            upload = { uri -> uploadGalleryPhoto(gateway, sessionToken, taskId, uri) },
            isRetryable = ::isRetryableGalleryPhotoUpload,
            onAccepted = { _, _, progress ->
                if (pendingGalleryBatch === batch) {
                    setStatus("Wysłano ${progress.finished} z ${progress.total} zdjęć. Panel przetwarza je w tle.")
                }
            },
            onFailed = { _, attempts, error, progress ->
                if (pendingGalleryBatch === batch) {
                    val detail = when (error) {
                        GalleryPhotoTooLarge -> "Zdjęcie przekracza limit 50 MB."
                        GalleryPhotoUploadRejected -> "Nie udało się odczytać zdjęcia."
                        else -> "Nie udało się wysłać zdjęcia po $attempts próbach."
                    }
                    setStatus("$detail Wysłano ${progress.finished} z ${progress.total} zdjęć.")
                }
            },
            onComplete = { progress -> finishGalleryBatch(batch, progress) },
        )
        pendingGalleryBatch = batch
        setStatus("Wysyłam ${uris.size} zdjęć do panelu. Obróbka odbędzie się w tle.")
        batch.start()
    }

    private fun uploadGalleryPhoto(
        gateway: MobileApiPhotoTasksGateway,
        token: String,
        taskId: String,
        uri: Uri,
    ): ProductPhotoTask {
        val sourceId = java.util.UUID.randomUUID().toString()
        val destination = File(cacheDir, "mobile-photo-uploads/$sourceId.bin")
        val mimeType = runCatching { contentResolver.getType(uri) }.getOrNull() ?: "image/jpeg"
        val input = try {
            contentResolver.openInputStream(uri)
        } catch (_: SecurityException) {
            throw GalleryPhotoUploadRejected
        } ?: throw GalleryPhotoUploadRejected
        val extension = mimeType.substringAfterLast('/').substringBefore('+').takeIf { it.matches(Regex("[A-Za-z0-9]{1,8}")) } ?: "jpg"
        val prepared = input.use { stream ->
            prepareMobilePhotoUpload(
                input = stream,
                destination = destination,
                sourceId = sourceId,
                fileName = "zdjecie.$extension",
                mimeType = mimeType,
            )
        }
        val source = when (prepared) {
            is MobilePhotoUploadPreparationResult.Ready -> prepared.source
            MobilePhotoUploadPreparationResult.TooLarge -> throw GalleryPhotoTooLarge
            MobilePhotoUploadPreparationResult.Empty -> throw GalleryPhotoUploadRejected
            MobilePhotoUploadPreparationResult.Unavailable -> throw java.io.IOException("Photo source is temporarily unavailable.")
        }
        return try {
            gateway.upload(token, taskId, source)
        } finally {
            source.dispose()
        }
    }

    private fun isRetryableGalleryPhotoUpload(error: Throwable): Boolean = when (error) {
        is MobileApiException -> error.statusCode == 408 || error.statusCode == 429 || error.statusCode >= 500
        is java.io.IOException -> true
        else -> false
    }

    private fun uploadPhoto(taskId: String, input: java.io.InputStream, fileName: String, mimeType: String) {
        val capture = photoCaptureStateHolder.pending
        val currentSession = session ?: run {
            input.close()
            clearPendingCameraPhoto()
            photoTasksCoordinator.mediaSelectionCancelled()
            setStatus("Sesja telefonu wygasła. Wybierz zdjęcie ponownie.")
            return
        }
        if (capture == null || capture.taskId != taskId || capture.sessionKey != currentSession.token) {
            input.close()
            clearPendingCameraPhoto()
            photoTasksCoordinator.mediaSelectionCancelled()
            setStatus("Sesja telefonu zmieniła się. Wybierz zdjęcie ponownie.")
            return
        }
        if (!photoCaptureStateHolder.advance(capture, pl.dlaflow.mobile.feature.products.PhotoCapturePhase.PREPARING)) {
            input.close()
            return
        }
        val preparingCapture = capture.copy(phase = pl.dlaflow.mobile.feature.products.PhotoCapturePhase.PREPARING)
        setStatus("Przygotowuję pełne zdjęcie...")
        executor.execute {
            val destination = File(cacheDir, "mobile-photo-uploads/${capture.sourceId}.bin")
            val prepared = input.use { stream ->
                prepareMobilePhotoUpload(stream, destination, capture.sourceId, fileName, mimeType)
            }
            runOnUiThread {
                val source = (prepared as? MobilePhotoUploadPreparationResult.Ready)?.source
                if (!photoCaptureStateHolder.matches(preparingCapture) || !isCurrentSessionToken(currentSession.token)) {
                    source?.let(photoTasksCoordinator::discardUploadSource)
                    return@runOnUiThread
                }
                clearPendingCameraPhoto()
                when {
                    source == null -> setStatus("Zdjęcie jest puste, za duże albo niedostępne.")
                    photoTasksCoordinator.submitUpload(
                        token = currentSession.token,
                        taskId = taskId,
                        source = source,
                        waitForProcessing = true,
                    ) -> {
                        setStatus("Wysyłam pełne zdjęcie...")
                    }
                    else -> setStatus("Nie udało się przygotować zdjęcia do wysłania.")
                }
            }
        }
    }

    private fun finishGalleryBatch(
        batch: PhotoGalleryBatchUploadCoordinator<Uri, ProductPhotoTask>,
        progress: pl.dlaflow.mobile.feature.products.PhotoGalleryBatchUploadProgress,
    ) {
        if (pendingGalleryBatch !== batch) return
        pendingGalleryBatch = null
        pendingGalleryTaskId = null
        photoTasksCoordinator.mediaSelectionCancelled()
        session?.token?.let { token ->
            photoTasksCoordinator.refresh(token, allowUnauthorizedRetry = true)
            dashboardCoordinator.refresh(token, showFeedback = false)
        }
        setStatus(
            if (progress.failed == 0) {
                "Przyjęto ${progress.accepted} z ${progress.total} zdjęć. Panel przetwarza je w tle."
            } else {
                "Przyjęto ${progress.accepted} z ${progress.total} zdjęć. Nie udało się wysłać ${progress.failed}; spróbuj ponownie."
            },
        )
    }

    private fun abortGalleryBatch(message: String) {
        pendingGalleryBatch?.cancel()
        pendingGalleryBatch = null
        pendingGalleryTaskId = null
        clearPendingCameraPhoto()
        photoTasksCoordinator.mediaSelectionCancelled()
        setStatus(message)
    }

    private fun clearGalleryUploadQueue() {
        pendingGalleryBatch?.cancel()
        pendingGalleryBatch = null
        pendingGalleryTaskId = null
    }

    private object GalleryPhotoUploadRejected : RuntimeException()
    private object GalleryPhotoTooLarge : RuntimeException()

    private fun createCameraPhotoFile(): File {
        val directory = File(cacheDir, "mobile-photo-captures").apply {
            mkdirs()
        }
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

        return File.createTempFile("dlaflow_${timestamp}_", ".jpg", directory)
    }

    private fun clearPendingCameraPhoto() {
        pendingCameraPhotoUri = null
        pendingCameraPhotoFile?.delete()
        pendingCameraPhotoFile = null
        pendingPhotoTaskId = null
        pendingPhotoResultRequestCode = null
        pendingPhotoResultSourceId = null
        photoCaptureStateHolder.reset()
    }

    private fun beginPendingPhoto(taskId: String, kind: PhotoCaptureKind): Boolean {
        val sessionToken = session?.token ?: return false
        val capture = photoCaptureStateHolder.begin(sessionToken, taskId, kind, java.util.UUID.randomUUID().toString()) ?: return false
        pendingPhotoTaskId = taskId
        pendingPhotoResultRequestCode = allocatePhotoResultRequestCode()
        pendingPhotoResultSourceId = capture.sourceId
        return true
    }

    private fun allocatePhotoResultRequestCode(): Int {
        val requestCode = nextPhotoResultRequestCode
        nextPhotoResultRequestCode = if (requestCode >= photoResultRequestCodeMax) photoResultRequestCodeMin else requestCode + 1
        return requestCode
    }

    private fun requestCallerIdRole() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            setStatus("Włącz Caller ID w ustawieniach domyślnych aplikacji telefonu.")
            return
        }

        val missingPermissions = missingCallerIdRuntimePermissions()
        if (missingPermissions.isNotEmpty()) {
            requestPermissions(missingPermissions, phoneStatePermissionRequestCode)
            return
        }

        val roleManager = getSystemService(RoleManager::class.java)
        if (!roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            setStatus("Ten telefon nie udostępnia roli Caller ID.")
            return
        }

        if (roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
            setStatus("Caller ID jest już włączony.")
            render()
            return
        }

        startActivityForResult(roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), callerIdRoleRequestCode)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), notificationPermissionRequestCode)
        }
    }

    private fun areNotificationsAllowed(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(this).areNotificationsEnabled()
        }
    }

    private fun openNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        }

        openResolvedSystemSettings(
            intent,
            getString(R.string.settings_host_notification_settings_open_failed),
            allowApplicationFallback = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
        )
    }

    private fun requestOverlayPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return
        }

        openResolvedSystemSettings(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
            getString(R.string.settings_host_overlay_settings_open_failed),
        )
    }

    private fun openAppSystemSettings() {
        openResolvedSystemSettings(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")),
            getString(R.string.settings_host_app_settings_open_failed),
            allowApplicationFallback = false,
        )
    }

    private fun ensureProductsLoaded() {
        val currentSession = session ?: return
        val state = productsStateHolder.state
        if (state.activeListRequestId == null && state.listState == pl.dlaflow.mobile.core.state.DlaFlowUiState.Loading) {
            productsCoordinator.resetList(currentSession.token, state.query, showFeedback = true)
        }
    }

    private fun handleProductsAction(action: ProductsAction) {
        session?.token?.let { productsCoordinator.handleAction(it, action, showFeedback = true) }
        syncProductsUiState()
    }

    private fun handleProductsFeedback(feedback: ProductsFeedback) {
        syncProductsUiState()
        setStatus(feedback.toAssistantStatusMessage())
        render()
    }

    private fun handleProductsUnauthorized(
        error: Throwable,
        @Suppress("UNUSED_PARAMETER") operation: ProductsOperation,
        allowRetry: Boolean,
        retryConfirmedRequest: () -> Unit,
        finishUnconfirmedRequest: () -> Unit,
    ) {
        confirmRevokedSession(
            error = error,
            fallbackMessage = "Nie udało się wykonać operacji na produktach.",
            showNonAuthStatus = false,
            onSessionValid = { if (allowRetry) retryConfirmedRequest() },
            onSessionUnconfirmed = finishUnconfirmedRequest,
        )
    }

    private fun handlePhotoTasksAction(action: PhotoTasksAction) {
        photoTasksCoordinator.handleAction(session?.token, action)
    }

    private fun handlePhotoTasksEffect(effect: PhotoTasksEffect) {
        when (effect) {
            is PhotoTasksEffect.LaunchCamera -> requestCamera(effect.taskId)
            is PhotoTasksEffect.LaunchGallery -> openGallery(effect.taskId)
            is PhotoTasksEffect.PresentDispatch -> presentPhotoTaskDispatch(effect.task)
            PhotoTasksEffect.UploadSucceeded -> {
                session?.token?.let { token -> dashboardCoordinator.refresh(token, showFeedback = false) }
                setStatus("Zdjęcie przyjęte. Panel przetwarza zdjęcie.")
            }
            PhotoTasksEffect.CompletionSucceeded -> {
                session?.token?.let { token -> dashboardCoordinator.refresh(token, showFeedback = false) }
                setStatus("Zadanie zakończone.")
            }
            PhotoTasksEffect.OperationFailed -> {
                setStatus("Nie udało się wykonać operacji na zadaniu zdjęciowym.")
            }
            is PhotoTasksEffect.UploadFailed -> {
                setStatus(if (effect.retryable) "Nie udało się wysłać zdjęcia. Możesz spróbować ponownie." else "Nie udało się wysłać zdjęcia.")
            }
        }
        render()
    }

    private fun handlePhotoTasksUnauthorized(
        error: Throwable,
        allowRetry: Boolean,
        retryConfirmedRequest: () -> Unit,
        finishUnconfirmedRequest: () -> Unit,
    ) {
        confirmRevokedSession(
            error = error,
            fallbackMessage = "Nie udało się wykonać operacji na zadaniu zdjęciowym.",
            showNonAuthStatus = false,
            onSessionValid = { if (allowRetry) retryConfirmedRequest() },
            onSessionUnconfirmed = finishUnconfirmedRequest,
        )
    }

    private fun syncProductsUiState() {
        val featureState = productsStateHolder.state
        val content = featureState.listState.let { state ->
            when (state) {
                is pl.dlaflow.mobile.core.state.DlaFlowUiState.Content -> state.data
                is pl.dlaflow.mobile.core.state.DlaFlowUiState.Offline -> state.lastContent
                else -> null
            }
        }
        mobileProducts = content?.items.orEmpty().map { item ->
            MobileProduct(
                id = item.id,
                name = item.name,
                sku = item.sku,
                ean = item.ean,
                image = item.thumbnailUrl,
                thumbnailUrl = item.thumbnailUrl,
                grossPrice = item.grossPrice,
                stock = item.stock,
                status = item.status.label,
                currency = item.currency,
                variantCount = item.variantCount,
                lowStock = item.lowStock,
                editableFields = MobileProductEditableFields(item.editableFields.grossPrice, item.editableFields.stock),
            )
        }
        mobileProductsNextCursor = content?.nextCursor
        mobileProductsTotal = content?.total ?: 0
        mobileProductsLoadingMore = featureState.isLoadingMore
        mobileProductsLoading = featureState.isRefreshing ||
            (featureState.activeListRequestId != null && content == null)
        mobileProductsSearch = featureState.query.search
        mobileProductsSort = featureState.query.sort
        mobileProductsFilter = when (featureState.query.filter) {
            pl.dlaflow.mobile.feature.products.ProductsFilter.ALL -> MobileProductFilter.ALL
            pl.dlaflow.mobile.feature.products.ProductsFilter.LOW_STOCK -> MobileProductFilter.LOW_STOCK
            pl.dlaflow.mobile.feature.products.ProductsFilter.NO_IMAGE -> MobileProductFilter.NO_IMAGE
            pl.dlaflow.mobile.feature.products.ProductsFilter.HAS_VARIANTS -> MobileProductFilter.HAS_VARIANTS
        }
        mobileProductsReadOnly = content?.canEdit == false
        mobileProductsNoAccess = featureState.listState is pl.dlaflow.mobile.core.state.DlaFlowUiState.NoAccess
        mobileProductVariants = featureState.variants.mapValues { (_, value) ->
            when (value) {
                is pl.dlaflow.mobile.core.state.DlaFlowUiState.Content -> value.data.map { variant ->
                    MobileProductVariant(
                        id = variant.id,
                        productId = variant.productId,
                        name = variant.name,
                        sku = variant.sku,
                        ean = variant.ean,
                        image = variant.thumbnailUrl,
                        thumbnailUrl = variant.thumbnailUrl,
                        price = variant.price,
                        stock = variant.stock,
                        status = variant.status.label,
                        editableFields = MobileProductVariantEditableFields(variant.editableFields.price, variant.editableFields.stock),
                    )
                }
                else -> emptyList()
            }
        }
        mobileProductVariantsLoading = featureState.variants.filterValues { it is pl.dlaflow.mobile.core.state.DlaFlowUiState.Loading }.keys
    }

    private fun syncPhotoTasksUiState() {
        val featureTasks = photoTasksStateHolder.state.orderedTasks()
        photoTasks = featureTasks.map { task ->
            MobilePhotoTask(
                id = task.id,
                productName = task.productName,
                productSku = task.productSku,
                status = task.status.name.lowercase(Locale.ROOT),
                mediaCount = task.mediaCount,
                maxPhotos = task.maxPhotos,
                expiresAt = task.expiresAt,
                media = task.media.map { media ->
                    MobilePhotoTaskMedia(
                        id = media.id,
                        filename = media.filename,
                        status = media.status.name,
                        progress = media.progress,
                        previewUrl = media.previewUrl,
                        url = media.url,
                        errorCode = media.errorCode,
                    )
                },
            )
        }
        focusedPhotoTaskId = photoTasksStateHolder.state.focusedTaskId
    }

    private fun presentPhotoTaskDispatch(task: ProductPhotoTask) {
        syncPhotoTasksUiState()
        val mobileTask = MobilePhotoTask(
            id = task.id,
            productName = task.productName,
            productSku = task.productSku,
            status = task.status.name.lowercase(Locale.ROOT),
            mediaCount = task.mediaCount,
            maxPhotos = task.maxPhotos,
            expiresAt = task.expiresAt,
            media = task.media.map { media ->
                MobilePhotoTaskMedia(
                    id = media.id,
                    filename = media.filename,
                    status = media.status.name,
                    progress = media.progress,
                    previewUrl = media.previewUrl,
                    url = media.url,
                    errorCode = media.errorCode,
                )
            },
        )
        showPhotoTaskNotification(mobileTask)
        openPhotoTaskIfAllowed(mobileTask)
        session?.token?.let { token -> dashboardCoordinator.refresh(token, showFeedback = false) }
        render()
    }

    private fun openResolvedSystemSettings(
        intent: Intent,
        failureMessage: String,
        allowApplicationFallback: Boolean = true,
    ): Boolean {
        val candidates = buildList {
            add(intent)
            if (allowApplicationFallback) add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
        val result = launchFirstResolvedSettingsTarget(
            candidates = candidates,
            canResolve = { it.resolveActivity(packageManager) != null },
            launch = ::startActivity,
        )
        if (result.candidateIndex == 1) setStatus(getString(R.string.settings_host_system_settings_fallback_opened))
        if (!result.launched) setStatus(failureMessage)
        return result.launched
    }

    private fun canDrawOverOtherApps(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
    }

    private fun autoOpenStatusText(): String {
        return if (canDrawOverOtherApps()) {
            "Telefon może pokazać nowe zadanie od razu. Gdy Android zablokuje ekran, użyj powiadomienia."
        } else {
            "Bez dodatkowej zgody Android pokaże powiadomienie z zadaniem."
        }
    }

    private fun testCallerIdLookup(requestedPhone: String? = null) {
        val currentSession = session ?: return
        val phone = (requestedPhone ?: callerIdTestPhoneValue).trim()
        if (phone.isBlank()) {
            setStatus("Wpisz numer do testu Caller ID.")
            return
        }

        val request = SettingsCallerIdLookupRequest(++nextCallerIdLookupRequestId, settingsSessionEpoch, phone)
        activeCallerIdLookupRequest = request
        callerIdPreview = null
        setStatus("Sprawdzam numer...")
        executor.execute {
            runCatching {
                mobileApiClientForSession(sessionStore).lookupCallerId(currentSession.token, phone)
            }.onSuccess { lookup ->
                runOnUiThread {
                    if (activeCallerIdLookupRequest != request || !isCurrentSessionToken(currentSession.token)) {
                        return@runOnUiThread
                    }
                    activeCallerIdLookupRequest = null
                    callerIdPreview = lookup
                    render()
                    setStatus(if (lookup.primaryOrder == null) "Brak zamówienia dla numeru." else "Znaleziono zamówienie.")
                }
            }.onFailure { error ->
                runOnUiThread {
                    if (activeCallerIdLookupRequest != request || !isCurrentSessionToken(currentSession.token)) {
                        return@runOnUiThread
                    }
                    activeCallerIdLookupRequest = null
                    handleMobileApiFailure(error, "Nie udało się sprawdzić numeru.")
                }
            }
        }
    }

    private fun handleMobileApiFailure(
        error: Throwable,
        fallbackMessage: String,
        showNonAuthStatus: Boolean = true,
        confirmUnauthorized: Boolean = true,
    ): Boolean {
        if (isMobileSessionRevoked(error)) {
            if (confirmUnauthorized) {
                confirmRevokedSession(error, fallbackMessage, showNonAuthStatus)
            } else {
                clearRevokedSession()
            }
            return true
        }

        if (showNonAuthStatus) {
            setStatus(mobileApiBusinessMessage(error, fallbackMessage))
        }

        return false
    }

    private fun confirmRevokedSession(
        error: Throwable,
        fallbackMessage: String,
        showNonAuthStatus: Boolean,
        onSessionValid: () -> Unit = {},
        onSessionUnconfirmed: () -> Unit = {},
        onSessionUnconfirmedWithError: (Throwable) -> Unit = {},
    ) {
        val currentSession = session
        if (currentSession == null) {
            clearRevokedSession()
            return
        }

        if (showNonAuthStatus) {
            setStatus("Sprawdzam połączenie telefonu...")
        }

        executor.execute {
            var sessionConfirmedValid = false
            var sessionUnconfirmed = false
            var sessionUnconfirmedError: Throwable? = null
            val shouldClearSession = shouldClearMobileSessionAfterUnauthorized(
                error = error,
                verifyCurrentSession = {
                    mobileApiClientForSession(sessionStore).verifySession(currentSession.token)
                },
                onSessionValid = { sessionConfirmedValid = true },
                onSessionUnconfirmed = { sessionUnconfirmed = true },
                onSessionUnconfirmedWithError = { sessionUnconfirmedError = it },
            )

            runOnUiThread {
                if (!isCurrentSessionToken(currentSession.token)) {
                    return@runOnUiThread
                }

                if (shouldClearSession) {
                    clearRevokedSession()
                } else {
                    if (showNonAuthStatus) {
                        setStatus(mobileApiBusinessMessage(error, fallbackMessage))
                    }
                    if (sessionConfirmedValid) {
                        onSessionValid()
                    } else if (sessionUnconfirmed) {
                        onSessionUnconfirmed()
                        sessionUnconfirmedError?.let(onSessionUnconfirmedWithError)
                    }
                }
            }
        }
    }

    private fun mobileApiBusinessMessage(error: Throwable, fallbackMessage: String): String {
        if (error !is MobileApiException) {
            return fallbackMessage
        }

        return when (error.statusCode) {
            400 -> "Sprawdź dane i spróbuj ponownie."
            403 -> "Brak uprawnień do tej akcji."
            404 -> "Nie znaleziono danych dla tej akcji."
            409 -> "Ta akcja nie jest dostępna dla tego elementu."
            410 -> "Ta akcja wygasła. Odśwież dane."
            else -> fallbackMessage
        }
    }

    private fun isMobileSessionRevoked(error: Throwable): Boolean {
        return error is MobileApiException && (error.statusCode == 401 || error.code == "AUTH_REQUIRED")
    }

    private fun isCurrentSessionToken(token: String): Boolean {
        return session?.token == token
    }

    private fun isStoredSessionToken(token: String): Boolean {
        return isSameMobileSessionToken(sessionStore.readToken(), token)
    }

    private fun clearMobileProductsData(invalidateCallbacks: Boolean = false) {
        if (invalidateCallbacks) {
            mobileProductsStateVersion += 1
        }
        mobileProducts = emptyList()
        mobileProductsNextCursor = null
        mobileProductsTotal = 0
        mobileProductsLoading = false
        mobileProductsLoadingMore = false
        mobileProductVariants = emptyMap()
        mobileProductVariantsLoading = emptySet()
    }

    private fun clearMobileProductsState() {
        mobileProductsRequestVersion += 1
        clearMobileProductsData(invalidateCallbacks = true)
        mobileProductsSearch = ""
        mobileProductsFilter = MobileProductFilter.ALL
        mobileProductsSort = MobileProductSort.DEFAULT
        mobileProductsReadOnly = false
        mobileProductsNoAccess = false
    }

    private fun clearMobileNotificationsState() {
        mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
        mobileNotifications = emptyList()
        mobileNotificationsLoading = false
        mobileNotificationFilter = MobileNotificationFilter.ALL
        markNotificationsReadOnOpen = false
    }

    private fun clearAppUpdateState() {
        appUpdate = null
        appUpdateDialogVisible = false
        appUpdateChecking = false
        appUpdateDownloading = false
        appUpdateDownloadProgress = 0
        appUpdateError = ""
        pendingInstallApkFile = null
        pendingInstallUpdate = null
    }

    private fun clearRevokedSession() {
        clearDisconnectedSession("Telefon został odłączony w panelu. Sparuj go ponownie.")
    }

    private fun clearDisconnectedSession(message: String) {
        dispatchHandler.removeCallbacks(savedSessionRetryRunnable)
        savedSessionVerificationInFlight = false
        savedSessionRetryAttempt = 0
        startupHasSavedSession = false
        sessionStore.clearSession()
        MobileImageCache.clearAll(cacheDir)
        DlaFlowBackgroundSyncService.stop(this)
        stopPhotoTaskDispatchPolling()
        clearGalleryUploadQueue()
        clearPendingCameraPhoto()
        session = null
        notificationPreferences = MobileNotificationPreferences.defaults()
        dashboardCoordinator.reset()
        photoTasks = emptyList()
        callerIdPreview = null
        focusedPhotoTaskId = null
        focusedPhotoTaskView = null
        productsCoordinator.reset()
        photoTasksCoordinator.reset()
        notificationsCoordinator.reset()
        messagesCoordinator.reset()
        scannerCoordinator.reset()
        clearAppUpdateState()
        ordersCoordinator.reset()
        clearMobileProductsState()
        clearMobileNotificationsState()
        selectedTab = MobileAssistantTab.DASHBOARD
        pairingStateHolder.reset()
        sessionUiState = MobileSessionUiState.PAIRING
        render()
        setStatus(message)
        if (!contentReadyForDisplay) hideSessionTransition()
    }

    private fun renameConnectedPhone(effect: SettingsEffect.Rename) {
        val activeSession = session
        if (activeSession == null) {
            settingsCoordinator.finishRename(effect.request, success = false)
            return
        }
        val baseUrl = sessionStore.readBaseUrl()
        val api = mobileApiClientForBaseUrl(baseUrl, sessionStore)
        executor.execute {
            val result = runCatching { api.renameCurrentDevice(activeSession.token, effect.name) }
            runOnUiThread {
                if (!isCurrentSessionToken(activeSession.token)) return@runOnUiThread
                val name = result.getOrNull()
                if (!settingsCoordinator.finishRename(effect.request, success = name != null)) return@runOnUiThread
                if (name != null && sessionStore.saveDeviceNameForSession(baseUrl, activeSession, name)) {
                    session = session?.copy(deviceName = name)
                }
                result.exceptionOrNull()?.let { error ->
                    handleMobileApiFailure(error, getString(R.string.settings_device_rename_failed), showNonAuthStatus = false)
                }
            }
        }
    }

    private fun disconnectLocalPhone(request: SettingsDisconnectRequest? = null) {
        val currentSession = session

        if (currentSession == null) {
            if (request == null || settingsCoordinator.acceptsDisconnectSuccess(request)) {
                clearDisconnectedSession("Telefon odłączony. Sparuj go ponownie w panelu.")
            }
            return
        }

        setStatus("Odłączam telefon w panelu...")
        executor.execute {
            runCatching {
                mobileApiClientForSession(sessionStore).revokeCurrentDevice(currentSession.token)
            }.onSuccess {
                runOnUiThread {
                    if ((request != null && !settingsCoordinator.acceptsDisconnectSuccess(request)) || !isCurrentSessionToken(currentSession.token)) {
                        return@runOnUiThread
                    }
                    clearDisconnectedSession("Telefon odłączony. Panel nie będzie go już pokazywać.")
                }
            }.onFailure { error ->
                runOnUiThread {
                    if ((request != null && !settingsCoordinator.acceptDisconnectFailure(request)) || !isCurrentSessionToken(currentSession.token)) {
                        return@runOnUiThread
                    }
                    if (!handleMobileApiFailure(error, "Nie udało się odłączyć telefonu w panelu. Sprawdź połączenie i spróbuj ponownie.")) {
                        render()
                    }
                }
            }
        }
    }

    private fun isCallerIdRoleAvailable(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return false
        }

        return getSystemService(RoleManager::class.java).isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)
    }

    private fun isCallerIdRoleHeld(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return false
        }

        return getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }

    private fun hasPhoneStatePermission(): Boolean {
        return checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasContactsPermission(): Boolean {
        return checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasCallerIdRuntimePermissions(): Boolean {
        return hasPhoneStatePermission() && hasContactsPermission()
    }

    private fun missingCallerIdRuntimePermissions(): Array<String> {
        return buildList {
            if (!hasPhoneStatePermission()) {
                add(Manifest.permission.READ_PHONE_STATE)
            }
            if (!hasContactsPermission()) {
                add(Manifest.permission.READ_CONTACTS)
            }
        }.toTypedArray()
    }

    private fun isCallerIdOperational(): Boolean {
        return isCallerIdRoleHeld() && hasCallerIdRuntimePermissions()
    }

    private fun setStatus(value: String) {
        statusMessage = value
        if (::statusView.isInitialized) {
            statusView.text = value
        }
    }

    private fun openOrdersDestination(destination: MobileKpiDestination) {
        if (destination == MobileKpiDestination.MESSAGES) {
            mobileOverlayScreen = MobileAssistantOverlayScreen.NONE
            selectedTab = MobileAssistantTab.MESSAGES
            render()
            return
        }

        selectedTab = MobileAssistantTab.ORDERS
        destination.toOrdersFilterOrNull()?.let { filter ->
            handleOrdersAction(OrdersAction.FilterChanged(filter))
        }
        render()
    }

    private fun completeSessionTransition(onHidden: (() -> Unit)? = null) {
        val overlay = sessionTransitionOverlay
        if (overlay == null || overlay.visibility != View.VISIBLE) {
            revealContent()
            onHidden?.invoke()
            return
        }

        screenView.doOnPreDraw {
            overlay.advance(SessionTransitionStage.READY)
            revealContent()
            overlay.finishAndHide(onHidden)
        }
        screenView.invalidate()
    }

    private fun hideSessionTransition() {
        dashboardStartupCompletion = null
        revealContent()
        sessionTransitionOverlay?.finishAndHide()
    }

    private fun revealContent() {
        contentReadyForDisplay = true
        if (::contentView.isInitialized) {
            contentView.animate().cancel()
            contentView.animate().alpha(1f).setDuration(220L).start()
        }
    }

    private fun card(prominent: Boolean = false): LinearLayout {
        val theme = mobileTheme()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(theme.surface, dp(8), if (prominent) theme.primarySoftBorder else theme.borderSubtle, dp(1))
            root.addViewSpacer(12)
        }
    }

    private fun innerCard(focused: Boolean = false): LinearLayout {
        val theme = mobileTheme()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(theme.surfaceSubtle, dp(8), if (focused) theme.primarySoftBorder else theme.borderSubtle, dp(1))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).withTop(10)
        }
    }

    private fun input(hint: String, value: String): EditText {
        val theme = mobileTheme()
        return EditText(this).apply {
            this.hint = hint
            setText(value)
            textSize = 13f
            setTextColor(theme.strong)
            setHintTextColor(theme.muted)
            typeface = appTypeface(Typeface.BOLD)
            setSingleLine(true)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = rounded(theme.surfaceSubtle, dp(8), theme.border, dp(1))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)).withTop(12)
        }
    }

    private fun primaryButton(text: String, onClick: () -> Unit): Button {
        val theme = mobileTheme()
        return Button(this).apply {
            this.text = text
            textSize = 13f
            setTextColor(Color.WHITE)
            background = rounded(theme.primary, dp(8))
            typeface = appTypeface(Typeface.BOLD)
            includeFontPadding = false
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(50)).withTop(12)
        }
    }

    private fun secondaryButton(text: String, onClick: () -> Unit): Button {
        val theme = mobileTheme()
        return Button(this).apply {
            this.text = text
            textSize = 13f
            setTextColor(theme.primaryDark)
            background = rounded(theme.primarySoft, dp(8), theme.primarySoftBorder, dp(1))
            typeface = appTypeface(Typeface.BOLD)
            includeFontPadding = false
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)).withTop(10)
        }
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false, top: Int = 0): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            includeFontPadding = false
            if (bold) {
                typeface = appTypeface(Typeface.BOLD)
            } else {
                typeface = appTypeface(Typeface.NORMAL)
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).withTop(top)
        }
    }

    private fun sectionLabel(text: String): TextView {
        val theme = mobileTheme()
        return label(text, size = 10f, color = theme.muted, bold = true).apply {
            letterSpacing = 0.04f
        }
    }

    private fun pill(text: String, textColor: Int, fillColor: Int): TextView {
        val theme = mobileTheme()
        return label(text, size = 10f, color = textColor, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), 0, dp(10), 0)
            background = rounded(fillColor, dp(14), theme.borderSubtle, dp(1))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(30))
        }
    }

    private fun statusTile(title: String, value: String, theme: DlaFlowMobileTheme): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = rounded(theme.surface, dp(8), theme.borderSubtle, dp(1))
            addView(label(title, size = 13f, color = theme.strong, bold = true))
            addView(label(value, size = 11f, color = theme.muted, bold = true, top = 6).apply {
                maxLines = 1
            })
        }
    }

    private fun twoColumnText(leftValue: String, rightValue: String, theme: DlaFlowMobileTheme, top: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).withTop(top)
            addView(label(leftValue, size = 12f, color = theme.muted, bold = true).apply {
                maxLines = 1
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(label(rightValue, size = 12f, color = theme.muted, bold = true).apply {
                gravity = Gravity.RIGHT
                maxLines = 1
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
        }
    }

    private fun progressTrack(current: Int, max: Int, theme: DlaFlowMobileTheme): View {
        val safeMax = max.coerceAtLeast(1)
        val safeCurrent = current.coerceIn(0, safeMax)
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(theme.borderSubtle, dp(3))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6)).withTop(12)
            addView(View(context).apply {
                background = rounded(theme.primary, dp(3))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, safeCurrent.toFloat())
            })
            addView(View(context), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, (safeMax - safeCurrent).toFloat()))
        }
    }

    private fun rounded(fill: Int, radius: Int, strokeColor: Int? = null, strokeWidth: Int = 0): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radius.toFloat()
            if (strokeColor != null && strokeWidth > 0) {
                setStroke(strokeWidth, strokeColor)
            }
        }
    }

    private fun mobileTheme(): DlaFlowMobileTheme {
        val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        return if (dark) {
            DlaFlowMobileTheme(
                dark = true,
                appBg = color(0x0F131D),
                surface = color(0x171C27),
                surfaceSubtle = color(0x151A24),
                border = color(0x2A3342),
                borderSubtle = color(0x202735),
                strong = color(0xF8FAFC),
                text = color(0xD7DEEA),
                muted = color(0x9AA7BA),
                primary = color(0x9B83FF),
                primaryDark = color(0xC8B8FF),
                primarySoft = colorWithAlpha(0x7B5CF6, 0x29),
                primarySoftBorder = colorWithAlpha(0x9B83FF, 0x3D),
                successText = color(0x5EEAD4),
                warningText = color(0xFBBF24),
                warningBg = colorWithAlpha(0xF59E0B, 0x24),
            )
        } else {
            DlaFlowMobileTheme(
                dark = false,
                appBg = color(0xF8F9FC),
                surface = color(0xFFFFFF),
                surfaceSubtle = color(0xFBFCFE),
                border = color(0xDFE4EC),
                borderSubtle = color(0xEDF0F5),
                strong = color(0x0F172A),
                text = color(0x334155),
                muted = color(0x64748B),
                primary = color(0x7B5CF6),
                primaryDark = color(0x4F1BD8),
                primarySoft = color(0xF1ECFF),
                primarySoftBorder = color(0xE4DCFF),
                successText = color(0x0B8F78),
                warningText = color(0xC2410C),
                warningBg = color(0xFFF7ED),
            )
        }
    }

    private fun appTypeface(style: Int): Typeface {
        val base = ResourcesCompat.getFont(this, resources.getIdentifier("inter_variable", "font", packageName))
            ?: Typeface.create("sans-serif", Typeface.NORMAL)
        return Typeface.create(base, style)
    }

    private fun LinearLayout.addViewSpacer(height: Int) {
        if (childCount > 0) {
            addView(View(context), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(height)))
        }
    }

    private fun LinearLayout.LayoutParams.withTop(top: Int): LinearLayout.LayoutParams {
        topMargin = dp(top)
        return this
    }

    private fun LinearLayout.LayoutParams.withLeft(left: Int): LinearLayout.LayoutParams {
        leftMargin = dp(left)
        return this
    }

    private fun LinearLayout.LayoutParams.withRight(right: Int): LinearLayout.LayoutParams {
        rightMargin = dp(right)
        return this
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun formatBytes(bytes: Int): String {
        return if (bytes >= 1024 * 1024) {
            String.format(Locale.US, "%.1f MB", bytes.toDouble() / 1024.0 / 1024.0)
        } else {
            "${bytes / 1024} KB"
        }
    }

    private fun color(value: Long): Int {
        return (0xFF000000L or value).toInt()
    }

    private fun colorWithAlpha(rgb: Long, alpha: Int): Int {
        return ((alpha.toLong().coerceIn(0, 255) shl 24) or rgb).toInt()
    }

    data class DlaFlowMobileTheme(
        val dark: Boolean,
        val appBg: Int,
        val surface: Int,
        val surfaceSubtle: Int,
        val border: Int,
        val borderSubtle: Int,
        val strong: Int,
        val text: Int,
        val muted: Int,
        val primary: Int,
        val primaryDark: Int,
        val primarySoft: Int,
        val primarySoftBorder: Int,
        val successText: Int,
        val warningText: Int,
        val warningBg: Int,
    )

    private enum class QrScanMode {
        PAIRING,
        PACKAGE,
    }

    companion object {
        private const val dispatchPollIntervalMs = 5_000L
        private const val extraSmokeApiUrl = "pl.dlaflow.mobile.SMOKE_API_URL"
        private const val extraSmokePairingCode = "pl.dlaflow.mobile.SMOKE_PAIRING_CODE"
        private const val extraSmokePairingDeviceName = "pl.dlaflow.mobile.SMOKE_PAIRING_DEVICE_NAME"
        private const val startupLogoRevealDelayMs = 180L
        private const val startupLogoHandoffDelayMs = 2_000L
        private const val photoResultRequestCodeMin = 4_200
        private const val photoResultRequestCodeMax = 65_000
    }
}

internal fun callerIdMissingPermissionMessage(needsPhoneState: Boolean, needsContacts: Boolean): String {
    return when {
        needsPhoneState && needsContacts -> "Caller ID wymaga zgody na telefon i kontakty, żeby pokazywać kartę także dla zapisanych klientów."
        needsContacts -> "Caller ID wymaga zgody na kontakty, żeby działać dla numerów zapisanych w telefonie."
        needsPhoneState -> "Caller ID wymaga zgody na stan telefonu, żeby karta pojawiała się przy połączeniu."
        else -> "Caller ID wymaga jeszcze zgody systemowej."
    }
}

private fun MobileProductFilter.toFeatureProductsFilter(): pl.dlaflow.mobile.feature.products.ProductsFilter = when (this) {
    MobileProductFilter.ALL -> pl.dlaflow.mobile.feature.products.ProductsFilter.ALL
    MobileProductFilter.LOW_STOCK -> pl.dlaflow.mobile.feature.products.ProductsFilter.LOW_STOCK
    MobileProductFilter.NO_IMAGE -> pl.dlaflow.mobile.feature.products.ProductsFilter.NO_IMAGE
    MobileProductFilter.HAS_VARIANTS -> pl.dlaflow.mobile.feature.products.ProductsFilter.HAS_VARIANTS
}

private fun MobileProductQuickEditField.toFeatureField(): pl.dlaflow.mobile.feature.products.ProductQuickEditField = when (this) {
    MobileProductQuickEditField.GROSS_PRICE -> pl.dlaflow.mobile.feature.products.ProductQuickEditField.GROSS_PRICE
    MobileProductQuickEditField.STOCK -> pl.dlaflow.mobile.feature.products.ProductQuickEditField.STOCK
}

private fun MobileVariantQuickEditField.toFeatureField(): pl.dlaflow.mobile.feature.products.VariantQuickEditField = when (this) {
    MobileVariantQuickEditField.PRICE -> pl.dlaflow.mobile.feature.products.VariantQuickEditField.PRICE
    MobileVariantQuickEditField.STOCK -> pl.dlaflow.mobile.feature.products.VariantQuickEditField.STOCK
}

private fun MobileNotificationFilter.toFeatureNotificationFilter(): NotificationFilter = when (this) {
    MobileNotificationFilter.ALL -> NotificationFilter.ALL
    MobileNotificationFilter.ATTENTION -> NotificationFilter.ATTENTION
    MobileNotificationFilter.UNREAD -> NotificationFilter.UNREAD
}

private fun NotificationItem.toMobileAssistantNotification() = MobileAssistantNotification(
    id = id,
    title = title,
    description = description,
    tone = when (tone) {
        NotificationTone.Neutral -> "neutral"
        NotificationTone.Info -> "info"
        NotificationTone.Success -> "success"
        NotificationTone.Attention -> "warning"
    },
    source = source,
    account = account,
    occurredAt = occurredAt,
    readAt = readAt,
    mobileAction = MobileNotificationAction(
        type = when (destination) {
            NotificationDestination.Orders -> "OPEN_ORDERS"
            is NotificationDestination.Order -> "OPEN_ORDER"
            NotificationDestination.OverdueOrders -> "OPEN_ORDERS"
            NotificationDestination.Products -> "OPEN_PRODUCTS"
            NotificationDestination.Messages -> "OPEN_MESSAGES"
            NotificationDestination.PhotoTasks -> "OPEN_PHOTO_TASKS"
            NotificationDestination.LogsSummary -> "OPEN_LOGS_SUMMARY"
            NotificationDestination.ContactAdmin -> "CONTACT_ADMIN"
            NotificationDestination.Unsupported -> ""
        },
        label = actionLabel.orEmpty(),
        orderNumber = (destination as? NotificationDestination.Order)?.orderNumber,
        filter = if (destination == NotificationDestination.OverdueOrders) "OVERDUE" else null,
    ),
)
