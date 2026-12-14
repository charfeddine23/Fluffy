package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.example.data.model.FabMenuStyle
import com.example.data.model.NotesSortOrder
import com.example.data.model.NotesViewMode
import com.example.data.repository.FirebaseSyncRepository
import com.example.data.storage.FluffySettingsSnapshot
import com.example.data.storage.LocalDeviceStorageManager
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.AppWallpaperStorageManager
import com.example.ui.theme.AppearanceConfig
import com.example.ui.theme.BackdropOrbMode
import com.example.ui.theme.CardCornerStyle
import com.example.ui.theme.CardPreviewDensity
import com.example.ui.theme.ThemeModeOption
import com.example.ui.theme.translateText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal class FluffyAppearanceAndSettingsDelegate(
    private val vm: FluffyViewModel
) {

    fun toggleDarkMode() {
        val next = !vm.isDarkMode.value
        vm.isDarkMode.value = next

        val currentTheme = AppThemeRegistry.resolve(vm.selectedThemeId.value, !next)
        val switchedTheme = currentTheme.pairedThemeId?.let { AppThemeRegistry.findById(it) }
            ?: if (next) AppThemeRegistry.defaultDark else AppThemeRegistry.defaultLight

        val nextMode = if (next) ThemeModeOption.DARK else ThemeModeOption.LIGHT
        vm.appearanceConfig.value = vm.appearanceConfig.value.copy(themeMode = nextMode)
        vm.selectedThemeId.value = switchedTheme.id
        vm.applyPrefs {
            putBoolean("is_dark_mode", next)
            putString("selected_theme_id", switchedTheme.id)
            putString("appearance_theme_mode", nextMode.id)
        }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun selectTheme(preset: AppThemePreset) {
        if (preset.isPremium && !vm.isPremium.value) {
            vm.openPremiumUpgradeDialog()
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "ثيم \"${preset.name}\" حصري لوضع Premium 👑",
                    fr = "Le thème « ${preset.name} » est réservé à Premium 👑",
                    en = "\"${preset.name}\" is a Premium signature theme 👑",
                    tzm = "Asentel \"${preset.name}\" d Premium 👑"
                )
            )
            return
        }
        vm.selectedThemeId.value = preset.id
        vm.isDarkMode.value = preset.isDark
        val updatedMode = when {
            !preset.isDark -> ThemeModeOption.LIGHT
            vm.appearanceConfig.value.themeMode == ThemeModeOption.AMOLED -> ThemeModeOption.AMOLED
            else -> ThemeModeOption.DARK
        }
        vm.appearanceConfig.value = vm.appearanceConfig.value.copy(themeMode = updatedMode)
        vm.applyPrefs {
            putString("selected_theme_id", preset.id)
            putBoolean("is_dark_mode", preset.isDark)
            putString("appearance_theme_mode", updatedMode.id)
        }
        persistSettingsSnapshot(syncToCloud = true)
    }

    private fun updateAppearanceConfig(
        syncToCloud: Boolean = true,
        debounceSnapshot: Boolean = false,
        transform: (AppearanceConfig) -> AppearanceConfig
    ) {
        val updated = transform(vm.appearanceConfig.value)
        vm.appearanceConfig.value = updated
        vm.applyPrefs {
            putString("appearance_theme_mode", updated.themeMode.id)
            putFloat("appearance_font_scale", updated.appFontScale)
            putFloat("appearance_line_height", updated.lineHeightMultiplier)
            remove("appearance_glass_intensity")
            remove("liquid_glass_buttons_enabled")
            putString("appearance_card_corner_style", updated.cardCornerStyle.id)
            putString("appearance_orb_mode", updated.backdropOrbMode.id)
            putString("appearance_wallpaper_path", updated.customWallpaperPath)
            putFloat("appearance_wallpaper_dim", updated.wallpaperDimAlpha)
            putBoolean("appearance_wallpaper_blur", updated.wallpaperBlurEnabled)
            putString("appearance_card_density", updated.cardPreviewDensity.id)
            putBoolean("appearance_card_show_images", updated.cardShowImagePreview)
            putBoolean("appearance_card_show_checklists", updated.cardShowChecklistPreview)
            putBoolean("appearance_card_show_date", updated.cardShowDateFooter)
            putBoolean("appearance_dynamic_color", updated.useDynamicColor)
            putLong("appearance_custom_accent_argb", updated.customAccentArgb)
            putBoolean("appearance_reduce_motion", updated.reduceMotionEnabled)
        }
        if (debounceSnapshot) {
            persistSettingsSnapshotDebounced(syncToCloud = syncToCloud)
        } else {
            persistSettingsSnapshot(syncToCloud = syncToCloud)
        }
    }

    fun setThemeMode(mode: ThemeModeOption, systemIsDark: Boolean) {
        val effectiveDark = when (mode) {
            ThemeModeOption.SYSTEM -> systemIsDark
            ThemeModeOption.DARK, ThemeModeOption.AMOLED -> true
            ThemeModeOption.LIGHT -> false
        }
        val currentTheme = AppThemeRegistry.resolve(vm.selectedThemeId.value, effectiveDark)
        val switchedTheme = if (currentTheme.isDark == effectiveDark) {
            currentTheme
        } else {
            currentTheme.pairedThemeId?.let { AppThemeRegistry.findById(it) }
                ?: if (effectiveDark) AppThemeRegistry.defaultDark else AppThemeRegistry.defaultLight
        }
        vm.isDarkMode.value = effectiveDark
        vm.selectedThemeId.value = switchedTheme.id
        vm.applyPrefs {
            putBoolean("is_dark_mode", effectiveDark)
            putString("selected_theme_id", switchedTheme.id)
        }
        updateAppearanceConfig { it.copy(themeMode = mode) }
    }

    fun syncSystemDarkModeIfNeeded(systemIsDark: Boolean) {
        if (vm.appearanceConfig.value.themeMode != ThemeModeOption.SYSTEM) return
        if (vm.isDarkMode.value == systemIsDark) return
        val currentTheme = AppThemeRegistry.resolve(vm.selectedThemeId.value, systemIsDark)
        val switchedTheme = if (currentTheme.isDark == systemIsDark) {
            currentTheme
        } else {
            currentTheme.pairedThemeId?.let { AppThemeRegistry.findById(it) }
                ?: if (systemIsDark) AppThemeRegistry.defaultDark else AppThemeRegistry.defaultLight
        }
        vm.isDarkMode.value = systemIsDark
        vm.selectedThemeId.value = switchedTheme.id
        vm.applyPrefs {
            putBoolean("is_dark_mode", systemIsDark)
            putString("selected_theme_id", switchedTheme.id)
        }
    }

    fun setAppFontScale(scale: Float) {
        updateAppearanceConfig { it.copy(appFontScale = scale.coerceIn(0.85f, 1.35f)) }
    }

    fun setLineHeightMultiplier(multiplier: Float) {
        updateAppearanceConfig { it.copy(lineHeightMultiplier = multiplier.coerceIn(0.95f, 1.40f)) }
    }

    fun setCardCornerStyle(style: CardCornerStyle) {
        updateAppearanceConfig { it.copy(cardCornerStyle = style) }
    }

    fun setBackdropOrbMode(mode: BackdropOrbMode) {
        updateAppearanceConfig { it.copy(backdropOrbMode = mode) }
    }

    fun setCustomWallpaperUri(uri: Uri) {
        vm.viewModelScope.launch {
            val savedPath = AppWallpaperStorageManager.saveWallpaperFromUri(vm.getApplication(), uri)
            if (!savedPath.isNullOrBlank()) {
                updateAppearanceConfig(syncToCloud = false) {
                    it.copy(customWallpaperPath = savedPath)
                }
            }
        }
    }

    fun clearCustomWallpaper() {
        AppWallpaperStorageManager.clearWallpaper(vm.getApplication())
        updateAppearanceConfig(syncToCloud = false) { it.copy(customWallpaperPath = "") }
    }

    fun setWallpaperDimAlpha(alpha: Float) {
        updateAppearanceConfig { it.copy(wallpaperDimAlpha = alpha.coerceIn(0.10f, 0.85f)) }
    }

    fun setWallpaperBlurEnabled(enabled: Boolean) {
        updateAppearanceConfig { it.copy(wallpaperBlurEnabled = enabled) }
    }

    fun setCardPreviewDensity(density: CardPreviewDensity) {
        updateAppearanceConfig { it.copy(cardPreviewDensity = density) }
    }

    fun setCardShowImagePreview(show: Boolean) {
        updateAppearanceConfig { it.copy(cardShowImagePreview = show) }
    }

    fun setCardShowChecklistPreview(show: Boolean) {
        updateAppearanceConfig { it.copy(cardShowChecklistPreview = show) }
    }

    fun setCardShowDateFooter(show: Boolean) {
        updateAppearanceConfig { it.copy(cardShowDateFooter = show) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        updateAppearanceConfig { it.copy(useDynamicColor = enabled) }
    }

    fun setCustomAccentArgb(argb: Long) {
        updateAppearanceConfig { it.copy(customAccentArgb = argb) }
    }

    fun setReduceMotionEnabled(enabled: Boolean) {
        updateAppearanceConfig { it.copy(reduceMotionEnabled = enabled) }
    }

    fun resetAppearanceToDefaults() {
        AppWallpaperStorageManager.clearWallpaper(vm.getApplication())
        updateAppearanceConfig {
            AppearanceConfig(
                themeMode = if (vm.isDarkMode.value) ThemeModeOption.DARK else ThemeModeOption.LIGHT
            )
        }
    }

    fun setColoredBordersEnabled(enabled: Boolean) {
        vm.isColoredBordersEnabled.value = enabled
        vm.applyPrefs { putBoolean("colored_container_borders", enabled) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setFloatingGlassDockEnabled(enabled: Boolean) {
        vm.isFloatingGlassDockEnabled.value = enabled
        vm.applyPrefs { putBoolean("floating_glass_dock_enabled", enabled) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setNotesSortOrder(order: NotesSortOrder) {
        vm.notesSortOrder.value = order
        vm.applyPrefs { putString("notes_sort_order", order.id) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setVaultSortOrder(order: NotesSortOrder) {
        vm.vaultSortOrder.value = order
        vm.applyPrefs { putString("vault_sort_order", order.id) }
    }

    fun setFabMenuStyle(style: FabMenuStyle) {
        vm.fabMenuStyle.value = style
        vm.applyPrefs {
            putString("fab_menu_style", style.id)
            if (style.isCustomEnabled) {
                vm.lastCustomFabMenuStyle = style
                putString("last_custom_fab_menu_style", style.id)
            }
        }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setCustomFabMenuEnabled(enabled: Boolean) {
        if (enabled) {
            val target = if (vm.lastCustomFabMenuStyle.isCustomEnabled) {
                vm.lastCustomFabMenuStyle
            } else {
                FabMenuStyle.VERTICAL_STACK
            }
            setFabMenuStyle(target)
        } else {
            setFabMenuStyle(FabMenuStyle.ORIGINAL)
        }
    }

    fun selectFont(font: com.example.ui.theme.AppFontOption) {
        vm.selectedFontId.value = font.id
        vm.applyPrefs { putString("selected_font_id", font.id) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setEditorFontSizeSp(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(12f, 32f)
        vm.editorFontSizeSp.value = clamped
        vm.applyPrefs { putFloat("editor_font_size_sp", clamped) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setEditorTextAlign(alignKey: String) {
        val normalized = when (alignKey.lowercase()) {
            "center" -> "center"
            "end" -> "end"
            else -> "start"
        }
        vm.editorTextAlign.value = normalized
        vm.applyPrefs { putString("editor_text_align", normalized) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun syncProfileNameFromUser(displayName: String?, forceIfGoogleNaming: Boolean = false) {
        if (!forceIfGoogleNaming && (vm.profileFirstName.value.isNotBlank() || vm.profileLastName.value.isNotBlank())) return
        val raw = displayName?.trim().orEmpty()
        if (raw.isBlank()) return
        val parts = raw.split("\\s+".toRegex()).filter { it.isNotBlank() }
        val first = parts.firstOrNull().orEmpty()
        val last = if (parts.size > 1) parts.drop(1).joinToString(" ") else ""
        vm.profileFirstName.value = first
        vm.profileLastName.value = last
        vm.applyPrefs {
            putString("profile_first_name", first)
            putString("profile_last_name", last)
        }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setUseGoogleAccountName(enabled: Boolean) {
        vm.useGoogleAccountName.value = enabled
        vm.applyPrefs { putBoolean("use_google_account_name", enabled) }
        if (enabled) {
            val googleName = vm.currentUser.value?.displayName?.trim().orEmpty()
            if (googleName.isNotBlank()) {
                syncProfileNameFromUser(googleName, forceIfGoogleNaming = true)
                vm.showSnackbar(
                    if (vm.isArabic.value) "تم تفعيل التسمية حسب حساب Google ✨"
                    else "Using Google account name ✨"
                )
            } else {
                persistSettingsSnapshot(syncToCloud = true)
                vm.showSnackbar(
                    if (vm.isArabic.value) "تم تفعيل التسمية التلقائية من Google ✨"
                    else "Google account naming enabled ✨"
                )
            }
        } else {
            persistSettingsSnapshot(syncToCloud = true)
            vm.showSnackbar(
                if (vm.isArabic.value) "يمكنك الآن كتابة الاسم واللقب المخصص"
                else "Custom Name & Surname enabled"
            )
        }
    }

    fun updateProfileName(firstName: String, lastName: String) {
        val cleanFirst = firstName.trim()
        val cleanLast = lastName.trim()
        vm.useGoogleAccountName.value = false
        vm.profileFirstName.value = cleanFirst
        vm.profileLastName.value = cleanLast
        vm.applyPrefs {
            putBoolean("use_google_account_name", false)
            putString("profile_first_name", cleanFirst)
            putString("profile_last_name", cleanLast)
        }
        persistSettingsSnapshot(syncToCloud = true)

        val fullName = listOf(cleanFirst, cleanLast).filter { it.isNotBlank() }.joinToString(" ")
        if (vm.currentUser.value != null && fullName.isNotBlank()) {
            vm.viewModelScope.launch {
                FirebaseSyncRepository.updateUserDisplayName(vm.getApplication(), fullName)
                    .onSuccess { updatedUser ->
                        vm.currentUser.value = updatedUser
                    }
            }
        }
        vm.showSnackbar(if (vm.isArabic.value) "تم حفظ الاسم واللقب بنجاح ✨" else "Profile name updated ✨")
    }

    fun selectPresetAvatar(presetId: String) {
        val choice = "preset:$presetId"
        vm.profileAvatarChoice.value = choice
        vm.applyPrefs { putString("profile_avatar_choice", choice) }
        persistSettingsSnapshot(syncToCloud = true)
        vm.showSnackbar(if (vm.isArabic.value) "تم تحديث صورة الأفاتار ✨" else "Avatar updated ✨")
    }

    fun useGoogleProfilePhoto() {
        vm.profileAvatarChoice.value = "google"
        vm.applyPrefs { putString("profile_avatar_choice", "google") }
        persistSettingsSnapshot(syncToCloud = true)
        vm.showSnackbar(if (vm.isArabic.value) "تم تفعيل صورة حساب Google ✨" else "Google profile photo enabled ✨")
    }

    fun resetProfileAvatarToInitials() {
        vm.profileAvatarChoice.value = "initials"
        vm.applyPrefs { putString("profile_avatar_choice", "initials") }
        persistSettingsSnapshot(syncToCloud = true)
        vm.showSnackbar(if (vm.isArabic.value) "تم تعيين الأحرف الأولى للصورة ✨" else "Monogram avatar enabled ✨")
    }

    fun selectCustomProfilePhoto(uri: Uri) {
        vm.viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val app = vm.getApplication<Application>()
                    val dir = File(app.filesDir, "profile_avatars").apply {
                        if (!exists()) mkdirs()
                    }
                    dir.listFiles()?.forEach { oldFile ->
                        if (oldFile.name.startsWith("custom_avatar_")) {
                            oldFile.delete()
                        }
                    }

                    val outFile = File(dir, "custom_avatar_${System.currentTimeMillis()}.jpg")
                    val rawBytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@runCatching null

                    val decoded = android.graphics.BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                    if (decoded != null) {
                        val maxDim = 512
                        val w = decoded.width
                        val h = decoded.height
                        val scale = if (w > maxDim || h > maxDim) {
                            maxDim.toFloat() / maxOf(w, h).toFloat()
                        } else {
                            1f
                        }
                        val finalBmp = if (scale < 1f) {
                            android.graphics.Bitmap.createScaledBitmap(
                                decoded,
                                (w * scale).toInt().coerceAtLeast(1),
                                (h * scale).toInt().coerceAtLeast(1),
                                true
                            )
                        } else {
                            decoded
                        }
                        outFile.outputStream().use { stream ->
                            finalBmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, stream)
                        }
                        if (finalBmp !== decoded) {
                            finalBmp.recycle()
                        }
                        decoded.recycle()
                    } else {
                        outFile.writeBytes(rawBytes)
                    }
                    outFile.absolutePath
                }.getOrNull()
            }

            if (!savedPath.isNullOrBlank()) {
                val choice = "custom:$savedPath"
                vm.profileAvatarChoice.value = choice
                vm.applyPrefs { putString("profile_avatar_choice", choice) }
                persistSettingsSnapshot(syncToCloud = true)
                vm.showSnackbar(
                    if (vm.isArabic.value) "تم تعيين صورة البروفايل بنجاح ✨"
                    else "Profile picture updated ✨"
                )
            } else {
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر قراءة الصورة المختارة"
                    else "Unable to load selected image"
                )
            }
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        val arabicFlag = language == AppLanguage.ARABIC
        vm.appLanguage.value = language
        vm.isArabic.value = arabicFlag
        vm.applyPrefs {
            putString("app_language_code", language.code)
            putBoolean("is_arabic", arabicFlag)
        }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun toggleLanguage() {
        val languages = AppLanguage.entries
        val currentIdx = languages.indexOf(vm.appLanguage.value)
        val next = languages[(currentIdx + 1) % languages.size]
        setAppLanguage(next)
    }

    fun setViewMode(mode: NotesViewMode) {
        vm.viewMode.value = mode
        vm.isGridView.value = mode.isGridLike
        vm.applyPrefs {
            putString("notes_view_mode", mode.id)
            putBoolean("is_grid_view", mode.isGridLike)
        }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun toggleViewMode() {
        setViewMode(vm.viewMode.value.next())
    }

    fun setVaultViewMode(mode: NotesViewMode) {
        vm.vaultViewMode.value = mode
        vm.applyPrefs { putString("vault_view_mode", mode.id) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setSearch(query: String) {
        vm.searchQuery.value = query
    }

    fun selectCategory(cat: String) {
        vm.selectedCategory.value = cat
        vm.applyPrefs { putString("selected_category", cat) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun currentSettingsSnapshot(): FluffySettingsSnapshot = FluffySettingsSnapshot(
        isDarkMode = vm.isDarkMode.value,
        isArabic = vm.isArabic.value,
        isGridView = vm.isGridView.value,
        isBiometricEnabled = vm.isBiometricEnabled.value,
        selectedCategory = vm.selectedCategory.value,
        cloudSyncEnabled = true,
        selectedThemeId = vm.selectedThemeId.value,
        appLanguageCode = vm.appLanguage.value.code,
        nonScreenshotEnabled = vm.isScreenshotProtectionEnabled.value,
        coloredContainerBorders = vm.isColoredBordersEnabled.value,
        notesViewMode = vm.viewMode.value.id,
        isPremium = vm.isPremium.value,
        fabMenuStyle = vm.fabMenuStyle.value.id,
        selectedFontId = vm.selectedFontId.value,
        vaultViewMode = vm.vaultViewMode.value.id,
        lastCustomFabMenuStyle = vm.lastCustomFabMenuStyle.id,
        isVaultLockEnabled = vm.isVaultLockEnabled.value,
        editorFontSizeSp = vm.editorFontSizeSp.value,
        editorTextAlign = vm.editorTextAlign.value,
        useGoogleAccountName = vm.useGoogleAccountName.value,
        profileFirstName = vm.profileFirstName.value,
        profileLastName = vm.profileLastName.value,
        profileAvatarChoice = vm.profileAvatarChoice.value,
        notesSortOrder = vm.notesSortOrder.value.id,
        floatingGlassDockEnabled = vm.isFloatingGlassDockEnabled.value,
        themeMode = vm.appearanceConfig.value.themeMode.id,
        appFontScale = vm.appearanceConfig.value.appFontScale,
        lineHeightMultiplier = vm.appearanceConfig.value.lineHeightMultiplier,
        cardCornerStyle = vm.appearanceConfig.value.cardCornerStyle.id,
        backdropOrbMode = vm.appearanceConfig.value.backdropOrbMode.id,
        customWallpaperPath = vm.appearanceConfig.value.customWallpaperPath,
        wallpaperDimAlpha = vm.appearanceConfig.value.wallpaperDimAlpha,
        wallpaperBlurEnabled = vm.appearanceConfig.value.wallpaperBlurEnabled,
        cardPreviewDensity = vm.appearanceConfig.value.cardPreviewDensity.id,
        cardShowImagePreview = vm.appearanceConfig.value.cardShowImagePreview,
        cardShowChecklistPreview = vm.appearanceConfig.value.cardShowChecklistPreview,
        cardShowDateFooter = vm.appearanceConfig.value.cardShowDateFooter,
        useDynamicColor = vm.appearanceConfig.value.useDynamicColor,
        customAccentArgb = vm.appearanceConfig.value.customAccentArgb,
        reduceMotionEnabled = vm.appearanceConfig.value.reduceMotionEnabled
    )

    fun persistSettingsSnapshotDebounced(syncToCloud: Boolean = true) {
        vm.settingsPersistDebounceJob?.cancel()
        vm.settingsPersistDebounceJob = vm.viewModelScope.launch {
            delay(120L)
            val now = System.currentTimeMillis()
            if (syncToCloud) {
                vm.applyPrefs { putLong("local_settings_updated_at", now) }
            }
            val snapshot = currentSettingsSnapshot()
            val uid = vm.currentUser.value?.uid
            withContext(Dispatchers.IO + NonCancellable) {
                LocalDeviceStorageManager.saveSettingsSnapshot(vm.getApplication(), snapshot)
                if (syncToCloud && uid != null) {
                    runCatching {
                        FirebaseSyncRepository.upsertSettings(vm.getApplication(), uid, snapshot, now)
                    }
                }
            }
            if (syncToCloud) {
                vm.scheduleDebouncedDriveBackupIfEnabled()
            }
        }
    }

    fun persistSettingsSnapshot(syncToCloud: Boolean = true) {
        vm.settingsPersistDebounceJob?.cancel()
        val now = System.currentTimeMillis()
        if (syncToCloud) {
            vm.applyPrefs { putLong("local_settings_updated_at", now) }
        }
        val snapshot = currentSettingsSnapshot()
        val uid = vm.currentUser.value?.uid
        vm.viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            LocalDeviceStorageManager.saveSettingsSnapshot(vm.getApplication(), snapshot)
            if (syncToCloud && uid != null) {
                runCatching {
                    FirebaseSyncRepository.upsertSettings(vm.getApplication(), uid, snapshot, now)
                }
            }
        }
        if (syncToCloud) {
            vm.scheduleDebouncedDriveBackupIfEnabled()
        }
    }

    fun applyRestoredSettings(
        s: FluffySettingsSnapshot,
        fromRemote: Boolean,
        remoteUpdatedAt: Long = 0L
    ) {
        val resolvedTheme = AppThemeRegistry.resolve(s.selectedThemeId, s.isDarkMode)
        val resolvedLanguage = AppLanguage.fromCode(s.appLanguageCode, fallbackArabic = s.isArabic)
        val resolvedViewMode = NotesViewMode.fromId(s.notesViewMode, fallbackGrid = s.isGridView)
        val resolvedVaultViewMode = NotesViewMode.fromId(s.vaultViewMode, fallbackGrid = resolvedViewMode.isGridLike)
        val resolvedFabStyle = FabMenuStyle.fromId(s.fabMenuStyle)
        val resolvedCustomFabStyle = FabMenuStyle.fromId(s.lastCustomFabMenuStyle).let {
            if (it.isCustomEnabled) it
            else if (resolvedFabStyle.isCustomEnabled) resolvedFabStyle
            else FabMenuStyle.VERTICAL_STACK
        }
        val resolvedFont = com.example.ui.theme.AppFontCatalog.resolve(s.selectedFontId)
        val arabicFlag = resolvedLanguage == AppLanguage.ARABIC
        val resolvedPremium = vm.isPremium.value
        val resolvedFontSize = s.editorFontSizeSp.coerceIn(12f, 32f)
        val resolvedAlign = when (s.editorTextAlign.lowercase()) {
            "center" -> "center"
            "end" -> "end"
            else -> "start"
        }
        val resolvedAvatar = if (fromRemote && s.profileAvatarChoice.startsWith("custom:")) {
            val remotePath = s.profileAvatarChoice.removePrefix("custom:")
            if (remotePath.isNotBlank() && File(remotePath).exists()) s.profileAvatarChoice
            else vm.profileAvatarChoice.value
        } else {
            s.profileAvatarChoice
        }

        vm.isDarkMode.value = s.isDarkMode
        vm.appLanguage.value = resolvedLanguage
        vm.isArabic.value = arabicFlag
        vm.viewMode.value = resolvedViewMode
        vm.isGridView.value = resolvedViewMode.isGridLike
        vm.vaultViewMode.value = resolvedVaultViewMode
        vm.isBiometricEnabled.value = s.isBiometricEnabled
        vm.isScreenshotProtectionEnabled.value = s.nonScreenshotEnabled
        vm.isColoredBordersEnabled.value = s.coloredContainerBorders
        vm.isFloatingGlassDockEnabled.value = s.floatingGlassDockEnabled
        vm.notesSortOrder.value = NotesSortOrder.fromId(s.notesSortOrder)
        vm.selectedCategory.value = s.selectedCategory
        vm.selectedThemeId.value = resolvedTheme.id
        vm.isPremium.value = resolvedPremium
        vm.remainingFreeAiQuota.value =
            com.example.data.model.AiDailyQuotaTracker.getRemainingToday(vm.prefs, resolvedPremium)
        vm.fabMenuStyle.value = resolvedFabStyle
        vm.lastCustomFabMenuStyle = resolvedCustomFabStyle
        vm.selectedFontId.value = resolvedFont.id
        vm.isVaultLockEnabled.value = s.isVaultLockEnabled
        vm.editorFontSizeSp.value = resolvedFontSize
        vm.editorTextAlign.value = resolvedAlign
        vm.useGoogleAccountName.value = s.useGoogleAccountName
        if (s.profileFirstName.isNotBlank() || !fromRemote) {
            vm.profileFirstName.value = s.profileFirstName
        }
        if (s.profileLastName.isNotBlank() || !fromRemote) {
            vm.profileLastName.value = s.profileLastName
        }
        if (resolvedAvatar.isNotBlank() || !fromRemote) {
            vm.profileAvatarChoice.value = resolvedAvatar
        }

        val currentWallpaper = vm.appearanceConfig.value.customWallpaperPath
        val resolvedWallpaper = if (s.customWallpaperPath.isNotBlank() && File(s.customWallpaperPath).exists()) {
            s.customWallpaperPath
        } else if (fromRemote) {
            currentWallpaper
        } else {
            ""
        }
        val resolvedAppearance = AppearanceConfig(
            themeMode = ThemeModeOption.fromId(s.themeMode),
            appFontScale = s.appFontScale.coerceIn(0.85f, 1.35f),
            lineHeightMultiplier = s.lineHeightMultiplier.coerceIn(0.95f, 1.40f),
            cardCornerStyle = CardCornerStyle.fromId(s.cardCornerStyle),
            backdropOrbMode = BackdropOrbMode.fromId(s.backdropOrbMode),
            customWallpaperPath = resolvedWallpaper,
            wallpaperDimAlpha = s.wallpaperDimAlpha.coerceIn(0.10f, 0.85f),
            wallpaperBlurEnabled = s.wallpaperBlurEnabled,
            cardPreviewDensity = CardPreviewDensity.fromId(s.cardPreviewDensity),
            cardShowImagePreview = s.cardShowImagePreview,
            cardShowChecklistPreview = s.cardShowChecklistPreview,
            cardShowDateFooter = s.cardShowDateFooter,
            useDynamicColor = s.useDynamicColor,
            customAccentArgb = s.customAccentArgb,
            reduceMotionEnabled = s.reduceMotionEnabled
        )
        vm.appearanceConfig.value = resolvedAppearance

        vm.applyPrefs {
            putBoolean("is_dark_mode", s.isDarkMode)
            putBoolean("is_arabic", arabicFlag)
            putString("app_language_code", resolvedLanguage.code)
            putString("notes_view_mode", resolvedViewMode.id)
            putBoolean("is_grid_view", resolvedViewMode.isGridLike)
            putString("vault_view_mode", resolvedVaultViewMode.id)
            putBoolean("biometric_enabled", s.isBiometricEnabled)
            putBoolean("non_screenshot_enabled", s.nonScreenshotEnabled)
            putBoolean("colored_container_borders", s.coloredContainerBorders)
            remove("liquid_glass_buttons_enabled")
            remove("second_liquid_glass_enabled")
            remove("liquid_glass_lab_enabled")
            remove("liquid_glass_lab_corner_dp")
            remove("liquid_glass_lab_blur")
            remove("liquid_glass_lab_refraction")
            remove("liquid_glass_lab_specular")
            remove("liquid_glass_lab_tint")
            remove("liquid_glass_lab_glow")
            remove("liquid_glass_lab_edge_falloff")
            remove("liquid_glass_lab_lens_zoom")
            remove("liquid_glass_lab_refraction_curve")
            remove("liquid_glass_lab_dispersion")
            putBoolean("floating_glass_dock_enabled", s.floatingGlassDockEnabled)
            putString("notes_sort_order", NotesSortOrder.fromId(s.notesSortOrder).id)
            putString("selected_category", s.selectedCategory)
            putString("selected_theme_id", resolvedTheme.id)
            putBoolean("is_premium", resolvedPremium)
            putString("fab_menu_style", resolvedFabStyle.id)
            putString("last_custom_fab_menu_style", resolvedCustomFabStyle.id)
            putString("selected_font_id", resolvedFont.id)
            putBoolean("vault_lock_enabled", s.isVaultLockEnabled)
            putFloat("editor_font_size_sp", resolvedFontSize)
            putString("editor_text_align", resolvedAlign)
            putString("appearance_theme_mode", resolvedAppearance.themeMode.id)
            putFloat("appearance_font_scale", resolvedAppearance.appFontScale)
            putFloat("appearance_line_height", resolvedAppearance.lineHeightMultiplier)
            remove("appearance_glass_intensity")
            putString("appearance_card_corner_style", resolvedAppearance.cardCornerStyle.id)
            putString("appearance_orb_mode", resolvedAppearance.backdropOrbMode.id)
            putString("appearance_wallpaper_path", resolvedAppearance.customWallpaperPath)
            putFloat("appearance_wallpaper_dim", resolvedAppearance.wallpaperDimAlpha)
            putBoolean("appearance_wallpaper_blur", resolvedAppearance.wallpaperBlurEnabled)
            putString("appearance_card_density", resolvedAppearance.cardPreviewDensity.id)
            putBoolean("appearance_card_show_images", resolvedAppearance.cardShowImagePreview)
            putBoolean("appearance_card_show_checklists", resolvedAppearance.cardShowChecklistPreview)
            putBoolean("appearance_card_show_date", resolvedAppearance.cardShowDateFooter)
            putBoolean("appearance_dynamic_color", resolvedAppearance.useDynamicColor)
            putLong("appearance_custom_accent_argb", resolvedAppearance.customAccentArgb)
            putBoolean("appearance_reduce_motion", resolvedAppearance.reduceMotionEnabled)
            putBoolean("use_google_account_name", s.useGoogleAccountName)
            if (s.profileFirstName.isNotBlank() || !fromRemote) {
                putString("profile_first_name", s.profileFirstName)
            }
            if (s.profileLastName.isNotBlank() || !fromRemote) {
                putString("profile_last_name", s.profileLastName)
            }
            if (resolvedAvatar.isNotBlank() || !fromRemote) {
                putString("profile_avatar_choice", resolvedAvatar)
            }
            if (fromRemote && remoteUpdatedAt > 0L) {
                val mergedLocalAt = maxOf(vm.prefs.getLong("local_settings_updated_at", 0L), remoteUpdatedAt)
                putLong("local_settings_updated_at", mergedLocalAt)
                putLong("last_remote_settings_at", remoteUpdatedAt)
            }
        }

        persistSettingsSnapshot(syncToCloud = !fromRemote)
    }
}
