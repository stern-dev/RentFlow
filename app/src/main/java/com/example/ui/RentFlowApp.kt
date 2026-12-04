package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddHomeWork
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Surface
import com.example.data.notifications.FcmTokenRepository
import com.example.data.notifications.NotificationHelper
import com.example.data.notifications.PushDeepLink
import com.example.data.notifications.RentReminderScheduler
import com.example.data.notifications.RentReminderWorker
import com.example.data.repository.DocumentAnnotationRepository
import com.example.data.repository.DocumentScannerRepository
import com.example.data.repository.FinanceRepository
import com.example.data.repository.HandoverRepository
import com.example.data.repository.MoveInChecklistRepository
import com.example.data.repository.MpesaCapturePreferences
import com.example.data.repository.MpesaCapturePreferencesRepository
import com.example.data.repository.MpesaReceiptRepository
import com.example.data.repository.OperationsRepository
import com.example.data.repository.PaymentMethodRepository
import com.example.data.repository.PaymentReceiptRepository
import com.example.data.repository.PropertyRepository
import com.example.data.repository.SecurityPreferences
import com.example.data.repository.ThemeMode
import com.example.data.repository.UserOrgRepository
import com.example.data.repository.UserRepository
import com.example.data.security.BiometricAvailability
import com.example.domain.finance.CurrencyUtils
import com.example.domain.finance.MaintenanceScanPrefill
import com.example.domain.finance.MpesaReceiptMatcher
import com.example.domain.finance.MpesaSmsParser
import com.example.domain.finance.ParsedRentQrNotice
import com.example.domain.finance.PropertyQrCodeParser
import com.example.domain.finance.PropertyQrIntent
import com.example.domain.finance.RentReminderEngine
import com.example.domain.finance.ScannedPropertyQrResolution
import com.example.domain.model.InviteStatus
import com.example.domain.model.MpesaCaptureSource
import com.example.domain.model.MpesaReceipt
import com.example.domain.model.NotificationType
import com.example.domain.model.Organization
import com.example.domain.model.PaymentChannelType
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.security.PermissionPolicy
import com.example.data.ai.AiAssistantRepository
import com.example.data.ai.ScanOcrUiState
import com.example.domain.model.DocumentOcrSource
import com.example.domain.model.DocumentStorageScope
import com.example.domain.model.DocumentType
import com.example.domain.model.LeaseStatus
import com.example.domain.model.ScannedDocument
import com.example.ui.components.DashboardEntranceRegistry
import com.example.ui.components.DashboardFabAction
import com.example.ui.components.DashboardFrostedFabMenu
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import com.example.ui.components.DocumentScannerModal
import com.example.ui.components.DocumentVaultDialog
import com.example.ui.components.DocumentVaultTab
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.LocalDashboardEntranceRegistry
import com.example.ui.components.LocalFloatingChromePadding
import com.example.ui.components.LocalHazeState
import com.example.ui.components.NavItemData
import com.example.ui.components.PendingScanPayload
import com.example.ui.components.ProfileBootstrapSkeletonScreen
import com.example.ui.components.PropertyQrHubDialog
import com.example.ui.components.QrCodeScannerModal
import com.example.ui.components.RentFlowAtmosphereBackdrop
import com.example.ui.components.RentFlowFloatingPillDock
import com.example.ui.components.RentFlowFrostedNavigationRail
import com.example.ui.components.RentFlowFrostedTopBar
import com.example.ui.components.SensitiveScreenScopeEffect
import com.example.ui.media.MlKitDocumentScannerHelper
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import com.example.ui.screens.AdminPortalScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ConversationsScreen
import com.example.ui.screens.EmailVerificationScreen
import com.example.ui.screens.LandlordDashboardScreen
import com.example.ui.screens.LandlordFinanceScreen
import com.example.ui.screens.LandlordOperationsScreen
import com.example.ui.screens.LandlordPortfolioScreen
import com.example.ui.screens.MpesaReconcileScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PaymentMethodSelectionScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.PropertyDiscoveryScreen
import com.example.ui.screens.PropertyMpesaSuggestion
import com.example.ui.screens.RoleOnboardingScreen
import com.example.ui.screens.StaffMaintenanceQueueScreen
import com.example.ui.screens.TenantDashboardScreen
import com.example.ui.screens.TenantMaintenanceScreen
import com.example.ui.screens.TenantPaymentsScreen
import com.example.ui.screens.WelcomeOnboardingScreen
import com.example.ui.performance.ReportRentFlowStartupReady
import com.example.ui.performance.TrackScreenPerformance
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.AuthSessionState
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.DiscoveryViewModel
import com.example.ui.viewmodel.LandlordViewModel
import com.example.ui.viewmodel.MpesaReconcileViewModel
import com.example.ui.viewmodel.OperationsViewModel
import com.example.ui.viewmodel.PaymentMethodViewModel
import com.example.ui.viewmodel.RoleScopePolicy
import com.example.ui.viewmodel.TenantViewModel
import com.example.ui.viewmodel.UiState

