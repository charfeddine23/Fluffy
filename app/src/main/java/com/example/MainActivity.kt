package com.example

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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.auth.BiometricAuthManager
import com.example.auth.BiometricAvailability
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.storage.NoteImageStorageManager
import com.example.ui.components.AiAssistantSheet
import com.example.ui.components.FirebaseAuthDialog
import com.example.ui.components.FlashcardsStudySheet
import com.example.ui.components.FolderManagerAndPickerDialog
import com.example.ui.components.KnowledgeGraphSheet
import com.example.ui.components.NoteVersionHistorySheet
import com.example.ui.components.PremiumUpgradeDialog
import com.example.ui.components.SingleNoteUnlockDialog
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.screens.AccountProfileScreen
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.AuthWelcomeScreen
import com.example.ui.screens.BiometricLockScreen
import com.example.ui.screens.FluffyHomeScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.ThemesScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.AppearanceCatalog
import com.example.ui.theme.FluffyTheme
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.tr
import com.example.ui.theme.translateText
import com.example.reminders.NoteReminderScheduler
import com.example.update.AppUpdateManager
import com.example.utils.AppLockSuppression
import com.example.utils.IncomingSharePayload
import com.example.utils.ShareIntentParser
import com.example.viewmodel.FluffyViewModel
import com.example.widget.FluffyWidgetIntentContract
import com.charfeddine.fluffy.scanner.domain.ScannerViewModel
import com.charfeddine.fluffy.scanner.ui.components.ScannerRootHost
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private sealed interface AiLaunchTarget {
    data object General : AiLaunchTarget
    data class NoteContext(val note: NoteEntity) : AiLaunchTarget
}

