package com.example.data.repository

import android.content.Context
import android.util.Base64
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.example.data.model.AdminAccountEntry
import com.example.data.model.AdminAccountPolicy
import com.example.data.model.CrashReportItem
import com.example.data.model.CrashReportStatus
import com.example.data.model.DriveAccessRequestItem
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.PremiumPlanDuration
import com.example.data.model.PremiumRequestItem
import com.example.data.model.PremiumRequestStatus
import com.example.data.model.VaultItemEntity
import com.example.data.storage.AudioCloudPolicy
import com.example.data.storage.FluffySettingsSnapshot
import com.example.data.storage.LocalDeviceStorageManager
import com.example.data.storage.NoteImageStorageManager
import com.example.data.storage.NotesVaultCryptoHelper
import com.example.utils.CrashReporter
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

data class FirebaseUserInfo(
    val uid: String,
    val email: String?,
    val displayName: String?,
    val photoUrl: String?
)

sealed interface CloudSyncStatus {
    data object Disconnected : CloudSyncStatus
    data object Syncing : CloudSyncStatus
    data class Synced(val lastSyncAt: Long, val syncedCount: Int) : CloudSyncStatus
    data class Error(val messageAr: String, val messageEn: String) : CloudSyncStatus
}

data class RemoteNotesSnapshot(
    val upserted: List<NoteEntity>,
    val removedSyncIds: List<String>,
    val hasPendingWrites: Boolean
)

data class RemoteVaultItemPayload(
    val item: VaultItemEntity,
    val rawFileBase64: String?,
    val noteMetaJson: String? = null
)

data class RemoteSettingsPayload(
    val snapshot: FluffySettingsSnapshot,
    val updatedAt: Long
)

object FirebaseSyncRepository {

    private const val TAG = "FirebaseSyncRepository"
    private const val COLLECTION_USERS = "users"
    private const val COLLECTION_NOTES = "notes"
    private const val COLLECTION_SETTINGS = "settings"
    private const val DOC_PREFERENCES = "preferences"
    private const val COLLECTION_VAULT = "vault"
    private const val COLLECTION_PREMIUM_REQUESTS = "premium_requests"
    private const val COLLECTION_DRIVE_ACCESS_REQUESTS = "drive_access_requests"
    private const val COLLECTION_ADMINS = "admins"
    private const val COLLECTION_CRASH_REPORTS = "crash_reports"

    // Keep inline file base64 strictly below Firestore's 1 MiB document size limit
    private const val MAX_FIRESTORE_INLINE_BYTES = 520 * 1024L

    fun isFirebaseAvailable(context: Context): Boolean {
        return try {
            FirebaseApp.getApps(context.applicationContext).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveStringResourceByName(context: Context, name: String): String {
        val appCtx = context.applicationContext ?: context
        val res = appCtx.resources
        val candidatePackages = listOf(appCtx.packageName, context.packageName, "com.example").distinct()
        for (pkg in candidatePackages) {
            val resId = res.getIdentifier(name, "string", pkg)
            if (resId != 0) {
                val value = runCatching { res.getString(resId).trim() }.getOrNull().orEmpty()
                if (value.isNotEmpty()) return value
            }
        }
        val reflectedResId = runCatching {
            val rStringClass = Class.forName("com.example.R\$string")
            rStringClass.getField(name).getInt(null)
        }.getOrNull() ?: 0
        if (reflectedResId != 0) {
            val value = runCatching { res.getString(reflectedResId).trim() }.getOrNull().orEmpty()
            if (value.isNotEmpty()) return value
        }
        return ""
    }

    fun getWebClientId(context: Context): String {
        return resolveStringResourceByName(context, "default_web_client_id")
    }

    private fun getAuthOrNull(context: Context): FirebaseAuth? {
        if (!isFirebaseAvailable(context)) return null
        return runCatching { Firebase.auth }.getOrNull()
    }

    private fun getFirestoreOrNull(context: Context): FirebaseFirestore? {
        if (!isFirebaseAvailable(context)) return null
        return runCatching {
            val dbId = resolveStringResourceByName(context, "firestore_database_id")
                .ifBlank { context.getString(com.example.R.string.firestore_database_id).trim() }
            require(dbId.isNotEmpty() && dbId != "(default)") {
                "Named firestore_database_id resource is missing"
            }
            FirebaseFirestore.getInstance(FirebaseApp.getInstance(), dbId)
        }.getOrNull()
    }

    fun FirebaseUser.toUserInfo(): FirebaseUserInfo = FirebaseUserInfo(
        uid = uid,
        email = email,
        displayName = displayName,
        photoUrl = photoUrl?.toString()
    )

    fun observeAuthState(context: Context): Flow<FirebaseUserInfo?> {
        val auth = getAuthOrNull(context) ?: return flowOf(null)
        return callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                trySend(firebaseAuth.currentUser?.toUserInfo())
            }
            auth.addAuthStateListener(listener)
            trySend(auth.currentUser?.toUserInfo())
            awaitClose { auth.removeAuthStateListener(listener) }
        }
    }

    fun currentUser(context: Context): FirebaseUserInfo? {
        return getAuthOrNull(context)?.currentUser?.toUserInfo()
    }

