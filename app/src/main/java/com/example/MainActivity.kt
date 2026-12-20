package com.example

import android.accounts.Account
import android.accounts.AccountManager
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.charfeddine.fluffy.scanner.domain.ScannerViewModel
import com.example.auth.BiometricAuthManager
import com.example.auth.BiometricAvailability
import com.example.data.model.NoteEntity
import com.example.reminders.NoteReminderScheduler
import com.example.ui.screens.BiometricLockScreen
import com.example.ui.theme.AppearanceCatalog
import com.example.ui.theme.FluffyTheme
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.translateText
import com.example.utils.AppLockSuppression
import com.example.utils.IncomingSharePayload
import com.example.utils.ShareIntentParser
import com.example.viewmodel.FluffyViewModel
import com.example.widget.FluffyWidgetIntentContract
import com.google.android.gms.common.AccountPicker
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : FragmentActivity() {

    private lateinit var biometricAuthManager: BiometricAuthManager
    private val pendingNotificationNoteId = MutableStateFlow<Long?>(null)
    private val pendingExternalPdfUri = MutableStateFlow<Uri?>(null)
    private val pendingWidgetAction = MutableStateFlow<Pair<String, Long>?>(null)
    private val pendingIncomingShare = MutableStateFlow<IncomingSharePayload?>(null)

    private fun extractReminderNoteId(intent: Intent?): Long? {
        val raw = intent?.getLongExtra(NoteReminderScheduler.EXTRA_NOTE_ID, -1L) ?: -1L
        return raw.takeIf { it > 0L }
    }

    private fun extractWidgetAction(intent: Intent?): Pair<String, Long>? {
        val action = intent?.getStringExtra(FluffyWidgetIntentContract.EXTRA_WIDGET_ACTION) ?: return null
        val noteId = intent.getLongExtra(FluffyWidgetIntentContract.EXTRA_WIDGET_NOTE_ID, -1L)
        return action to noteId
    }

    private fun extractIncomingPdfUri(intent: Intent?): Uri? {
        if (intent?.action != Intent.ACTION_VIEW) return null
        val uri = intent.data
            ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "content" && scheme != "file") return null
        val declaredMime = intent.type?.lowercase()
        val resolvedMime = runCatching { contentResolver.getType(uri)?.lowercase() }.getOrNull()
        val pathLower = uri.toString().lowercase()
        val looksLikePdf = declaredMime == "application/pdf" ||
            resolvedMime == "application/pdf" ||
            pathLower.contains(".pdf")
        return uri.takeIf { looksLikePdf }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        com.example.ai.handleAppCheckDebugIntentIfPresent(this, intent)
        extractReminderNoteId(intent)?.let { pendingNotificationNoteId.value = it }
        extractIncomingPdfUri(intent)?.let { pendingExternalPdfUri.value = it }
        extractWidgetAction(intent)?.let { pendingWidgetAction.value = it }
        ShareIntentParser.parse(intent, contentResolver)?.let { pendingIncomingShare.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.utils.CrashReporter.installGlobalHandler(applicationContext)
        com.example.ai.configureAppCheck(this, intent)
        biometricAuthManager = BiometricAuthManager(this)
        if (savedInstanceState == null) {
            pendingNotificationNoteId.value = extractReminderNoteId(intent)
            pendingExternalPdfUri.value = extractIncomingPdfUri(intent)
            pendingWidgetAction.value = extractWidgetAction(intent)
            pendingIncomingShare.value = ShareIntentParser.parse(intent, contentResolver)
        }
        enableEdgeToEdge()

        setContent {
            val viewModel: FluffyViewModel = viewModel()
            val scannerViewModel: ScannerViewModel = viewModel()
            val isDark by viewModel.isDarkMode.collectAsState()
            val appLanguage by viewModel.appLanguage.collectAsState()
            val isArabic by viewModel.isArabic.collectAsState()
            val selectedThemeId by viewModel.selectedThemeId.collectAsState()
            val isColoredBordersEnabled by viewModel.isColoredBordersEnabled.collectAsState()
            val selectedFontId by viewModel.selectedFontId.collectAsState()
            val isScreenshotProtectionEnabled by viewModel.isScreenshotProtectionEnabled.collectAsState()
            val isVaultLockEnabled by viewModel.isVaultLockEnabled.collectAsState()
            val hasVaultPasskey by viewModel.hasVaultPasskey.collectAsState()
            val vaultPasskeyLockoutUntilMs by viewModel.vaultPasskeyLockoutUntilMs.collectAsState()
            val isVaultUnlockedForSession by viewModel.isVaultUnlockedForSession.collectAsState()
            val vaultSessionId by viewModel.vaultSessionId.collectAsState()
            val isThemesScreenOpen by viewModel.isThemesScreenOpen.collectAsState()
            val isTrashScreenOpen by viewModel.isTrashScreenOpen.collectAsState()
            val isArchiveScreenOpen by viewModel.isArchiveScreenOpen.collectAsState()
            val isScannerHubOpen by viewModel.isScannerHubOpen.collectAsState()
            val trashedNotes by viewModel.trashedNotes.collectAsState()
            val archivedNotes by viewModel.archivedNotes.collectAsState()
            val isAppLocked by viewModel.isAppLocked.collectAsState()
            val editingNote by viewModel.editingNote.collectAsState()
            val isCreatingNew by viewModel.isCreatingNew.collectAsState()
            val isVaultOpen by viewModel.isVaultOpen.collectAsState()
            val vaultItems by viewModel.vaultItems.collectAsState()
            val vaultViewMode by viewModel.vaultViewMode.collectAsState()
            val vaultNoteMetaMap by viewModel.vaultNoteMetaMap.collectAsState()
            val updateState by viewModel.updateState.collectAsState()
            val showUpdateDialog by viewModel.showUpdateDialog.collectAsState()
            val currentUser by viewModel.currentUser.collectAsState()
            val isGuestMode by viewModel.isGuestMode.collectAsState()
            val isAuthBusy by viewModel.isAuthBusy.collectAsState()
            val signInErrorMessage by viewModel.authErrorMessage.collectAsState()
            val signInInfoMessage by viewModel.authInfoMessage.collectAsState()
            val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsState()
            val driveBackupState by viewModel.driveBackupState.collectAsState()
            val pendingDriveConsentIntent by viewModel.pendingDriveConsentIntent.collectAsState()
            val pendingDriveAccountPicker by viewModel.pendingDriveAccountPicker.collectAsState()
            val showAuthDialog by viewModel.showAuthDialog.collectAsState()
            val showPremiumUpgradeDialog by viewModel.showPremiumUpgradeDialog.collectAsState()
            val isPremium by viewModel.isPremium.collectAsState()
            val remainingFreeAiQuota by viewModel.remainingFreeAiQuota.collectAsState()
            val ownPremiumRequest by viewModel.ownPremiumRequest.collectAsState()
            val isSubmittingPremiumRequest by viewModel.isSubmittingPremiumRequest.collectAsState()
            val editorFontSizeSp by viewModel.editorFontSizeSp.collectAsState()
            val editorTextAlign by viewModel.editorTextAlign.collectAsState()
            val vaultSortOrder by viewModel.vaultSortOrder.collectAsState()
            val scannedDocs by scannerViewModel.allActiveDocs.collectAsState()
            val snackbarMessage by viewModel.snackbarMessage.collectAsState()
            val appearanceConfig by viewModel.appearanceConfig.collectAsState()
            val allActiveNotes by viewModel.allActiveNotes.collectAsState()
            val allFolders by viewModel.allFolders.collectAsState()
            val pendingLockedNoteUnlock by viewModel.pendingLockedNoteUnlock.collectAsState()
            val editorExternalSyncNonce by viewModel.editorExternalSyncNonce.collectAsState()
            val incomingShare by pendingIncomingShare.collectAsState()
            val systemIsDark = isSystemInDarkTheme()
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            val mainScope = rememberCoroutineScope()

            var activeVersionHistoryNote by remember { mutableStateOf<NoteEntity?>(null) }
            var showEditorFolderPicker by remember { mutableStateOf(false) }
            var aiLaunchTarget by remember { mutableStateOf<AiLaunchTarget?>(null) }
            var flashcardsTargetNote by remember { mutableStateOf<NoteEntity?>(null) }
            var showKnowledgeGraph by remember { mutableStateOf(false) }
            var pendingSharedImagesChooser by remember { mutableStateOf<List<Uri>?>(null) }

            LaunchedEffect(systemIsDark, appearanceConfig.themeMode) {
                viewModel.syncSystemDarkModeIfNeeded(systemIsDark)
            }

            val activeThemePreset = remember(selectedThemeId, appearanceConfig, systemIsDark, context) {
                AppearanceCatalog.resolveEffectiveTheme(
                    context = context,
                    selectedThemeId = selectedThemeId,
                    themeMode = appearanceConfig.themeMode,
                    systemDark = systemIsDark,
                    useDynamicColor = appearanceConfig.useDynamicColor,
                    customAccentArgb = appearanceConfig.customAccentArgb
                )
            }
            val effectiveIsDark = activeThemePreset.isDark
            LaunchedEffect(effectiveIsDark) {
                val barStyle = if (effectiveIsDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }
            val activeFontOption = remember(selectedFontId) {
                com.example.ui.theme.AppFontCatalog.resolve(selectedFontId)
            }

            LaunchedEffect(isScreenshotProtectionEnabled) {
                if (isScreenshotProtectionEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            LaunchedEffect(isVaultOpen) {
                if (!isVaultOpen) {
                    biometricAuthManager.cancelPrompt(tag = "vault")
                }
            }

            val driveConsentLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartIntentSenderForResult()
            ) { result ->
                viewModel.onGoogleDriveConsentResult(
                    data = result.data,
                    isCancelled = result.resultCode != Activity.RESULT_OK
                )
            }

            val driveAccountPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { result ->
                if (result.resultCode == Activity.RESULT_OK) {
                    val selectedEmail = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
                    if (!selectedEmail.isNullOrBlank()) {
                        viewModel.onGoogleDriveAccountSelected(selectedEmail)
                    } else {
                        viewModel.onGoogleDriveAccountPickerCancelled()
                    }
                } else {
                    viewModel.onGoogleDriveAccountPickerCancelled()
                }
            }

            LaunchedEffect(pendingDriveAccountPicker) {
                if (!pendingDriveAccountPicker) return@LaunchedEffect
                viewModel.consumePendingDriveAccountPicker()
                AppLockSuppression.markExternalSystemFlow()
                runCatching {
                    val optionsBuilder = AccountPicker.AccountChooserOptions.Builder()
                        .setAllowableAccountsTypes(listOf("com.google"))
                        .setAlwaysShowAccountPicker(true)
                    driveBackupState.linkedAccountEmail?.trim()?.takeIf { it.isNotEmpty() }?.let { email ->
                        optionsBuilder.setSelectedAccount(Account(email, "com.google"))
                    }
                    driveAccountPickerLauncher.launch(AccountPicker.newChooseAccountIntent(optionsBuilder.build()))
                }.onFailure { err ->
                    viewModel.onGoogleDriveAccountPickerLaunchFailed(err.localizedMessage)
                }
            }

            LaunchedEffect(pendingDriveConsentIntent) {
                val consentIntent = pendingDriveConsentIntent ?: return@LaunchedEffect
                viewModel.consumePendingDriveConsentIntent()
                AppLockSuppression.markExternalSystemFlow()
                runCatching {
                    driveConsentLauncher.launch(IntentSenderRequest.Builder(consentIntent.intentSender).build())
                }.onFailure { err ->
                    viewModel.onGoogleDriveConsentLaunchFailed(err.localizedMessage)
                }
            }

            val pendingNoteToOpen by pendingNotificationNoteId.collectAsState()
            val pendingExternalPdf by pendingExternalPdfUri.collectAsState()
            val pendingWidget by pendingWidgetAction.collectAsState()
            var isExternalPdfSessionActive by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(pendingNoteToOpen, isAppLocked, currentUser, isGuestMode) {
                val targetId = pendingNoteToOpen ?: return@LaunchedEffect
                if (!isAppLocked && (currentUser != null || isGuestMode)) {
                    pendingNotificationNoteId.value = null
                    viewModel.openNoteById(targetId)
                }
            }

            LaunchedEffect(pendingWidget, isAppLocked, currentUser, isGuestMode) {
                val (action, noteId) = pendingWidget ?: return@LaunchedEffect
                if (!isAppLocked && (currentUser != null || isGuestMode)) {
                    pendingWidgetAction.value = null
                    when (action) {
                        FluffyWidgetIntentContract.ACTION_OPEN_NOTE -> {
                            if (noteId > 0L) viewModel.openNoteById(noteId)
                        }
                        FluffyWidgetIntentContract.ACTION_NEW_NOTE -> {
                            viewModel.closeScannerHub()
                            viewModel.closeVault()
                            viewModel.openNewNote()
                        }
                        FluffyWidgetIntentContract.ACTION_NEW_CHECKLIST -> {
                            viewModel.closeScannerHub()
                            viewModel.closeVault()
                            viewModel.openNewNote(startWithChecklist = true)
                        }
                        FluffyWidgetIntentContract.ACTION_VOICE_MEMO -> {
                            viewModel.closeScannerHub()
                            viewModel.closeVault()
                            viewModel.closeEditor()
                            viewModel.showVoiceRecorder.value = true
                        }
                        FluffyWidgetIntentContract.ACTION_SCANNER -> {
                            viewModel.closeVault()
                            viewModel.closeEditor()
                            viewModel.openScannerHub()
                        }
                    }
                }
            }

            LaunchedEffect(pendingExternalPdf, isAppLocked, currentUser, isGuestMode) {
                val targetUri = pendingExternalPdf ?: return@LaunchedEffect
                if (!isAppLocked && (currentUser != null || isGuestMode)) {
                    pendingExternalPdfUri.value = null
                    isExternalPdfSessionActive = true
                    viewModel.openScannerHub()
                    scannerViewModel.openExternalPdfUri(targetUri, isArabic = isArabic)
                }
            }

            LaunchedEffect(incomingShare, isAppLocked, currentUser, isGuestMode) {
                val share = incomingShare ?: return@LaunchedEffect
                if (isAppLocked) return@LaunchedEffect
                when (share) {
                    is IncomingSharePayload.PdfShare -> {
                        if (currentUser != null || isGuestMode) {
                            pendingIncomingShare.value = null
                            isExternalPdfSessionActive = true
                            viewModel.openScannerHub()
                            scannerViewModel.openExternalPdfUri(share.uri, isArabic = isArabic)
                        }
                    }
                    is IncomingSharePayload.TextShare -> {
                        if (currentUser != null || isGuestMode) {
                            pendingIncomingShare.value = null
                            viewModel.openNewNoteWithInitialContent(
                                initialTitle = share.title,
                                initialContent = share.body
                            )
                        }
                    }
                    is IncomingSharePayload.ImagesShare -> {
                        if (currentUser != null || isGuestMode) {
                            pendingIncomingShare.value = null
                            pendingSharedImagesChooser = share.uris
                        }
                    }
                }
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> {
                            AppLockSuppression.clearOnResume()
                            viewModel.retryInstallAfterPermissionIfReady()
                        }
                        Lifecycle.Event.ON_STOP -> {
                            if (!isChangingConfigurations && !AppLockSuppression.shouldSuppressLockOnStop()) {
                                viewModel.lockApp()
                            }
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            var authErrorMessage by remember { mutableStateOf<String?>(null) }
            val layoutDirection = if (appLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(
                LocalLayoutDirection provides layoutDirection,
                LocalAppLanguage provides appLanguage
            ) {
                FluffyTheme(
                    darkTheme = effectiveIsDark,
                    themePreset = activeThemePreset,
                    coloredContainerBorders = isColoredBordersEnabled,
                    fontOption = activeFontOption,
                    appearanceConfig = appearanceConfig
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = Color.Transparent
                    ) {
                        if (isAppLocked) {
                            BiometricLockScreen(
                                isDark = effectiveIsDark,
                                isArabic = isArabic,
                                onTriggerAuth = {
                                    authErrorMessage = null
                                    val availability = biometricAuthManager.checkAvailability()
                                    if (availability == BiometricAvailability.AVAILABLE) {
                                        biometricAuthManager.promptBiometricAuth(
                                            title = if (isArabic) "حماية ملاحظات Fluffy" else "Fluffy Notes Protection",
                                            subtitle = if (isArabic) "قم بتأكيد بصمة الإصبع أو رمز قفل الجهاز" else "Confirm with biometrics or device PIN",
                                            onSuccess = {
                                                authErrorMessage = null
                                                viewModel.unlockApp()
                                            },
                                            onError = { err -> authErrorMessage = err }
                                        )
                                    } else {
                                        authErrorMessage = translateText(
                                            appLanguage,
                                            ar = "لا تتوفر مصادقة حيوية أو قفل جهاز على هذا الهاتف — فعّل قفل الجهاز أو استخدم Passkey",
                                            fr = "Biométrie et code d'appareil indisponibles — utilisez votre Passkey ou activez un code système",
                                            en = "Biometrics and device lock are unavailable — enable a device PIN or use your Passkey",
                                            tzm = "Ulac tasemzert neɣ tangalt n yibenk — seqdec Passkey neɣ rmed tangalt n unagraw"
                                        )
                                    }
                                },
                                errorMessage = authErrorMessage,
                                hasPasskeyFallback = hasVaultPasskey,
                                lockoutUntilMs = vaultPasskeyLockoutUntilMs,
                                onVerifyPasskey = { passkey -> viewModel.verifyVaultPasskeyForAppUnlock(passkey) }
                            )
                        } else {
                            val currentEditingNote = editingNote
                            val activeScreen = when {
                                currentUser == null && !isGuestMode -> FluffyScreenState.Welcome
                                isScannerHubOpen && (currentUser != null || isGuestMode || isExternalPdfSessionActive) -> FluffyScreenState.ScannerHub
                                isVaultOpen -> FluffyScreenState.Vault
                                isScannerHubOpen -> FluffyScreenState.ScannerHub
                                currentEditingNote != null -> FluffyScreenState.Editor(currentEditingNote)
                                isTrashScreenOpen -> FluffyScreenState.Trash
                                isArchiveScreenOpen -> FluffyScreenState.Archive
                                isThemesScreenOpen -> FluffyScreenState.Themes
                                else -> FluffyScreenState.Home
                            }

                            Box(modifier = Modifier.fillMaxSize()) {
                                MainAppScreenHost(
                                    activeScreen = activeScreen,
                                    viewModel = viewModel,
                                    scannerViewModel = scannerViewModel,
                                    biometricAuthManager = biometricAuthManager,
                                    effectiveIsDark = effectiveIsDark,
                                    appLanguage = appLanguage,
                                    isArabic = isArabic,
                                    appearanceConfig = appearanceConfig,
                                    isPremium = isPremium,
                                    isCreatingNew = isCreatingNew,
                                    selectedThemeId = selectedThemeId,
                                    isAuthBusy = isAuthBusy,
                                    signInErrorMessage = signInErrorMessage,
                                    signInInfoMessage = signInInfoMessage,
                                    trashedNotes = trashedNotes,
                                    archivedNotes = archivedNotes,
                                    allActiveNotes = allActiveNotes,
                                    remainingFreeAiQuota = remainingFreeAiQuota,
                                    vaultItems = vaultItems,
                                    vaultViewMode = vaultViewMode,
                                    vaultNoteMetaMap = vaultNoteMetaMap,
                                    vaultSortOrder = vaultSortOrder,
                                    scannedDocs = scannedDocs,
                                    isVaultOpen = isVaultOpen,
                                    isVaultLockEnabled = isVaultLockEnabled,
                                    isVaultUnlockedForSession = isVaultUnlockedForSession,
                                    vaultSessionId = vaultSessionId,
                                    hasVaultPasskey = hasVaultPasskey,
                                    vaultPasskeyLockoutUntilMs = vaultPasskeyLockoutUntilMs,
                                    snackbarMessage = snackbarMessage,
                                    editorFontSizeSp = editorFontSizeSp,
                                    editorTextAlign = editorTextAlign,
                                    editorExternalSyncNonce = editorExternalSyncNonce,
                                    onExitExternalPdfSession = { isExternalPdfSessionActive = false },
                                    onOpenAiAssistant = { aiLaunchTarget = it },
                                    onOpenFlashcards = { flashcardsTargetNote = it },
                                    onOpenVersionHistory = { activeVersionHistoryNote = it },
                                    onOpenEditorFolderPicker = { showEditorFolderPicker = true },
                                    onOpenKnowledgeGraph = { showKnowledgeGraph = true }
                                )

                                MainAppOverlaysAndDialogs(
                                    context = context,
                                    mainScope = mainScope,
                                    viewModel = viewModel,
                                    scannerViewModel = scannerViewModel,
                                    biometricAuthManager = biometricAuthManager,
                                    effectiveIsDark = effectiveIsDark,
                                    appLanguage = appLanguage,
                                    isArabic = isArabic,
                                    showAuthDialog = showAuthDialog,
                                    currentUser = currentUser,
                                    isGuestMode = isGuestMode,
                                    isAuthBusy = isAuthBusy,
                                    cloudSyncStatus = cloudSyncStatus,
                                    showUpdateDialog = showUpdateDialog,
                                    isAppLocked = isAppLocked,
                                    isVaultOpen = isVaultOpen,
                                    updateState = updateState,
                                    showPremiumUpgradeDialog = showPremiumUpgradeDialog,
                                    isPremium = isPremium,
                                    ownPremiumRequest = ownPremiumRequest,
                                    isSubmittingPremiumRequest = isSubmittingPremiumRequest,
                                    pendingLockedNoteUnlock = pendingLockedNoteUnlock,
                                    hasVaultPasskey = hasVaultPasskey,
                                    vaultPasskeyLockoutUntilMs = vaultPasskeyLockoutUntilMs,
                                    activeVersionHistoryNote = activeVersionHistoryNote,
                                    onDismissVersionHistory = { activeVersionHistoryNote = null },
                                    editingNote = editingNote,
                                    showEditorFolderPicker = showEditorFolderPicker,
                                    onDismissEditorFolderPicker = { showEditorFolderPicker = false },
                                    allFolders = allFolders,
                                    allActiveNotes = allActiveNotes,
                                    aiLaunchTarget = aiLaunchTarget,
                                    onDismissAiLaunch = { aiLaunchTarget = null },
                                    remainingFreeAiQuota = remainingFreeAiQuota,
                                    flashcardsTargetNote = flashcardsTargetNote,
                                    onDismissFlashcards = { flashcardsTargetNote = null },
                                    showKnowledgeGraph = showKnowledgeGraph,
                                    onDismissKnowledgeGraph = { showKnowledgeGraph = false },
                                    pendingSharedImagesChooser = pendingSharedImagesChooser,
                                    onDismissSharedImagesChooser = { pendingSharedImagesChooser = null }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
