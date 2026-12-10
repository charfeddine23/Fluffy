package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr
import kotlinx.coroutines.delay

@Composable
fun SingleNoteUnlockDialog(
    note: NoteEntity?,
    isDark: Boolean,
    hasVaultPasskey: Boolean,
    lockoutUntilMs: Long,
    onTriggerBiometric: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onVerifyPasskey: (String) -> Boolean,
    onSetPasskey: (String) -> Unit,
    onUnlocked: (NoteEntity) -> Unit,
    onDismiss: () -> Unit
) {
    if (note == null) return
    val preset = LocalAppThemePreset.current
    var passkeyInput by remember(note.id) { mutableStateOf("") }
    var newPasskeyConfirm by remember(note.id) { mutableStateOf("") }
    var showPasskeySetup by remember(note.id) { mutableStateOf(false) }
    var errorMsg by remember(note.id) { mutableStateOf<String?>(null) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(lockoutUntilMs) {
        while (lockoutUntilMs > System.currentTimeMillis()) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
        nowMs = System.currentTimeMillis()
    }

    LaunchedEffect(note.id) {
        onTriggerBiometric(
            { onUnlocked(note) },
            { err ->
                if (err.isNotBlank()) errorMsg = err
            }
        )
    }

    val remainingLockoutSec = ((lockoutUntilMs - nowMs) / 1000L).coerceAtLeast(0L)
    val isLockedOut = remainingLockoutSec > 0L

    val incorrectPasskeyMsg = tr("رمز Passkey غير صحيح", "Passkey incorrect", "Incorrect Passkey", "Passkey mačči d ameɣtu")
    val lockoutMsg = tr(
        "محاولات كثيرة — انتظر ${remainingLockoutSec} ث",
        "Trop d'essais — attendez ${remainingLockoutSec}s",
        "Too many attempts — wait ${remainingLockoutSec}s",
        "Aṭas n termi — rǧu ${remainingLockoutSec}s"
    )
    val passkeyMinMsg = tr(
        "أدخل رمزاً من 4 أحرف أو أرقام على الأقل",
        "Minimum 4 caractères requis",
        "Enter at least 4 characters",
        "Sekcem 4 n yisekkilen neɣ ugar"
    )

    fun submitPasskey() {
        if (isLockedOut) {
            errorMsg = lockoutMsg
            return
        }
        if (onVerifyPasskey(passkeyInput)) {
            errorMsg = null
            onUnlocked(note)
        } else {
            errorMsg = incorrectPasskeyMsg
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.FROST,
                shape = RoundedCornerShape(26.dp),
                borderWidth = 1.5.dp,
                isOverlaySurface = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("single_note_unlock_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(modifier = Modifier.size(40.dp))
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(preset.primary.copy(alpha = 0.16f))
                                .border(1.2.dp, preset.primary.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = preset.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Close, tr("إلغاء", "Annuler", "Cancel", "Sefsex"), tint = preset.onSurface)
                        }
                    }

                    Text(
                        text = tr("ملاحظة محمية بقفل خاص", "Note protégée", "Protected Note", "Tazmilt tettwaḥrez"),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = preset.onSurface,
                        textAlign = TextAlign.Center
                    )

                    if (note.title.isNotBlank()) {
                        Text(
                            text = note.title,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = preset.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = tr(
                            "أكّد هويتك بالبصمة أو رمز Passkey لفتح هذه الملاحظة.",
                            "Confirmez votre identité par biométrie ou Passkey pour ouvrir cette note.",
                            "Confirm your identity with biometrics or Passkey to read this note.",
                            "Sentem timagit-ik s uḍad neɣ Passkey i wakken ad teldiḍ tazmilt-a."
                        ),
                        fontSize = 12.5.sp,
                        color = preset.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Button(
                        onClick = {
                            errorMsg = null
                            onTriggerBiometric(
                                { onUnlocked(note) },
                                { err -> errorMsg = err }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = preset.primary),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("single_note_biometric_btn")
                    ) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = tr("فتح بالبصمة / قفل الجهاز", "Déverrouiller par biométrie", "Unlock with Biometrics", "Ldi s uḍad"),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (hasVaultPasskey) {
                        OutlinedTextField(
                            value = passkeyInput,
                            onValueChange = {
                                passkeyInput = it
                                errorMsg = null
                            },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            label = { Text(tr("أو أدخل Passkey", "Ou entrez votre Passkey", "Or enter Passkey", "Neɣ sekcem Passkey")) },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitPasskey() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = preset.primary,
                                unfocusedBorderColor = preset.onSurfaceVariant.copy(alpha = 0.45f),
                                focusedTextColor = preset.onSurface,
                                unfocusedTextColor = preset.onSurface
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("single_note_passkey_input")
                        )

                        OutlinedButton(
                            onClick = { submitPasskey() },
                            enabled = passkeyInput.isNotBlank() && !isLockedOut,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 46.dp)
                                .testTag("single_note_passkey_unlock_btn")
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("فتح عبر Passkey", "Déverrouiller par Passkey", "Unlock with Passkey", "Ldi s Passkey"))
                        }
                    } else if (!showPasskeySetup) {
                        OutlinedButton(
                            onClick = { showPasskeySetup = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 46.dp)
                                .testTag("single_note_setup_passkey_btn")
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("تعيين رمز Passkey احتياطي", "Configurer un Passkey", "Set Backup Passkey", "Sers Passkey"))
                        }
                    } else {
                        OutlinedTextField(
                            value = newPasskeyConfirm,
                            onValueChange = {
                                newPasskeyConfirm = it
                                errorMsg = null
                            },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            label = { Text(tr("Passkey جديد (4+ أحرف)", "Nouveau Passkey (4+)", "New Passkey (4+ chars)", "Passkey amaynut")) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val trimmed = newPasskeyConfirm.trim()
                                if (trimmed.length < 4) {
                                    errorMsg = passkeyMinMsg
                                } else {
                                    onSetPasskey(trimmed)
                                    onUnlocked(note)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 46.dp)
                        ) {
                            Text(tr("حفظ وفتح الملاحظة", "Enregistrer et ouvrir", "Save Passkey & Open", "Ḥfeḍ & ldi"))
                        }
                    }

                    val displayedError = if (isLockedOut) lockoutMsg else errorMsg
                    if (!displayedError.isNullOrBlank()) {
                        Text(
                            text = displayedError,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFEF4444),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
