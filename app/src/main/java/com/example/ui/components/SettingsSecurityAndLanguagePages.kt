package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.GlassTint
import com.example.ui.glass.FluffyButton
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.tr

@Composable
internal fun SettingsSecurityPage(
    effectiveDark: Boolean,
    isBiometricEnabled: Boolean,
    isScreenshotProtectionEnabled: Boolean,
    isVaultLockEnabled: Boolean,
    hasVaultPasskey: Boolean,
    activePreset: AppThemePreset,
    cardTileColor: Color,
    primaryAccent: Color,
    secondaryAccent: Color,
    tertiaryAccent: Color,
    textColor: Color,
    subTextColor: Color,
    onToggleBiometric: (Boolean) -> Unit,
    onClose: () -> Unit,
    onLockAppNow: () -> Unit,
    onToggleScreenshotProtection: (Boolean) -> Unit,
    onToggleVaultLock: (Boolean) -> Unit,
    onShowPasskeySetupDialog: () -> Unit
) {
    // 1. App Biometric Lock
    LiquidGlassCard(
        isDark = effectiveDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(20.dp),
        borderWidth = 1.dp,
        customFill = cardTileColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(primaryAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = tr("قفل البصمة", "Verrouillage biométrique", "Biometric Lock", "Asekkeṛ s uḍad"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                        Text(
                            text = tr(
                                "حماية الملاحظات عند الفتح",
                                "Protéger les notes au lancement",
                                "Protect notes on launch",
                                "Mmesten tira mi ara yeldi"
                            ),
                            fontSize = 11.5.sp,
                            color = subTextColor
                        )
                    }
                }

                Switch(
                    checked = isBiometricEnabled,
                    onCheckedChange = onToggleBiometric,
                    modifier = Modifier.testTag("biometric_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = if (effectiveDark) activePreset.background else Color.White,
                        checkedTrackColor = primaryAccent,
                        uncheckedThumbColor = subTextColor,
                        uncheckedTrackColor = activePreset.surfaceVariant
                    )
                )
            }

            AnimatedVisibility(
                visible = isBiometricEnabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .adaptiveGlassButtonSurface(
                                shape = RoundedCornerShape(14.dp),
                                isDark = effectiveDark,
                                accentTint = primaryAccent,
                                fallbackBackground = primaryAccent.copy(alpha = 0.12f)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true)
                            ) {
                                onClose()
                                onLockAppNow()
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tr(
                                "قفل التطبيق الآن",
                                "Verrouiller l'application",
                                "Lock App Now",
                                "Sekkeṛ asnas tura"
                            ),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryAccent
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 2. Non-Screenshot Protection (FLAG_SECURE)
    LiquidGlassCard(
        isDark = effectiveDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(20.dp),
        borderWidth = 1.dp,
        customFill = cardTileColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(tertiaryAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = tertiaryAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = tr(
                            "منع لقطة الشاشة (Non-Screenshot)",
                            "Anti-Capture d'écran",
                            "Non-Screenshot Protection",
                            "Tagdelt n tuṭṭfa n ugdil"
                        ),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor
                    )
                    Text(
                        text = tr(
                            "حظر التصوير والتسجيل للشاشة داخل التطبيق",
                            "Bloque les captures et l'enregistrement vidéo",
                            "Block screenshots & screen recording",
                            "Gdel tuṭṭfa akked usekles n ugdil"
                        ),
                        fontSize = 11.sp,
                        color = subTextColor
                    )
                }
            }

            Switch(
                checked = isScreenshotProtectionEnabled,
                onCheckedChange = onToggleScreenshotProtection,
                modifier = Modifier.testTag("non_screenshot_switch"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = if (effectiveDark) activePreset.background else Color.White,
                    checkedTrackColor = tertiaryAccent,
                    uncheckedThumbColor = subTextColor,
                    uncheckedTrackColor = activePreset.surfaceVariant
                )
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 3. Vault Lock (Biometric + Passkey)
    LiquidGlassCard(
        isDark = effectiveDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(20.dp),
        borderWidth = 1.dp,
        customFill = cardTileColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(secondaryAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = secondaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = tr(
                                "قفل الـ Vault (البصمة و Passkey)",
                                "Verrouillage Vault (Empreinte & Passkey)",
                                "Vault Lock (Biometric & Passkey)",
                                "Asekkeṛ n Vault (Aḍad & Passkey)"
                            ),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                        Text(
                            text = if (hasVaultPasskey) {
                                tr(
                                    "البصمة + Passkey مهيّأ",
                                    "Empreinte + Passkey configuré",
                                    "Biometric + Passkey ready",
                                    "Aḍad + Passkey yemmed"
                                )
                            } else {
                                tr(
                                    "يتطلب بصمة أو Passkey عند فتح الـ Vault",
                                    "Protège l'accès au coffre Vault",
                                    "Require Biometric or Passkey for Vault",
                                    "Yesra aḍad neɣ Passkey i Vault"
                                )
                            },
                            fontSize = 11.sp,
                            color = subTextColor
                        )
                    }
                }

                Switch(
                    checked = isVaultLockEnabled,
                    onCheckedChange = { enable ->
                        if (enable && !hasVaultPasskey) {
                            onShowPasskeySetupDialog()
                        } else {
                            onToggleVaultLock(enable)
                        }
                    },
                    modifier = Modifier.testTag("vault_lock_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = if (effectiveDark) activePreset.background else Color.White,
                        checkedTrackColor = secondaryAccent,
                        uncheckedThumbColor = subTextColor,
                        uncheckedTrackColor = activePreset.surfaceVariant
                    )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp)
                    .testTag("change_vault_passkey_button")
                    .adaptiveGlassButtonSurface(
                        shape = RoundedCornerShape(14.dp),
                        isDark = effectiveDark,
                        accentTint = secondaryAccent,
                        fallbackBackground = secondaryAccent.copy(alpha = 0.14f)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true)
                    ) {
                        onShowPasskeySetupDialog()
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = secondaryAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (hasVaultPasskey) {
                        tr(
                            "تغيير Passkey للخزنة",
                            "Modifier le Passkey du Vault",
                            "Change Vault Passkey",
                            "Beddel Passkey n Vault"
                        )
                    } else {
                        tr(
                            "تعيين Passkey للخزنة",
                            "Configurer le Passkey du Vault",
                            "Set Vault Passkey",
                            "Sbadu Passkey n Vault"
                        )
                    },
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = secondaryAccent
                )
            }
        }
    }
}

