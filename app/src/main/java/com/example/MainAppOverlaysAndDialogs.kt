package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.charfeddine.fluffy.scanner.domain.ScannerViewModel
import com.example.auth.BiometricAuthManager
import com.example.auth.BiometricAvailability
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteEntity
import com.example.data.model.NoteFolderEntity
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
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.tr
import com.example.ui.theme.translateText
import com.example.update.AppUpdateManager
import com.example.update.UpdateUiState
import com.example.utils.AppLockSuppression
import com.example.data.repository.FirebaseUserInfo
import com.example.viewmodel.FluffyViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal sealed interface AiLaunchTarget {
    data object General : AiLaunchTarget
    data class NoteContext(val note: NoteEntity) : AiLaunchTarget
}

@Composable
internal fun MainAppOverlaysAndDialogs(
    context: Context,
    mainScope: CoroutineScope,
    viewModel: FluffyViewModel,
    scannerViewModel: ScannerViewModel,
    biometricAuthManager: BiometricAuthManager,
    effectiveIsDark: Boolean,
    appLanguage: AppLanguage,
    isArabic: Boolean,
    showAuthDialog: Boolean,
    currentUser: FirebaseUserInfo?,
    isGuestMode: Boolean,
    isAuthBusy: Boolean,
    cloudSyncStatus: com.example.data.repository.CloudSyncStatus,
    showUpdateDialog: Boolean,
    isAppLocked: Boolean,
    isVaultOpen: Boolean,
    updateState: UpdateUiState,
    showPremiumUpgradeDialog: Boolean,
    isPremium: Boolean,
    ownPremiumRequest: com.example.data.model.PremiumRequestItem?,
    isSubmittingPremiumRequest: Boolean,
    pendingLockedNoteUnlock: NoteEntity?,
    hasVaultPasskey: Boolean,
    vaultPasskeyLockoutUntilMs: Long,
    activeVersionHistoryNote: NoteEntity?,
    onDismissVersionHistory: () -> Unit,
    editingNote: NoteEntity?,
    showEditorFolderPicker: Boolean,
    onDismissEditorFolderPicker: () -> Unit,
    allFolders: List<NoteFolderEntity>,
    allActiveNotes: List<NoteEntity>,
    aiLaunchTarget: AiLaunchTarget?,
    onDismissAiLaunch: () -> Unit,
    remainingFreeAiQuota: Int,
    flashcardsTargetNote: NoteEntity?,
    onDismissFlashcards: () -> Unit,
    showKnowledgeGraph: Boolean,
    onDismissKnowledgeGraph: () -> Unit,
    pendingSharedImagesChooser: List<Uri>?,
    onDismissSharedImagesChooser: () -> Unit
) {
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
        onSubmitActivationRequestWithPlan = { note, plan -> viewModel.submitPremiumActivationRequest(note, plan) },
        onDismiss = { viewModel.closePremiumUpgradeDialog() }
    )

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
                onDismissVersionHistory()
            },
            onDismiss = onDismissVersionHistory
        )
    }

    FolderManagerAndPickerDialog(
        visible = showEditorFolderPicker && editingNote != null,
        folders = allFolders,
        currentFolderId = editingNote?.folderId,
        isPickerMode = true,
        isDark = effectiveIsDark,
        isPremium = isPremium,
        onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
        onDismiss = onDismissEditorFolderPicker,
        onCreateFolder = { name, parentId, colorArgb -> viewModel.createFolder(name, parentId, colorArgb) },
        onRenameFolder = { folder, newName, colorArgb -> viewModel.renameFolder(folder, newName, colorArgb) },
        onDeleteFolder = { folder -> viewModel.deleteFolder(folder) },
        onSelectTargetFolder = { targetFolderId ->
            editingNote?.let { viewModel.moveNoteToFolder(it, targetFolderId) }
            onDismissEditorFolderPicker()
        }
    )

    if (aiLaunchTarget != null) {
        val noteCtx = (aiLaunchTarget as? AiLaunchTarget.NoteContext)?.note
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
            onDismiss = onDismissAiLaunch,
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
                viewModel.openNewNoteWithInitialContent(initialTitle = newTitle, initialContent = newBody)
            } else null
        )
    }

    FlashcardsStudySheet(
        visible = flashcardsTargetNote != null,
        note = flashcardsTargetNote,
        isDark = effectiveIsDark,
        isArabic = isArabic,
        isPremium = isPremium,
        remainingFreeAiQuota = remainingFreeAiQuota,
        onConsumeAiQuota = { viewModel.consumeAiQuotaIfAllowed() },
        onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
        onDismiss = onDismissFlashcards
    )

    KnowledgeGraphSheet(
        visible = showKnowledgeGraph,
        notes = allActiveNotes,
        isDark = effectiveIsDark,
        isArabic = isArabic,
        isPremium = isPremium,
        onRequestPremiumUpgrade = { viewModel.openPremiumUpgradeDialog() },
        onOpenNote = { targetNote -> viewModel.requestOpenNote(targetNote) },
        onFilterByTag = { tag -> viewModel.selectCategory("TAG:$tag") },
        onDismiss = onDismissKnowledgeGraph
    )

    pendingSharedImagesChooser?.let { sharedUris ->
        AlertDialog(
            onDismissRequest = onDismissSharedImagesChooser,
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
                        onDismissSharedImagesChooser()
                        mainScope.launch {
                            val stored = sharedUris.mapNotNull { uri ->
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
                        onDismissSharedImagesChooser()
                        viewModel.openScannerHub()
                        scannerViewModel.importDeviceFiles(sharedUris, appendToDocId = null, isArabic = isArabic)
                    }
                ) {
                    Text(tr("ماسح المستندات", "Scanner", "Document Scanner", "Amseḍru"))
                }
            }
        )
    }
}