@Composable
fun RentFlowApp(
    currentTheme: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    pendingPushDeepLink: PushDeepLink? = null,
    onConsumePushDeepLink: () -> Unit = {},
    pendingSharedSmsText: String? = null,
    onConsumeSharedSms: () -> Unit = {},
    securityPrefs: SecurityPreferences = SecurityPreferences(),
    biometricAvailability: BiometricAvailability = BiometricAvailability.AVAILABLE,
    isAppLocked: Boolean = false,
    lockError: String? = null,
    onUnlockRequested: () -> Unit = {},
    onToggleBiometricLock: (Boolean) -> Unit = {},
    onToggleScreenPrivacy: (Boolean) -> Unit = {},
    onSessionTimeoutChange: (Int) -> Unit = {},
    onClearAppLockOnSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val userRepository = remember(context) { UserRepository(context) }
    val userOrgRepo = remember(context) { UserOrgRepository(context) }

    val sessionAuthViewModel: AuthViewModel = viewModel(
        key = "session_auth",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AuthViewModel(userRepository, userOrgRepo, currentUserId = null) as T
            }
        }
    )

    val authSessionState by sessionAuthViewModel.authSessionState.collectAsStateWithLifecycle()
    val firebaseUser by sessionAuthViewModel.currentUser.collectAsStateWithLifecycle()
    val isEmailVerified by sessionAuthViewModel.isEmailVerified.collectAsStateWithLifecycle()
    val authInfoMessage by sessionAuthViewModel.authInfoMessage.collectAsStateWithLifecycle()
    val verificationBusy by sessionAuthViewModel.busy.collectAsStateWithLifecycle()
    val verificationError by sessionAuthViewModel.authError.collectAsStateWithLifecycle()
    var browsingPublicListings by remember { mutableStateOf(false) }
    var showWelcomeIntro by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        sessionAuthViewModel.attemptAutoSignIn(context)
    }

    val user = firebaseUser
    if (user == null) {
        if (browsingPublicListings) {
            BackHandler { browsingPublicListings = false }
            TrackScreenPerformance(screenName = "public_discovery", roleName = "GUEST")
            ReportRentFlowStartupReady(
                ready = true,
                entryScreen = "public_discovery",
                roleName = "GUEST",
                isAuthenticated = false
            )
            val publicDiscoveryVm: DiscoveryViewModel = viewModel(
                key = "public_discovery",
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return DiscoveryViewModel(PropertyRepository(context), null) as T
                    }
                }
            )
            PropertyDiscoveryScreen(
                viewModel = publicDiscoveryVm,
                currentUser = null,
                isPublicMode = true,
                onBackToSignIn = { browsingPublicListings = false },
                onRequireAuthToApply = { browsingPublicListings = false }
            )
        } else if (showWelcomeIntro && authSessionState !is AuthSessionState.SigningIn) {
            TrackScreenPerformance(screenName = "welcome_onboarding", roleName = "GUEST")
            ReportRentFlowStartupReady(
                ready = true,
                entryScreen = "welcome_onboarding",
                roleName = "GUEST",
                isAuthenticated = false
            )
            WelcomeOnboardingScreen(
                onFinish = { showWelcomeIntro = false },
                onSkip = { showWelcomeIntro = false }
            )
        } else {
            TrackScreenPerformance(screenName = "auth", roleName = "GUEST")
            ReportRentFlowStartupReady(
                ready = authSessionState !is AuthSessionState.SigningIn,
                entryScreen = "auth",
                roleName = "GUEST",
                isAuthenticated = false
            )
            AuthScreen(
                onAuthSuccess = { browsingPublicListings = false },
                onBrowsePublicListings = { browsingPublicListings = true },
                isSigningIn = authSessionState is AuthSessionState.SigningIn,
                externalError = (authSessionState as? AuthSessionState.Error)?.message,
                infoMessage = authInfoMessage,
                onSignInClick = {
                    sessionAuthViewModel.signInWithGoogle(context) {
                        browsingPublicListings = false
                    }
                },
                onEmailSignIn = { email, password ->
                    sessionAuthViewModel.signInWithEmail(email, password) {
                        browsingPublicListings = false
                    }
                },
                onEmailRegister = { fullName, email, password ->
                    sessionAuthViewModel.registerWithEmail(fullName, email, password) {
                        browsingPublicListings = false
                    }
                },
                onSendPasswordReset = { email ->
                    sessionAuthViewModel.sendPasswordReset(email)
                },
                onClearMessages = { sessionAuthViewModel.clearAuthMessages() },
                onOpenWelcomeTour = { showWelcomeIntro = true }
            )
        }
    } else if (!isEmailVerified) {
        TrackScreenPerformance(screenName = "email_verification", roleName = "UNVERIFIED")
        ReportRentFlowStartupReady(
            ready = true,
            entryScreen = "email_verification",
            roleName = "UNVERIFIED",
            isAuthenticated = true
        )
        EmailVerificationScreen(
            email = user.email.orEmpty(),
            isBusy = verificationBusy,
            errorText = verificationError,
            infoText = authInfoMessage,
            onCheckVerified = { sessionAuthViewModel.refreshEmailVerification() },
            onResendEmail = { sessionAuthViewModel.resendVerificationEmail() },
            onSignOut = { sessionAuthViewModel.signOut(context) }
        )
    } else {
        key(user.uid) {
            AuthenticatedRentFlowShell(
                uid = user.uid,
                userRepository = userRepository,
                userOrgRepo = userOrgRepo,
                currentTheme = currentTheme,
                onThemeChange = onThemeChange,
                pendingPushDeepLink = pendingPushDeepLink,
                onConsumePushDeepLink = onConsumePushDeepLink,
                pendingSharedSmsText = pendingSharedSmsText,
                onConsumeSharedSms = onConsumeSharedSms,
                securityPrefs = securityPrefs,
                biometricAvailability = biometricAvailability,
                isAppLocked = isAppLocked,
                lockError = lockError,
                onUnlockRequested = onUnlockRequested,
                onToggleBiometricLock = onToggleBiometricLock,
                onToggleScreenPrivacy = onToggleScreenPrivacy,
                onSessionTimeoutChange = onSessionTimeoutChange,
                onClearAppLockOnSignOut = onClearAppLockOnSignOut,
                onSignOut = {
                    RentReminderScheduler.cancelAllTenantScheduledReminders(context.applicationContext)
                    onClearAppLockOnSignOut()
                    sessionAuthViewModel.signOut(context)
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedRentFlowShell(
    uid: String,
    userRepository: UserRepository,
    userOrgRepo: UserOrgRepository,
    currentTheme: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    pendingPushDeepLink: PushDeepLink?,
    onConsumePushDeepLink: () -> Unit,
    pendingSharedSmsText: String?,
    onConsumeSharedSms: () -> Unit,
    securityPrefs: SecurityPreferences,
    biometricAvailability: BiometricAvailability,
    isAppLocked: Boolean,
    lockError: String?,
    onUnlockRequested: () -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onToggleScreenPrivacy: (Boolean) -> Unit,
    onSessionTimeoutChange: (Int) -> Unit,
    onClearAppLockOnSignOut: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current

    val propertyRepo = remember(context) { PropertyRepository(context) }
    val financeRepo = remember(context) { FinanceRepository(context) }
    val opsRepo = remember(context) { OperationsRepository(context) }
    val handoverRepo = remember(context) { HandoverRepository(context) }
    val conditionChecklistRepo = remember(context) { MoveInChecklistRepository(context) }
    val paymentMethodRepo = remember(context) { PaymentMethodRepository(context) }
    val mpesaReceiptRepo = remember(context) { MpesaReceiptRepository(context) }
    val mpesaPrefsRepo = remember(context) { MpesaCapturePreferencesRepository(context) }
    val documentRepo = remember(context) { DocumentScannerRepository(context) }
    val paymentReceiptRepo = remember(context) { PaymentReceiptRepository(context) }
    val annotationRepo = remember(context) { DocumentAnnotationRepository(context) }

    val authViewModel: AuthViewModel = viewModel(
        key = "auth_$uid",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AuthViewModel(userRepository, userOrgRepo, uid) as T
            }
        }
    )

    val profileState by authViewModel.userProfile.collectAsStateWithLifecycle()
    val orgsState by authViewModel.organizations.collectAsStateWithLifecycle()
    val incomingInvitesState by authViewModel.incomingInvites.collectAsStateWithLifecycle()
    val busy by authViewModel.busy.collectAsStateWithLifecycle()
    val authFeedback by authViewModel.feedback.collectAsStateWithLifecycle()

    val profileStage = when (profileState) {
        is UiState.Loading -> 0
        is UiState.Error -> 1
        is UiState.Success -> 2
    }

    Crossfade(
        targetState = profileStage,
        animationSpec = tween(durationMillis = 220),
        label = "profile_bootstrap_crossfade"
    ) { stage ->
        when (stage) {
            0 -> {
                ProfileBootstrapSkeletonScreen()
            }
            1 -> {
                val errMsg = (profileState as? UiState.Error)?.message ?: "Unable to load profile"
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        ErrorBannerCard(errMsg)
                        OutlinedButton(onClick = onSignOut) { Text("Sign Out") }
                    }
                }
            }
            else -> {
                val profile = (profileState as? UiState.Success)?.data
            if (profile == null) {
                val detectedInvites = (incomingInvitesState as? UiState.Success)?.data ?: emptyList()
                TrackScreenPerformance(screenName = "role_onboarding", roleName = "NEW_USER")
                ReportRentFlowStartupReady(
                    ready = true,
                    entryScreen = "role_onboarding",
                    roleName = "NEW_USER",
                    isAuthenticated = true
                )
                RoleOnboardingScreen(
                    isBusy = busy,
                    errorText = authFeedback,
                    pendingInvites = detectedInvites,
                    onSubmit = { name, email, phone, roles, activeRole, orgName, invitesToAccept ->
                        authViewModel.completeOnboarding(name, email, phone, roles, activeRole, orgName, invitesToAccept)
                    },
                    onSignOut = onSignOut
                )
            } else if (profile.suspended) {
                ReportRentFlowStartupReady(
                    ready = true,
                    entryScreen = "account_suspended",
                    roleName = profile.activeRoleEnum().name,
                    isAuthenticated = true
                )
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        title = "Account Suspended",
                        message = "Your RentFlow account (${profile.email}) is currently suspended by platform administration. Contact support for assistance.",
                        ctaLabel = "Sign Out",
                        onCtaClick = onSignOut
                    )
                }
            } else {
                val organizations = (orgsState as? UiState.Success)?.data ?: emptyList()
                Box(modifier = Modifier.fillMaxSize()) {
                    RoleRoutedWorkspace(
                        uid = uid,
                        profile = profile,
                        organizations = organizations,
                        authViewModel = authViewModel,
                        userOrgRepo = userOrgRepo,
                        propertyRepo = propertyRepo,
                        financeRepo = financeRepo,
                        opsRepo = opsRepo,
                        handoverRepo = handoverRepo,
                        conditionChecklistRepo = conditionChecklistRepo,
                        paymentMethodRepo = paymentMethodRepo,
                        mpesaReceiptRepo = mpesaReceiptRepo,
                        mpesaPrefsRepo = mpesaPrefsRepo,
                        documentRepo = documentRepo,
                        paymentReceiptRepo = paymentReceiptRepo,
                        annotationRepo = annotationRepo,
                        currentTheme = currentTheme,
                        onThemeChange = onThemeChange,
                        pendingPushDeepLink = pendingPushDeepLink,
                        onConsumePushDeepLink = onConsumePushDeepLink,
                        pendingSharedSmsText = pendingSharedSmsText,
                        onConsumeSharedSms = onConsumeSharedSms,
                        securityPrefs = securityPrefs,
                        biometricAvailability = biometricAvailability,
                        onToggleBiometricLock = onToggleBiometricLock,
                        onToggleScreenPrivacy = onToggleScreenPrivacy,
                        onSessionTimeoutChange = onSessionTimeoutChange,
                        onClearAppLockOnSignOut = onClearAppLockOnSignOut,
                        onSignOut = onSignOut
                    )
                    if (isAppLocked) {
                        BiometricAppLockOverlay(
                            userName = profile.fullName,
                            lockError = lockError,
                            onUnlockClick = onUnlockRequested,
                            onSignOutClick = onSignOut
                        )
                    }
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoleRoutedWorkspace(
    uid: String,
    profile: UserProfile,
    organizations: List<Organization>,
    authViewModel: AuthViewModel,
    userOrgRepo: UserOrgRepository,
    propertyRepo: PropertyRepository,
    financeRepo: FinanceRepository,
    opsRepo: OperationsRepository,
    handoverRepo: HandoverRepository,
    conditionChecklistRepo: MoveInChecklistRepository,
    paymentMethodRepo: PaymentMethodRepository,
    mpesaReceiptRepo: MpesaReceiptRepository,
    mpesaPrefsRepo: MpesaCapturePreferencesRepository,
    documentRepo: DocumentScannerRepository,
    paymentReceiptRepo: PaymentReceiptRepository,
    annotationRepo: DocumentAnnotationRepository,
    currentTheme: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    pendingPushDeepLink: PushDeepLink?,
    onConsumePushDeepLink: () -> Unit,
    pendingSharedSmsText: String?,
    onConsumeSharedSms: () -> Unit,
    securityPrefs: SecurityPreferences,
    biometricAvailability: BiometricAvailability,
    onToggleBiometricLock: (Boolean) -> Unit,
    onToggleScreenPrivacy: (Boolean) -> Unit,
    onSessionTimeoutChange: (Int) -> Unit,
    onClearAppLockOnSignOut: () -> Unit,
    onSignOut: () -> Unit
) {
    val activeRole = profile.activeRoleEnum()
    val navItems = remember(activeRole) {
        when (activeRole) {
            UserRole.LANDLORD, UserRole.PROPERTY_MANAGER -> listOf(
                NavItemData("overview", "Overview", Icons.Filled.Dashboard),
                NavItemData("portfolio", "Portfolio", Icons.Filled.Apartment),
                NavItemData("finance", "Finance", Icons.Filled.AccountBalanceWallet),
                NavItemData("operations", "Ops", Icons.Filled.Build),
                NavItemData("more", "More", Icons.Filled.Person)
            )
            UserRole.TENANT -> listOf(
                NavItemData("tenant_home", "Home", Icons.Filled.Home),
                NavItemData("tenant_pay", "Rent & Pay", Icons.Filled.Payments),
                NavItemData("tenant_repairs", "Repairs", Icons.Filled.Build),
                NavItemData("discover", "Discover", Icons.Filled.Search),
                NavItemData("inbox_profile", "Account", Icons.Filled.Person)
            )
            UserRole.MAINTENANCE_STAFF -> listOf(
                NavItemData("staff_jobs", "Jobs", Icons.Filled.Build),
                NavItemData("messages", "Messages", Icons.AutoMirrored.Filled.Chat),
                NavItemData("notifications", "Alerts", Icons.Filled.Notifications),
                NavItemData("profile", "Profile", Icons.Filled.Person)
            )
            UserRole.ADMIN -> listOf(
                NavItemData("admin_hub", "Admin", Icons.Filled.AdminPanelSettings),
                NavItemData("admin_audit", "Audit", Icons.Filled.History),
                NavItemData("admin_issues", "Issues", Icons.Filled.ReportProblem),
                NavItemData("profile", "Profile", Icons.Filled.Person)
            )
        }
    }

    var currentRoute by remember(activeRole) { mutableStateOf(navItems.first().route) }
    var showNotificationsOverlay by remember { mutableStateOf(false) }
    var showPaymentMethodsOverlay by remember { mutableStateOf(false) }
    var showMpesaReconcileOverlay by remember { mutableStateOf(false) }
    var showTenantQrScanner by remember { mutableStateOf(false) }
    var showGlobalAccountVault by remember { mutableStateOf(false) }
    var showGlobalAccountScanner by remember { mutableStateOf(false) }
    var prefilledTenantReceipt by remember { mutableStateOf<MpesaReceipt?>(null) }
    var prefilledTenantQrNotice by remember { mutableStateOf<ParsedRentQrNotice?>(null) }
    var pendingMaintenanceScanPrefill by remember { mutableStateOf<MaintenanceScanPrefill?>(null) }
    var activePropertyQrResolution by remember { mutableStateOf<ScannedPropertyQrResolution?>(null) }
    var activeTenantPayDeepLink by remember { mutableStateOf<PushDeepLink?>(null) }
    var activeTenantHomeDeepLink by remember { mutableStateOf<PushDeepLink?>(null) }
    var activePortfolioDeepLink by remember { mutableStateOf<PushDeepLink?>(null) }
    var showCreateOrgDialog by remember { mutableStateOf(false) }
    var triggerAddProperty by remember { mutableStateOf(false) }
    var triggerOpenPortfolioMap by remember { mutableStateOf(false) }
    var triggerRecordPayment by remember { mutableStateOf(false) }
    var triggerRecordExpense by remember { mutableStateOf(false) }
    var triggerCreateMaint by remember { mutableStateOf(false) }
    var triggerNewAnnouncement by remember { mutableStateOf(false) }
    var triggerTenantPayRent by remember { mutableStateOf(false) }
    var triggerTenantNewTicket by remember { mutableStateOf(false) }
    var triggerStaffNextTask by remember { mutableStateOf(false) }
    var requestedAdminTab by remember { mutableStateOf<Int?>(null) }
    var fabMenuExpanded by remember(currentRoute, activeRole) { mutableStateOf(false) }
    var roleMenuExpanded by remember { mutableStateOf(false) }
    var moreSubTab by remember { mutableStateOf(0) } // 0=Profile, 1=Discover, 2=Messages
    var tenantAccountSubTab by remember { mutableStateOf(0) } // 0=Profile, 1=Messages

    val activeTrackedScreen = when {
        showMpesaReconcileOverlay -> "mpesa_reconcile_overlay"
        showPaymentMethodsOverlay -> "payment_methods_overlay"
        showNotificationsOverlay -> "notifications_overlay"
        currentRoute == "more" && moreSubTab == 1 -> "landlord_public_listings"
        currentRoute == "inbox_profile" && tenantAccountSubTab == 1 -> "tenant_messages"
        else -> currentRoute
    }
    TrackScreenPerformance(screenName = activeTrackedScreen, roleName = activeRole.name)
    ReportRentFlowStartupReady(
        ready = true,
        entryScreen = activeTrackedScreen,
        roleName = activeRole.name,
        isAuthenticated = true
    )

    val collectLandlord = RoleScopePolicy.shouldCollectLandlord(activeRole)
    val collectTenant = RoleScopePolicy.shouldCollectTenant(activeRole)
    val collectAdmin = RoleScopePolicy.shouldCollectAdmin(activeRole)
    val collectDiscovery = RoleScopePolicy.shouldCollectDiscovery(
        role = activeRole,
        landlordViewingPublicListings = currentRoute == "more" && moreSubTab == 1
    )
    val collectFinanceChannels = RoleScopePolicy.shouldCollectFinanceChannels(
        role = activeRole,
        showPaymentMethodsOverlay = showPaymentMethodsOverlay,
        showMpesaReconcileOverlay = showMpesaReconcileOverlay,
        currentRoute = currentRoute,
        hasPendingSharedSms = !pendingSharedSmsText.isNullOrBlank()
    )

    val opsVm: OperationsViewModel = viewModel(
        key = "ops_$uid",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = OperationsViewModel(opsRepo, uid) as T
        }
    )

    val discoveryVm: DiscoveryViewModel? = if (collectDiscovery) {
        viewModel(
            key = "disc_$uid",
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = DiscoveryViewModel(propertyRepo, uid) as T
            }
        )
    } else null

    val landlordVm: LandlordViewModel? = if (collectLandlord) {
        viewModel(
            key = "landlord_$uid",
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    LandlordViewModel(
                        propertyRepo,
                        financeRepo,
                        opsRepo,
                        uid,
                        handoverRepo = handoverRepo,
                        conditionChecklistRepo = conditionChecklistRepo,
                        documentRepo = documentRepo,
                        paymentReceiptRepo = paymentReceiptRepo,
                        annotationRepo = annotationRepo
                    ) as T
            }
        )
    } else null

    val resolvedOrgId = remember(profile.activeOrgId, organizations) {
        profile.activeOrgId?.takeIf { id -> organizations.any { it.id == id } }
            ?: organizations.firstOrNull()?.id
    }
    LaunchedEffect(landlordVm, resolvedOrgId) {
        landlordVm?.setActiveOrgId(resolvedOrgId)
    }
    val activeOrgId = if (landlordVm != null) {
        val id by landlordVm.activeOrgId.collectAsStateWithLifecycle()
        id
    } else resolvedOrgId
    val activeOrganization = remember(activeOrgId, organizations) {
        organizations.firstOrNull { it.id == activeOrgId } ?: organizations.firstOrNull()
    }
    LaunchedEffect(collectLandlord, activeOrganization?.id) {
        authViewModel.setActiveInviteOrgId(if (collectLandlord) activeOrganization?.id else null)
    }

    val tenantVm: TenantViewModel? = if (collectTenant) {
        viewModel(
            key = "tenant_$uid",
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    TenantViewModel(
                        propertyRepo,
                        financeRepo,
                        opsRepo,
                        uid,
                        handoverRepo = handoverRepo,
                        conditionChecklistRepo = conditionChecklistRepo,
                        documentRepo = documentRepo,
                        paymentReceiptRepo = paymentReceiptRepo,
                        annotationRepo = annotationRepo
                    ) as T
            }
        )
    } else null

    val adminVm: AdminViewModel? = if (collectAdmin) {
        viewModel(
            key = "admin_$uid",
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AdminViewModel(userOrgRepo, uid, authViewModel.isBootstrappedAdmin) as T
            }
        )
    } else null

    val paymentMethodVm: PaymentMethodViewModel? = if (collectFinanceChannels) {
        viewModel(
            key = "pm_$uid",
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = PaymentMethodViewModel(paymentMethodRepo, uid) as T
            }
        )
    } else null

    val mpesaReconcileVm: MpesaReconcileViewModel? = if (collectFinanceChannels) {
        viewModel(
            key = "mpesa_$uid",
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    MpesaReconcileViewModel(mpesaReceiptRepo, financeRepo, mpesaPrefsRepo, uid) as T
            }
        )
    } else null

    val context = LocalContext.current
    val fcmTokenRepo = remember(context) { FcmTokenRepository(context.applicationContext) }
    var requestedNotificationPermission by remember(uid) { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Permission status updates reactively via NotificationHelper.hasNotificationPermission */ }

    LaunchedEffect(uid, profile.notifyMaintenance, profile.notifyRentDue) {
        NotificationHelper.ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            (profile.notifyMaintenance || profile.notifyRentDue) &&
            !requestedNotificationPermission &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            requestedNotificationPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(uid, profile.notifyMaintenance, profile.notifyRentDue, profile.activeRole) {
        fcmTokenRepo.syncCurrentToken(profile)
    }

    val tenantInvoicesState = if (tenantVm != null) {
        val st by tenantVm.invoices.collectAsStateWithLifecycle()
        st
    } else UiState.Success(emptyList())
    val tenantInvoicesList = (tenantInvoicesState as? UiState.Success)?.data ?: emptyList()
    val tenantSchedulePlans = remember(activeRole, profile.notifyRentDue, tenantInvoicesList) {
        if (activeRole == UserRole.TENANT && profile.notifyRentDue) {
            RentReminderEngine.buildSchedulePlans(tenantInvoicesList)
        } else {
            emptyList()
        }
    }
    val nextTenantReminderSummary = remember(tenantSchedulePlans, profile.notifyRentDue, activeRole) {
        if (activeRole != UserRole.TENANT) {
            null
        } else if (!profile.notifyRentDue) {
            "Paused • Enable Rent Due Alerts to receive 3-day, due-day, and overdue reminders"
        } else {
            val nextPlan = RentReminderEngine.nextScheduledReminder(tenantSchedulePlans)
            if (nextPlan != null) {
                "Next ${nextPlan.stage.label.lowercase()} alert on ${CurrencyUtils.formatDate(nextPlan.triggerAtEpochMs)} (Unit ${nextPlan.unitNumber})"
            } else {
                "Armed • Automatically schedules alerts 3 days before rent is due, on due day, and if overdue"
            }
        }
    }

    LaunchedEffect(uid, activeRole, profile.notifyRentDue, tenantInvoicesState) {
        if (activeRole == UserRole.TENANT && profile.notifyRentDue) {
            if (tenantInvoicesState is UiState.Success) {
                RentReminderScheduler.syncTenantSchedule(
                    context = context.applicationContext,
                    userId = uid,
                    notifyRentDue = true,
                    invoices = tenantInvoicesList
                )
            } else {
                RentReminderWorker.scheduleDaily(context.applicationContext)
            }
        } else {
            RentReminderScheduler.cancelAllTenantScheduledReminders(context.applicationContext)
            if (!profile.notifyRentDue) {
                RentReminderWorker.cancelDaily(context.applicationContext)
            }
        }
    }

    LaunchedEffect(pendingPushDeepLink, activeRole) {
        val deepLink = pendingPushDeepLink ?: return@LaunchedEffect
        val route = deepLink.targetRoute.trim()
        if (route.isNotBlank()) {
            when (route) {
                NotificationHelper.ROUTE_NOTIFICATIONS -> showNotificationsOverlay = true
                NotificationHelper.ROUTE_TENANT_HOME -> {
                    showNotificationsOverlay = false
                    if (activeRole == UserRole.TENANT) {
                        currentRoute = "tenant_home"
                        activeTenantHomeDeepLink = deepLink
                    }
                }
                NotificationHelper.ROUTE_LANDLORD_PORTFOLIO -> {
                    showNotificationsOverlay = false
                    if (activeRole == UserRole.LANDLORD || activeRole == UserRole.PROPERTY_MANAGER) {
                        currentRoute = "portfolio"
                        activePortfolioDeepLink = deepLink
                    }
                }
                NotificationHelper.ROUTE_TENANT_PAY -> {
                    showNotificationsOverlay = false
                    if (activeRole == UserRole.TENANT) {
                        currentRoute = "tenant_pay"
                        activeTenantPayDeepLink = deepLink
                    }
                }
                NotificationHelper.ROUTE_LANDLORD_FINANCE -> {
                    showNotificationsOverlay = false
                    if (activeRole == UserRole.LANDLORD || activeRole == UserRole.PROPERTY_MANAGER) {
                        currentRoute = "finance"
                    }
                }
                NotificationHelper.ROUTE_TENANT_REPAIRS,
                NotificationHelper.ROUTE_LANDLORD_OPERATIONS,
                NotificationHelper.ROUTE_STAFF_JOBS -> {
                    showNotificationsOverlay = false
                    currentRoute = when (activeRole) {
                        UserRole.TENANT -> "tenant_repairs"
                        UserRole.LANDLORD, UserRole.PROPERTY_MANAGER -> "operations"
                        UserRole.MAINTENANCE_STAFF -> "staff_jobs"
                        UserRole.ADMIN -> "admin_hub"
                    }
                }
            }
        }
        onConsumePushDeepLink()
    }

    val notificationsState by opsVm.notifications.collectAsStateWithLifecycle()
    var initializedNotifSnapshot by remember(uid) { mutableStateOf(false) }
    val seenNotifIds = remember(uid) { mutableSetOf<String>() }

    LaunchedEffect(notificationsState, profile.notifyMaintenance, profile.notifyRentDue, activeRole) {
        val items = (notificationsState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (!initializedNotifSnapshot) {
            seenNotifIds.addAll(items.map { it.id })
            initializedNotifSnapshot = true
            return@LaunchedEffect
        }
        val newlyArrived = items.filter { it.id !in seenNotifIds }
        seenNotifIds.addAll(items.map { it.id })

        if (profile.notifyMaintenance) {
            val roleMaintenanceRoute = when (activeRole) {
                UserRole.TENANT -> NotificationHelper.ROUTE_TENANT_REPAIRS
                UserRole.LANDLORD, UserRole.PROPERTY_MANAGER -> NotificationHelper.ROUTE_LANDLORD_OPERATIONS
                UserRole.MAINTENANCE_STAFF -> NotificationHelper.ROUTE_STAFF_JOBS
                UserRole.ADMIN -> NotificationHelper.ROUTE_NOTIFICATIONS
            }
            newlyArrived
                .filter { !it.read && it.typeEnum() == NotificationType.MAINTENANCE }
                .forEach { notif ->
                    val dedupKey = NotificationHelper.buildMaintenanceDedupKey(
                        requestId = notif.relatedEntityId,
                        title = notif.title,
                        fallbackId = notif.id
                    )
                    NotificationHelper.showMaintenancePushNotification(
                        context = context,
                        title = notif.title,
                        body = notif.body,
                        requestId = notif.relatedEntityId,
                        targetRoute = roleMaintenanceRoute,
                        dedupKey = dedupKey
                    )
                }
        }

        if (profile.notifyRentDue && activeRole == UserRole.TENANT) {
            newlyArrived
                .filter { !it.read && it.typeEnum() == NotificationType.INVOICE }
                .forEach { notif ->
                    val dedupKey = NotificationHelper.buildInvoiceGeneratedDedupKey(
                        invoiceId = notif.relatedEntityId,
                        fallbackId = notif.id
                    )
                    NotificationHelper.showBillingPushNotification(
                        context = context,
                        title = notif.title,
                        body = notif.body,
                        targetRoute = NotificationHelper.ROUTE_TENANT_PAY,
                        targetTab = NotificationHelper.TAB_TENANT_INVOICES,
                        invoiceId = notif.relatedEntityId,
                        dedupKey = dedupKey
                    )
                }

            newlyArrived
                .filter {
                    !it.read &&
                        it.typeEnum() == NotificationType.PAYMENT &&
                        it.title.startsWith("Payment Verified", ignoreCase = true)
                }
                .forEach { notif ->
                    val dedupKey = NotificationHelper.buildPaymentConfirmedDedupKey(
                        paymentId = notif.relatedEntityId,
                        fallbackId = notif.id
                    )
                    NotificationHelper.showBillingPushNotification(
                        context = context,
                        title = notif.title,
                        body = notif.body,
                        targetRoute = NotificationHelper.ROUTE_TENANT_PAY,
                        targetTab = NotificationHelper.TAB_TENANT_PAYMENTS,
                        paymentId = notif.relatedEntityId,
                        dedupKey = dedupKey
                    )
                }
        }

        if (profile.notifyRentDue) {
            newlyArrived
                .filter { !it.read && it.typeEnum() == NotificationType.LEASE }
                .forEach { notif ->
                    val entityId = notif.relatedEntityId?.trim().takeIf { !it.isNullOrBlank() }
                    val isChecklist = notif.title.contains("Checklist", ignoreCase = true)
                    val isSettlement = notif.title.contains("Deposit", ignoreCase = true)
                    if (isChecklist || isSettlement) {
                        val isLandlordSide = activeRole == UserRole.LANDLORD || activeRole == UserRole.PROPERTY_MANAGER
                        val eventHint = when {
                            isChecklist && notif.title.contains("Signed Off", ignoreCase = true) -> NotificationHelper.EVENT_CHECKLIST_ACKNOWLEDGED
                            isChecklist && notif.title.contains("Discrepancy", ignoreCase = true) -> NotificationHelper.EVENT_CHECKLIST_DISPUTED
                            isChecklist -> NotificationHelper.EVENT_CHECKLIST_PENDING_REVIEW
                            notif.title.contains("Approved", ignoreCase = true) -> NotificationHelper.EVENT_SETTLEMENT_APPROVED
                            notif.title.contains("Review Requested", ignoreCase = true) -> NotificationHelper.EVENT_SETTLEMENT_DISPUTED
                            notif.title.contains("Settled", ignoreCase = true) -> NotificationHelper.EVENT_SETTLEMENT_SETTLED
                            else -> NotificationHelper.EVENT_SETTLEMENT_ISSUED
                        }
                        val checklistId = if (isChecklist) entityId else null
                        val settlementId = if (isSettlement) entityId else null
                        NotificationHelper.showHandoverPushNotification(
                            context = context,
                            title = notif.title,
                            body = notif.body,
                            targetRoute = if (isLandlordSide) NotificationHelper.ROUTE_LANDLORD_PORTFOLIO else NotificationHelper.ROUTE_TENANT_HOME,
                            targetTab = if (isLandlordSide) NotificationHelper.TAB_LANDLORD_LEASES else null,
                            checklistId = checklistId,
                            settlementId = settlementId,
                            dedupKey = NotificationHelper.buildHandoverDedupKey(
                                eventType = eventHint,
                                checklistId = checklistId,
                                settlementId = settlementId,
                                fallbackId = notif.id
                            )
                        )
                    }
                }
        }
    }

    val unreadCount by opsVm.unreadNotificationCount.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val appScope = rememberCoroutineScope()

    val authFb by authViewModel.feedback.collectAsStateWithLifecycle()
    val opsFb by opsVm.feedback.collectAsStateWithLifecycle()
    val discFb = if (discoveryVm != null) {
        val fb by discoveryVm.feedback.collectAsStateWithLifecycle()
        fb
    } else null
    val landFb = if (landlordVm != null) {
        val fb by landlordVm.feedback.collectAsStateWithLifecycle()
        fb
    } else null
    val tenFb = if (tenantVm != null) {
        val fb by tenantVm.feedback.collectAsStateWithLifecycle()
        fb
    } else null
    val admFb = if (adminVm != null) {
        val fb by adminVm.feedback.collectAsStateWithLifecycle()
        fb
    } else null
    val pmFb = if (paymentMethodVm != null) {
        val fb by paymentMethodVm.feedback.collectAsStateWithLifecycle()
        fb
    } else null
    val mpesaFb = if (mpesaReconcileVm != null) {
        val fb by mpesaReconcileVm.feedback.collectAsStateWithLifecycle()
        fb
    } else null

    LaunchedEffect(authFb, discFb, landFb, tenFb, opsFb, admFb, pmFb, mpesaFb) {
        val msg = authFb ?: discFb ?: landFb ?: tenFb ?: opsFb ?: admFb ?: pmFb ?: mpesaFb
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            authViewModel.clearFeedback()
            discoveryVm?.clearFeedback()
            landlordVm?.clearFeedback()
            tenantVm?.clearFeedback()
            opsViewModelClear(opsVm)
            adminVm?.clearFeedback()
            paymentMethodVm?.clearFeedback()
            mpesaReconcileVm?.clearFeedback()
        }
    }

    LaunchedEffect(pendingSharedSmsText, activeRole, mpesaReconcileVm) {
        val shared = pendingSharedSmsText?.trim().orEmpty()
        val reconciler = mpesaReconcileVm
        if (shared.isNotBlank() && reconciler != null) {
            reconciler.stageSmsText(shared, MpesaCaptureSource.SHARE_INTENT) { staged ->
                if (activeRole == UserRole.LANDLORD || activeRole == UserRole.PROPERTY_MANAGER) {
                    showNotificationsOverlay = false
                    showPaymentMethodsOverlay = false
                    showMpesaReconcileOverlay = true
                } else if (activeRole == UserRole.TENANT) {
                    showNotificationsOverlay = false
                    showPaymentMethodsOverlay = false
                    showMpesaReconcileOverlay = false
                    currentRoute = "tenant_pay"
                    prefilledTenantReceipt = staged.firstOrNull()
                }
            }
            onConsumeSharedSms()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var mpesaListenerEnabled by remember {
        mutableStateOf(MpesaCapturePreferencesRepository.isNotificationListenerEnabled(context))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mpesaListenerEnabled = MpesaCapturePreferencesRepository.isNotificationListenerEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showNotificationsOverlay) {
        BackHandler { showNotificationsOverlay = false }
    }
    if (showPaymentMethodsOverlay) {
        BackHandler { showPaymentMethodsOverlay = false }
    }
    if (showMpesaReconcileOverlay) {
        BackHandler { showMpesaReconcileOverlay = false }
    }

    val paymentMethodsState = if (paymentMethodVm != null) {
        val st by paymentMethodVm.methods.collectAsStateWithLifecycle()
        st
    } else UiState.Success(emptyList())
    val selectedPaymentMethodId = if (paymentMethodVm != null) {
        val id by paymentMethodVm.selectedMethodId.collectAsStateWithLifecycle()
        id
    } else null
    val paymentMethodBusy = if (paymentMethodVm != null) {
        val b by paymentMethodVm.busy.collectAsStateWithLifecycle()
        b
    } else false
    val savedMethodsCount = ((paymentMethodsState as? UiState.Success)?.data ?: emptyList()).size

    val tenantActiveUnit = if (tenantVm != null) {
        val unit by tenantVm.activeUnit.collectAsStateWithLifecycle()
        unit
    } else null
    val tenantActiveLease = if (tenantVm != null) {
        val lease by tenantVm.activeLease.collectAsStateWithLifecycle()
        lease
    } else null
    val tenantLinkedLeases = if (tenantVm != null) {
        val list by tenantVm.linkedLeases.collectAsStateWithLifecycle()
        list
    } else emptyList()
    val tenantLinkedUnits = if (tenantVm != null) {
        val unitsMap by tenantVm.linkedUnits.collectAsStateWithLifecycle()
        unitsMap
    } else emptyMap()
    val landlordPropertiesState = if (landlordVm != null) {
        val st by landlordVm.properties.collectAsStateWithLifecycle()
        st
    } else UiState.Success(emptyList())
    val landlordUnitsState = if (landlordVm != null) {
        val st by landlordVm.units.collectAsStateWithLifecycle()
        st
    } else UiState.Success(emptyList())

    val propertyMpesaSuggestions = remember(activeRole, tenantActiveUnit, tenantActiveLease, landlordPropertiesState, activeOrganization) {
        buildList {
            if (activeRole == UserRole.TENANT) {
                val unit = tenantActiveUnit
                val unitNum = tenantActiveLease?.unitNumber ?: unit?.unitNumber.orEmpty()
                if (!unit?.mpesaPaybill.isNullOrBlank()) {
                    add(
                        PropertyMpesaSuggestion(
                            title = "${unit!!.propertyName} Paybill",
                            channelType = PaymentChannelType.MPESA_PAYBILL,
                            paybillNumber = unit.mpesaPaybill,
                            accountReference = MpesaSmsParser.buildMpesaAccountReference(unit.mpesaAccountPrefix, unitNum)
                        )
                    )
                }
                if (!unit?.mpesaTill.isNullOrBlank()) {
                    add(
                        PropertyMpesaSuggestion(
                            title = "${unit!!.propertyName} Till",
                            channelType = PaymentChannelType.MPESA_TILL,
                            tillNumber = unit.mpesaTill
                        )
                    )
                }
            } else if (activeRole == UserRole.LANDLORD || activeRole == UserRole.PROPERTY_MANAGER) {
                val props = (landlordPropertiesState as? UiState.Success)?.data ?: emptyList()
                props.forEach { prop ->
                    if (!prop.mpesaPaybill.isNullOrBlank()) {
                        add(
                            PropertyMpesaSuggestion(
                                title = "${prop.name} Paybill",
                                channelType = PaymentChannelType.MPESA_PAYBILL,
                                paybillNumber = prop.mpesaPaybill,
                                accountReference = prop.mpesaAccountPrefix?.takeIf { it.isNotBlank() } ?: "RENT"
                            )
                        )
                    }
                    if (!prop.mpesaTill.isNullOrBlank()) {
                        add(
                            PropertyMpesaSuggestion(
                                title = "${prop.name} Till",
                                channelType = PaymentChannelType.MPESA_TILL,
                                tillNumber = prop.mpesaTill
                            )
                        )
                    }
                }
                if (isEmpty() && activeOrganization != null) {
                    if (!activeOrganization.mpesaPaybill.isNullOrBlank()) {
                        add(
                            PropertyMpesaSuggestion(
                                title = "${activeOrganization.name} Paybill",
                                channelType = PaymentChannelType.MPESA_PAYBILL,
                                paybillNumber = activeOrganization.mpesaPaybill,
                                accountReference = "RENT"
                            )
                        )
                    }
                    if (!activeOrganization.mpesaTill.isNullOrBlank()) {
                        add(
                            PropertyMpesaSuggestion(
                                title = "${activeOrganization.name} Till",
                                channelType = PaymentChannelType.MPESA_TILL,
                                tillNumber = activeOrganization.mpesaTill
                            )
                        )
                    }
                }
            }
        }
    }

    val tenantLeases = if (tenantVm != null) {
        val st by tenantVm.leases.collectAsStateWithLifecycle()
        st
    } else UiState.Success(emptyList())
    val landlordLeases = if (landlordVm != null) {
        val st by landlordVm.leases.collectAsStateWithLifecycle()
        st
    } else UiState.Success(emptyList())
    val knownLeases = when (activeRole) {
        UserRole.TENANT -> (tenantLeases as? UiState.Success)?.data ?: emptyList()
        else -> (landlordLeases as? UiState.Success)?.data ?: emptyList()
    }

    val mpesaReceiptsState = if (mpesaReconcileVm != null) {
        val st by mpesaReconcileVm.receipts.collectAsStateWithLifecycle()
        st
    } else UiState.Success(emptyList())
    val mpesaCapturePrefs = if (mpesaReconcileVm != null) {
        val prefs by mpesaReconcileVm.capturePrefs.collectAsStateWithLifecycle()
        prefs
    } else MpesaCapturePreferences()
    val mpesaReconcileBusy = if (mpesaReconcileVm != null) {
        val b by mpesaReconcileVm.busy.collectAsStateWithLifecycle()
        b
    } else false
    val landlordPaymentsState = if (landlordVm != null) {
        val st by landlordVm.payments.collectAsStateWithLifecycle()
        st
    } else UiState.Success(emptyList())
    val landlordInvoicesState = if (landlordVm != null) {
        val st by landlordVm.invoices.collectAsStateWithLifecycle()
        st
    } else UiState.Success(emptyList())
    val tenantPaymentsState = if (tenantVm != null) {
        val st by tenantVm.payments.collectAsStateWithLifecycle()
        st
    } else UiState.Success(emptyList())
    val landlordScannedDocsState = if (landlordVm != null) {
        val st by landlordVm.scannedDocuments.collectAsStateWithLifecycle()
        st
    } else UiState.Success(emptyList())
    val tenantScannedDocsState = if (tenantVm != null) {
        val st by tenantVm.scannedDocuments.collectAsStateWithLifecycle()
        st
    } else UiState.Success(emptyList())
    val standaloneAccountDocs by remember(documentRepo, uid, collectLandlord, collectTenant) {
        if (!collectLandlord && !collectTenant) documentRepo.observeAccountVaultDocuments(uid)
        else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    var standaloneOcrState by remember(uid) { mutableStateOf<ScanOcrUiState>(ScanOcrUiState.Idle) }
    var standaloneOcrJob by remember(uid) { mutableStateOf<Job?>(null) }
    var standaloneBusy by remember(uid) { mutableStateOf(false) }

    val allMpesaReceipts = (mpesaReceiptsState as? UiState.Success)?.data ?: emptyList()
    val landlordPaymentList = (landlordPaymentsState as? UiState.Success)?.data ?: emptyList()
    val landlordInvoiceList = (landlordInvoicesState as? UiState.Success)?.data ?: emptyList()
    val landlordLeaseList = (landlordLeases as? UiState.Success)?.data ?: emptyList()
    val tenantPaymentList = (tenantPaymentsState as? UiState.Success)?.data ?: emptyList()
    val landlordScannedDocsList = (landlordScannedDocsState as? UiState.Success)?.data ?: emptyList()
    val tenantScannedDocsList = (tenantScannedDocsState as? UiState.Success)?.data ?: emptyList()
    val accountVaultDocCount = remember(
        activeRole,
        landlordScannedDocsList,
        tenantScannedDocsList,
        standaloneAccountDocs
    ) {
        when {
            collectLandlord -> landlordScannedDocsList.count { it.isAccountVault() }
            collectTenant -> tenantScannedDocsList.count { it.isAccountVault() }
            else -> standaloneAccountDocs.size
        }
    }

    val stagedMpesaEvaluations = remember(allMpesaReceipts, landlordPaymentList, landlordLeaseList, activeRole) {
        if (activeRole == UserRole.LANDLORD || activeRole == UserRole.PROPERTY_MANAGER) {
            MpesaReceiptMatcher.evaluateAllForLandlord(allMpesaReceipts, landlordPaymentList, landlordLeaseList)
        } else {
            emptyList()
        }
    }
    val tenantAutofillCandidates = remember(allMpesaReceipts, tenantPaymentList, activeRole) {
        if (activeRole == UserRole.TENANT) {
            MpesaReceiptMatcher.filterTenantAutofillCandidates(allMpesaReceipts, tenantPaymentList)
        } else {
            emptyList()
        }
    }

    val incomingInvitesState by authViewModel.incomingInvites.collectAsStateWithLifecycle()
    val orgInvitesState = if (collectLandlord) {
        val st by authViewModel.orgInvites.collectAsStateWithLifecycle()
        st
    } else UiState.Success(emptyList())
    val incomingInvites = (incomingInvitesState as? UiState.Success)?.data ?: emptyList()
    val orgInvites = (orgInvitesState as? UiState.Success)?.data ?: emptyList()
    val pendingInviteCount = remember(incomingInvites) {
        incomingInvites.count { it.statusEnum() == InviteStatus.PENDING }
    }

    val availableRoles = remember(profile, authViewModel.isBootstrappedAdmin) {
        PermissionPolicy.assignableRolesForProfile(profile, authViewModel.isBootstrappedAdmin)
    }
    val canCreateProperty = activeRole == UserRole.LANDLORD || activeRole == UserRole.ADMIN

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val hazeState = remember { HazeState() }
        val dashboardEntranceRegistry = remember(uid, activeRole) { DashboardEntranceRegistry() }
        val density = LocalDensity.current
        var topBarHeightPx by remember { mutableIntStateOf(0) }
        var bottomDockHeightPx by remember { mutableIntStateOf(0) }
        val showBottomDock = !useRail && !showNotificationsOverlay && !showPaymentMethodsOverlay && !showMpesaReconcileOverlay
        val showNavRail = useRail && !showNotificationsOverlay && !showPaymentMethodsOverlay && !showMpesaReconcileOverlay

        val fallbackTopInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp
        val fallbackBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
            if (showBottomDock) 86.dp else 12.dp
        val topOverlayPadding = if (topBarHeightPx > 0) with(density) { topBarHeightPx.toDp() } else fallbackTopInset
        val bottomOverlayPadding = if (!showBottomDock) {
            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        } else if (bottomDockHeightPx > 0) {
            with(density) { bottomDockHeightPx.toDp() }
        } else {
            fallbackBottomInset
        }
        val chromePadding = PaddingValues(top = topOverlayPadding, bottom = bottomOverlayPadding)
        val isFullBleedDashboardRoute = !showMpesaReconcileOverlay &&
            !showPaymentMethodsOverlay &&
            !showNotificationsOverlay &&
            (currentRoute == "overview" || currentRoute == "tenant_home")

        val topBarTitle = when {
            showMpesaReconcileOverlay -> "M-Pesa SMS Auto-Verify"
            showPaymentMethodsOverlay -> "Payment Methods"
            showNotificationsOverlay -> "Notifications"
            else -> "RentFlow"
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
        ) {
            RentFlowAtmosphereBackdrop(modifier = Modifier.fillMaxSize())

            CompositionLocalProvider(
                LocalHazeState provides hazeState,
                LocalFloatingChromePadding provides chromePadding,
                LocalDashboardEntranceRegistry provides dashboardEntranceRegistry
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (showNavRail) {
                        Spacer(Modifier.width(96.dp))
                    }

                    Box(
                        modifier = Modifier.weight(1f).fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentPaddingModifier = if (isFullBleedDashboardRoute) {
                            Modifier
                        } else {
                            Modifier.padding(chromePadding)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 960.dp)
                                .then(contentPaddingModifier)
                        ) {
                        if (showMpesaReconcileOverlay) {
                            mpesaReconcileVm?.let { reconciler ->
                                MpesaReconcileScreen(
                                    evaluations = stagedMpesaEvaluations,
                                    leases = landlordLeaseList,
                                    autoCaptureEnabled = mpesaCapturePrefs.autoCaptureEnabled,
                                    listenerEnabled = mpesaListenerEnabled,
                                    isBusy = mpesaReconcileBusy,
                                    onToggleAutoCapture = { reconciler.setAutoCaptureEnabled(it) },
                                    onOpenNotificationSettings = {
                                        MpesaCapturePreferencesRepository.openNotificationListenerSettings(context)
                                    },
                                    onStageSmsBatch = { rawBatch, onDone ->
                                        reconciler.stageSmsText(rawBatch, MpesaCaptureSource.MANUAL_PASTE) {
                                            onDone()
                                        }
                                    },
                                    onApproveMatched = { eval ->
                                        reconciler.approveMatchedReceipt(
                                            evaluation = eval,
                                            invoices = landlordInvoiceList,
                                            actorName = profile.fullName
                                        )
                                    },
                                    onReconcileToLease = { receipt, lease ->
                                        reconciler.reconcileUnmatchedToLease(
                                            receipt = receipt,
                                            lease = lease,
                                            invoices = landlordInvoiceList,
                                            actorName = profile.fullName
                                        )
                                    },
                                    onMarkAlreadyVerified = { eval ->
                                        reconciler.markAlreadyVerifiedReconciled(eval)
                                    },
                                    onDismissReceipt = { receipt ->
                                        reconciler.dismissReceipt(receipt)
                                    },
                                    onReopenReceipt = { receipt ->
                                        reconciler.reopenReceipt(receipt)
                                    },
                                    onBack = { showMpesaReconcileOverlay = false }
                                )
                            }
                        } else if (showPaymentMethodsOverlay) {
                            paymentMethodVm?.let { pmVm ->
                                PaymentMethodSelectionScreen(
                                    methodsState = paymentMethodsState,
                                    selectedMethodId = selectedPaymentMethodId,
                                    userRole = activeRole,
                                    propertySuggestions = propertyMpesaSuggestions,
                                    isBusy = paymentMethodBusy,
                                    onBack = { showPaymentMethodsOverlay = false },
                                    onSelectMethod = { pmVm.selectMethod(it.id) },
                                    onConfirmUseMethod = { chosen ->
                                        pmVm.selectMethod(chosen.id)
                                        showPaymentMethodsOverlay = false
                                    },
                                    onSaveMethod = { existingId, label, channel, scope, pb, acct, till, phone, bankName, bankAcct, makeDef, smsVer, smsRef, onDone ->
                                        pmVm.saveMethod(
                                            existingMethodId = existingId,
                                            label = label,
                                            channelType = channel,
                                            roleScope = scope,
                                            paybillNumber = pb,
                                            accountReference = acct,
                                            tillNumber = till,
                                            phoneNumber = phone,
                                            bankName = bankName,
                                            bankAccountNumber = bankAcct,
                                            defaultMethod = makeDef,
                                            smsVerified = smsVer,
                                            smsSampleRef = smsRef
                                        ) {
                                            onDone()
                                        }
                                    },
                                    onSetDefaultMethod = { pmVm.setDefaultMethod(it) },
                                    onDeleteMethod = { pmVm.deleteMethod(it) }
                                )
                            }
                        } else if (showNotificationsOverlay) {
                            NotificationsScreen(opsViewModel = opsVm)
                        } else {
                            when (currentRoute) {
                                "overview" -> landlordVm?.let { lVm ->
                                    LandlordDashboardScreen(
                                        viewModel = lVm,
                                        organizations = organizations,
                                        onNavigatePortfolio = { currentRoute = "portfolio" },
                                        onNavigateFinance = { currentRoute = "finance" },
                                        onNavigateOperations = { currentRoute = "operations" },
                                        onOpenCreateOrg = { if (canCreateProperty) showCreateOrgDialog = true else currentRoute = "portfolio" },
                                        onOpenAddProperty = {
                                            if (!canCreateProperty) currentRoute = "portfolio"
                                            else if (organizations.isEmpty()) showCreateOrgDialog = true
                                            else {
                                                triggerAddProperty = true
                                                currentRoute = "portfolio"
                                            }
                                        },
                                        canCreateProperty = canCreateProperty,
                                        onOpenDocumentScanner = { showGlobalAccountScanner = true },
                                        onOpenAccountVault = { showGlobalAccountVault = true },
                                        onOpenPortfolioMap = {
                                            triggerOpenPortfolioMap = true
                                            currentRoute = "portfolio"
                                        }
                                    )
                                }
                                "portfolio" -> landlordVm?.let { lVm ->
                                    LandlordPortfolioScreen(
                                        viewModel = lVm,
                                        currentUser = profile,
                                        organizations = organizations,
                                        onCreateOrgRequest = { showCreateOrgDialog = true },
                                        openAddPropertyImmediately = triggerAddProperty,
                                        onConsumeAddPropertyTrigger = { triggerAddProperty = false },
                                        activeOrganization = activeOrganization,
                                        orgInvites = orgInvites,
                                        onCreateRoleInvite = { org, email, role, propertyIds, onSuccess ->
                                            authViewModel.createRoleInvite(
                                                org = org,
                                                inviteeEmail = email,
                                                role = role,
                                                inviterName = profile.fullName,
                                                propertyIds = propertyIds,
                                                onSuccess = onSuccess
                                            )
                                        },
                                        onRevokeRoleInvite = { invite ->
                                            authViewModel.revokeRoleInvite(invite, profile.fullName)
                                        },
                                        isRecentlyAuthenticated = { authViewModel.isRecentlySignedIn() },
                                        onReauthenticate = { ctx -> authViewModel.verifyRecentGoogleAuth(ctx) },
                                        deepLinkTarget = activePortfolioDeepLink,
                                        onConsumeDeepLinkTarget = { activePortfolioDeepLink = null },
                                        openPropertiesMapImmediately = triggerOpenPortfolioMap,
                                        onConsumePropertiesMapTrigger = { triggerOpenPortfolioMap = false }
                                    )
                                }
                                "finance" -> if (landlordVm != null && paymentMethodVm != null) {
                                    LandlordFinanceScreen(
                                        viewModel = landlordVm,
                                        currentUser = profile,
                                        paymentMethodViewModel = paymentMethodVm,
                                        onOpenPaymentMethods = { showPaymentMethodsOverlay = true },
                                        stagedMpesaEvaluations = stagedMpesaEvaluations,
                                        mpesaReconcileBusy = mpesaReconcileBusy,
                                        onOpenMpesaReconcile = { showMpesaReconcileOverlay = true },
                                        onStageMpesaSmsText = { rawSms, onDone ->
                                            val reconciler = mpesaReconcileVm
                                            if (reconciler != null) {
                                                reconciler.stageSmsText(rawSms, MpesaCaptureSource.MANUAL_PASTE) {
                                                    onDone()
                                                }
                                            } else {
                                                onDone()
                                            }
                                        },
                                        isRecentlyAuthenticated = { authViewModel.isRecentlySignedIn() },
                                        onReauthenticate = { ctx -> authViewModel.verifyRecentGoogleAuth(ctx) },
                                        openRecordPaymentImmediately = triggerRecordPayment,
                                        onConsumeRecordPaymentTrigger = { triggerRecordPayment = false },
                                        openRecordExpenseImmediately = triggerRecordExpense,
                                        onConsumeRecordExpenseTrigger = { triggerRecordExpense = false }
                                    )
                                }
                                "operations" -> landlordVm?.let { lVm ->
                                    LandlordOperationsScreen(
                                        landlordViewModel = lVm,
                                        opsViewModel = opsVm,
                                        currentUser = profile,
                                        openCreateMaintenanceImmediately = triggerCreateMaint,
                                        onConsumeCreateMaintenanceTrigger = { triggerCreateMaint = false },
                                        openAnnouncementImmediately = triggerNewAnnouncement,
                                        onConsumeAnnouncementTrigger = { triggerNewAnnouncement = false }
                                    )
                                }
                                "more" -> Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        FilterChip(selected = moreSubTab == 0, onClick = { moreSubTab = 0 }, label = { Text("Profile & Settings") })
                                        FilterChip(selected = moreSubTab == 1, onClick = { moreSubTab = 1 }, label = { Text("Public Listings") })
                                    }
                                    if (moreSubTab == 0) {
                                        ProfileSettingsScreen(
                                            authViewModel = authViewModel,
                                            opsViewModel = opsVm,
                                            currentUser = profile,
                                            currentTheme = currentTheme,
                                            onThemeChange = onThemeChange,
                                            onSignOut = onSignOut,
                                            incomingInvites = incomingInvites,
                                            onAcceptInvite = { invite -> authViewModel.acceptRoleInvite(invite, profile) },
                                            onDeclineInvite = { invite -> authViewModel.declineRoleInvite(invite, profile.fullName) },
                                            securityPrefs = securityPrefs,
                                            biometricAvailability = biometricAvailability,
                                            onToggleBiometricLock = onToggleBiometricLock,
                                            onToggleScreenPrivacy = onToggleScreenPrivacy,
                                            onSessionTimeoutChange = onSessionTimeoutChange,
                                            savedMethodsCount = savedMethodsCount,
                                            onOpenPaymentMethods = { showPaymentMethodsOverlay = true },
                                            mpesaAutoCaptureEnabled = mpesaCapturePrefs.autoCaptureEnabled,
                                            mpesaListenerEnabled = mpesaListenerEnabled,
                                            onToggleMpesaAutoCapture = { mpesaReconcileVm?.setAutoCaptureEnabled(it) },
                                            onOpenMpesaListenerSettings = {
                                                MpesaCapturePreferencesRepository.openNotificationListenerSettings(context)
                                            },
                                            onOpenMpesaReconcile = { showMpesaReconcileOverlay = true },
                                            onClearAllLocalStateAfterAccountDeletion = {
                                                RentReminderScheduler.cancelAllTenantScheduledReminders(context.applicationContext)
                                                onClearAppLockOnSignOut()
                                            },
                                            exportOrganizations = organizations,
                                            exportPaymentMethods = (paymentMethodsState as? UiState.Success)?.data ?: emptyList(),
                                            exportMpesaReceipts = allMpesaReceipts,
                                            exportLeases = knownLeases,
                                            accountVaultDocCount = accountVaultDocCount,
                                            onOpenAccountVault = { showGlobalAccountVault = true },
                                            onOpenAccountScanner = { showGlobalAccountScanner = true }
                                        )
                                    } else {
                                        discoveryVm?.let { dVm ->
                                            PropertyDiscoveryScreen(viewModel = dVm, currentUser = profile, isPublicMode = false)
                                        }
                                    }
                                }

                                "tenant_home" -> tenantVm?.let { tVm ->
                                    TenantDashboardScreen(
                                        viewModel = tVm,
                                        currentUser = profile,
                                        onNavigatePayRent = { currentRoute = "tenant_pay" },
                                        onNavigatePayInvoice = { invoiceId ->
                                            activeTenantPayDeepLink = PushDeepLink(
                                                targetRoute = NotificationHelper.ROUTE_TENANT_PAY,
                                                targetTab = NotificationHelper.TAB_TENANT_INVOICES,
                                                invoiceId = invoiceId
                                            )
                                            currentRoute = "tenant_pay"
                                        },
                                        onNavigateMaintenance = { currentRoute = "tenant_repairs" },
                                        onNavigateDiscovery = { currentRoute = "discover" },
                                        deepLinkTarget = activeTenantHomeDeepLink,
                                        onConsumeDeepLinkTarget = { activeTenantHomeDeepLink = null },
                                        onOpenQrScanner = { showTenantQrScanner = true }
                                    )
                                }
                                "tenant_pay" -> if (tenantVm != null && paymentMethodVm != null) {
                                    TenantPaymentsScreen(
                                        viewModel = tenantVm,
                                        currentUser = profile,
                                        paymentMethodViewModel = paymentMethodVm,
                                        onOpenPaymentMethods = { showPaymentMethodsOverlay = true },
                                        detectedMpesaReceipts = tenantAutofillCandidates,
                                        initialPrefilledReceipt = prefilledTenantReceipt,
                                        onConsumePrefilledReceipt = { prefilledTenantReceipt = null },
                                        deepLinkTarget = activeTenantPayDeepLink,
                                        onConsumeDeepLinkTarget = { activeTenantPayDeepLink = null },
                                        onReceiptSubmittedForPayment = { receipt, paymentId, leaseId ->
                                            mpesaReconcileVm?.markTenantReceiptSubmitted(receipt, paymentId, leaseId)
                                        },
                                        onDismissDetectedReceipt = { receipt ->
                                            mpesaReconcileVm?.dismissReceipt(receipt)
                                        },
                                        onOpenQrScanner = { showTenantQrScanner = true },
                                        initialQrNotice = prefilledTenantQrNotice,
                                        onConsumeQrNotice = { prefilledTenantQrNotice = null },
                                        openPayDialogImmediately = triggerTenantPayRent,
                                        onConsumePayDialogTrigger = { triggerTenantPayRent = false }
                                    )
                                }
                                "tenant_repairs" -> tenantVm?.let { tVm ->
                                    TenantMaintenanceScreen(
                                        viewModel = tVm,
                                        currentUser = profile,
                                        openCreateDialogImmediately = triggerTenantNewTicket,
                                        onConsumeCreateDialogTrigger = { triggerTenantNewTicket = false },
                                        initialScanPrefill = pendingMaintenanceScanPrefill,
                                        onConsumeScanPrefill = { pendingMaintenanceScanPrefill = null }
                                    )
                                }
                                "discover" -> discoveryVm?.let { dVm ->
                                    PropertyDiscoveryScreen(viewModel = dVm, currentUser = profile, isPublicMode = false)
                                }
                                "inbox_profile" -> Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        FilterChip(selected = tenantAccountSubTab == 0, onClick = { tenantAccountSubTab = 0 }, label = { Text("Profile") })
                                        FilterChip(selected = tenantAccountSubTab == 1, onClick = { tenantAccountSubTab = 1 }, label = { Text("Messages") })
                                    }
                                    if (tenantAccountSubTab == 0) {
                                        ProfileSettingsScreen(
                                            authViewModel = authViewModel,
                                            opsViewModel = opsVm,
                                            currentUser = profile,
                                            currentTheme = currentTheme,
                                            onThemeChange = onThemeChange,
                                            onSignOut = onSignOut,
                                            incomingInvites = incomingInvites,
                                            onAcceptInvite = { invite -> authViewModel.acceptRoleInvite(invite, profile) },
                                            onDeclineInvite = { invite -> authViewModel.declineRoleInvite(invite, profile.fullName) },
                                            securityPrefs = securityPrefs,
                                            biometricAvailability = biometricAvailability,
                                            onToggleBiometricLock = onToggleBiometricLock,
                                            onToggleScreenPrivacy = onToggleScreenPrivacy,
                                            onSessionTimeoutChange = onSessionTimeoutChange,
                                            savedMethodsCount = savedMethodsCount,
                                            onOpenPaymentMethods = { showPaymentMethodsOverlay = true },
                                            mpesaAutoCaptureEnabled = mpesaCapturePrefs.autoCaptureEnabled,
                                            mpesaListenerEnabled = mpesaListenerEnabled,
                                            onToggleMpesaAutoCapture = { mpesaReconcileVm?.setAutoCaptureEnabled(it) },
                                            onOpenMpesaListenerSettings = {
                                                MpesaCapturePreferencesRepository.openNotificationListenerSettings(context)
                                            },
                                            rentReminderScheduleSummary = nextTenantReminderSummary,
                                            onClearAllLocalStateAfterAccountDeletion = {
                                                RentReminderScheduler.cancelAllTenantScheduledReminders(context.applicationContext)
                                                onClearAppLockOnSignOut()
                                            },
                                            exportOrganizations = organizations,
                                            exportPaymentMethods = (paymentMethodsState as? UiState.Success)?.data ?: emptyList(),
                                            exportMpesaReceipts = allMpesaReceipts,
                                            exportLeases = knownLeases,
                                            accountVaultDocCount = accountVaultDocCount,
                                            onOpenAccountVault = { showGlobalAccountVault = true },
                                            onOpenAccountScanner = { showGlobalAccountScanner = true }
                                        )
                                    } else {
                                        ConversationsScreen(opsViewModel = opsVm, currentUser = profile, knownLeases = knownLeases)
                                    }
                                }

                                "staff_jobs" -> StaffMaintenanceQueueScreen(
                                    opsViewModel = opsVm,
                                    openNextTaskImmediately = triggerStaffNextTask,
                                    onConsumeNextTaskTrigger = { triggerStaffNextTask = false },
                                    onNoOpenTaskAvailable = {
                                        appScope.launch {
                                            snackbarHostState.showSnackbar("All assigned repair jobs are already up to date.")
                                        }
                                    }
                                )
                                "messages" -> ConversationsScreen(opsViewModel = opsVm, currentUser = profile, knownLeases = knownLeases)
                                "notifications" -> NotificationsScreen(opsViewModel = opsVm)
                                "profile" -> ProfileSettingsScreen(
                                    authViewModel = authViewModel,
                                    opsViewModel = opsVm,
                                    currentUser = profile,
                                    currentTheme = currentTheme,
                                    onThemeChange = onThemeChange,
                                    onSignOut = onSignOut,
                                    incomingInvites = incomingInvites,
                                    onAcceptInvite = { invite -> authViewModel.acceptRoleInvite(invite, profile) },
                                    onDeclineInvite = { invite -> authViewModel.declineRoleInvite(invite, profile.fullName) },
                                    securityPrefs = securityPrefs,
                                    biometricAvailability = biometricAvailability,
                                    onToggleBiometricLock = onToggleBiometricLock,
                                    onToggleScreenPrivacy = onToggleScreenPrivacy,
                                    onSessionTimeoutChange = onSessionTimeoutChange,
                                    savedMethodsCount = savedMethodsCount,
                                    onOpenPaymentMethods = { showPaymentMethodsOverlay = true },
                                    mpesaAutoCaptureEnabled = mpesaCapturePrefs.autoCaptureEnabled,
                                    mpesaListenerEnabled = mpesaListenerEnabled,
                                    onToggleMpesaAutoCapture = { mpesaReconcileVm?.setAutoCaptureEnabled(it) },
                                    onOpenMpesaListenerSettings = {
                                        MpesaCapturePreferencesRepository.openNotificationListenerSettings(context)
                                    },
                                    onClearAllLocalStateAfterAccountDeletion = {
                                        RentReminderScheduler.cancelAllTenantScheduledReminders(context.applicationContext)
                                        onClearAppLockOnSignOut()
                                    },
                                    exportOrganizations = organizations,
                                    exportPaymentMethods = (paymentMethodsState as? UiState.Success)?.data ?: emptyList(),
                                    exportMpesaReceipts = allMpesaReceipts,
                                    exportLeases = knownLeases,
                                    accountVaultDocCount = accountVaultDocCount,
                                    onOpenAccountVault = { showGlobalAccountVault = true },
                                    onOpenAccountScanner = { showGlobalAccountScanner = true }
                                )

                                "admin_hub" -> adminVm?.let { aVm ->
                                    AdminPortalScreen(
                                        adminViewModel = aVm,
                                        initialSection = 0,
                                        actorName = profile.fullName,
                                        isRecentlyAuthenticated = { authViewModel.isRecentlySignedIn() },
                                        onReauthenticate = { ctx -> authViewModel.verifyRecentGoogleAuth(ctx) },
                                        requestedTab = requestedAdminTab,
                                        onConsumeRequestedTab = { requestedAdminTab = null }
                                    )
                                }
                                "admin_issues" -> adminVm?.let { aVm ->
                                    AdminPortalScreen(
                                        adminViewModel = aVm,
                                        initialSection = 2,
                                        actorName = profile.fullName,
                                        isRecentlyAuthenticated = { authViewModel.isRecentlySignedIn() },
                                        onReauthenticate = { ctx -> authViewModel.verifyRecentGoogleAuth(ctx) }
                                    )
                                }
                                "admin_audit" -> adminVm?.let { aVm ->
                                    AdminPortalScreen(
                                        adminViewModel = aVm,
                                        initialSection = 3,
                                        actorName = profile.fullName,
                                        isRecentlyAuthenticated = { authViewModel.isRecentlySignedIn() },
                                        onReauthenticate = { ctx -> authViewModel.verifyRecentGoogleAuth(ctx) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        RentFlowFrostedTopBar(
            title = topBarTitle,
            activeRole = activeRole,
            activeOrganization = activeOrganization,
            availableRoles = availableRoles,
            pendingInviteCount = pendingInviteCount,
            unreadNotificationCount = unreadCount,
            roleMenuExpanded = roleMenuExpanded,
            onRoleMenuExpandedChange = { roleMenuExpanded = it },
            onSelectRole = { role ->
                showNotificationsOverlay = false
                showMpesaReconcileOverlay = false
                authViewModel.switchRole(role, profile.roles, profile.fullName)
            },
            onOpenPendingInvites = {
                showNotificationsOverlay = false
                moreSubTab = 0
                tenantAccountSubTab = 0
                currentRoute = when (activeRole) {
                    UserRole.LANDLORD, UserRole.PROPERTY_MANAGER -> "more"
                    UserRole.TENANT -> "inbox_profile"
                    UserRole.MAINTENANCE_STAFF, UserRole.ADMIN -> "profile"
                }
            },
            onToggleNotifications = { showNotificationsOverlay = !showNotificationsOverlay },
            hazeState = hazeState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { topBarHeightPx = it.height }
        )

        if (showNavRail) {
            RentFlowFrostedNavigationRail(
                items = navItems,
                currentRoute = currentRoute,
                onSelectRoute = { currentRoute = it },
                hazeState = hazeState,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(top = topOverlayPadding)
            )
        }

        if (showBottomDock) {
            RentFlowFloatingPillDock(
                items = navItems,
                currentRoute = currentRoute,
                onSelectRoute = { currentRoute = it },
                hazeState = hazeState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { bottomDockHeightPx = it.height }
            )
        }

        val showDashboardFab = !showNotificationsOverlay &&
            !showPaymentMethodsOverlay &&
            !showMpesaReconcileOverlay &&
            currentRoute in listOf("overview", "tenant_home", "staff_jobs", "admin_hub")

        if (showDashboardFab) {
            val activeProps = ((landlordPropertiesState as? UiState.Success)?.data ?: emptyList()).filter { !it.archived }
            val activeUnits = (landlordUnitsState as? UiState.Success)?.data ?: emptyList()
            val hasTenantLease = tenantActiveLease != null || tenantLinkedLeases.isNotEmpty() || knownLeases.isNotEmpty()
            val dashboardFabActions = remember(
                activeRole,
                canCreateProperty,
                organizations.size,
                activeProps.size,
                activeUnits.size,
                hasTenantLease
            ) {
                when (activeRole) {
                    UserRole.LANDLORD -> listOf(
                        DashboardFabAction(
                            id = "add_property",
                            label = "Add New Property",
                            subtitle = if (organizations.isEmpty()) "Create an organization workspace first" else "Register a building and units",
                            icon = Icons.Filled.AddHomeWork,
                            onClick = {
                                if (organizations.isEmpty()) {
                                    showCreateOrgDialog = true
                                } else {
                                    triggerAddProperty = true
                                    currentRoute = "portfolio"
                                }
                            }
                        ),
                        DashboardFabAction(
                            id = "portfolio_map",
                            label = "Portfolio Map",
                            subtitle = "View properties & unit vacancies on map",
                            icon = Icons.Filled.LocationOn,
                            onClick = {
                                triggerOpenPortfolioMap = true
                                currentRoute = "portfolio"
                            }
                        ),
                        DashboardFabAction(
                            id = "create_org",
                            label = "Create Organization",
                            subtitle = "Add a new portfolio group",
                            icon = Icons.Filled.Business,
                            onClick = { showCreateOrgDialog = true }
                        ),
                        DashboardFabAction(
                            id = "record_payment",
                            label = "Record Payment",
                            subtitle = "Log tenant rent or M-Pesa receipt",
                            icon = Icons.Filled.Payments,
                            onClick = {
                                triggerRecordPayment = true
                                currentRoute = "finance"
                            }
                        ),
                        DashboardFabAction(
                            id = "log_expense",
                            label = "Log Expense",
                            subtitle = "Track repair or operating bills",
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            onClick = {
                                triggerRecordExpense = true
                                currentRoute = "finance"
                            }
                        ),
                        DashboardFabAction(
                            id = "post_announcement",
                            label = "Post Announcement",
                            subtitle = if (activeProps.isEmpty()) "Requires at least one property" else "Broadcast notice to tenants",
                            icon = Icons.Filled.Campaign,
                            onClick = {
                                if (activeProps.isEmpty()) {
                                    appScope.launch {
                                        snackbarHostState.showSnackbar("Add a property first before posting an announcement.")
                                    }
                                } else {
                                    triggerNewAnnouncement = true
                                    currentRoute = "operations"
                                }
                            }
                        ),
                        DashboardFabAction(
                            id = "scan_document",
                            label = "Scan Lease / Receipt",
                            subtitle = "Digitize documents with ML Kit OCR",
                            icon = Icons.Filled.DocumentScanner,
                            onClick = { showGlobalAccountScanner = true }
                        ),
                        DashboardFabAction(
                            id = "open_account_vault",
                            label = "Account Vault",
                            subtitle = "View stored leases & receipts",
                            icon = Icons.Filled.FolderOpen,
                            onClick = { showGlobalAccountVault = true }
                        )
                    )
                    UserRole.PROPERTY_MANAGER -> listOf(
                        DashboardFabAction(
                            id = "log_maintenance",
                            label = "Log Maintenance Ticket",
                            subtitle = if (activeUnits.isEmpty()) "Requires an assigned unit" else "Create a unit repair ticket",
                            icon = Icons.Filled.Build,
                            onClick = {
                                if (activeUnits.isEmpty()) {
                                    appScope.launch {
                                        snackbarHostState.showSnackbar("No units available yet. Ask your landlord to assign properties.")
                                    }
                                } else {
                                    triggerCreateMaint = true
                                    currentRoute = "operations"
                                }
                            }
                        ),
                        DashboardFabAction(
                            id = "record_payment",
                            label = "Record Payment",
                            subtitle = "Log tenant rent or M-Pesa receipt",
                            icon = Icons.Filled.Payments,
                            onClick = {
                                triggerRecordPayment = true
                                currentRoute = "finance"
                            }
                        ),
                        DashboardFabAction(
                            id = "log_expense",
                            label = "Log Expense",
                            subtitle = "Track repair or operating bills",
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            onClick = {
                                triggerRecordExpense = true
                                currentRoute = "finance"
                            }
                        ),
                        DashboardFabAction(
                            id = "post_announcement",
                            label = "Post Announcement",
                            subtitle = if (activeProps.isEmpty()) "Requires an assigned property" else "Broadcast notice to residents",
                            icon = Icons.Filled.Campaign,
                            onClick = {
                                if (activeProps.isEmpty()) {
                                    appScope.launch {
                                        snackbarHostState.showSnackbar("No properties assigned yet for announcements.")
                                    }
                                } else {
                                    triggerNewAnnouncement = true
                                    currentRoute = "operations"
                                }
                            }
                        ),
                        DashboardFabAction(
                            id = "scan_document",
                            label = "Scan Lease / Receipt",
                            subtitle = "Digitize documents with ML Kit OCR",
                            icon = Icons.Filled.DocumentScanner,
                            onClick = { showGlobalAccountScanner = true }
                        ),
                        DashboardFabAction(
                            id = "open_account_vault",
                            label = "Account Vault",
                            subtitle = "View stored leases & receipts",
                            icon = Icons.Filled.FolderOpen,
                            onClick = { showGlobalAccountVault = true }
                        )
                    )
                    UserRole.TENANT -> listOf(
                        DashboardFabAction(
                            id = "pay_rent",
                            label = "Pay Rent",
                            subtitle = if (hasTenantLease) "Submit payment or M-Pesa receipt" else "Requires an active linked lease",
                            icon = Icons.Filled.Payments,
                            onClick = {
                                if (hasTenantLease) {
                                    triggerTenantPayRent = true
                                    currentRoute = "tenant_pay"
                                } else {
                                    appScope.launch {
                                        snackbarHostState.showSnackbar("Link an active lease with your landlord to submit rent payments.")
                                    }
                                }
                            }
                        ),
                        DashboardFabAction(
                            id = "submit_ticket",
                            label = "Submit New Ticket",
                            subtitle = if (hasTenantLease) "Report a repair or unit issue" else "Requires an active linked lease",
                            icon = Icons.Filled.Build,
                            onClick = {
                                if (hasTenantLease) {
                                    triggerTenantNewTicket = true
                                    currentRoute = "tenant_repairs"
                                } else {
                                    appScope.launch {
                                        snackbarHostState.showSnackbar("Link an active lease first to submit maintenance tickets.")
                                    }
                                }
                            }
                        ),
                        DashboardFabAction(
                            id = "scan_qr",
                            label = "Scan Property QR",
                            subtitle = "Repairs, property hub, or M-Pesa QRs",
                            icon = Icons.Filled.QrCodeScanner,
                            onClick = { showTenantQrScanner = true }
                        ),
                        DashboardFabAction(
                            id = "scan_document",
                            label = "Scan Lease / Receipt",
                            subtitle = "ML Kit document scanner & OCR",
                            icon = Icons.Filled.DocumentScanner,
                            onClick = { showGlobalAccountScanner = true }
                        ),
                        DashboardFabAction(
                            id = "open_account_vault",
                            label = "Account Vault",
                            subtitle = "Personal leases & payment slips",
                            icon = Icons.Filled.FolderOpen,
                            onClick = { showGlobalAccountVault = true }
                        ),
                        DashboardFabAction(
                            id = "browse_rentals",
                            label = "Browse Rentals",
                            subtitle = "Explore verified available units",
                            icon = Icons.Filled.Search,
                            onClick = { currentRoute = "discover" }
                        )
                    )
                    UserRole.MAINTENANCE_STAFF -> listOf(
                        DashboardFabAction(
                            id = "update_next_job",
                            label = "Update Next Open Job",
                            subtitle = "Jump straight into active repair task",
                            icon = Icons.Filled.TaskAlt,
                            onClick = { triggerStaffNextTask = true }
                        ),
                        DashboardFabAction(
                            id = "team_messages",
                            label = "Team Messages",
                            subtitle = "Message landlords or residents",
                            icon = Icons.AutoMirrored.Filled.Chat,
                            onClick = { currentRoute = "messages" }
                        ),
                        DashboardFabAction(
                            id = "job_alerts",
                            label = "Job Alerts",
                            subtitle = "Review repair notifications",
                            icon = Icons.Filled.Notifications,
                            onClick = { currentRoute = "notifications" }
                        )
                    )
                    UserRole.ADMIN -> listOf(
                        DashboardFabAction(
                            id = "review_kyc_queue",
                            label = "Review KYC Queue",
                            subtitle = "Approve ID & ownership scans",
                            icon = Icons.Filled.Badge,
                            onClick = { requestedAdminTab = 4 }
                        ),
                        DashboardFabAction(
                            id = "verify_landlords",
                            label = "Verify Landlords",
                            subtitle = "Review landlord organizations",
                            icon = Icons.Filled.VerifiedUser,
                            onClick = { requestedAdminTab = 1 }
                        ),
                        DashboardFabAction(
                            id = "triage_issues",
                            label = "Triage Reported Issues",
                            subtitle = "Resolve flagged support tickets",
                            icon = Icons.Filled.ReportProblem,
                            onClick = { requestedAdminTab = 2 }
                        ),
                        DashboardFabAction(
                            id = "manage_users",
                            label = "Manage User Roles",
                            subtitle = "Grant or review account roles",
                            icon = Icons.Filled.ManageAccounts,
                            onClick = { requestedAdminTab = 0 }
                        ),
                        DashboardFabAction(
                            id = "view_audit",
                            label = "View Audit Trail",
                            subtitle = "Inspect platform activity logs",
                            icon = Icons.Filled.History,
                            onClick = { requestedAdminTab = 3 }
                        )
                    )
                }
            }

            DashboardFrostedFabMenu(
                roleLabel = activeRole.label,
                actions = dashboardFabActions,
                expanded = fabMenuExpanded,
                onExpandedChange = { fabMenuExpanded = it },
                hazeState = hazeState,
                bottomClearance = bottomOverlayPadding + if (showBottomDock) 0.dp else 12.dp
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomOverlayPadding)
        )
    }

    if (showCreateOrgDialog) {
        var orgName by remember { mutableStateOf("") }
        var dueDay by remember { mutableStateOf("5") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showCreateOrgDialog = false },
            title = { Text("Create Property Organization") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!err.isNullOrBlank()) ErrorBannerCard(err!!)
                    OutlinedTextField(
                        value = orgName,
                        onValueChange = { orgName = it },
                        label = { Text("Portfolio / Company Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dueDay,
                        onValueChange = { dueDay = it },
                        label = { Text("Default Rent Due Day (1-28)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val d = dueDay.toLongOrNull() ?: 5L
                    if (orgName.trim().length < 2) err = "Enter a valid organization name"
                    else {
                        authViewModel.createOrganization(orgName, d.coerceIn(1L, 28L))
                        showCreateOrgDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateOrgDialog = false }) { Text("Cancel") } }
        )
    }

    if (showTenantQrScanner && activeRole == UserRole.TENANT) {
        QrCodeScannerModal(
            onDismiss = { showTenantQrScanner = false },
            onPropertyQrParsed = { parsedPayload ->
                val candidateLeases = tenantLinkedLeases.ifEmpty { listOfNotNull(tenantActiveLease) }
                val candidateUnits = if (tenantActiveUnit != null) {
                    tenantLinkedUnits + (tenantActiveUnit.id to tenantActiveUnit)
                } else {
                    tenantLinkedUnits
                }
                val resolution = PropertyQrCodeParser.resolveForTenant(
                    payload = parsedPayload,
                    leases = candidateLeases,
                    unitsById = candidateUnits,
                    invoices = tenantInvoicesList
                )
                showTenantQrScanner = false
                showNotificationsOverlay = false
                showPaymentMethodsOverlay = false
                showMpesaReconcileOverlay = false
                when {
                    !resolution.isLinkedPropertyMatch -> {
                        activePropertyQrResolution = resolution
                    }
                    parsedPayload.intent == PropertyQrIntent.MAINTENANCE -> {
                        pendingMaintenanceScanPrefill = resolution.maintenancePrefill
                        triggerTenantNewTicket = true
                        currentRoute = "tenant_repairs"
                    }
                    parsedPayload.intent == PropertyQrIntent.PAYMENT -> {
                        prefilledTenantReceipt = null
                        if (resolution.resolvedPaymentNotice != null) {
                            prefilledTenantQrNotice = resolution.resolvedPaymentNotice
                        } else {
                            triggerTenantPayRent = true
                        }
                        currentRoute = "tenant_pay"
                    }
                    else -> {
                        activePropertyQrResolution = resolution
                    }
                }
            }
        )
    }

    activePropertyQrResolution?.let { resolution ->
        PropertyQrHubDialog(
            resolution = resolution,
            onDismiss = { activePropertyQrResolution = null },
            onSubmitMaintenance = {
                activePropertyQrResolution = null
                pendingMaintenanceScanPrefill = resolution.maintenancePrefill
                triggerTenantNewTicket = true
                currentRoute = "tenant_repairs"
            },
            onOpenPaymentPortal = {
                activePropertyQrResolution = null
                prefilledTenantReceipt = null
                if (resolution.resolvedPaymentNotice != null) {
                    prefilledTenantQrNotice = resolution.resolvedPaymentNotice
                } else {
                    triggerTenantPayRent = true
                }
                currentRoute = "tenant_pay"
            },
            onRescan = {
                activePropertyQrResolution = null
                showTenantQrScanner = true
            }
        )
    }

    if (showGlobalAccountVault) {
        when {
            landlordVm != null -> {
                val unitsList = (landlordUnitsState as? UiState.Success)?.data ?: emptyList()
                val receiptsState by landlordVm.paymentReceipts.collectAsStateWithLifecycle()
                val receiptsList = (receiptsState as? UiState.Success)?.data ?: emptyList()
                val annotationsState by landlordVm.activeDocumentAnnotations.collectAsStateWithLifecycle()
                val annotationsList = (annotationsState as? UiState.Success)?.data ?: emptyList()
                val lBusy by landlordVm.busy.collectAsStateWithLifecycle()
                DocumentVaultDialog(
                    title = "Account & Portfolio Document Vault",
                    subtitle = activeOrganization?.name?.let { "$it & Personal Account Storage" } ?: "Personal Account Storage",
                    documents = landlordScannedDocsList,
                    canUpload = true,
                    canDeleteDoc = { doc ->
                        doc.ownerUid == uid || doc.uploadedByUid == uid || activeRole == UserRole.ADMIN
                    },
                    canToggleTenantVisibility = true,
                    isBusy = lBusy,
                    onScanNewDocument = { showGlobalAccountScanner = true },
                    onToggleTenantVisibility = { doc, visible ->
                        landlordVm.updateScannedDocumentMetadata(doc, doc.title, doc.notes, visible)
                    },
                    onDeleteDocument = { doc -> landlordVm.deleteScannedDocument(doc.id) },
                    onDismiss = { showGlobalAccountVault = false },
                    leases = landlordLeaseList,
                    paymentReceipts = receiptsList,
                    payments = landlordPaymentList,
                    invoices = landlordInvoiceList,
                    initialTab = DocumentVaultTab.LEASES,
                    annotations = annotationsList,
                    authorUid = uid,
                    authorName = profile.fullName,
                    authorRole = activeRole,
                    onActivePreviewDocChanged = { docId -> landlordVm.setActiveAnnotatedDocument(docId) },
                    onCreateAnnotation = { annotation -> landlordVm.createDocumentAnnotation(annotation) },
                    onUpdateAnnotation = { existing, noteText, color, excerpt, visibility, participants ->
                        landlordVm.updateDocumentAnnotation(existing, noteText, color, excerpt, visibility, participants)
                    },
                    onDeleteAnnotation = { annotation -> landlordVm.deleteDocumentAnnotation(annotation.id) },
                    onBatchMoveAnnotations = { moves -> landlordVm.batchMoveDocumentAnnotations(moves) },
                    onBatchRecolorAnnotations = { items, color -> landlordVm.batchRecolorDocumentAnnotations(items, color) },
                    onBatchUpdateAnnotationVisibility = { items, visibility, participants ->
                        landlordVm.batchUpdateDocumentAnnotationVisibility(items, visibility, participants)
                    },
                    onBatchDeleteAnnotations = { items -> landlordVm.batchDeleteDocumentAnnotations(items.map { it.id }) }
                )
            }
            tenantVm != null -> {
                val receiptsState by tenantVm.paymentReceipts.collectAsStateWithLifecycle()
                val receiptsList = (receiptsState as? UiState.Success)?.data ?: emptyList()
                val announcementsState by tenantVm.announcements.collectAsStateWithLifecycle()
                val announcementsList = (announcementsState as? UiState.Success)?.data ?: emptyList()
                val annotationsState by tenantVm.activeDocumentAnnotations.collectAsStateWithLifecycle()
                val annotationsList = (annotationsState as? UiState.Success)?.data ?: emptyList()
                val tBusy by tenantVm.busy.collectAsStateWithLifecycle()
                DocumentVaultDialog(
                    title = "Account & Unit Document Vault",
                    subtitle = tenantActiveLease?.let { "${it.propertyName} • Unit ${it.unitNumber} & Account Storage" }
                        ?: "Personal Account Storage",
                    documents = tenantScannedDocsList,
                    canUpload = true,
                    canDeleteDoc = { doc -> doc.uploadedByUid == uid },
                    canToggleTenantVisibility = false,
                    isBusy = tBusy,
                    onScanNewDocument = { showGlobalAccountScanner = true },
                    onToggleTenantVisibility = { _, _ -> },
                    onDeleteDocument = { doc -> tenantVm.deleteScannedDocument(doc.id) },
                    onDismiss = { showGlobalAccountVault = false },
                    preferPreviewSheet = true,
                    leases = tenantLinkedLeases.ifEmpty { listOfNotNull(tenantActiveLease) },
                    paymentReceipts = receiptsList,
                    payments = tenantPaymentList,
                    invoices = tenantInvoicesList,
                    announcements = announcementsList,
                    initialTab = DocumentVaultTab.LEASES,
                    annotations = annotationsList,
                    authorUid = uid,
                    authorName = profile.fullName,
                    authorRole = activeRole,
                    onActivePreviewDocChanged = { docId -> tenantVm.setActiveAnnotatedDocument(docId) },
                    onCreateAnnotation = { annotation -> tenantVm.createDocumentAnnotation(annotation) },
                    onUpdateAnnotation = { existing, noteText, color, excerpt, visibility, participants ->
                        tenantVm.updateDocumentAnnotation(existing, noteText, color, excerpt, visibility, participants)
                    },
                    onDeleteAnnotation = { annotation -> tenantVm.deleteDocumentAnnotation(annotation.id) },
                    onBatchMoveAnnotations = { moves -> tenantVm.batchMoveDocumentAnnotations(moves) },
                    onBatchRecolorAnnotations = { items, color -> tenantVm.batchRecolorDocumentAnnotations(items, color) },
                    onBatchUpdateAnnotationVisibility = { items, visibility, participants ->
                        tenantVm.batchUpdateDocumentAnnotationVisibility(items, visibility, participants)
                    },
                    onBatchDeleteAnnotations = { items -> tenantVm.batchDeleteDocumentAnnotations(items.map { it.id }) }
                )
            }
            else -> {
                DocumentVaultDialog(
                    title = "Personal Account Document Vault",
                    subtitle = "Personal Account Storage",
                    documents = standaloneAccountDocs,
                    canUpload = true,
                    canDeleteDoc = { doc -> doc.uploadedByUid == uid || doc.ownerUid == uid },
                    canToggleTenantVisibility = false,
                    isBusy = standaloneBusy,
                    onScanNewDocument = { showGlobalAccountScanner = true },
                    onToggleTenantVisibility = { _, _ -> },
                    onDeleteDocument = { doc ->
                        appScope.launch {
                            standaloneBusy = true
                            documentRepo.deleteDocument(doc.id).onFailure { err ->
                                snackbarHostState.showSnackbar(err.localizedMessage ?: "Failed to delete document.")
                            }
                            standaloneBusy = false
                        }
                    },
                    onDismiss = { showGlobalAccountVault = false },
                    initialTab = DocumentVaultTab.LEASES
                )
            }
        }
    }

    if (showGlobalAccountScanner) {
        when {
            landlordVm != null -> {
                val unitsList = (landlordUnitsState as? UiState.Success)?.data ?: emptyList()
                val defaultUnit = unitsList.firstOrNull()
                val matchedLease = defaultUnit?.let { u ->
                    landlordLeaseList.firstOrNull { it.unitId == u.id && it.statusEnum() == LeaseStatus.ACTIVE }
                }
                val lOcrState by landlordVm.scanOcrState.collectAsStateWithLifecycle()
                DocumentScannerModal(
                    unitLabel = defaultUnit?.let { "${it.propertyName} • Unit ${it.unitNumber}" },
                    tenantLabel = matchedLease?.tenantName,
                    allowedDocumentTypes = DocumentType.entries,
                    accountAllowedDocumentTypes = DocumentType.entries,
                    initialDocumentType = DocumentType.LEASE_AGREEMENT,
                    allowTenantVisibilityToggle = defaultUnit != null,
                    initialTenantVisible = false,
                    allowAccountStorageOption = defaultUnit != null,
                    defaultStorageScope = DocumentStorageScope.ACCOUNT_VAULT,
                    scanOcrState = lOcrState,
                    onExtractWithAi = { bmp, hint -> landlordVm.extractDocumentWithAi(bmp, hint) },
                    onExtractWithMlKit = { bmps, hint -> landlordVm.extractDocumentWithMlKit(bmps, hint) },
                    onClearOcr = { landlordVm.clearDocumentOcr() },
                    onDismiss = { showGlobalAccountScanner = false },
                    onConfirmScan = { payload: PendingScanPayload ->
                        landlordVm.uploadScannedDocument(
                            unit = if (payload.storageScope == DocumentStorageScope.ACCOUNT_VAULT) null else defaultUnit,
                            lease = if (payload.storageScope == DocumentStorageScope.ACCOUNT_VAULT) null else matchedLease,
                            documentType = payload.documentType,
                            title = payload.title,
                            notes = payload.notes,
                            filterMode = payload.filterMode,
                            pageImageRefs = payload.pageImageRefs,
                            extractedReference = payload.extractedReference,
                            extractedAmountCents = payload.extractedAmountCents,
                            extractedDateText = payload.extractedDateText,
                            extractedSummary = payload.extractedSummary,
                            aiExtracted = payload.aiExtracted,
                            ocrSource = payload.ocrSource,
                            storageScope = payload.storageScope,
                            tenantVisible = payload.tenantVisible,
                            uploaderName = profile.fullName,
                            uploaderRole = activeRole
                        ) {
                            showGlobalAccountScanner = false
                        }
                    }
                )
            }
            tenantVm != null -> {
                val hasActiveUnit = tenantActiveUnit != null && tenantActiveLease != null
                val tOcrState by tenantVm.scanOcrState.collectAsStateWithLifecycle()
                DocumentScannerModal(
                    unitLabel = tenantActiveUnit?.let { "${it.propertyName} • Unit ${it.unitNumber}" },
                    tenantLabel = profile.fullName,
                    allowedDocumentTypes = if (hasActiveUnit) listOf(DocumentType.PAYMENT_RECEIPT, DocumentType.OTHER) else DocumentType.entries,
                    accountAllowedDocumentTypes = DocumentType.entries,
                    initialDocumentType = DocumentType.LEASE_AGREEMENT,
                    allowTenantVisibilityToggle = false,
                    initialTenantVisible = true,
                    allowAccountStorageOption = hasActiveUnit,
                    defaultStorageScope = DocumentStorageScope.ACCOUNT_VAULT,
                    scanOcrState = tOcrState,
                    onExtractWithAi = { bmp, hint -> tenantVm.extractDocumentWithAi(bmp, hint) },
                    onExtractWithMlKit = { bmps, hint -> tenantVm.extractDocumentWithMlKit(bmps, hint) },
                    onClearOcr = { tenantVm.clearDocumentOcr() },
                    onDismiss = { showGlobalAccountScanner = false },
                    onConfirmScan = { payload: PendingScanPayload ->
                        tenantVm.uploadScannedDocument(
                            unit = if (payload.storageScope == DocumentStorageScope.ACCOUNT_VAULT) null else tenantActiveUnit,
                            lease = if (payload.storageScope == DocumentStorageScope.ACCOUNT_VAULT) null else tenantActiveLease,
                            documentType = payload.documentType,
                            title = payload.title,
                            notes = payload.notes,
                            filterMode = payload.filterMode,
                            pageImageRefs = payload.pageImageRefs,
                            extractedReference = payload.extractedReference,
                            extractedAmountCents = payload.extractedAmountCents,
                            extractedDateText = payload.extractedDateText,
                            extractedSummary = payload.extractedSummary,
                            aiExtracted = payload.aiExtracted,
                            ocrSource = payload.ocrSource,
                            storageScope = payload.storageScope,
                            uploaderName = profile.fullName
                        ) {
                            showGlobalAccountScanner = false
                        }
                    }
                )
            }
            else -> {
                val aiRepo = remember { AiAssistantRepository() }
                DocumentScannerModal(
                    unitLabel = null,
                    tenantLabel = profile.fullName,
                    allowedDocumentTypes = DocumentType.entries,
                    accountAllowedDocumentTypes = DocumentType.entries,
                    initialDocumentType = DocumentType.LEASE_AGREEMENT,
                    allowTenantVisibilityToggle = false,
                    allowAccountStorageOption = false,
                    defaultStorageScope = DocumentStorageScope.ACCOUNT_VAULT,
                    scanOcrState = standaloneOcrState,
                    onExtractWithAi = { bmp, hint ->
                        standaloneOcrJob?.cancel()
                        standaloneOcrJob = appScope.launch {
                            standaloneOcrState = ScanOcrUiState.Loading
                            val res = aiRepo.extractDocumentFields(bmp, hint)
                            standaloneOcrState = res.fold(
                                onSuccess = { ScanOcrUiState.Success(it.copy(source = DocumentOcrSource.GEMINI_AI)) },
                                onFailure = { ScanOcrUiState.Error(it.localizedMessage ?: "AI extraction failed.") }
                            )
                        }
                    },
                    onExtractWithMlKit = { bmps, hint ->
                        standaloneOcrJob?.cancel()
                        standaloneOcrJob = appScope.launch {
                            standaloneOcrState = ScanOcrUiState.Loading
                            val res = MlKitDocumentScannerHelper.recognizeTextFromBitmaps(bmps, hint)
                            standaloneOcrState = res.fold(
                                onSuccess = { ScanOcrUiState.Success(it.copy(source = DocumentOcrSource.ML_KIT)) },
                                onFailure = { ScanOcrUiState.Error(it.localizedMessage ?: "On-device OCR failed.") }
                            )
                        }
                    },
                    onClearOcr = {
                        standaloneOcrJob?.cancel()
                        standaloneOcrState = ScanOcrUiState.Idle
                    },
                    onDismiss = { showGlobalAccountScanner = false },
                    onConfirmScan = { payload: PendingScanPayload ->
                        appScope.launch {
                            standaloneBusy = true
                            val res = documentRepo.uploadAccountScannedDocument(
                                documentType = payload.documentType,
                                title = payload.title,
                                notes = payload.notes,
                                filterMode = payload.filterMode,
                                pageImageRefs = payload.pageImageRefs,
                                extractedReference = payload.extractedReference,
                                extractedAmountCents = payload.extractedAmountCents,
                                extractedDateText = payload.extractedDateText,
                                extractedSummary = payload.extractedSummary,
                                aiExtracted = payload.aiExtracted,
                                ocrSource = payload.ocrSource,
                                uploaderName = profile.fullName,
                                uploaderRole = activeRole
                            )
                            standaloneBusy = false
                            res.fold(
                                onSuccess = {
                                    showGlobalAccountScanner = false
                                    snackbarHostState.showSnackbar("Document saved to your Account Vault")
                                },
                                onFailure = { err ->
                                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Failed to save scanned document.")
                                }
                            )
                        }
                    }
                )
            }
        }
    }
}

private fun opsViewModelClear(opsVm: OperationsViewModel) {
    opsVm.clearFeedback()
}

@Composable
fun BiometricAppLockOverlay(
    userName: String,
    lockError: String?,
    onUnlockClick: () -> Unit,
    onSignOutClick: () -> Unit
) {
    SensitiveScreenScopeEffect()
    LaunchedEffect(Unit) {
        onUnlockClick()
    }
    Surface(
        modifier = Modifier.fillMaxSize().testTag("biometric_lock_overlay"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .widthIn(max = 420.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "RentFlow locked",
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "RentFlow is Locked",
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Verify your fingerprint, face, or device PIN to resume as $userName.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!lockError.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                ErrorBannerCard(lockError)
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onUnlockClick,
                modifier = Modifier.fillMaxWidth().testTag("biometric_unlock_button")
            ) {
                Icon(Icons.Filled.Fingerprint, contentDescription = null)
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text("Unlock RentFlow")
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onSignOutClick,
                modifier = Modifier.fillMaxWidth().testTag("biometric_sign_out_button")
            ) {
                Text("Sign Out Instead")
            }
        }
    }
}