@Composable
internal fun SettingsLanguageSubPage(
    currentLanguage: AppLanguage,
    effectiveDark: Boolean,
    cardTileColor: Color,
    surfaceVariantColor: Color,
    textColor: Color,
    subTextColor: Color,
    primaryAccent: Color,
    dividerColor: Color,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_language_page"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = GlassTint.FROST,
            shape = RoundedCornerShape(20.dp),
            borderWidth = 1.dp,
            customFill = cardTileColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(primaryAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = primaryAccent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("اختر اللغة", "Choisir la langue", "Choose Language", "Fren tutlayt"),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Text(
                        text = tr(
                            "4 لغات متوفرة • ${currentLanguage.nativeName}",
                            "4 langues disponibles • ${currentLanguage.nativeName}",
                            "4 languages available • ${currentLanguage.nativeName}",
                            "4 n tutlayin yellan • ${currentLanguage.nativeName}"
                        ),
                        fontSize = 11.5.sp,
                        color = subTextColor
                    )
                }
            }
        }

        CalmSectionLabel(
            title = tr("اللغات المتوفرة", "Langues disponibles", "Available Languages", "Tutlayin yellan"),
            color = subTextColor
        )

        LiquidGlassCard(
            isDark = effectiveDark,
            tint = GlassTint.FROST,
            shape = RoundedCornerShape(20.dp),
            borderWidth = 1.dp,
            customFill = cardTileColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppLanguage.entries.forEach { lang ->
                    val selected = lang == currentLanguage
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .testTag("language_option_${lang.code}")
                            .adaptiveGlassButtonSurface(
                                shape = RoundedCornerShape(16.dp),
                                isDark = effectiveDark,
                                isPressed = selected,
                                accentTint = if (selected) primaryAccent else null,
                                fallbackBackground = if (selected) {
                                    primaryAccent.copy(alpha = 0.16f)
                                } else {
                                    surfaceVariantColor.copy(alpha = 0.36f)
                                },
                                fallbackBorderColor = if (selected) primaryAccent else dividerColor,
                                fallbackBorderWidth = if (selected) 1.5.dp else 0.85.dp,
                                isOutlined = !selected
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true)
                            ) {
                                onSelectLanguage(lang)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) primaryAccent else subTextColor.copy(alpha = 0.16f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lang.shortBadge,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else textColor
                                )
                            }
                            Column {
                                Text(
                                    text = lang.nativeName,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = textColor
                                )
                                Text(
                                    text = lang.localizedSubtitle(currentLanguage),
                                    fontSize = 11.5.sp,
                                    color = subTextColor
                                )
                            }
                        }

                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(primaryAccent.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
internal fun VaultPasskeySetupDialog(
    hasExistingPasskey: Boolean,
    effectiveDark: Boolean,
    surfaceColor: Color,
    textColor: Color,
    subTextColor: Color,
    primaryAccent: Color,
    onSavePasskey: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var passkey by remember { mutableStateOf("") }
    var confirmPasskey by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = GlassTint.FROST,
            shape = RoundedCornerShape(26.dp),
            borderWidth = 1.4.dp,
            customFill = surfaceColor.copy(alpha = 0.95f),
            isOverlaySurface = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vault_passkey_setup_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(primaryAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (hasExistingPasskey) {
                                tr("تغيير Passkey للخزنة", "Modifier le Passkey", "Change Vault Passkey", "Beddel Passkey n Vault")
                            } else {
                                tr("إعداد Passkey للخزنة", "Configurer le Passkey", "Set Vault Passkey", "Sbadu Passkey n Vault")
                            },
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        Text(
                            text = tr(
                                "أدخل 4 رموز أو أرقام على الأقل",
                                "Au moins 4 caractères",
                                "Minimum 4 characters or digits",
                                "Mačči ddaw 4 yisekkilen"
                            ),
                            fontSize = 11.5.sp,
                            color = subTextColor
                        )
                    }
                }

                OutlinedTextField(
                    value = passkey,
                    onValueChange = {
                        passkey = it
                        errorMsg = null
                    },
                    label = {
                        Text(tr("Passkey الجديد", "Nouveau Passkey", "New Passkey", "Passkey amaynut"))
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primaryAccent,
                        focusedLabelColor = primaryAccent,
                        focusedTextColor = textColor,
                        unfocusedTextColor = textColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_passkey_input")
                )

                OutlinedTextField(
                    value = confirmPasskey,
                    onValueChange = {
                        confirmPasskey = it
                        errorMsg = null
                    },
                    label = {
                        Text(tr("تأكيد Passkey", "Confirmer le Passkey", "Confirm Passkey", "Sentem Passkey"))
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primaryAccent,
                        focusedLabelColor = primaryAccent,
                        focusedTextColor = textColor,
                        unfocusedTextColor = textColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_passkey_confirm_input")
                )

                val err = errorMsg
                if (!err.isNullOrBlank()) {
                    Text(
                        text = err,
                        fontSize = 12.sp,
                        color = Color(0xFFEF4444)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = tr("إلغاء", "Annuler", "Cancel", "Sefsex"),
                            color = subTextColor
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    val saveBtnFg = Color.White
                    FluffyButton(
                        onClick = {
                            val clean = passkey.trim()
                            when {
                                clean.length < 4 -> errorMsg = "Min 4 characters required"
                                clean != confirmPasskey.trim() -> errorMsg = "Passkeys do not match"
                                else -> onSavePasskey(clean)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = primaryAccent),
                        shape = RoundedCornerShape(14.dp),
                        accentTint = primaryAccent,
                        modifier = Modifier.testTag("vault_passkey_save_button")
                    ) {
                        Text(
                            text = tr("حفظ وتفعيل", "Enregistrer", "Save & Enable", "Sekles"),
                            color = saveBtnFg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
