package com.example

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.style.TextAlign
import com.charfeddine.fluffy.scanner.domain.ScannerViewModel
import com.charfeddine.fluffy.scanner.ui.components.ScannerRootHost
import com.example.auth.BiometricAuthManager
import com.example.auth.BiometricAvailability
import com.example.data.model.NoteEntity
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.AuthWelcomeScreen
import com.example.ui.screens.FluffyHomeScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.ThemesScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppearanceConfig
import com.example.ui.theme.translateText
import com.example.utils.AppLockSuppression
import com.example.viewmodel.FluffyViewModel

internal sealed interface FluffyScreenState {
    data object Welcome : FluffyScreenState
    data object Home : FluffyScreenState
    data object Themes : FluffyScreenState
    data object Trash : FluffyScreenState
    data object Archive : FluffyScreenState
    data object ScannerHub : FluffyScreenState
    data class Editor(val note: NoteEntity) : FluffyScreenState
    data object Vault : FluffyScreenState
}

@Composable
internal fun MainAppScreenHost(
    activeScreen: FluffyScreenState,
    viewModel: FluffyViewModel,
    scannerViewModel: ScannerViewModel,
    biometricAuthManager: BiometricAuthManager,
    effectiveIsDark: Boolean,
    appLanguage: AppLanguage,
    isArabic: Boolean,
    appearanceConfig: AppearanceConfig,
    isPremium: Boolean,
    isCreatingNew: Boolean,
    selectedThemeId: String,
    isAuthBusy: Boolean,
    signInErrorMessage: String?,
    signInInfoMessage: String?,
    trashedNotes: List<NoteEntity>,
    archivedNotes: List<NoteEntity>,
    allActiveNotes: List<NoteEntity>,
    remainingFreeAiQuota: Int,
    vaultItems: List<com.example.data.model.VaultItemEntity>,
    vaultViewMode: com.example.data.model.NotesViewMode,
    vaultNoteMetaMap: Map<String, NoteEntity>,
    vaultSortOrder: com.example.data.model.NotesSortOrder,
    scannedDocs: List<com.charfeddine.fluffy.scanner.data.model.ScannedDocumentEntity>,
    isVaultOpen: Boolean,
    isVaultLockEnabled: Boolean,
    isVaultUnlockedForSession: Boolean,
    vaultSessionId: Long,
    hasVaultPasskey: Boolean,
    vaultPasskeyLockoutUntilMs: Long,
    snackbarMessage: String?,
    editorFontSizeSp: Float,
    editorTextAlign: String,
    editorExternalSyncNonce: Long,
    onExitExternalPdfSession: () -> Unit,
    onOpenAiAssistant: (AiLaunchTarget) -> Unit,
    onOpenFlashcards: (NoteEntity) -> Unit,
    onOpenVersionHistory: (NoteEntity) -> Unit,
    onOpenEditorFolderPicker: () -> Unit,
    onOpenKnowledgeGraph: () -> Unit
) {
    val isOnline by viewModel.isOnline.collectAsState()
    val isSynced by viewModel.isSynced.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val hasLoadedInitialVault by viewModel.hasLoadedInitialVault.collectAsState()
    val hasLoadedInitialArchive by viewModel.hasLoadedInitialArchive.collectAsState()
    val hasLoadedInitialTrash by viewModel.hasLoadedInitialTrash.collectAsState()
    val lastKnownVaultItemsCount by viewModel.lastKnownVaultItemsCount.collectAsState()
    val lastKnownArchiveNotesCount by viewModel.lastKnownArchiveNotesCount.collectAsState()
    val lastKnownTrashNotesCount by viewModel.lastKnownTrashNotesCount.collectAsState()

    AnimatedContent(
        targetState = activeScreen,
        contentKey = { screen ->
            when (screen) {
                FluffyScreenState.Welcome -> "welcome"
                FluffyScreenState.Home -> "home"
                FluffyScreenState.Themes -> "themes"
                FluffyScreenState.Trash -> "trash"
                FluffyScreenState.Archive -> "archive"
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
                        (slideInVertically { -it / 2 } + fadeIn()).togetherWith(fadeOut())
                    }
                    initialState is FluffyScreenState.Vault -> {
                        fadeIn().togetherWith(slideOutVertically { -it / 2 } + fadeOut())
                    }
                    targetState is FluffyScreenState.Editor ||
                        targetState is FluffyScreenState.Themes ||
                        targetState is FluffyScreenState.Trash ||
                        targetState is FluffyScreenState.Archive ||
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
                    onGoogleIdToken = { idToken -> viewModel.signInWithGoogleIdToken(idToken) },
                    onEmailSignIn = { email, password -> viewModel.signInWithEmailPassword(email, password) },
                    onEmailSignUp = { username, email, password, confirm ->
                        viewModel.signUpWithEmailPassword(username, email, password, confirm)
                    },
                    onResetPassword = { email -> viewModel.sendPasswordResetEmail(email) },
                    onClearAuthMessages = { viewModel.clearAuthMessages() },
                    onEnterGuestMode = { guestName -> viewModel.enterGuestMode(guestName) }
                )
            }
            FluffyScreenState.Themes -> {
                ThemesScreen(
                    selectedThemeId = selectedThemeId,
                    isDark = effectiveIsDark,
                    isArabic = isArabic,
                    isPremium = isPremium,
                    onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
                    onSelectTheme = { preset -> viewModel.selectTheme(preset) },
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
                    isOnline = isOnline,
                    isSynced = isSynced,
                    isSyncing = isSyncing,
                    syncState = syncState,
                    isCloudSignedIn = currentUser != null,
                    isInitialLoading = !hasLoadedInitialTrash,
                    lastKnownItemCount = lastKnownTrashNotesCount,
                    onRetrySync = { viewModel.retrySync() },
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
                    isOnline = isOnline,
                    isSynced = isSynced,
                    isSyncing = isSyncing,
                    syncState = syncState,
                    isCloudSignedIn = currentUser != null,
                    isInitialLoading = !hasLoadedInitialArchive,
                    lastKnownItemCount = lastKnownArchiveNotesCount,
                    onRetrySync = { viewModel.retrySync() },
                    onBack = { viewModel.closeArchiveScreen() }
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
                        onExitExternalPdfSession()
                        viewModel.closeScannerHub()
                    },
                    isOnline = isOnline,
                    isSynced = isSynced,
                    isSyncing = isSyncing,
                    syncState = syncState,
                    isCloudSignedIn = currentUser != null,
                    onRetrySync = { viewModel.retrySync() },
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
                    onSaveLiteralText = { title, content -> viewModel.saveLiteralTextToVault(title, content) },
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
                    onReorderVaultItems = { reordered -> viewModel.reorderVaultItems(reordered) },
                    onTogglePinItem = { item -> viewModel.toggleVaultItemPin(item) },
                    onToggleFavoriteItem = { item -> viewModel.toggleVaultItemFavorite(item) },
                    onToggleChecklistItem = { item, index -> viewModel.toggleVaultChecklistItem(item, index) },
                    onSetItemReminder = { item, millis -> viewModel.setVaultItemReminder(item, millis) },
                    onSaveFileUri = { uri -> viewModel.saveFileToVault(uri) },
                    onExportItemToUri = { item, destUri -> viewModel.exportVaultItemToUri(item, destUri) },
                    onMoveToNotes = { item -> viewModel.moveVaultItemToNotes(item) },
                    onMoveOutOfVaultWithEdits = { item, updatedNote -> viewModel.moveVaultItemToNotes(item, updatedNote) },
                    onDeleteItem = { item -> viewModel.deleteVaultItem(item) },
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
                    onVerifyPasskey = { passkey -> viewModel.verifyVaultPasskey(passkey) },
                    editorFontSizeSp = editorFontSizeSp,
                    editorTextAlign = when (editorTextAlign.lowercase()) {
                        "center" -> TextAlign.Center
                        "end" -> TextAlign.End
                        else -> TextAlign.Start
                    },
                    onEditorFontSizeChanged = { sizeSp -> viewModel.setEditorFontSizeSp(sizeSp) },
                    onEditorTextAlignChanged = { align ->
                        val key = when (align) {
                            TextAlign.Center -> "center"
                            TextAlign.End -> "end"
                            else -> "start"
                        }
                        viewModel.setEditorTextAlign(key)
                    },
                    onOpenScanner = {
                        viewModel.closeVault()
                        viewModel.openScannerHub()
                    },
                    isOnline = isOnline,
                    isSynced = isSynced,
                    isSyncing = isSyncing,
                    syncState = syncState,
                    isCloudSignedIn = currentUser != null,
                    isInitialLoading = !hasLoadedInitialVault,
                    lastKnownItemCount = lastKnownVaultItemsCount,
                    onRetrySync = { viewModel.retrySync() }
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
                        "center" -> TextAlign.Center
                        "end" -> TextAlign.End
                        else -> TextAlign.Start
                    },
                    onFontSizeChanged = { sizeSp -> viewModel.setEditorFontSizeSp(sizeSp) },
                    onTextAlignChanged = { align ->
                        val key = when (align) {
                            TextAlign.Center -> "center"
                            TextAlign.End -> "end"
                            else -> "start"
                        }
                        viewModel.setEditorTextAlign(key)
                    },
                    allNotes = allActiveNotes,
                    onOpenLinkedNote = { target -> viewModel.requestOpenNote(target) },
                    onFilterByTag = { tag ->
                        viewModel.selectCategory("TAG:$tag")
                        viewModel.closeEditor()
                    },
                    externalContentNonce = editorExternalSyncNonce,
                    onOpenAiAssistant = { currentNote -> onOpenAiAssistant(AiLaunchTarget.NoteContext(currentNote)) },
                    onOpenFlashcards = { currentNote -> onOpenFlashcards(currentNote) },
                    onOpenVersionHistory = { currentNote -> onOpenVersionHistory(currentNote) },
                    onOpenFolderPicker = onOpenEditorFolderPicker,
                    onToggleNoteLock = { currentNote -> viewModel.toggleNoteLock(currentNote) }
                )
            }
            FluffyScreenState.Home -> {
                FluffyHomeScreen(
                    viewModel = viewModel,
                    onToggleBiometricAuth = { enable ->
                        AppLockSuppression.markExternalSystemFlow()
                        biometricAuthManager.promptBiometricAuth(
                            title = if (enable) {
                                if (isArabic) "تفعيل قفل البصمة" else "Enable Biometric Lock"
                            } else {
                                if (isArabic) "إلغاء قفل البصمة" else "Disable Biometric Lock"
                            },
                            subtitle = if (enable) {
                                if (isArabic) "يرجى تأكيد هويتك لتفعيل القفل" else "Please confirm your identity to enable lock"
                            } else {
                                if (isArabic) "يرجى تأكيد هويتك لإلغاء القفل" else "Confirm your identity to disable lock"
                            },
                            onSuccess = {
                                viewModel.setBiometricEnabled(enable)
                                viewModel.showSnackbar(
                                    if (enable) {
                                        if (isArabic) "تم تفعيل قفل البصمة بنجاح 🔒" else "Biometric lock enabled 🔒"
                                    } else {
                                        if (isArabic) "تم إلغاء قفل البصمة" else "Biometric lock disabled"
                                    }
                                )
                            },
                            onError = {
                                viewModel.showSnackbar(
                                    if (isArabic) "تعذر تأكيد الهوية: $it" else "Authentication cancelled: $it"
                                )
                            }
                        )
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
                    onOpenKnowledgeGraph = onOpenKnowledgeGraph,
                    onOpenFreeAi = { onOpenAiAssistant(AiLaunchTarget.General) }
                )
            }
        }
    }
}