private sealed interface FluffyScreenState {
    data object Welcome : FluffyScreenState
    data object Home : FluffyScreenState
    data object Themes : FluffyScreenState
    data object Trash : FluffyScreenState
    data object Archive : FluffyScreenState
    data object Account : FluffyScreenState
    data object ScannerHub : FluffyScreenState
    data class Editor(val note: NoteEntity) : FluffyScreenState
    data object Vault : FluffyScreenState
}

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
        extractReminderNoteId(intent)?.let { noteId ->
            pendingNotificationNoteId.value = noteId
        }
        extractIncomingPdfUri(intent)?.let { pdfUri ->
            pendingExternalPdfUri.value = pdfUri
        }
        extractWidgetAction(intent)?.let { widgetReq ->
            pendingWidgetAction.value = widgetReq
        }
        ShareIntentParser.parse(intent, contentResolver)?.let { sharePayload ->
            pendingIncomingShare.value = sharePayload
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
            val isAccountScreenOpen by viewModel.isAccountScreenOpen.collectAsState()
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
            val showAuthDialog by viewModel.showAuthDialog.collectAsState()
            val showPremiumUpgradeDialog by viewModel.showPremiumUpgradeDialog.collectAsState()
            val isPremium by viewModel.isPremium.collectAsState()
            val remainingFreeAiQuota by viewModel.remainingFreeAiQuota.collectAsState()
            val ownPremiumRequest by viewModel.ownPremiumRequest.collectAsState()
            val isSubmittingPremiumRequest by viewModel.isSubmittingPremiumRequest.collectAsState()
            val isAdminUser by viewModel.isAdminUser.collectAsState()
            val isPrimaryAdminUser by viewModel.isPrimaryAdminUser.collectAsState()
            val adminPremiumRequests by viewModel.adminPremiumRequests.collectAsState()
            val reviewingRequestUserId by viewModel.reviewingRequestUserId.collectAsState()
            val secondaryAdmins by viewModel.secondaryAdmins.collectAsState()
            val isManagingAdmins by viewModel.isManagingAdmins.collectAsState()
            val profileFirstName by viewModel.profileFirstName.collectAsState()
            val profileLastName by viewModel.profileLastName.collectAsState()
            val profileAvatarChoice by viewModel.profileAvatarChoice.collectAsState()
            val useGoogleAccountName by viewModel.useGoogleAccountName.collectAsState()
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
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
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

            LaunchedEffect(pendingDriveConsentIntent) {
                val consentIntent = pendingDriveConsentIntent ?: return@LaunchedEffect
                viewModel.consumePendingDriveConsentIntent()
                AppLockSuppression.markExternalSystemFlow()
                runCatching {
                    driveConsentLauncher.launch(
                        IntentSenderRequest.Builder(consentIntent.intentSender).build()
                    )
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

            LaunchedEffect(pendingExternalPdf, isAppLocked) {
                val targetUri = pendingExternalPdf ?: return@LaunchedEffect
                if (!isAppLocked) {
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
                        pendingIncomingShare.value = null
                        isExternalPdfSessionActive = true
                        viewModel.openScannerHub()
                        scannerViewModel.openExternalPdfUri(share.uri, isArabic = isArabic)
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
                                            onError = { err ->
                                                authErrorMessage = err
                                            }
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
                                onVerifyPasskey = { passkey ->
                                    viewModel.verifyVaultPasskeyForAppUnlock(passkey)
                                }
                            )
                        } else {
                            val currentEditingNote = editingNote
                            val activeScreen = when {
                                isScannerHubOpen && (currentUser != null || isGuestMode || isExternalPdfSessionActive) -> FluffyScreenState.ScannerHub
                                currentUser == null && !isGuestMode -> FluffyScreenState.Welcome
                                isVaultOpen -> FluffyScreenState.Vault
                                isScannerHubOpen -> FluffyScreenState.ScannerHub
                                currentEditingNote != null -> FluffyScreenState.Editor(currentEditingNote)
                                isAccountScreenOpen -> FluffyScreenState.Account
                                isTrashScreenOpen -> FluffyScreenState.Trash
                                isArchiveScreenOpen -> FluffyScreenState.Archive
                                isThemesScreenOpen -> FluffyScreenState.Themes
                                else -> FluffyScreenState.Home
                            }

                            Box(modifier = Modifier.fillMaxSize()) {
                                AnimatedContent(
                                    targetState = activeScreen,
                                    contentKey = { screen ->
                                        when (screen) {
                                            FluffyScreenState.Welcome -> "welcome"
                                            FluffyScreenState.Home -> "home"
                                            FluffyScreenState.Themes -> "themes"
                                            FluffyScreenState.Trash -> "trash"
                                            FluffyScreenState.Archive -> "archive"
                                            FluffyScreenState.Account -> "account"
                                            FluffyScreenState.ScannerHub -> "scanner_hub"
                                            FluffyScreenState.Vault -> "vault"
                                            is FluffyScreenState.Editor -> "editor_${screen.note.syncId.ifBlank { screen.note.id }}"
                                        }
                                    },
                                    transitionSpec = {
                                        if (appearanceConfig.reduceMotionEnabled) {
                                            fadeIn(tween(80)).togetherWith(fadeOut(tween(60)))
                                        } else {
                                            when {
                                                targetState is FluffyScreenState.Welcome || initialState is FluffyScreenState.Welcome -> {
                                                    fadeIn().togetherWith(fadeOut())
                                                }
                                                targetState is FluffyScreenState.Vault -> {
                                                    (slideInVertically { -it / 2 } + fadeIn())
                                                        .togetherWith(fadeOut())
                                                }
                                                initialState is FluffyScreenState.Vault -> {
                                                    fadeIn()
                                                        .togetherWith(slideOutVertically { -it / 2 } + fadeOut())
                                                }
                                                targetState is FluffyScreenState.Editor ||
                                                    targetState is FluffyScreenState.Themes ||
                                                    targetState is FluffyScreenState.Trash ||
                                                    targetState is FluffyScreenState.Archive ||
                                                    targetState is FluffyScreenState.Account ||
                                                    targetState is FluffyScreenState.ScannerHub -> {
                                                    (slideInHorizontally { width -> if (appLanguage.isRtl) -width else width } + fadeIn())
                                                        .togetherWith(slideOutHorizontally { width -> if (appLanguage.isRtl) width else -width } + fadeOut())
                                                }
                                                else -> {
                                                    (slideInHorizontally { width -> if (appLanguage.isRtl) width else -width } + fadeIn())
                                                        .togetherWith(slideOutHorizontally { width -> if (appLanguage.isRtl) -width else width } + fadeOut())
                                                }
                                            }
                                        }
                                    },
                                    label = "screen_transition"
                                ) { screen ->
                                    when (screen) {
                                        FluffyScreenState.Welcome -> {
                                            AuthWelcomeScreen(
                                                isDark = effectiveIsDark,
                                                isArabic = isArabic,
                                                isAuthBusy = isAuthBusy,
                                                authErrorMessage = signInErrorMessage,
                                                authInfoMessage = signInInfoMessage,
                                                onToggleTheme = { viewModel.toggleDarkMode() },
                                                onToggleLanguage = { viewModel.toggleLanguage() },
                                                onGoogleIdToken = { idToken ->
                                                    viewModel.signInWithGoogleIdToken(idToken)
                                                },
                                                onEmailSignIn = { email, password ->
                                                    viewModel.signInWithEmailPassword(email, password)
                                                },
                                                onEmailSignUp = { username, email, password, confirm ->
                                                    viewModel.signUpWithEmailPassword(username, email, password, confirm)
                                                },
                                                onResetPassword = { email ->
                                                    viewModel.sendPasswordResetEmail(email)
                                                },
                                                onClearAuthMessages = {
                                                    viewModel.clearAuthMessages()
                                                },
                                                onEnterGuestMode = { guestName ->
                                                    viewModel.enterGuestMode(guestName)
                                                }
                                            )
                                        }
                                        FluffyScreenState.Themes -> {
                                            ThemesScreen(
                                                selectedThemeId = selectedThemeId,
                                                isDark = effectiveIsDark,
                                                isArabic = isArabic,
                                                isPremium = isPremium,
                                                onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
                                                onSelectTheme = { preset ->
                                                    viewModel.selectTheme(preset)
                                                },
                                                onBack = { viewModel.closeThemesScreen() }
                                            )
                                        }
                                        FluffyScreenState.Trash -> {
                                            TrashScreen(
                                                trashedNotes = trashedNotes,
                                                isDark = effectiveIsDark,
                                                isArabic = isArabic,
                                                onRestoreNote = { note -> viewModel.restoreFromTrash(note) },
                                                onDeletePermanently = { note -> viewModel.deletePermanentlyFromTrash(note) },
                                                onRestoreBatch = { notes -> viewModel.restoreNotesBatch(notes) },
                                                onDeleteForeverBatch = { notes -> viewModel.deleteNotesForeverBatch(notes) },
                                                onEmptyTrash = { viewModel.emptyTrash() },
                                                onBack = { viewModel.closeTrashScreen() }
                                            )
                                        }
                                        FluffyScreenState.Archive -> {
                                            ArchiveScreen(
                                                archivedNotes = archivedNotes,
                                                isDark = effectiveIsDark,
                                                isArabic = isArabic,
                                                onOpenNote = { note -> viewModel.requestOpenNote(note) },
                                                onUnarchiveNote = { note -> viewModel.toggleArchive(note) },
                                                onMoveToVault = { note -> viewModel.moveNoteToVault(note) },
                                                onMoveToTrash = { note -> viewModel.deleteNoteDirectly(note) },
                                                onUnarchiveBatch = { notes -> viewModel.archiveNotesBatch(notes, archived = false) },
                                                onMoveToVaultBatch = { notes -> viewModel.moveNotesToVaultBatch(notes) },
                                                onMoveToTrashBatch = { notes -> viewModel.deleteNotesBatch(notes) },
                                                onBack = { viewModel.closeArchiveScreen() }
                                            )
                                        }
                                        FluffyScreenState.Account -> {
                                            AccountProfileScreen(
                                                currentUser = currentUser,
                                                isGuestMode = isGuestMode,
                                                firstName = profileFirstName,
                                                lastName = profileLastName,
                                                avatarChoice = profileAvatarChoice,
                                                useGoogleAccountName = useGoogleAccountName,
                                                cloudSyncStatus = cloudSyncStatus,
                                                isDark = effectiveIsDark,
                                                isArabic = isArabic,
                                                isPremium = isPremium,
                                                ownPremiumRequest = ownPremiumRequest,
                                                isSubmittingPremiumRequest = isSubmittingPremiumRequest,
                                                isAdminUser = isAdminUser,
                                                isPrimaryAdmin = isPrimaryAdminUser,
                                                adminPremiumRequests = adminPremiumRequests,
                                                reviewingRequestUserId = reviewingRequestUserId,
                                                secondaryAdmins = secondaryAdmins,
                                                isManagingAdmins = isManagingAdmins,
                                                onOpenPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
                                                onSubmitPremiumRequest = { note -> viewModel.submitPremiumActivationRequest(note) },
                                                onSubmitPremiumRequestWithPlan = { note, plan ->
                                                    viewModel.submitPremiumActivationRequest(note, plan)
                                                },
                                                onReviewPremiumRequest = { uid, approve -> viewModel.reviewPremiumRequest(uid, approve) },
                                                onReviewPremiumRequestDetailed = { uid, approve, reason, plan ->
                                                    viewModel.reviewPremiumRequest(uid, approve, reason, plan)
                                                },
                                                onDeletePremiumRequest = { uid -> viewModel.deletePremiumRequest(uid) },
                                                onAddSecondaryAdmin = { email -> viewModel.addSecondaryAdmin(email) },
                                                onRemoveSecondaryAdmin = { email -> viewModel.removeSecondaryAdmin(email) },
                                                onUpdateProfileName = { first, last ->
                                                    viewModel.updateProfileName(first, last)
                                                },
                                                onToggleUseGoogleAccountName = { enabled ->
                                                    viewModel.setUseGoogleAccountName(enabled)
                                                },
                                                onSelectCustomPhoto = { uri ->
                                                    viewModel.selectCustomProfilePhoto(uri)
                                                },
                                                onSelectPresetAvatar = { presetId ->
                                                    viewModel.selectPresetAvatar(presetId)
                                                },
                                                onUseGooglePhoto = {
                                                    viewModel.useGoogleProfilePhoto()
                                                },
                                                onUseInitialsAvatar = {
                                                    viewModel.resetProfileAvatarToInitials()
                                                },
                                                onOpenAuthDialog = { viewModel.openAuthDialog() },
                                                onSyncCloudNow = { viewModel.syncCloudNow() },
                                                onSignOutFirebase = {
                                                    viewModel.closeAccountScreen()
                                                    viewModel.signOutFirebase()
                                                },
                                                driveBackupState = driveBackupState,
                                                onToggleDriveAutoBackup = { enabled ->
                                                    viewModel.setDriveAutoBackupEnabled(enabled)
                                                },
                                                onBackupToDriveNow = {
                                                    viewModel.backUpToGoogleDriveNow()
                                                },
                                                onRestoreFromDriveNow = {
                                                    viewModel.restoreFromGoogleDriveNow()
                                                },
                                                snackbarMessage = snackbarMessage,
                                                onClearSnackbar = { viewModel.clearSnackbar() },
                                                onBack = { viewModel.closeAccountScreen() }
                                            )
                                        }
                                        FluffyScreenState.ScannerHub -> {
                                            ScannerRootHost(
                                                isArabic = isArabic,
                                                isPremium = isPremium,
                                                remainingFreeAiQuota = remainingFreeAiQuota,
                                                onConsumeAiQuota = { viewModel.consumeAiQuotaIfAllowed() },
                                                onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
                                                onTriggerBiometricPrompt = { title, subtitle, onSuccess, onError ->
                                                    val availability = biometricAuthManager.checkAvailability()
                                                    if (availability == BiometricAvailability.NO_HARDWARE) {
                                                        onError(if (isArabic) "لا توجد بصمة على الجهاز، استخدم رمز PIN" else "Biometric hardware unavailable, use PIN")
                                                    } else {
                                                        AppLockSuppression.markExternalSystemFlow()
                                                        biometricAuthManager.promptBiometricAuth(
                                                            title = title,
                                                            subtitle = subtitle,
                                                            onSuccess = onSuccess,
                                                            onError = onError
                                                        )
                                                    }
                                                },
                                                onSaveQrAsFluffyNote = { title, content ->
                                                    viewModel.saveQuickScannedNote(title, content)
                                                },
                                                onExitScanner = {
                                                    isExternalPdfSessionActive = false
                                                    viewModel.closeScannerHub()
                                                },
                                                scannerViewModel = scannerViewModel
                                            )
                                        }
                                        FluffyScreenState.Vault -> {
                                            VaultScreen(
                                                vaultItems = vaultItems,
                                                isDark = effectiveIsDark,
                                                isArabic = isArabic,
                                                viewMode = vaultViewMode,
                                                onSelectViewMode = { mode -> viewModel.setVaultViewMode(mode) },
                                                vaultNoteMetaMap = vaultNoteMetaMap,
                                                isPremium = isPremium,
                                                onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
                                                onSaveLiteralText = { title, content ->
                                                    viewModel.saveLiteralTextToVault(title, content)
                                                },
                                                onCreateRichNote = { title, content, pagesJson, category, colorPreset, backgroundId, customColorArgb, isPinned, checklist, audioDurationSec, audioFilePath, audioByteSize ->
                                                    viewModel.createRichNoteInVault(
                                                        title = title,
                                                        content = content,
                                                        pagesJson = pagesJson,
                                                        category = category,
                                                        colorPreset = colorPreset,
                                                        backgroundId = backgroundId,
                                                        customColorArgb = customColorArgb,
                                                        isPinned = isPinned,
                                                        checklist = checklist,
                                                        audioDurationSec = audioDurationSec,
                                                        audioFilePath = audioFilePath,
                                                        audioByteSize = audioByteSize
                                                    )
                                                },
                                                onUpdateVaultNoteFull = { existingItem, existingMeta, title, content, pagesJson, category, colorPreset, backgroundId, customColorArgb, isPinned, isFavorite, checklist, audioDurationSec, audioFilePath, audioByteSize, reminderAt, showFeedback ->
                                                    viewModel.updateVaultNoteItem(
                                                        existingItem = existingItem,
                                                        existingMeta = existingMeta,
                                                        title = title,
                                                        content = content,
                                                        pagesJson = pagesJson,
                                                        category = category,
                                                        colorPreset = colorPreset,
                                                        backgroundId = backgroundId,
                                                        customColorArgb = customColorArgb,
                                                        isPinned = isPinned,
                                                        checklist = checklist,
                                                        audioDurationSec = audioDurationSec,
                                                        audioFilePath = audioFilePath,
                                                        audioByteSize = audioByteSize,
                                                        isFavorite = isFavorite,
                                                        reminderAt = reminderAt,
                                                        showFeedback = showFeedback
                                                    )
                                                },
                                                onReorderVaultItems = { reordered ->
                                                    viewModel.reorderVaultItems(reordered)
                                                },
                                                onTogglePinItem = { item ->
                                                    viewModel.toggleVaultItemPin(item)
                                                },
                                                onToggleFavoriteItem = { item ->
                                                    viewModel.toggleVaultItemFavorite(item)
                                                },
                                                onToggleChecklistItem = { item, index ->
                                                    viewModel.toggleVaultChecklistItem(item, index)
                                                },
                                                onSetItemReminder = { item, millis ->
                                                    viewModel.setVaultItemReminder(item, millis)
                                                },
                                                onSaveFileUri = { uri ->
                                                    viewModel.saveFileToVault(uri)
                                                },
                                                onExportItemToUri = { item, destUri ->
                                                    viewModel.exportVaultItemToUri(item, destUri)
                                                },
                                                onMoveToNotes = { item ->
                                                    viewModel.moveVaultItemToNotes(item)
                                                },
                                                onMoveOutOfVaultWithEdits = { item, updatedNote ->
                                                    viewModel.moveVaultItemToNotes(item, updatedNote)
                                                },
                                                onDeleteItem = { item ->
                                                    viewModel.deleteVaultItem(item)
                                                },
                                                sortOrder = vaultSortOrder,
                                                onSelectSortOrder = { order -> viewModel.setVaultSortOrder(order) },
                                                onBatchPin = { items, pinned -> viewModel.pinVaultItemsBatch(items, pinned) },
                                                onBatchFavorite = { items, fav -> viewModel.favoriteVaultItemsBatch(items, fav) },
                                                onBatchCategory = { items, cat -> viewModel.changeVaultItemsCategoryBatch(items, cat) },
                                                onBatchMoveToNotes = { items -> viewModel.moveVaultItemsToNotesBatch(items) },
                                                onBatchDelete = { items -> viewModel.deleteVaultItemsBatch(items) },
                                                scannedDocuments = scannedDocs,
                                                onOpenScannedDocument = { doc ->
                                                    viewModel.closeVault()
                                                    viewModel.openScannerHub()
                                                    scannerViewModel.openDocumentDetail(doc.id)
                                                },
                                                onOpenPdfStudio = {
                                                    viewModel.closeVault()
                                                    viewModel.openScannerHub()
                                                    scannerViewModel.openPdfLibrary()
                                                },
                                                onBack = {
                                                    biometricAuthManager.cancelPrompt(tag = "vault")
                                                    viewModel.closeVault()
                                                },
                                                isVaultLockEnabled = isVaultLockEnabled,
                                                isVaultUnlocked = isVaultUnlockedForSession,
                                                isVaultActive = isVaultOpen,
                                                vaultSessionId = vaultSessionId,
                                                hasVaultPasskey = hasVaultPasskey,
                                                vaultLockoutUntilMs = vaultPasskeyLockoutUntilMs,
                                                snackbarMessage = snackbarMessage,
                                                onClearSnackbar = { viewModel.clearSnackbar() },
                                                onShowSnackbar = { msg -> viewModel.showSnackbar(msg) },
                                                onTriggerBiometricUnlock = {
                                                    if (!viewModel.isVaultOpen.value || viewModel.isVaultUnlockedForSession.value) {
                                                        return@VaultScreen
                                                    }
                                                    val availability = biometricAuthManager.checkAvailability()
                                                    if (availability == BiometricAvailability.AVAILABLE) {
                                                        AppLockSuppression.markExternalSystemFlow()
                                                        biometricAuthManager.promptBiometricAuth(
                                                            title = translateText(
                                                                appLanguage,
                                                                ar = "حماية خزنة Vault",
                                                                fr = "Protection du coffre Vault",
                                                                en = "Vault Protection",
                                                                tzm = "Ammesten n Vault"
                                                            ),
                                                            subtitle = translateText(
                                                                appLanguage,
                                                                ar = "قم بتأكيد هويتك لفتح الـ Vault",
                                                                fr = "Confirmez votre identité pour ouvrir le Vault",
                                                                en = "Confirm your identity to unlock Vault",
                                                                tzm = "Sentem timagit-ik i wakken ad teldiḍ Vault"
                                                            ),
                                                            tag = "vault",
                                                            onSuccess = {
                                                                if (viewModel.isVaultOpen.value) {
                                                                    viewModel.markVaultUnlocked()
                                                                }
                                                            },
                                                            onError = { }
                                                        )
                                                    } else {
                                                        viewModel.showSnackbar(
                                                            translateText(
                                                                appLanguage,
                                                                ar = if (hasVaultPasskey) "البصمة غير متوفرة — استخدم رمز Passkey لفتح الـ Vault" else "البصمة وقفل الجهاز غير متوفرين على هذا الجهاز",
                                                                fr = if (hasVaultPasskey) "Biométrie indisponible — utilisez votre Passkey" else "Biométrie et verrouillage système indisponibles",
                                                                en = if (hasVaultPasskey) "Biometrics unavailable — use your Vault Passkey" else "Biometrics and device credential are unavailable",
                                                                tzm = if (hasVaultPasskey) "Ulac adad — seqdec Passkey i Vault" else "Ulac adad neɣ tangalt n unagraw"
                                                            )
                                                        )
                                                    }
                                                },
                                                onVerifyPasskey = { passkey ->
                                                    viewModel.verifyVaultPasskey(passkey)
                                                },
                                                editorFontSizeSp = editorFontSizeSp,
                                                editorTextAlign = when (editorTextAlign.lowercase()) {
                                                    "center" -> androidx.compose.ui.text.style.TextAlign.Center
                                                    "end" -> androidx.compose.ui.text.style.TextAlign.End
                                                    else -> androidx.compose.ui.text.style.TextAlign.Start
                                                },
                                                onEditorFontSizeChanged = { sizeSp ->
                                                    viewModel.setEditorFontSizeSp(sizeSp)
                                                },
                                                onEditorTextAlignChanged = { align ->
                                                    val key = when (align) {
                                                        androidx.compose.ui.text.style.TextAlign.Center -> "center"
                                                        androidx.compose.ui.text.style.TextAlign.End -> "end"
                                                        else -> "start"
                                                    }
                                                    viewModel.setEditorTextAlign(key)
                                                },
                                                onOpenScanner = {
                                                    viewModel.closeVault()
                                                    viewModel.openScannerHub()
                                                }
                                            )
                                        }
                                        is FluffyScreenState.Editor -> {
                                            NoteEditorScreen(
                                                note = screen.note,
                                                isCreatingNew = isCreatingNew,
                                                isDark = effectiveIsDark,
                                                isArabic = isArabic,
                                                isPremium = isPremium,
                                                onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
                                                onBack = { viewModel.closeEditor() },
                                                onSave = { title, content, pagesJson, category, colorPreset, backgroundId, customColorArgb, isPinned, isFav, checklist, audioDuration, audioPath, audioSize, reminderAt ->
                                                    viewModel.saveNote(
                                                        title = title,
                                                        content = content,
                                                        pagesJson = pagesJson,
                                                        category = category,
                                                        colorPreset = colorPreset,
                                                        backgroundId = backgroundId,
                                                        customColorArgb = customColorArgb,
                                                        isPinned = isPinned,
                                                        isFavorite = isFav,
                                                        checklist = checklist,
                                                        audioDurationSec = audioDuration,
                                                        audioFilePath = audioPath,
                                                        audioByteSize = audioSize,
                                                        reminderAt = reminderAt
                                                    )
                                                },
                                                onDelete = { viewModel.deleteCurrentNote() },
                                                onToggleArchive = { viewModel.toggleArchive(screen.note) },
                                                onMoveToVault = { updatedNote -> viewModel.moveNoteToVault(updatedNote) },
                                                onAutoSave = { title, content, pagesJson, category, colorPreset, backgroundId, customColorArgb, isPinned, isFav, checklist, audioDuration, audioPath, audioSize, reminderAt ->
                                                    viewModel.autoSaveNote(
                                                        title = title,
                                                        content = content,
                                                        pagesJson = pagesJson,
                                                        category = category,
                                                        colorPreset = colorPreset,
                                                        backgroundId = backgroundId,
                                                        customColorArgb = customColorArgb,
                                                        isPinned = isPinned,
                                                        isFavorite = isFav,
                                                        checklist = checklist,
                                                        audioDurationSec = audioDuration,
                                                        audioFilePath = audioPath,
                                                        audioByteSize = audioSize,
                                                        reminderAt = reminderAt
                                                    )
                                                },
                                                onReminderPermissionDenied = {
                                                    viewModel.showSnackbar(
                                                        if (isArabic) "تم حفظ وقت التذكير — فعّل إذن الإشعارات لتنبيهك في الوقت المحدد"
                                                        else "Reminder saved — enable notifications in system settings to receive alerts"
                                                    )
                                                },
                                                onOpenScanner = {
                                                    viewModel.closeEditor()
                                                    viewModel.openScannerHub()
                                                },
                                                initialFontSizeSp = editorFontSizeSp,
                                                initialTextAlign = when (editorTextAlign.lowercase()) {
                                                    "center" -> androidx.compose.ui.text.style.TextAlign.Center
                                                    "end" -> androidx.compose.ui.text.style.TextAlign.End
                                                    else -> androidx.compose.ui.text.style.TextAlign.Start
                                                },
                                                onFontSizeChanged = { sizeSp ->
                                                    viewModel.setEditorFontSizeSp(sizeSp)
                                                },
                                                onTextAlignChanged = { align ->
                                                    val key = when (align) {
                                                        androidx.compose.ui.text.style.TextAlign.Center -> "center"
                                                        androidx.compose.ui.text.style.TextAlign.End -> "end"
                                                        else -> "start"
                                                    }
                                                    viewModel.setEditorTextAlign(key)
                                                },
                                                allNotes = allActiveNotes,
                                                onOpenLinkedNote = { target ->
                                                    viewModel.requestOpenNote(target)
                                                },
                                                onFilterByTag = { tag ->
                                                    viewModel.selectCategory("TAG:$tag")
                                                    viewModel.closeEditor()
                                                },
                                                externalContentNonce = editorExternalSyncNonce,
                                                onOpenAiAssistant = { currentNote ->
                                                    aiLaunchTarget = AiLaunchTarget.NoteContext(currentNote)
                                                },
                                                onOpenFlashcards = { currentNote ->
                                                    flashcardsTargetNote = currentNote
                                                },
                                                onOpenVersionHistory = { currentNote ->
                                                    activeVersionHistoryNote = currentNote
                                                },
                                                onOpenFolderPicker = {
                                                    showEditorFolderPicker = true
                                                },
                                                onToggleNoteLock = { currentNote ->
                                                    viewModel.toggleNoteLock(currentNote)
                                                }
                                            )
                                        }
                                        FluffyScreenState.Home -> {
                                            FluffyHomeScreen(
                                                viewModel = viewModel,
                                                onToggleBiometricAuth = { enable ->
                                                    if (enable) {
                                                        // Verify identity first before enabling
                                                        AppLockSuppression.markExternalSystemFlow()
                                                        biometricAuthManager.promptBiometricAuth(
                                                            title = if (isArabic) "تفعيل قفل البصمة" else "Enable Biometric Lock",
                                                            subtitle = if (isArabic) "يرجى تأكيد هويتك لتفعيل القفل" else "Please confirm your identity to enable lock",
                                                            onSuccess = {
                                                                viewModel.setBiometricEnabled(true)
                                                                viewModel.showSnackbar(
                                                                    if (isArabic) "تم تفعيل قفل البصمة بنجاح 🔒" else "Biometric lock enabled 🔒"
                                                                )
                                                            },
                                                            onError = {
                                                                viewModel.showSnackbar(
                                                                    if (isArabic) "تعذر تفعيل البصمة: $it" else "Authentication cancelled: $it"
                                                                )
                                                            }
                                                        )
                                                    } else {
                                                        // Confirm before disabling
                                                        AppLockSuppression.markExternalSystemFlow()
                                                        biometricAuthManager.promptBiometricAuth(
                                                            title = if (isArabic) "إلغاء قفل البصمة" else "Disable Biometric Lock",
                                                            subtitle = if (isArabic) "يرجى تأكيد هويتك لإلغاء القفل" else "Confirm your identity to disable lock",
                                                            onSuccess = {
                                                                viewModel.setBiometricEnabled(false)
                                                                viewModel.showSnackbar(
                                                                    if (isArabic) "تم إلغاء قفل البصمة" else "Biometric lock disabled"
                                                                )
                                                            },
                                                            onError = {
                                                                viewModel.showSnackbar(
                                                                    if (isArabic) "تعذر إلغاء القفل: $it" else "Authentication cancelled: $it"
                                                                )
                                                            }
                                                        )
                                                    }
                                                },
                                                scannedDocuments = scannedDocs,
                                                onOpenScannedDocument = { doc ->
                                                    viewModel.openScannerHub()
                                                    scannerViewModel.openDocumentDetail(doc.id)
                                                },
                                                onOpenPdfStudio = {
                                                    viewModel.openScannerHub()
                                                    scannerViewModel.openPdfLibrary()
                                                },
                                                onOpenKnowledgeGraph = {
                                                    showKnowledgeGraph = true
                                                },
                                                onOpenFreeAi = {
                                                    aiLaunchTarget = AiLaunchTarget.General
                                                }
                                            )
                                        }
                                    }
                                }

                                // Global Liquid Glass Google Account & Guest Mode Sync Dialog
                                FirebaseAuthDialog(
                                    visible = showAuthDialog,
                                    currentUser = currentUser,
                                    isGuestMode = isGuestMode,
                                    isAuthBusy = isAuthBusy,
                                    cloudSyncStatus = cloudSyncStatus,
                                    isDark = effectiveIsDark,
                                    isArabic = isArabic,
                                    onDismiss = { viewModel.closeAuthDialog() },
                                    onGoogleIdToken = { idToken -> viewModel.signInWithGoogleIdToken(idToken) },
                                    onSyncNow = { viewModel.syncCloudNow() },
                                    onSignOut = { viewModel.signOutFirebase() }
                                )

                                // Floating Liquid Glass OTA Update Dialog (Compact, Dynamic, Theme-Matched)
                                UpdateAvailableDialog(
                                    visible = showUpdateDialog && !isAppLocked && !isVaultOpen,
                                    updateState = updateState,
                                    isDark = effectiveIsDark,
                                    isArabic = isArabic,
                                    onDismiss = { viewModel.dismissUpdateDialog() },
                                    onStartDownload = { info -> viewModel.startUpdateDownload(info) },
                                    onInstallNow = { viewModel.installDownloadedUpdate() },
                                    onRequestPermission = {
                                        AppUpdateManager.createInstallPermissionIntent(context)?.let { intent ->
                                            AppLockSuppression.markExternalSystemFlow()
                                            context.startActivity(intent)
                                        }
                                    }
                                )

                                // Floating Liquid Glass Premium Upgrade Request Dialog
                                PremiumUpgradeDialog(
                                    visible = showPremiumUpgradeDialog,
                                    isPremium = isPremium,
                                    isDark = effectiveIsDark,
                                    isArabic = isArabic,
                                    isCloudLinked = currentUser != null,
                                    ownRequest = ownPremiumRequest,
                                    isSubmittingRequest = isSubmittingPremiumRequest,
                                    onRequestAuth = { viewModel.openAuthDialog() },
                                    onSubmitActivationRequest = { note -> viewModel.submitPremiumActivationRequest(note) },
                                    onSubmitActivationRequestWithPlan = { note, plan ->
                                        viewModel.submitPremiumActivationRequest(note, plan)
                                    },
                                    onDismiss = { viewModel.closePremiumUpgradeDialog() }
                                )

                                // Single-Note Biometric / Passkey Unlock Gate
                                SingleNoteUnlockDialog(
                                    note = pendingLockedNoteUnlock,
                                    isDark = effectiveIsDark,
                                    hasVaultPasskey = hasVaultPasskey,
                                    lockoutUntilMs = vaultPasskeyLockoutUntilMs,
                                    onTriggerBiometric = { onSuccess, onError ->
                                        val availability = biometricAuthManager.checkAvailability()
                                        if (availability == BiometricAvailability.AVAILABLE) {
                                            AppLockSuppression.markExternalSystemFlow()
                                            biometricAuthManager.promptBiometricAuth(
                                                title = translateText(
                                                    appLanguage,
                                                    ar = "فتح ملاحظة محمية",
                                                    fr = "Ouvrir une note protégée",
                                                    en = "Unlock Protected Note",
                                                    tzm = "Ldi tazmilt tettwaḥerzen"
                                                ),
                                                subtitle = translateText(
                                                    appLanguage,
                                                    ar = "أكّد هويتك لعرض محتوى الملاحظة",
                                                    fr = "Confirmez votre identité pour lire cette note",
                                                    en = "Confirm your identity to read this note",
                                                    tzm = "Sentem timagit-ik i wakken ad teɣreḍ"
                                                ),
                                                onSuccess = onSuccess,
                                                onError = onError
                                            )
                                        } else {
                                            onError(
                                                translateText(
                                                    appLanguage,
                                                    ar = if (hasVaultPasskey) "البصمة غير متوفرة — استخدم رمز Passkey" else "قم بتعيين رمز Passkey احتياطي لفتح الملاحظة",
                                                    fr = if (hasVaultPasskey) "Biométrie indisponible — utilisez votre Passkey" else "Configurez un Passkey pour déverrouiller",
                                                    en = if (hasVaultPasskey) "Biometrics unavailable — enter your Passkey" else "Set a backup Passkey below to unlock",
                                                    tzm = "Ulac adad — seqdec Passkey"
                                                )
                                            )
                                        }
                                    },
                                    onVerifyPasskey = { passkey -> viewModel.verifyPasskeyForNoteAccess(passkey) },
                                    onSetPasskey = { passkey -> viewModel.setVaultPasskey(passkey) },
                                    onUnlocked = { unlocked -> viewModel.completeLockedNoteUnlock(unlocked) },
                                    onDismiss = { viewModel.dismissPendingLockedNoteUnlock() }
                                )

                                // Note Version History & Snapshots Sheet
                                activeVersionHistoryNote?.let { verNote ->
                                    val targetSyncId = verNote.syncId.ifBlank { editingNote?.syncId.orEmpty() }
                                    val versions by remember(targetSyncId) {
                                        viewModel.observeNoteVersions(targetSyncId)
                                    }.collectAsState(initial = emptyList())
                                    NoteVersionHistorySheet(
                                        visible = true,
                                        versions = versions,
                                        isDark = effectiveIsDark,
                                        isArabic = isArabic,
                                        isPremium = isPremium,
                                        onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
                                        onSaveCheckpoint = {
                                            viewModel.saveManualVersionCheckpoint(
                                                note = verNote,
                                                currentTitle = verNote.title,
                                                currentContent = verNote.content,
                                                currentPagesJson = verNote.pagesJson,
                                                currentChecklist = ChecklistItem.jsonToList(verNote.checklistJson),
                                                currentCategory = verNote.category
                                            )
                                        },
                                        onRestoreVersion = { selectedVer ->
                                            viewModel.restoreNoteVersion(selectedVer)
                                            activeVersionHistoryNote = null
                                        },
                                        onDismiss = { activeVersionHistoryNote = null }
                                    )
                                }

                                // Move Current Editor Note to Nested Folder Dialog
                                val currentEditor = editingNote
                                FolderManagerAndPickerDialog(
                                    visible = showEditorFolderPicker && currentEditor != null,
                                    folders = allFolders,
                                    currentFolderId = currentEditor?.folderId,
                                    isPickerMode = true,
                                    isDark = effectiveIsDark,
                                    isPremium = isPremium,
                                    onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
                                    onDismiss = { showEditorFolderPicker = false },
                                    onCreateFolder = { name, parentId, colorArgb ->
                                        viewModel.createFolder(name, parentId, colorArgb)
                                    },
                                    onRenameFolder = { folder, newName, colorArgb ->
                                        viewModel.renameFolder(folder, newName, colorArgb)
                                    },
                                    onDeleteFolder = { folder ->
                                        viewModel.deleteFolder(folder)
                                    },
                                    onSelectTargetFolder = { targetFolderId ->
                                        currentEditor?.let { viewModel.moveNoteToFolder(it, targetFolderId) }
                                        showEditorFolderPicker = false
                                    }
                                )

                                // AI Assistant Sheet (General + Editor Note Context)
                                val currentAiTarget = aiLaunchTarget
                                if (currentAiTarget != null) {
                                    val noteCtx = (currentAiTarget as? AiLaunchTarget.NoteContext)?.note
                                    val noteContextBody = remember(noteCtx, isArabic) {
                                        if (noteCtx == null) "" else {
                                            NotePagesCodec.buildShareableDraftText(
                                                title = noteCtx.title,
                                                rawPages = NotePagesCodec.decodePages(noteCtx.content, noteCtx.pagesJson),
                                                checklist = ChecklistItem.jsonToList(noteCtx.checklistJson),
                                                isArabic = isArabic
                                            )
                                        }
                                    }
                                    AiAssistantSheet(
                                        visible = true,
                                        isDark = effectiveIsDark,
                                        isArabic = isArabic,
                                        contextTitle = noteCtx?.title.orEmpty(),
                                        noteContextText = noteContextBody,
                                        isPremium = isPremium,
                                        remainingFreeAiQuota = remainingFreeAiQuota,
                                        onConsumeAiQuota = { viewModel.consumeAiQuotaIfAllowed() },
                                        onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
                                        onDismiss = { aiLaunchTarget = null },
                                        onInsertToNote = if (noteCtx != null) { aiText ->
                                            viewModel.applyAiTextToEditingNote(aiText, replaceExisting = false)
                                        } else null,
                                        onReplaceNote = if (noteCtx != null) { aiText ->
                                            viewModel.applyAiTextToEditingNote(aiText, replaceExisting = true)
                                        } else null,
                                        onAddChecklistItems = if (noteCtx != null) { items ->
                                            viewModel.applyAiChecklistToEditingNote(items)
                                        } else null,
                                        onSaveAsNewNote = if (noteCtx == null) { newTitle, newBody ->
                                            viewModel.openNewNoteWithInitialContent(
                                                initialTitle = newTitle,
                                                initialContent = newBody
                                            )
                                        } else null
                                    )
                                }

                                // Flashcards Study Mode Sheet
                                FlashcardsStudySheet(
                                    visible = flashcardsTargetNote != null,
                                    note = flashcardsTargetNote,
                                    isDark = effectiveIsDark,
                                    isArabic = isArabic,
                                    isPremium = isPremium,
                                    remainingFreeAiQuota = remainingFreeAiQuota,
                                    onConsumeAiQuota = { viewModel.consumeAiQuotaIfAllowed() },
                                    onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
                                    onDismiss = { flashcardsTargetNote = null }
                                )

                                // Interactive Knowledge Graph (#Tags & [[Backlinks]])
                                KnowledgeGraphSheet(
                                    visible = showKnowledgeGraph,
                                    notes = allActiveNotes,
                                    isDark = effectiveIsDark,
                                    isArabic = isArabic,
                                    isPremium = isPremium,
                                    onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
                                    onOpenNote = { targetNote ->
                                        viewModel.requestOpenNote(targetNote)
                                    },
                                    onFilterByTag = { tag ->
                                        viewModel.selectCategory("TAG:$tag")
                                    },
                                    onDismiss = { showKnowledgeGraph = false }
                                )

                                // Incoming Android Share Sheet Images Chooser
                                pendingSharedImagesChooser?.let { sharedUris ->
                                    AlertDialog(
                                        onDismissRequest = { pendingSharedImagesChooser = null },
                                        title = {
                                            Text(
                                                translateText(
                                                    appLanguage,
                                                    ar = "استيراد ${sharedUris.size} صور",
                                                    fr = "Importer ${sharedUris.size} images",
                                                    en = "Import ${sharedUris.size} Shared Image(s)",
                                                    tzm = "Kter-d ${sharedUris.size} n tugniwin"
                                                )
                                            )
                                        },
                                        text = {
                                            Text(
                                                translateText(
                                                    appLanguage,
                                                    ar = "اختر كيف تريد استلام الصور المشتركة:",
                                                    fr = "Choisissez où enregistrer les images partagées :",
                                                    en = "Choose how to handle the shared images:",
                                                    tzm = "Fren amek ara teḥrezḍ tugniwin-a:"
                                                )
                                            )
                                        },
                                        confirmButton = {
                                            TextButton(
                                                onClick = {
                                                    val urisCopy = sharedUris
                                                    pendingSharedImagesChooser = null
                                                    mainScope.launch {
                                                        val stored = urisCopy.mapNotNull { uri ->
                                                            NoteImageStorageManager.copyImageUriToInternalStorage(context, uri)
                                                        }
                                                        if (stored.isEmpty()) {
                                                            viewModel.showSnackbar(
                                                                if (isArabic) "تعذّر قراءة الصور المشتركة"
                                                                else "Could not read shared images"
                                                            )
                                                        } else {
                                                            val markdownBody = stored.joinToString("\n\n") { img ->
                                                                "![${img.displayName}](${img.filePath})"
                                                            }
                                                            viewModel.openNewNoteWithInitialContent(
                                                                initialTitle = if (isArabic) "صور مستوردة" else "Shared Images",
                                                                initialContent = markdownBody
                                                            )
                                                        }
                                                    }
                                                }
                                            ) {
                                                Text(tr("ملاحظة جديدة", "Nouvelle note", "New Note", "Tazmilt tamaynut"))
                                            }
                                        },
                                        dismissButton = {
                                            TextButton(
                                                onClick = {
                                                    val urisCopy = sharedUris
                                                    pendingSharedImagesChooser = null
                                                    viewModel.openScannerHub()
                                                    scannerViewModel.importDeviceFiles(urisCopy, appendToDocId = null, isArabic = isArabic)
                                                }
                                            ) {
                                                Text(tr("ماسح المستندات", "Scanner", "Document Scanner", "Amseḍru"))
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
