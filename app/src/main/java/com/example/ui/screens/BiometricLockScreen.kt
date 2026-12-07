package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GlassTint
import com.example.ui.glass.FluffyButton
import com.example.ui.glass.FluffyOutlinedButton
import com.example.ui.glass.FrostedBackdrop
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.liquidGlass
import com.example.ui.theme.tr
import kotlinx.coroutines.delay

@Composable
fun BiometricLockScreen(
    isDark: Boolean,
    isArabic: Boolean,
    onTriggerAuth: () -> Unit,
    errorMessage: String? = null,
    hasPasskeyFallback: Boolean = false,
    lockoutUntilMs: Long = 0L,
    onVerifyPasskey: ((String) -> Boolean)? = null
) {
    // Automatically trigger biometric prompt on first entry
    LaunchedEffect(Unit) {
        onTriggerAuth()
    }

    var showPasskeyInput by remember { mutableStateOf(false) }
    var passkeyInput by remember { mutableStateOf("") }
    var passkeyError by remember { mutableStateOf(false) }
    var nowMs by remember(lockoutUntilMs) { mutableLongStateOf(System.currentTimeMillis()) }

    BackHandler(enabled = showPasskeyInput) {
        showPasskeyInput = false
        passkeyInput = ""
        passkeyError = false
    }

    LaunchedEffect(lockoutUntilMs) {
        if (lockoutUntilMs > System.currentTimeMillis()) {
            while (lockoutUntilMs > System.currentTimeMillis()) {
                nowMs = System.currentTimeMillis()
                delay(500L)
            }
            nowMs = System.currentTimeMillis()
        }
    }

    val remainingSec = ((lockoutUntilMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L
    val isLockedOut = remainingSec > 0L

    val infiniteTransition = rememberInfiniteTransition(label = "lock_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val textColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val metaColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    FrostedBackdrop(isDark = isDark) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.AMETHYST,
                shape = RoundedCornerShape(36.dp),
                borderWidth = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("biometric_lock_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Pulsing Glowing Biometric Shield Badge
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .scale(pulseScale)
                            .liquidGlass(
                                isDark = isDark,
                                tint = GlassTint.CYAN,
                                shape = CircleShape,
                                borderWidth = 2.dp,
                                customFill = if (isDark) Color(0xFF0284C7).copy(alpha = 0.35f) else Color(0xFF38BDF8).copy(alpha = 0.25f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = "Biometrics",
                            tint = Color.White,
                            modifier = Modifier.size(52.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = tr(
                            "ملاحظات Fluffy محمية 🔒",
                            "Notes Fluffy verrouillées 🔒",
                            "Fluffy Notes Locked 🔒",
                            "Tira n Fluffy ttwasekkṛent 🔒"
                        ),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            color = textColor,
                            textAlign = TextAlign.Center
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = tr(
                            "تم تفعيل قفل البصمة لحماية خصوصية ملاحظاتك. قم بتأكيد هويتك لفتح التطبيق.",
                            "Le verrouillage biométrique protège vos notes privées. Authentifiez-vous pour continuer.",
                            "Biometric lock is enabled to protect your private notes. Authenticate to view your notes.",
                            "Asekkeṛ s uḍad yermed i ummesten n tira-k. Sentem timagit-ik i wakken ad teldiḍ asnas."
                        ),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            color = metaColor,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp
                        )
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFEF4444).copy(alpha = 0.15f))
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = errorMessage,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFEF4444),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // Primary Unlock Button
                    val btnFg = Color.White
                    FluffyButton(
                        onClick = onTriggerAuth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("unlock_biometric_button"),
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF38BDF8)
                        ),
                        accentTint = Color(0xFF38BDF8)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                tint = btnFg,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = tr(
                                    "فتح القفل بالبصمة",
                                    "Déverrouiller par empreinte",
                                    "Unlock with Biometrics",
                                    "Ldi s uḍad"
                                ),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = btnFg
                            )
                        }
                    }

                    if (hasPasskeyFallback && onVerifyPasskey != null) {
                        val submitPasskey = {
                            if (!isLockedOut && passkeyInput.isNotBlank()) {
                                if (!onVerifyPasskey(passkeyInput)) {
                                    passkeyError = true
                                } else {
                                    passkeyInput = ""
                                    passkeyError = false
                                    showPasskeyInput = false
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (!showPasskeyInput) {
                            FluffyOutlinedButton(
                                onClick = {
                                    showPasskeyInput = true
                                    passkeyError = false
                                },
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("app_lock_passkey_toggle_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Key,
                                        contentDescription = null,
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = tr(
                                            "فتح بـ Passkey",
                                            "Déverrouiller avec Passkey",
                                            "Unlock with Passkey",
                                            "Ldi s Passkey"
                                        ),
                                        fontWeight = FontWeight.SemiBold,
                                        color = textColor
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = showPasskeyInput,
                            enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                            exit = fadeOut(tween(140)) + shrinkVertically(tween(180))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        if (isDark) Color(0x220F172A) else Color(0x0D0F172A)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = Color(0xFF38BDF8).copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .padding(14.dp)
                                    .testTag("app_lock_passkey_container"),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                OutlinedTextField(
                                    value = passkeyInput,
                                    onValueChange = {
                                        passkeyInput = it
                                        passkeyError = false
                                    },
                                    enabled = !isLockedOut,
                                    label = {
                                        Text(
                                            tr(
                                                "رمز Passkey",
                                                "Passkey",
                                                "Passkey",
                                                "Passkey"
                                            )
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            tr(
                                                "أدخل رمز Passkey...",
                                                "Entrez votre Passkey...",
                                                "Enter your Passkey...",
                                                "Sekcem Passkey..."
                                            )
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Key,
                                            contentDescription = null,
                                            tint = Color(0xFF38BDF8)
                                        )
                                    },
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { submitPasskey() }
                                    ),
                                    singleLine = true,
                                    isError = passkeyError || isLockedOut,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = textColor,
                                        unfocusedTextColor = textColor,
                                        focusedBorderColor = Color(0xFF38BDF8),
                                        unfocusedBorderColor = metaColor.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("app_lock_passkey_input")
                                )

                                if (isLockedOut) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = tr(
                                            "محاولات خاطئة كثيرة — أعد المحاولة بعد ${remainingSec}ث",
                                            "Trop de tentatives — réessayez dans ${remainingSec}s",
                                            "Too many attempts — retry in ${remainingSec}s",
                                            "Aṭas n tirmitin — ɛreḍ deg ${remainingSec}s"
                                        ),
                                        fontSize = 12.sp,
                                        color = Color(0xFFEF4444),
                                        textAlign = TextAlign.Center
                                    )
                                } else if (passkeyError) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = tr(
                                            "رمز Passkey غير صحيح",
                                            "Passkey incorrect",
                                            "Incorrect Passkey",
                                            "Passkey mačči d ameɣtu"
                                        ),
                                        fontSize = 12.sp,
                                        color = Color(0xFFEF4444)
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            showPasskeyInput = false
                                            passkeyInput = ""
                                            passkeyError = false
                                        },
                                        modifier = Modifier.testTag("app_lock_passkey_cancel")
                                    ) {
                                        Text(
                                            text = tr("إلغاء", "Annuler", "Cancel", "Sefsex"),
                                            color = metaColor,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }

                                    FluffyButton(
                                        onClick = { submitPasskey() },
                                        enabled = !isLockedOut && passkeyInput.isNotBlank(),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF38BDF8)
                                        ),
                                        accentTint = Color(0xFF38BDF8),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .testTag("app_lock_passkey_submit")
                                    ) {
                                        Text(
                                            text = tr(
                                                "تأكيد الفتح",
                                                "Déverrouiller",
                                                "Unlock",
                                                "Ldi"
                                            ),
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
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
}