    suspend fun signInWithGoogleIdToken(context: Context, idToken: String): Result<FirebaseUserInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val auth = getAuthOrNull(context)
                    ?: throw IllegalStateException("Firebase is not initialized. Check app/google-services.json")
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                val result = auth.signInWithCredential(credential).await()
                val user = result.user ?: throw IllegalStateException("No authenticated user returned")
                user.toUserInfo()
            }
        }

    suspend fun signInWithEmailPassword(
        context: Context,
        email: String,
        password: String
    ): Result<FirebaseUserInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val auth = getAuthOrNull(context)
                ?: throw IllegalStateException("Firebase is not initialized. Check app/google-services.json")
            val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: throw IllegalStateException("No authenticated user returned")
            user.toUserInfo()
        }
    }

    suspend fun signUpWithEmailPassword(
        context: Context,
        email: String,
        password: String
    ): Result<FirebaseUserInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val auth = getAuthOrNull(context)
                ?: throw IllegalStateException("Firebase is not initialized. Check app/google-services.json")
            val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: throw IllegalStateException("No authenticated user returned")
            user.toUserInfo()
        }
    }

    suspend fun sendPasswordResetEmail(
        context: Context,
        email: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val auth = getAuthOrNull(context)
                ?: throw IllegalStateException("Firebase is not initialized. Check app/google-services.json")
            auth.sendPasswordResetEmail(email.trim()).await()
            Unit
        }
    }

    suspend fun updateUserDisplayName(
        context: Context,
        fullName: String
    ): Result<FirebaseUserInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val user = getAuthOrNull(context)?.currentUser
                ?: throw IllegalStateException("No signed in user")
            val request = UserProfileChangeRequest.Builder()
                .setDisplayName(fullName.trim())
                .build()
            user.updateProfile(request).await()
            user.reload().await()
            user.toUserInfo()
        }
    }

    suspend fun signOut(context: Context) {
        runCatching {
            getAuthOrNull(context)?.signOut()
            val webClientId = getWebClientId(context)
            val gsoBuilder = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
            if (webClientId.isNotBlank()) {
                gsoBuilder.requestIdToken(webClientId)
            }
            GoogleSignIn.getClient(context, gsoBuilder.build()).signOut().await()
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }

    // --- Cloud Firestore Notes Sync (users/{userId}/notes) ---

    suspend fun upsertNote(context: Context, userId: String, note: NoteEntity) {
        if (userId.isBlank()) return
        // Rule: Notes (content + attached images) exceeding 900 KB are saved locally only and MUST NOT sync to cloud.
        if (!NoteImageStorageManager.canSyncNoteToCloud(note)) return

        val db = getFirestoreOrNull(context) ?: return
        val syncKey = note.syncId.ifBlank { return }
        val allowAudioInCloud = AudioCloudPolicy.canStoreNoteAudioInCloud(note)
        val isPureAudioNote = note.content.isBlank() &&
            note.pagesJson.isBlank() &&
            note.checklistJson.isBlank() &&
            (note.title.isBlank() || note.category == "صوتي" || note.category == "Audio")

        // Rule: Audio recordings exceeding 900 MB MUST NOT be stored in the cloud.
        if (!allowAudioInCloud && isPureAudioNote) {
            return
        }

        val path = "$COLLECTION_USERS/$userId/$COLLECTION_NOTES/$syncKey"
        val cloudAudioDuration = if (allowAudioInCloud) note.audioDurationSec else 0
        val cloudAudioByteSize = if (allowAudioInCloud) note.audioByteSize else 0L
        val data = hashMapOf(
            "syncId" to syncKey,
            "userId" to userId,
            "title" to note.title,
            "content" to note.content,
            "pagesJson" to note.pagesJson,
            "category" to note.category,
            "colorPreset" to note.colorPreset,
            "backgroundId" to note.backgroundId,
            "customColorArgb" to note.customColorArgb,
            "isPinned" to note.isPinned,
            "isFavorite" to note.isFavorite,
            "isArchived" to note.isArchived,
            "isDeleted" to note.isDeleted,
            "deletedAt" to note.deletedAt,
            "reminderAt" to note.reminderAt,
            "folderId" to note.folderId,
            "isLocked" to note.isLocked,
            "checklistJson" to note.checklistJson,
            "audioDurationSec" to cloudAudioDuration,
            "audioByteSize" to cloudAudioByteSize,
            "audioExcludedOverLimit" to !allowAudioInCloud,
            "createdAt" to note.createdAt,
            "updatedAt" to note.updatedAt,
            "sortOrder" to note.sortOrder,
            "serverUpdatedAt" to FieldValue.serverTimestamp()
        )
        try {
            db.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_NOTES)
                .document(syncKey)
                .set(data, SetOptions.merge())
                .await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, path)
            throw e
        }
    }

    suspend fun deleteNote(context: Context, userId: String, syncId: String) {
        if (userId.isBlank() || syncId.isBlank()) return
        val db = getFirestoreOrNull(context) ?: return
        val path = "$COLLECTION_USERS/$userId/$COLLECTION_NOTES/$syncId"
        try {
            db.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_NOTES)
                .document(syncId)
                .delete()
                .await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            throw e
        }
    }

    suspend fun fetchNotesOnce(context: Context, userId: String): List<NoteEntity> {
        if (userId.isBlank()) return emptyList()
        val db = getFirestoreOrNull(context) ?: return emptyList()
        val path = "$COLLECTION_USERS/$userId/$COLLECTION_NOTES"
        return try {
            val snap = db.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_NOTES)
                .get()
                .await()
            snap.documents.mapNotNull { it.toNoteEntityOrNull() }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            throw e
        }
    }

    fun observeNotes(context: Context, userId: String): Flow<RemoteNotesSnapshot> {
        if (userId.isBlank()) return flowOf()
        val db = getFirestoreOrNull(context) ?: return flowOf()
        val path = "$COLLECTION_USERS/$userId/$COLLECTION_NOTES"
        return callbackFlow {
            val reg = db.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_NOTES)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        close(error)
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener

                    val upserted = mutableListOf<NoteEntity>()
                    val removed = mutableListOf<String>()
                    snapshot.documentChanges.forEach { change ->
                        when (change.type) {
                            DocumentChange.Type.ADDED,
                            DocumentChange.Type.MODIFIED -> {
                                change.document.toNoteEntityOrNull()?.let { upserted.add(it) }
                            }
                            DocumentChange.Type.REMOVED -> {
                                val sid = change.document.getString("syncId")
                                    ?.takeIf { it.isNotBlank() }
                                    ?: change.document.id
                                removed.add(sid)
                            }
                        }
                    }

                    trySend(
                        RemoteNotesSnapshot(
                            upserted = upserted,
                            removedSyncIds = removed,
                            hasPendingWrites = snapshot.metadata.hasPendingWrites()
                        )
                    )
                }
            awaitClose { reg.remove() }
        }
    }

    // --- Cloud Firestore Settings Sync (users/{userId}/settings/preferences) ---

    suspend fun upsertSettings(
        context: Context,
        userId: String,
        settings: FluffySettingsSnapshot,
        updatedAt: Long = System.currentTimeMillis()
    ) {
        if (userId.isBlank()) return
        val db = getFirestoreOrNull(context) ?: return
        val path = "$COLLECTION_USERS/$userId/$COLLECTION_SETTINGS/$DOC_PREFERENCES"
        val data = hashMapOf(
            "userId" to userId,
            "isDarkMode" to settings.isDarkMode,
            "isArabic" to settings.isArabic,
            "isGridView" to settings.isGridView,
            "notesViewMode" to settings.notesViewMode,
            "isBiometricEnabled" to settings.isBiometricEnabled,
            "selectedCategory" to settings.selectedCategory,
            "cloudSyncEnabled" to settings.cloudSyncEnabled,
            "selectedThemeId" to settings.selectedThemeId,
            "appLanguageCode" to settings.appLanguageCode,
            "nonScreenshotEnabled" to settings.nonScreenshotEnabled,
            "coloredContainerBorders" to settings.coloredContainerBorders,
            "isPremium" to settings.isPremium,
            "fabMenuStyle" to settings.fabMenuStyle,
            "selectedFontId" to settings.selectedFontId,
            "vaultViewMode" to settings.vaultViewMode,
            "lastCustomFabMenuStyle" to settings.lastCustomFabMenuStyle,
            "isVaultLockEnabled" to settings.isVaultLockEnabled,
            "editorFontSizeSp" to settings.editorFontSizeSp.toDouble(),
            "editorTextAlign" to settings.editorTextAlign,
            "useGoogleAccountName" to settings.useGoogleAccountName,
            "profileFirstName" to settings.profileFirstName,
            "profileLastName" to settings.profileLastName,
            "profileAvatarChoice" to settings.profileAvatarChoice,
            "floatingGlassDockEnabled" to settings.floatingGlassDockEnabled,
            "themeMode" to settings.themeMode,
            "appFontScale" to settings.appFontScale.toDouble(),
            "lineHeightMultiplier" to settings.lineHeightMultiplier.toDouble(),
            "cardCornerStyle" to settings.cardCornerStyle,
            "backdropOrbMode" to settings.backdropOrbMode,
            "wallpaperDimAlpha" to settings.wallpaperDimAlpha.toDouble(),
            "wallpaperBlurEnabled" to settings.wallpaperBlurEnabled,
            "cardPreviewDensity" to settings.cardPreviewDensity,
            "cardShowImagePreview" to settings.cardShowImagePreview,
            "cardShowChecklistPreview" to settings.cardShowChecklistPreview,
            "cardShowDateFooter" to settings.cardShowDateFooter,
            "useDynamicColor" to settings.useDynamicColor,
            "customAccentArgb" to settings.customAccentArgb,
            "reduceMotionEnabled" to settings.reduceMotionEnabled,
            "updatedAt" to updatedAt,
            "serverUpdatedAt" to FieldValue.serverTimestamp()
        )
        try {
            db.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_SETTINGS)
                .document(DOC_PREFERENCES)
                .set(data, SetOptions.merge())
                .await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, path)
            throw e
        }
    }

    suspend fun fetchSettingsOnce(context: Context, userId: String): RemoteSettingsPayload? {
        if (userId.isBlank()) return null
        val db = getFirestoreOrNull(context) ?: return null
        val path = "$COLLECTION_USERS/$userId/$COLLECTION_SETTINGS/$DOC_PREFERENCES"
        return try {
            val doc = db.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_SETTINGS)
                .document(DOC_PREFERENCES)
                .get()
                .await()
            if (!doc.exists()) null else doc.toSettingsPayloadOrNull()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.GET, path)
            null
        }
    }

    fun observeSettings(context: Context, userId: String): Flow<RemoteSettingsPayload?> {
        if (userId.isBlank()) return flowOf()
        val db = getFirestoreOrNull(context) ?: return flowOf()
        val path = "$COLLECTION_USERS/$userId/$COLLECTION_SETTINGS/$DOC_PREFERENCES"
        return callbackFlow {
            val reg = db.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_SETTINGS)
                .document(DOC_PREFERENCES)
                .addSnapshotListener { doc, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.GET, path)
                        return@addSnapshotListener
                    }
                    if (doc != null && doc.exists() && !doc.metadata.hasPendingWrites()) {
                        trySend(doc.toSettingsPayloadOrNull())
                    }
                }
            awaitClose { reg.remove() }
        }
    }

    // --- Cloud Firestore Immutable Vault Sync (users/{userId}/vault/{vaultId}) ---

    suspend fun upsertVaultItemIfAbsent(context: Context, userId: String, item: VaultItemEntity) {
        if (userId.isBlank() || item.id.isBlank()) return
        val plainItem = LocalDeviceStorageManager.decryptVaultItemFromStorage(context, item)
        // Rule: Audio recordings exceeding 900 MB MUST NOT be stored in the cloud.
        if (!AudioCloudPolicy.canStoreVaultItemInCloud(plainItem)) return
        val vaultMeta = LocalDeviceStorageManager.loadVaultNoteMetadata(context, plainItem.id)
        if (vaultMeta != null && !NoteImageStorageManager.canSyncNoteToCloud(vaultMeta)) return

        val db = getFirestoreOrNull(context) ?: return
        val path = "$COLLECTION_USERS/$userId/$COLLECTION_VAULT/${plainItem.id}"
        try {
            val ref = db.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_VAULT)
                .document(plainItem.id)

            val existing = ref.get().await()
            if (existing.exists()) return // Write-once immutable guarantee!

            var inlineFileB64: String? = null
            if (plainItem.fileName.isNotEmpty() && plainItem.localFilePath.isNotBlank()) {
                val file = File(plainItem.localFilePath)
                if (file.exists() && file.length() <= MAX_FIRESTORE_INLINE_BYTES + 64L) {
                    val plainBytes = NotesVaultCryptoHelper.readDecryptedFileBytes(context, file)
                    if (plainBytes != null && plainBytes.size <= MAX_FIRESTORE_INLINE_BYTES) {
                        inlineFileB64 = Base64.encodeToString(plainBytes, Base64.NO_WRAP)
                    }
                }
            }

            val noteMetaJson = LocalDeviceStorageManager.loadVaultNoteMetaJson(context, plainItem.id)
                ?.takeIf { it.toByteArray(Charsets.UTF_8).size <= MAX_FIRESTORE_INLINE_BYTES }

            val data = hashMapOf(
                "id" to plainItem.id,
                "userId" to userId,
                "title" to plainItem.title,
                "literalContent" to plainItem.literalContent,
                "fileName" to plainItem.fileName,
                "mimeType" to plainItem.mimeType,
                "byteSize" to plainItem.byteSize,
                "sha256" to plainItem.sha256,
                "createdAt" to plainItem.createdAt,
                "isImmutable" to true,
                "rawFileBase64" to (inlineFileB64 ?: ""),
                "noteMetaJson" to (noteMetaJson ?: ""),
                "serverCreatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(data).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    /**
     * Updates an edited Vault note or voice note in Cloud Firestore (when within 900MB audio policy).
     * Note: Scanner files are strictly excluded from cloud sync per ScannerLocalStoragePolicy.
     */
    suspend fun upsertVaultItem(context: Context, userId: String, item: VaultItemEntity) {
        if (userId.isBlank() || item.id.isBlank()) return
        val plainItem = LocalDeviceStorageManager.decryptVaultItemFromStorage(context, item)
        if (!AudioCloudPolicy.canStoreVaultItemInCloud(plainItem)) return
        val vaultMeta = LocalDeviceStorageManager.loadVaultNoteMetadata(context, plainItem.id)
        if (vaultMeta != null && !NoteImageStorageManager.canSyncNoteToCloud(vaultMeta)) return

        val db = getFirestoreOrNull(context) ?: return
        val path = "$COLLECTION_USERS/$userId/$COLLECTION_VAULT/${plainItem.id}"
        try {
            val ref = db.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_VAULT)
                .document(plainItem.id)

            var inlineFileB64: String? = null
            if (plainItem.fileName.isNotEmpty() && plainItem.localFilePath.isNotBlank()) {
                val file = File(plainItem.localFilePath)
                if (file.exists() && file.length() <= MAX_FIRESTORE_INLINE_BYTES + 64L) {
                    val plainBytes = NotesVaultCryptoHelper.readDecryptedFileBytes(context, file)
                    if (plainBytes != null && plainBytes.size <= MAX_FIRESTORE_INLINE_BYTES) {
                        inlineFileB64 = Base64.encodeToString(plainBytes, Base64.NO_WRAP)
                    }
                }
            }

            val noteMetaJson = LocalDeviceStorageManager.loadVaultNoteMetaJson(context, plainItem.id)
                ?.takeIf { it.toByteArray(Charsets.UTF_8).size <= MAX_FIRESTORE_INLINE_BYTES }

            val data = hashMapOf(
                "id" to plainItem.id,
                "userId" to userId,
                "title" to plainItem.title,
                "literalContent" to plainItem.literalContent,
                "fileName" to plainItem.fileName,
                "mimeType" to plainItem.mimeType,
                "byteSize" to plainItem.byteSize,
                "sha256" to plainItem.sha256,
                "createdAt" to plainItem.createdAt,
                "isImmutable" to plainItem.isImmutable,
                "rawFileBase64" to (inlineFileB64 ?: ""),
                "noteMetaJson" to (noteMetaJson ?: ""),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(data, SetOptions.merge()).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    suspend fun fetchVaultItemsOnce(context: Context, userId: String): List<RemoteVaultItemPayload> {
        if (userId.isBlank()) return emptyList()
        val db = getFirestoreOrNull(context) ?: return emptyList()
        val path = "$COLLECTION_USERS/$userId/$COLLECTION_VAULT"
        return try {
            val snap = db.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_VAULT)
                .get()
                .await()
            snap.documents.mapNotNull { it.toVaultItemPayloadOrNull() }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    fun observeVaultItems(context: Context, userId: String): Flow<List<RemoteVaultItemPayload>> {
        if (userId.isBlank()) return flowOf()
        val db = getFirestoreOrNull(context) ?: return flowOf()
        val path = "$COLLECTION_USERS/$userId/$COLLECTION_VAULT"
        return callbackFlow {
            val reg = db.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_VAULT)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    val added = snapshot.documentChanges
                        .filter { it.type == DocumentChange.Type.ADDED }
                        .mapNotNull { it.document.toVaultItemPayloadOrNull() }
                    if (added.isNotEmpty()) {
                        trySend(added)
                    }
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun deleteVaultItem(context: Context, userId: String, itemId: String) {
        if (userId.isBlank() || itemId.isBlank()) return
        val db = getFirestoreOrNull(context) ?: return
        val path = "$COLLECTION_USERS/$userId/$COLLECTION_VAULT/$itemId"
        try {
            db.collection(COLLECTION_USERS)
                .document(userId)
                .collection(COLLECTION_VAULT)
                .document(itemId)
                .delete()
                .await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    // --- Cloud Firestore Premium Activation Requests (premium_requests/{userId}) ---

    suspend fun submitPremiumActivationRequest(
        context: Context,
        user: FirebaseUserInfo,
        note: String = "",
        planDuration: PremiumPlanDuration = PremiumPlanDuration.LIFETIME
    ): Result<PremiumRequestItem> = withContext(Dispatchers.IO) {
        val uid = user.uid.trim()
        val authUser = getAuthOrNull(context)?.currentUser
        val cleanEmail = (authUser?.email ?: user.email).orEmpty().trim().take(320)
        if (uid.isBlank() || cleanEmail.length < 3) {
            return@withContext Result.failure(
                IllegalStateException("Google account email is required to send a Premium activation request")
            )
        }
        val db = getFirestoreOrNull(context)
            ?: return@withContext Result.failure(IllegalStateException("Firestore is unavailable"))
        val path = "$COLLECTION_PREMIUM_REQUESTS/$uid"
        try {
            val ref = db.collection(COLLECTION_PREMIUM_REQUESTS).document(uid)
            val existing = ref.get().await()
            val existingItem = existing.toPremiumRequestItemOrNull()
            if (existingItem != null && existingItem.isCurrentlyActive()) {
                return@withContext Result.success(existingItem)
            }
            val now = System.currentTimeMillis()
            val createdAt = existing.getLong("createdAt")?.takeIf { it >= 0L } ?: now
            val cleanDisplayName = (user.displayName ?: authUser?.displayName).orEmpty().trim().take(120)
            val cleanNote = note.trim().take(500)
            val payload = hashMapOf(
                "userId" to uid,
                "userEmail" to cleanEmail,
                "displayName" to cleanDisplayName,
                "note" to cleanNote,
                "status" to PremiumRequestStatus.PENDING.id,
                "reviewedByEmail" to "",
                "rejectionReason" to "",
                "planDuration" to planDuration.id,
                "expiresAt" to 0L,
                "createdAt" to createdAt,
                "updatedAt" to now,
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(
                PremiumRequestItem(
                    userId = uid,
                    userEmail = cleanEmail,
                    displayName = cleanDisplayName,
                    note = cleanNote,
                    status = PremiumRequestStatus.PENDING.id,
                    reviewedByEmail = "",
                    rejectionReason = "",
                    planDuration = planDuration.id,
                    expiresAt = 0L,
                    createdAt = createdAt,
                    updatedAt = now
                )
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeOwnPremiumRequest(context: Context, userId: String): Flow<PremiumRequestItem?> {
        if (userId.isBlank()) return flowOf(null)
        val db = getFirestoreOrNull(context) ?: return flowOf(null)
        val path = "$COLLECTION_PREMIUM_REQUESTS/$userId"
        return callbackFlow {
            val reg = db.collection(COLLECTION_PREMIUM_REQUESTS)
                .document(userId)
                .addSnapshotListener { doc, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.GET, path)
                        return@addSnapshotListener
                    }
                    if (doc != null && doc.exists()) {
                        trySend(doc.toPremiumRequestItemOrNull())
                    } else {
                        trySend(null)
                    }
                }
            awaitClose { reg.remove() }
        }
    }

    fun observeAllPremiumRequestsForAdmin(
        context: Context,
        adminEmail: String?,
        allowAdmin: Boolean = AdminAccountPolicy.isAdminEmail(adminEmail)
    ): Flow<List<PremiumRequestItem>> {
        if (!allowAdmin && !AdminAccountPolicy.isAdminEmail(adminEmail)) return flowOf(emptyList())
        val db = getFirestoreOrNull(context) ?: return flowOf(emptyList())
        val path = COLLECTION_PREMIUM_REQUESTS
        return callbackFlow {
            val reg = db.collection(COLLECTION_PREMIUM_REQUESTS)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    val items = snapshot.documents
                        .mapNotNull { it.toPremiumRequestItemOrNull() }
                        .sortedWith(
                            compareBy<PremiumRequestItem> {
                                when (it.parsedStatus) {
                                    PremiumRequestStatus.PENDING -> 0
                                    PremiumRequestStatus.REJECTED -> 1
                                    PremiumRequestStatus.APPROVED -> 2
                                    PremiumRequestStatus.NONE -> 3
                                }
                            }.thenByDescending { it.updatedAt }
                        )
                    trySend(items)
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun reviewPremiumRequest(
        context: Context,
        adminEmail: String?,
        targetUserId: String,
        approve: Boolean,
        rejectionReason: String = "",
        planDuration: PremiumPlanDuration = PremiumPlanDuration.LIFETIME,
        allowAdmin: Boolean = AdminAccountPolicy.isAdminEmail(adminEmail)
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!allowAdmin && !AdminAccountPolicy.isAdminEmail(adminEmail)) {
            return@withContext Result.failure(SecurityException("Admin account required"))
        }
        val uid = targetUserId.trim()
        if (uid.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Target user ID is blank"))
        }
        val db = getFirestoreOrNull(context)
            ?: return@withContext Result.failure(IllegalStateException("Firestore is unavailable"))
        val path = "$COLLECTION_PREMIUM_REQUESTS/$uid"
        try {
            val now = System.currentTimeMillis()
            val nextStatus = if (approve) {
                PremiumRequestStatus.APPROVED.id
            } else {
                PremiumRequestStatus.REJECTED.id
            }
            val cleanReason = if (approve) "" else rejectionReason.trim().take(300)
            val expiresAt = if (approve) planDuration.computeExpiresAt(now) else 0L
            val updates = hashMapOf<String, Any>(
                "status" to nextStatus,
                "reviewedByEmail" to (adminEmail?.trim()?.lowercase() ?: AdminAccountPolicy.ADMIN_EMAIL),
                "rejectionReason" to cleanReason,
                "planDuration" to planDuration.id,
                "expiresAt" to expiresAt,
                "updatedAt" to now,
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection(COLLECTION_PREMIUM_REQUESTS)
                .document(uid)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePremiumRequest(
        context: Context,
        adminEmail: String?,
        targetUserId: String,
        allowAdmin: Boolean = AdminAccountPolicy.isAdminEmail(adminEmail)
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!allowAdmin && !AdminAccountPolicy.isAdminEmail(adminEmail)) {
            return@withContext Result.failure(SecurityException("Admin account required"))
        }
        val uid = targetUserId.trim()
        if (uid.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Target user ID is blank"))
        }
        val db = getFirestoreOrNull(context)
            ?: return@withContext Result.failure(IllegalStateException("Firestore is unavailable"))
        val path = "$COLLECTION_PREMIUM_REQUESTS/$uid"
        try {
            db.collection(COLLECTION_PREMIUM_REQUESTS)
                .document(uid)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeIsEmailAdmin(context: Context, email: String?): Flow<Boolean> {
        val normalized = email?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return flowOf(false)
        if (AdminAccountPolicy.isPrimaryAdminEmail(normalized)) return flowOf(true)
        val db = getFirestoreOrNull(context) ?: return flowOf(false)
        val path = "$COLLECTION_ADMINS/$normalized"
        return callbackFlow {
            val reg = db.collection(COLLECTION_ADMINS)
                .document(normalized)
                .addSnapshotListener { doc, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.GET, path)
                        trySend(false)
                        return@addSnapshotListener
                    }
                    trySend(doc != null && doc.exists())
                }
            awaitClose { reg.remove() }
        }
    }

    fun observeAdminList(context: Context, allowAdmin: Boolean): Flow<List<AdminAccountEntry>> {
        if (!allowAdmin) return flowOf(emptyList())
        val db = getFirestoreOrNull(context) ?: return flowOf(emptyList())
        return callbackFlow {
            val reg = db.collection(COLLECTION_ADMINS)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, COLLECTION_ADMINS)
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    val admins = snapshot.documents.mapNotNull { doc ->
                        val email = (doc.getString("email") ?: doc.id).trim().lowercase()
                        if (email.isBlank()) return@mapNotNull null
                        AdminAccountEntry(
                            email = email,
                            addedByEmail = doc.getString("addedByEmail") ?: "",
                            createdAt = doc.getLong("createdAt") ?: 0L
                        )
                    }.sortedBy { it.email }
                    trySend(admins)
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun addSecondaryAdmin(
        context: Context,
        primaryAdminEmail: String?,
        targetEmail: String
    ): Result<AdminAccountEntry> = withContext(Dispatchers.IO) {
        if (!AdminAccountPolicy.isPrimaryAdminEmail(primaryAdminEmail)) {
            return@withContext Result.failure(SecurityException("Primary admin required"))
        }
        val normalized = targetEmail.trim().lowercase()
        if (normalized.length !in 3..320 || !normalized.contains("@")) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid email address"))
        }
        if (AdminAccountPolicy.isPrimaryAdminEmail(normalized)) {
            return@withContext Result.failure(IllegalArgumentException("Already primary admin"))
        }
        val db = getFirestoreOrNull(context)
            ?: return@withContext Result.failure(IllegalStateException("Firestore is unavailable"))
        val path = "$COLLECTION_ADMINS/$normalized"
        try {
            val now = System.currentTimeMillis()
            val addedBy = primaryAdminEmail?.trim()?.lowercase() ?: AdminAccountPolicy.ADMIN_EMAIL
            val payload = hashMapOf(
                "email" to normalized,
                "addedByEmail" to addedBy,
                "createdAt" to now,
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection(COLLECTION_ADMINS)
                .document(normalized)
                .set(payload)
                .await()
            Result.success(AdminAccountEntry(email = normalized, addedByEmail = addedBy, createdAt = now))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeSecondaryAdmin(
        context: Context,
        primaryAdminEmail: String?,
        targetEmail: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!AdminAccountPolicy.isPrimaryAdminEmail(primaryAdminEmail)) {
            return@withContext Result.failure(SecurityException("Primary admin required"))
        }
        val normalized = targetEmail.trim().lowercase()
        if (normalized.isBlank() || AdminAccountPolicy.isPrimaryAdminEmail(normalized)) {
            return@withContext Result.failure(IllegalArgumentException("Cannot remove primary admin"))
        }
        val db = getFirestoreOrNull(context)
            ?: return@withContext Result.failure(IllegalStateException("Firestore is unavailable"))
        val path = "$COLLECTION_ADMINS/$normalized"
        try {
            db.collection(COLLECTION_ADMINS)
                .document(normalized)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun DocumentSnapshot.toPremiumRequestItemOrNull(): PremiumRequestItem? {
        if (!exists()) return null
        val uid = getString("userId")?.takeIf { it.isNotBlank() } ?: id
        return PremiumRequestItem(
            userId = uid,
            userEmail = getString("userEmail") ?: "",
            displayName = getString("displayName") ?: "",
            note = getString("note") ?: "",
            status = getString("status") ?: PremiumRequestStatus.PENDING.id,
            reviewedByEmail = getString("reviewedByEmail") ?: "",
            rejectionReason = getString("rejectionReason") ?: "",
            planDuration = getString("planDuration") ?: PremiumPlanDuration.LIFETIME.id,
            expiresAt = getLong("expiresAt") ?: 0L,
            createdAt = getLong("createdAt") ?: 0L,
            updatedAt = getLong("updatedAt") ?: 0L
        )
    }

    suspend fun submitDriveAccessRequest(
        context: Context,
        user: FirebaseUserInfo,
        note: String = ""
    ): Result<DriveAccessRequestItem> = withContext(Dispatchers.IO) {
        val uid = user.uid.trim()
        val authUser = getAuthOrNull(context)?.currentUser
        val cleanEmail = (authUser?.email ?: user.email).orEmpty().trim().take(320)
        if (uid.isBlank() || cleanEmail.length < 3) {
            return@withContext Result.failure(
                IllegalStateException("Google account email is required to send a Google Drive access request")
            )
        }
        val db = getFirestoreOrNull(context)
            ?: return@withContext Result.failure(IllegalStateException("Firestore is unavailable"))
        val path = "$COLLECTION_DRIVE_ACCESS_REQUESTS/$uid"
        try {
            val ref = db.collection(COLLECTION_DRIVE_ACCESS_REQUESTS).document(uid)
            val existing = ref.get().await()
            val existingItem = existing.toDriveAccessRequestItemOrNull()
            if (existingItem != null && existingItem.parsedStatus == PremiumRequestStatus.APPROVED) {
                return@withContext Result.success(existingItem)
            }
            val now = System.currentTimeMillis()
            val createdAt = existing.getLong("createdAt")?.takeIf { it >= 0L } ?: now
            val cleanDisplayName = (user.displayName ?: authUser?.displayName).orEmpty().trim().take(120)
            val cleanNote = note.trim().take(500)
            val payload = hashMapOf(
                "userId" to uid,
                "userEmail" to cleanEmail,
                "displayName" to cleanDisplayName,
                "note" to cleanNote,
                "status" to PremiumRequestStatus.PENDING.id,
                "reviewedByEmail" to "",
                "rejectionReason" to "",
                "createdAt" to createdAt,
                "updatedAt" to now,
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(
                DriveAccessRequestItem(
                    userId = uid,
                    userEmail = cleanEmail,
                    displayName = cleanDisplayName,
                    note = cleanNote,
                    status = PremiumRequestStatus.PENDING.id,
                    reviewedByEmail = "",
                    rejectionReason = "",
                    createdAt = createdAt,
                    updatedAt = now
                )
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeOwnDriveAccessRequest(context: Context, userId: String): Flow<DriveAccessRequestItem?> {
        if (userId.isBlank()) return flowOf(null)
        val db = getFirestoreOrNull(context) ?: return flowOf(null)
        val path = "$COLLECTION_DRIVE_ACCESS_REQUESTS/$userId"
        return callbackFlow {
            val reg = db.collection(COLLECTION_DRIVE_ACCESS_REQUESTS)
                .document(userId)
                .addSnapshotListener { doc, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.GET, path)
                        return@addSnapshotListener
                    }
                    if (doc != null && doc.exists()) {
                        trySend(doc.toDriveAccessRequestItemOrNull())
                    } else {
                        trySend(null)
                    }
                }
            awaitClose { reg.remove() }
        }
    }

    fun observeAllDriveAccessRequestsForAdmin(
        context: Context,
        adminEmail: String?,
        allowAdmin: Boolean = AdminAccountPolicy.isAdminEmail(adminEmail)
    ): Flow<List<DriveAccessRequestItem>> {
        if (!allowAdmin && !AdminAccountPolicy.isAdminEmail(adminEmail)) return flowOf(emptyList())
        val db = getFirestoreOrNull(context) ?: return flowOf(emptyList())
        val path = COLLECTION_DRIVE_ACCESS_REQUESTS
        return callbackFlow {
            val reg = db.collection(COLLECTION_DRIVE_ACCESS_REQUESTS)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    val items = snapshot.documents
                        .mapNotNull { it.toDriveAccessRequestItemOrNull() }
                        .sortedWith(
                            compareBy<DriveAccessRequestItem> {
                                when (it.parsedStatus) {
                                    PremiumRequestStatus.PENDING -> 0
                                    PremiumRequestStatus.REJECTED -> 1
                                    PremiumRequestStatus.APPROVED -> 2
                                    PremiumRequestStatus.NONE -> 3
                                }
                            }.thenByDescending { it.updatedAt }
                        )
                    trySend(items)
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun reviewDriveAccessRequest(
        context: Context,
        adminEmail: String?,
        targetUserId: String,
        approve: Boolean,
        rejectionReason: String = "",
        allowAdmin: Boolean = AdminAccountPolicy.isAdminEmail(adminEmail)
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!allowAdmin && !AdminAccountPolicy.isAdminEmail(adminEmail)) {
            return@withContext Result.failure(SecurityException("Admin account required"))
        }
        val uid = targetUserId.trim()
        if (uid.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Target user ID is blank"))
        }
        val db = getFirestoreOrNull(context)
            ?: return@withContext Result.failure(IllegalStateException("Firestore is unavailable"))
        val path = "$COLLECTION_DRIVE_ACCESS_REQUESTS/$uid"
        try {
            val now = System.currentTimeMillis()
            val nextStatus = if (approve) {
                PremiumRequestStatus.APPROVED.id
            } else {
                PremiumRequestStatus.REJECTED.id
            }
            val cleanReason = if (approve) "" else rejectionReason.trim().take(300)
            val updates = hashMapOf<String, Any>(
                "status" to nextStatus,
                "reviewedByEmail" to (adminEmail?.trim()?.lowercase() ?: AdminAccountPolicy.ADMIN_EMAIL),
                "rejectionReason" to cleanReason,
                "updatedAt" to now,
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection(COLLECTION_DRIVE_ACCESS_REQUESTS)
                .document(uid)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDriveAccessRequest(
        context: Context,
        adminEmail: String?,
        targetUserId: String,
        allowAdmin: Boolean = AdminAccountPolicy.isAdminEmail(adminEmail)
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!allowAdmin && !AdminAccountPolicy.isAdminEmail(adminEmail)) {
            return@withContext Result.failure(SecurityException("Admin account required"))
        }
        val uid = targetUserId.trim()
        if (uid.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Target user ID is blank"))
        }
        val db = getFirestoreOrNull(context)
            ?: return@withContext Result.failure(IllegalStateException("Firestore is unavailable"))
        val path = "$COLLECTION_DRIVE_ACCESS_REQUESTS/$uid"
        try {
            db.collection(COLLECTION_DRIVE_ACCESS_REQUESTS)
                .document(uid)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun DocumentSnapshot.toDriveAccessRequestItemOrNull(): DriveAccessRequestItem? {
        if (!exists()) return null
        val uid = getString("userId")?.takeIf { it.isNotBlank() } ?: id
        return DriveAccessRequestItem(
            userId = uid,
            userEmail = getString("userEmail") ?: "",
            displayName = getString("displayName") ?: "",
            note = getString("note") ?: "",
            status = getString("status") ?: PremiumRequestStatus.PENDING.id,
            reviewedByEmail = getString("reviewedByEmail") ?: "",
            rejectionReason = getString("rejectionReason") ?: "",
            createdAt = getLong("createdAt") ?: 0L,
            updatedAt = getLong("updatedAt") ?: 0L
        )
    }

    suspend fun submitCrashReport(
        context: Context,
        report: CrashReportItem
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val authUser = getAuthOrNull(context)?.currentUser
        val uid = authUser?.uid?.trim().orEmpty()
        if (uid.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Signed-in Firebase user required for crash upload"))
        }
        val db = getFirestoreOrNull(context)
            ?: return@withContext Result.failure(IllegalStateException("Firestore is unavailable"))

        val cleanId = report.reportId
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .ifBlank { "crash_${System.currentTimeMillis()}" }
            .take(128)
        val cleanEmail = (authUser?.email ?: report.userEmail).trim().take(320)
        val cleanDisplayName = (report.displayName.ifBlank { authUser?.displayName.orEmpty() })
            .trim()
            .take(120)
        val now = System.currentTimeMillis()
        val createdAt = report.createdAt.takeIf { it > 0L } ?: now
        val updatedAt = report.updatedAt.takeIf { it >= createdAt } ?: now

        val payload = hashMapOf<String, Any>(
            "reportId" to cleanId,
            "userId" to uid,
            "userEmail" to cleanEmail,
            "displayName" to cleanDisplayName,
            "errorType" to report.errorType.ifBlank { "Exception" }.take(160),
            "message" to report.message.take(2000),
            "stackTrace" to report.stackTrace.take(24000),
            "screenTag" to report.screenTag.ifBlank { "app" }.take(120),
            "deviceModel" to report.deviceModel.take(120),
            "androidVersion" to report.androidVersion.take(64),
            "appVersion" to report.appVersion.take(64),
            "fatal" to report.fatal,
            "status" to CrashReportStatus.OPEN.id,
            "createdAt" to createdAt,
            "updatedAt" to updatedAt,
            "serverUpdatedAt" to FieldValue.serverTimestamp()
        )

        try {
            db.collection(COLLECTION_CRASH_REPORTS)
                .document(cleanId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Failed submitting crash report $cleanId", e)
            Result.failure(e)
        }
    }

    fun observeAllCrashReportsForAdmin(
        context: Context,
        adminEmail: String?,
        allowAdmin: Boolean = AdminAccountPolicy.isAdminEmail(adminEmail)
    ): Flow<List<CrashReportItem>> {
        if (!allowAdmin && !AdminAccountPolicy.isAdminEmail(adminEmail)) return flowOf(emptyList())
        val db = getFirestoreOrNull(context) ?: return flowOf(emptyList())
        val path = COLLECTION_CRASH_REPORTS
        return callbackFlow {
            val reg = db.collection(COLLECTION_CRASH_REPORTS)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(200)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    val items = snapshot.documents
                        .mapNotNull { it.toCrashReportItemOrNull() }
                        .sortedByDescending { it.createdAt }
                    trySend(items)
                }
            awaitClose { reg.remove() }
        }
    }

    suspend fun updateCrashReportStatus(
        context: Context,
        adminEmail: String?,
        reportId: String,
        resolved: Boolean,
        allowAdmin: Boolean = AdminAccountPolicy.isAdminEmail(adminEmail)
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!allowAdmin && !AdminAccountPolicy.isAdminEmail(adminEmail)) {
            return@withContext Result.failure(SecurityException("Admin account required"))
        }
        val cleanId = reportId.trim()
        if (cleanId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Crash report ID is blank"))
        }
        val db = getFirestoreOrNull(context)
            ?: return@withContext Result.failure(IllegalStateException("Firestore is unavailable"))
        val path = "$COLLECTION_CRASH_REPORTS/$cleanId"
        try {
            val now = System.currentTimeMillis()
            val nextStatus = if (resolved) CrashReportStatus.RESOLVED.id else CrashReportStatus.OPEN.id
            db.collection(COLLECTION_CRASH_REPORTS)
                .document(cleanId)
                .update(
                    mapOf(
                        "status" to nextStatus,
                        "updatedAt" to now,
                        "serverUpdatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCrashReport(
        context: Context,
        adminEmail: String?,
        reportId: String,
        allowAdmin: Boolean = AdminAccountPolicy.isAdminEmail(adminEmail)
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!allowAdmin && !AdminAccountPolicy.isAdminEmail(adminEmail)) {
            return@withContext Result.failure(SecurityException("Admin account required"))
        }
        val cleanId = reportId.trim()
        if (cleanId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Crash report ID is blank"))
        }
        val db = getFirestoreOrNull(context)
            ?: return@withContext Result.failure(IllegalStateException("Firestore is unavailable"))
        val path = "$COLLECTION_CRASH_REPORTS/$cleanId"
        try {
            db.collection(COLLECTION_CRASH_REPORTS)
                .document(cleanId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun DocumentSnapshot.toCrashReportItemOrNull(): CrashReportItem? {
        if (!exists()) return null
        val rid = getString("reportId")?.takeIf { it.isNotBlank() } ?: id
        return CrashReportItem(
            reportId = rid,
            userId = getString("userId") ?: "",
            userEmail = getString("userEmail") ?: "",
            displayName = getString("displayName") ?: "",
            errorType = getString("errorType") ?: "Exception",
            message = getString("message") ?: "",
            stackTrace = getString("stackTrace") ?: "",
            screenTag = getString("screenTag") ?: "app",
            deviceModel = getString("deviceModel") ?: "",
            androidVersion = getString("androidVersion") ?: "",
            appVersion = getString("appVersion") ?: "",
            fatal = getBoolean("fatal") ?: false,
            status = getString("status") ?: CrashReportStatus.OPEN.id,
            createdAt = getLong("createdAt") ?: 0L,
            updatedAt = getLong("updatedAt") ?: 0L
        )
    }

    private fun DocumentSnapshot.toNoteEntityOrNull(): NoteEntity? {
        if (!exists()) return null
        val sid = getString("syncId")?.takeIf { it.isNotBlank() } ?: id
        return NoteEntity(
            id = 0L,
            title = getString("title") ?: "",
            content = getString("content") ?: "",
            pagesJson = getString("pagesJson") ?: "",
            category = getString("category") ?: "Ideas",
            colorPreset = getString("colorPreset") ?: "frost",
            backgroundId = getString("backgroundId") ?: "none",
            customColorArgb = getLong("customColorArgb") ?: 0L,
            isPinned = getBoolean("isPinned") ?: false,
            isFavorite = getBoolean("isFavorite") ?: false,
            isArchived = getBoolean("isArchived") ?: false,
            checklistJson = getString("checklistJson") ?: "",
            audioDurationSec = (getLong("audioDurationSec") ?: 0L).toInt(),
            audioFilePath = getString("audioFilePath") ?: "",
            audioByteSize = getLong("audioByteSize") ?: 0L,
            createdAt = getLong("createdAt") ?: System.currentTimeMillis(),
            updatedAt = getLong("updatedAt") ?: System.currentTimeMillis(),
            syncId = sid,
            sortOrder = getLong("sortOrder") ?: 0L,
            isDeleted = getBoolean("isDeleted") ?: false,
            deletedAt = getLong("deletedAt") ?: 0L,
            reminderAt = getLong("reminderAt") ?: 0L,
            folderId = getLong("folderId")?.takeIf { it > 0L },
            isLocked = getBoolean("isLocked") ?: false
        )
    }

    private fun DocumentSnapshot.toSettingsPayloadOrNull(): RemoteSettingsPayload? {
        if (!exists()) return null
        val isDark = getBoolean("isDarkMode") ?: true
        val arabic = getBoolean("isArabic") ?: true
        val isGrid = getBoolean("isGridView") ?: true
        val notesMode = getString("notesViewMode") ?: if (isGrid) "grid" else "list"
        val fabStyle = getString("fabMenuStyle") ?: "vertical_stack"
        val snapshot = FluffySettingsSnapshot(
            isDarkMode = isDark,
            isArabic = arabic,
            isGridView = isGrid,
            isBiometricEnabled = getBoolean("isBiometricEnabled") ?: false,
            selectedCategory = getString("selectedCategory") ?: "ALL",
            cloudSyncEnabled = getBoolean("cloudSyncEnabled") ?: true,
            selectedThemeId = getString("selectedThemeId")
                ?: if (isDark) "ayu_dark" else "frosted_arctic_glass",
            appLanguageCode = getString("appLanguageCode")
                ?: if (arabic) "ar" else "en",
            nonScreenshotEnabled = getBoolean("nonScreenshotEnabled") ?: false,
            coloredContainerBorders = getBoolean("coloredContainerBorders") ?: true,
            notesViewMode = notesMode,
            isPremium = getBoolean("isPremium") ?: false,
            fabMenuStyle = fabStyle,
            selectedFontId = getString("selectedFontId") ?: "sans_serif",
            vaultViewMode = getString("vaultViewMode") ?: notesMode,
            lastCustomFabMenuStyle = getString("lastCustomFabMenuStyle")
                ?: if (fabStyle == "original") "vertical_stack" else fabStyle,
            isVaultLockEnabled = getBoolean("isVaultLockEnabled") ?: false,
            editorFontSizeSp = (getDouble("editorFontSizeSp") ?: 16.0).toFloat().coerceIn(12f, 32f),
            editorTextAlign = getString("editorTextAlign") ?: "start",
            useGoogleAccountName = getBoolean("useGoogleAccountName") ?: false,
            profileFirstName = getString("profileFirstName") ?: "",
            profileLastName = getString("profileLastName") ?: "",
            profileAvatarChoice = getString("profileAvatarChoice") ?: "",
            floatingGlassDockEnabled = getBoolean("floatingGlassDockEnabled") ?: false,
            themeMode = getString("themeMode") ?: if (isDark) "dark" else "light",
            appFontScale = (getDouble("appFontScale") ?: 1.0).toFloat().coerceIn(0.85f, 1.35f),
            lineHeightMultiplier = (getDouble("lineHeightMultiplier") ?: 1.0).toFloat().coerceIn(0.95f, 1.40f),
            cardCornerStyle = getString("cardCornerStyle") ?: "balanced",
            backdropOrbMode = getString("backdropOrbMode") ?: "static",
            wallpaperDimAlpha = (getDouble("wallpaperDimAlpha") ?: 0.45).toFloat().coerceIn(0.10f, 0.85f),
            wallpaperBlurEnabled = getBoolean("wallpaperBlurEnabled") ?: true,
            cardPreviewDensity = getString("cardPreviewDensity") ?: "standard",
            cardShowImagePreview = getBoolean("cardShowImagePreview") ?: true,
            cardShowChecklistPreview = getBoolean("cardShowChecklistPreview") ?: true,
            cardShowDateFooter = getBoolean("cardShowDateFooter") ?: true,
            useDynamicColor = getBoolean("useDynamicColor") ?: false,
            customAccentArgb = getLong("customAccentArgb") ?: 0L,
            reduceMotionEnabled = getBoolean("reduceMotionEnabled") ?: false
        )
        return RemoteSettingsPayload(
            snapshot = snapshot,
            updatedAt = getLong("updatedAt") ?: 0L
        )
    }

    private fun DocumentSnapshot.toVaultItemPayloadOrNull(): RemoteVaultItemPayload? {
        if (!exists()) return null
        val itemId = getString("id")?.takeIf { it.isNotBlank() } ?: id
        val b64 = getString("rawFileBase64")?.takeIf { it.isNotBlank() }
        val noteMeta = getString("noteMetaJson")?.takeIf { it.isNotBlank() }
        val item = VaultItemEntity(
            id = itemId,
            title = getString("title") ?: "",
            literalContent = getString("literalContent") ?: "",
            fileName = getString("fileName") ?: "",
            mimeType = getString("mimeType") ?: "",
            localFilePath = "",
            byteSize = getLong("byteSize") ?: 0L,
            sha256 = getString("sha256") ?: "",
            createdAt = getLong("createdAt") ?: System.currentTimeMillis(),
            isImmutable = getBoolean("isImmutable") ?: true
        )
        return RemoteVaultItemPayload(item = item, rawFileBase64 = b64, noteMetaJson = noteMeta)
    }

    fun buildFirestoreErrorJson(
        exception: Throwable,
        operationType: OperationType,
        path: String?,
        currentUser: FirebaseUser? = null
    ): String {
        val causes = generateSequence(exception) { it.cause }
        val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
            ?: causes.firstOrNull { it !is CancellationException }
            ?: exception

        val providerInfoList = currentUser?.providerData?.map { provider ->
            JSONObject().apply {
                put("providerId", provider.providerId)
                put("email", provider.email)
            }
        } ?: emptyList()

        val authInfoJson = JSONObject().apply {
            put("userId", currentUser?.uid)
            put("email", currentUser?.email)
            put("emailVerified", currentUser?.isEmailVerified)
            put("tenantId", currentUser?.tenantId)
            put("providerInfo", JSONArray(providerInfoList))
        }

        val errorInfoJson = JSONObject().apply {
            put("error", rootError.message ?: rootError.toString())
            put("operationType", operationType.value)
            put("path", path)
            put("authInfo", authInfoJson)
        }
        return errorInfoJson.toString()
    }

    fun handleFirestoreError(
        exception: Throwable,
        operationType: OperationType,
        path: String?
    ): String {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val jsonString = buildFirestoreErrorJson(exception, operationType, path, currentUser)
        Log.e("FirestoreError", "Firestore Error: $jsonString")
        val fsEx = generateSequence(exception) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        val isTransientOffline = fsEx?.code == FirebaseFirestoreException.Code.UNAVAILABLE
        val isCrashPath = path?.startsWith(COLLECTION_CRASH_REPORTS) == true
        if (!isTransientOffline && !isCrashPath && exception !is CancellationException) {
            CrashReporter.reportNonFatal(
                throwable = exception,
                screenTag = "firestore:${operationType.value}",
                customMessage = "Firestore ${operationType.value} failed at ${path.orEmpty()}: ${exception.localizedMessage ?: exception.message.orEmpty()}"
            )
        }
        return jsonString
    }
}
