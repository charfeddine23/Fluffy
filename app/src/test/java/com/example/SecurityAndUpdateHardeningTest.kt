package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FluffyDatabase
import com.example.data.model.VaultItemEntity
import com.example.data.storage.LocalDeviceStorageManager
import com.example.data.storage.NotesVaultCryptoHelper
import com.example.ui.screens.BiometricLockScreen
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import com.example.update.AppUpdateManager
import com.example.viewmodel.FluffyViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SecurityAndUpdateHardeningTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun vaultCryptoHelperRoundtripsAndDetectsTampering() {
        val secretTitle = "Top Secret Key"
        val encryptedTitle = NotesVaultCryptoHelper.encryptText(app, secretTitle)
        assertTrue(NotesVaultCryptoHelper.isEncryptedText(encryptedTitle))
        assertNotEquals(secretTitle, encryptedTitle)
        assertEquals(secretTitle, NotesVaultCryptoHelper.decryptText(app, encryptedTitle))

        // Legacy plaintext passes through transparently
        assertEquals("legacy_plain", NotesVaultCryptoHelper.decryptText(app, "legacy_plain"))

        // Binary stream roundtrip + SHA-256 verification
        val payload = "Binary Vault Content • Fluffy 2026".repeat(20).toByteArray(Charsets.UTF_8)
        val expectedDigest = MessageDigest.getInstance("SHA-256")
            .digest(payload)
            .joinToString("") { "%02x".format(it) }

        val outFile = File(app.cacheDir, "vault_crypto_test.bin")
        val actualDigest = MessageDigest.getInstance("SHA-256")
        val writtenLen = NotesVaultCryptoHelper.encryptStreamToFile(
            context = app,
            input = ByteArrayInputStream(payload),
            destFile = outFile,
            sha256Out = actualDigest
        )
        assertEquals(payload.size.toLong(), writtenLen)
        assertTrue(NotesVaultCryptoHelper.isEncryptedFile(outFile))
        assertEquals(expectedDigest, NotesVaultCryptoHelper.computeDecryptedFileSha256(app, outFile))
        assertArrayEquals(payload, NotesVaultCryptoHelper.readDecryptedFileBytes(app, outFile))

        // Tampering with ciphertext invalidates GCM auth tag and leaves no temp/part file behind
        val tamperedBytes = outFile.readBytes()
        tamperedBytes[tamperedBytes.size - 1] = (tamperedBytes[tamperedBytes.size - 1].toInt() xor 0xFF).toByte()
        outFile.writeBytes(tamperedBytes)
        assertNull(NotesVaultCryptoHelper.readDecryptedFileBytes(app, outFile))
        assertNull(NotesVaultCryptoHelper.computeDecryptedFileSha256(app, outFile))
        val leakedTemp = File(app.cacheDir, "vault_tamper_dest.bin")
        assertFalse(NotesVaultCryptoHelper.decryptFileToTempFile(app, outFile, leakedTemp))
        assertFalse(leakedTemp.exists())
        assertFalse(File(app.cacheDir, "vault_tamper_dest.bin.part").exists())
        outFile.delete()
    }

    @Test
    fun scannerPinCryptoUsesPbkdf2MigratesLegacyHashAndEnforcesLockout() {
        val prefs = app.getSharedPreferences("fluffy_scanner_vault_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        com.charfeddine.fluffy.scanner.utils.CryptoVaultHelper.savePin(app, "2468")
        val stored = prefs.getString("scanner_pin_hash", "").orEmpty()
        assertTrue("Expected PBKDF2 prefix", stored.startsWith("pbkdf2v2:"))
        assertTrue(com.charfeddine.fluffy.scanner.utils.CryptoVaultHelper.verifyPin(app, "2468"))
        assertFalse(com.charfeddine.fluffy.scanner.utils.CryptoVaultHelper.verifyPin(app, "1111"))

        val legacyHash = MessageDigest.getInstance("SHA-256")
            .digest("fluffy_scanner_pin::4321".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        prefs.edit()
            .putString("scanner_pin_hash", legacyHash)
            .putInt("scanner_pin_fail_count", 0)
            .putLong("scanner_pin_lockout_until_ms", 0L)
            .commit()

        assertTrue(com.charfeddine.fluffy.scanner.utils.CryptoVaultHelper.verifyPin(app, "4321"))
        assertTrue(prefs.getString("scanner_pin_hash", "").orEmpty().startsWith("pbkdf2v2:"))

        repeat(5) {
            assertFalse(com.charfeddine.fluffy.scanner.utils.CryptoVaultHelper.verifyPin(app, "0000"))
        }
        assertTrue(com.charfeddine.fluffy.scanner.utils.CryptoVaultHelper.remainingLockoutSeconds(app) > 0)
        assertFalse(com.charfeddine.fluffy.scanner.utils.CryptoVaultHelper.verifyPin(app, "4321"))
        prefs.edit().clear().commit()
    }

    @Test
    fun passkeyUsesPbkdf2MigratesLegacyHashEnforcesLockoutAndLocksVault() {
        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        vm.setVaultPasskey("9876")
        val prefs = app.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE)
        val storedV2 = prefs.getString("vault_passkey_hash", "").orEmpty()
        assertTrue("Expected PBKDF2 prefix", storedV2.startsWith("pbkdf2v2:"))
        assertTrue(vm.verifyVaultPasskey("9876"))

        // Legacy SHA-256 hash compatibility + automatic upgrade to PBKDF2
        val legacyDigest = MessageDigest.getInstance("SHA-256")
            .digest("fluffy_vault_passkey_v1::5544".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        prefs.edit()
            .putString("vault_passkey_hash", legacyDigest)
            .putInt("vault_passkey_fail_count", 0)
            .putLong("vault_passkey_lockout_until_ms", 0L)
            .commit()

        assertTrue(vm.verifyVaultPasskey("5544"))
        val migrated = prefs.getString("vault_passkey_hash", "").orEmpty()
        assertTrue("Legacy hash must auto-upgrade to pbkdf2v2", migrated.startsWith("pbkdf2v2:"))

        // Lockout after 5 failed attempts blocks even the right passkey temporarily
        repeat(FluffyViewModel.MAX_PASSKEY_ATTEMPTS) {
            assertFalse(vm.verifyVaultPasskey("0000"))
        }
        assertTrue(vm.vaultPasskeyLockoutUntilMs.value > System.currentTimeMillis())
        assertFalse(vm.verifyVaultPasskey("5544"))

        // Reset lockout window and confirm app-unlock + background auto-lock behavior
        prefs.edit().putLong("vault_passkey_lockout_until_ms", 0L).commit()
        vm.setBiometricEnabled(true)
        vm.setVaultLockEnabled(true)
        vm.markVaultUnlocked()
        assertTrue(vm.isVaultUnlockedForSession.value)

        vm.lockApp()
        assertTrue(vm.isAppLocked.value)
        assertFalse(vm.isVaultUnlockedForSession.value)

        assertTrue(vm.verifyVaultPasskeyForAppUnlock("5544"))
        assertFalse(vm.isAppLocked.value)
    }

    @Test
    fun roomVaultItemsStayEncryptedAtRestWhileViewModelExposesDecryptedCopy() {
        val db = FluffyDatabase.getDatabase(app)
        val plainItem = VaultItemEntity(
            id = "vault_enc_test_1",
            title = "Private Key",
            fileName = "",
            mimeType = "text/plain",
            literalContent = "Sensitive recovery phrase",
            localFilePath = "",
            byteSize = 25L,
            sha256 = "abc",
            createdAt = 1_700_000_000_000L
        )
        val encryptedForRoom = LocalDeviceStorageManager.encryptVaultItemForStorage(app, plainItem)
        assertTrue(NotesVaultCryptoHelper.isEncryptedText(encryptedForRoom.title))
        assertTrue(NotesVaultCryptoHelper.isEncryptedText(encryptedForRoom.literalContent))
        runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            db.vaultDao().insertImmutableItem(encryptedForRoom)
        }

        val vm = FluffyViewModel(app)
        var collected: List<VaultItemEntity> = emptyList()
        val job = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            vm.vaultItems.collect { list ->
                collected = list
            }
        }
        try {
            val deadline = System.currentTimeMillis() + 5_000L
            while (System.currentTimeMillis() < deadline) {
                ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
                if (collected.any { it.id == "vault_enc_test_1" }) break
                Thread.sleep(40L)
            }
            val item = collected.firstOrNull { it.id == "vault_enc_test_1" }
            assertNotNull("Expected decrypted vault item from ViewModel StateFlow", item)
            assertEquals("Private Key", item!!.title)
            assertEquals("Sensitive recovery phrase", item.literalContent)
        } finally {
            job.cancel()
        }
    }

    @Test
    fun appUpdateVerifierParsesSha256AndRejectsInvalidOrMismatchedApks() {
        val validHex = "a1b2c3d4e5f60718293a4b5c6d7e8f9011223344556677889900aabbccddeeff"
        val notes = """
            - **Version Code**: 42
            - **SHA-256**: `$validHex`
        """.trimIndent()
        assertEquals(42, AppUpdateManager.extractVersionCode(notes))
        assertEquals(validHex, AppUpdateManager.extractSha256(notes))

        val missingFile = File(app.cacheDir, "does_not_exist.apk")
        assertTrue(
            AppUpdateManager.verifyDownloadedApk(app, missingFile) is AppUpdateManager.ApkVerificationResult.InvalidFile
        )

        val fakeApk = File(app.cacheDir, "fake_update.apk").apply {
            writeText("not-a-real-apk")
        }
        val wrongHex = "0".repeat(64)
        assertTrue(
            AppUpdateManager.verifyDownloadedApk(app, fakeApk, wrongHex) is AppUpdateManager.ApkVerificationResult.ChecksumMismatch
        )
        val actualHex = AppUpdateManager.computeFileSha256(fakeApk)
        assertNotNull(actualHex)
        assertTrue(
            AppUpdateManager.verifyDownloadedApk(app, fakeApk, actualHex) is AppUpdateManager.ApkVerificationResult.InvalidFile
        )
        fakeApk.delete()
    }

    @Test
    fun firebaseWebClientIdResolvesFromGoogleServicesResources() {
        val webClientId = com.example.data.repository.FirebaseSyncRepository.getWebClientId(app)
        assertTrue(
            "Expected non-empty default_web_client_id ending with .apps.googleusercontent.com, got '$webClientId'",
            webClientId.endsWith(".apps.googleusercontent.com")
        )
    }

    @Test
    fun biometricLockScreen_revealsPasskeyContainerOnlyAfterButtonClick() {
        var submittedPasskey: String? = null
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.ENGLISH,
                LocalAppThemePreset provides AppThemeRegistry.defaultDark
            ) {
                BiometricLockScreen(
                    isDark = true,
                    isArabic = false,
                    onTriggerAuth = {},
                    hasPasskeyFallback = true,
                    onVerifyPasskey = { entered ->
                        submittedPasskey = entered
                        entered == "9876"
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Or enter Passkey").assertDoesNotExist()
        composeRule.onNodeWithTag("app_lock_passkey_container").assertDoesNotExist()
        composeRule.onNodeWithTag("app_lock_passkey_input").assertDoesNotExist()
        composeRule.onNodeWithTag("app_lock_passkey_toggle_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_lock_passkey_container").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("app_lock_passkey_input").performScrollTo().assertIsDisplayed().performTextInput("9876")
        composeRule.onNodeWithTag("app_lock_passkey_submit").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("9876", submittedPasskey)
    }

    @Test
    fun appUpdateManager_parsesUpdateMetadataJsonAndRejectsMalformedHash() {
        val validHex = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        val json = """{"versionName":"1.2.0","versionCode":1050,"sha256":"$validHex"}"""
        val (code, sha) = AppUpdateManager.parseMetadataJson(json)
        assertEquals(1050, code)
        assertEquals(validHex, sha)

        val badJson = """{"versionCode":0,"sha256":"short-hash"}"""
        val (badCode, badSha) = AppUpdateManager.parseMetadataJson(badJson)
        assertNull(badCode)
        assertNull(badSha)
    }

    @Test
    fun audioStorageManager_cleansOrphanedAudioFilesAndPreservesReferencedOnes() {
        val orphaned = com.example.data.storage.AudioStorageManager.createNewRecordingFile(app, "wav").apply {
            writeText("orphan")
        }
        val referenced = com.example.data.storage.AudioStorageManager.createNewRecordingFile(app, "wav").apply {
            writeText("keep")
        }
        val remainingNote = com.example.data.model.NoteEntity(
            id = 1L,
            title = "Voice Note",
            content = "",
            audioFilePath = referenced.absolutePath
        )

        com.example.data.storage.AudioStorageManager.cleanupOrphanedAudioFiles(
            context = app,
            candidatePaths = listOf(orphaned.absolutePath, referenced.absolutePath),
            remainingNotes = listOf(remainingNote)
        )

        assertFalse("Orphaned internal audio file must be deleted", orphaned.exists())
        assertTrue("Referenced internal audio file must be preserved", referenced.exists())
        referenced.delete()
    }

    @Test
    fun scannerRepository_clearAllWorkspaceDataWipesDocsAndPrefs() {
        val docsDir = File(app.filesDir, "scanner_docs").apply { mkdirs() }
        val dummyDoc = File(docsDir, "doc_page.jpg").apply { writeText("scan") }
        val prefs = app.getSharedPreferences("fluffy_scanner_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("test_key", "sensitive").commit()

        runBlocking {
            com.charfeddine.fluffy.scanner.data.repository.ScannerRepository.clearAllWorkspaceData(app)
        }

        assertFalse("Scanner document file must be deleted on workspace wipe", dummyDoc.exists())
        assertFalse("Scanner prefs must be cleared on workspace wipe", prefs.contains("test_key"))
    }

    @Test
    fun driveAutoBackupGate_blocksEnablingAutoBackupWithoutApproval() {
        val vm = FluffyViewModel(app)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

        assertFalse(vm.isAdminUser.value)
        assertNull(vm.ownDriveAccessRequest.value)
        vm.setDriveAutoBackupEnabled(true)

        assertFalse(
            "Drive auto-backup must remain disabled when Drive access is not approved",
            vm.driveBackupState.value.autoBackupEnabled
        )
    }
}
