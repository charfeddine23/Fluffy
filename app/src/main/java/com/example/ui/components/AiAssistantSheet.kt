package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.AiAssistantSessionController
import com.example.ai.AiPresetAction
import com.example.ai.AiStreamState
import com.example.ai.FluffyAiEngine
import com.example.data.model.GlassTint
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr

@Composable
fun AiAssistantSheet(
    visible: Boolean,
    isDark: Boolean,
    isArabic: Boolean,
    isPremium: Boolean = false,
    remainingFreeAiQuota: Int = com.example.data.model.PremiumPolicy.FREE_DAILY_AI_LIMIT,
    onConsumeAiQuota: () -> Boolean = { true },
    onRequestPremiumUpgrade: () -> Unit = {},
    contextTitle: String = "",
    noteContextText: String = "",
    onDismiss: () -> Unit,
    onInsertToNote: ((String) -> Unit)? = null,
    onReplaceNote: ((String) -> Unit)? = null,
    onAddChecklistItems: ((List<String>) -> Unit)? = null,
    onSaveAsNewNote: ((title: String, body: String) -> Unit)? = null
) {
    if (!visible) return

    val preset = LocalAppThemePreset.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember { AiAssistantSessionController(scope) }
    val aiState by controller.state.collectAsState()
    var customPrompt by remember(noteContextText, contextTitle) { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose { controller.cancel() }
    }

    val hasNoteContext = noteContextText.isNotBlank()

    fun runWithQuota(action: () -> Unit) {
        if (!isPremium && (remainingFreeAiQuota <= 0 || !onConsumeAiQuota())) {
            onRequestPremiumUpgrade()
            return
        }
        action()
    }

    fun sendCustomPrompt() {
        val q = customPrompt.trim()
        if (q.isEmpty()) return
        val fullPrompt = if (hasNoteContext) {
            if (isArabic) {
                "الطلب: $q\n\nسياق الملاحظة (${contextTitle.ifBlank { "بدون عنوان" }}):\n${noteContextText.take(12_000)}"
            } else {
                "Request: $q\n\nNote Context (${contextTitle.ifBlank { "Untitled" }}):\n${noteContextText.take(12_000)}"
            }
        } else {
            q
        }
        runWithQuota {
            controller.submitPrompt(fullPrompt, isArabic)
        }
    }

    Dialog(
        onDismissRequest = {
            controller.cancel()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .imePadding()
        ) {
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.FROST,
                shape = RoundedCornerShape(26.dp),
                borderWidth = 1.5.dp,
                isOverlaySurface = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_assistant_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = preset.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = if (isPremium) {
                                        tr("المساعد الذكي VIP", "Assistant IA VIP", "AI Assistant VIP", "Amallal AI VIP")
                                    } else {
                                        tr("المساعد الذكي المجاني", "Assistant IA gratuit", "Free AI Assistant", "Amallal AI ilelli")
                                    },
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = preset.onSurface
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isPremium) {
                                        tr(
                                            "غير محدود 👑 • مدعوم عبر Firebase AI",
                                            "Illimité 👑 • Firebase AI Logic",
                                            "Unlimited 👑 • Firebase AI Logic",
                                            "War tilisa 👑 • Firebase AI"
                                        )
                                    } else {
                                        tr(
                                            "المتبقي اليوم: $remainingFreeAiQuota / ${com.example.data.model.PremiumPolicy.FREE_DAILY_AI_LIMIT}",
                                            "Reste aujourd'hui : $remainingFreeAiQuota / ${com.example.data.model.PremiumPolicy.FREE_DAILY_AI_LIMIT}",
                                            "Free today: $remainingFreeAiQuota / ${com.example.data.model.PremiumPolicy.FREE_DAILY_AI_LIMIT}",
                                            "Yeqqim-d ass-a: $remainingFreeAiQuota / ${com.example.data.model.PremiumPolicy.FREE_DAILY_AI_LIMIT}"
                                        )
                                    },
                                    fontSize = 11.sp,
                                    color = if (isPremium) Color(0xFFF59E0B) else if (remainingFreeAiQuota > 0) Color(0xFF10B981) else Color(0xFFEF4444),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!isPremium) {
                                    Text(
                                        text = tr("ترقية ∞", "Passer ∞", "Go ∞", "Premium"),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFF59E0B),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFFF59E0B).copy(alpha = 0.18f))
                                            .clickable { onRequestPremiumUpgrade() }
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                            .testTag("ai_quota_upgrade_pill")
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = {
                                controller.cancel()
                                onDismiss()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("ai_assistant_close_btn")
                        ) {
                            Icon(Icons.Default.Close, tr("إغلاق", "Fermer", "Close", "Mdel"), tint = preset.onSurface)
                        }
                    }

                    // Context Badge
                    if (hasNoteContext) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(preset.primary.copy(alpha = if (isDark) 0.16f else 0.10f))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.NoteAdd, null, tint = preset.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (contextTitle.isNotBlank()) {
                                    tr(
                                        "السياق: $contextTitle (${noteContextText.length} حرف)",
                                        "Contexte : $contextTitle",
                                        "Context: $contextTitle (${noteContextText.length} chars)",
                                        "Asatal: $contextTitle"
                                    )
                                } else {
                                    tr(
                                        "نص مرفق (${noteContextText.length} حرف)",
                                        "Texte joint (${noteContextText.length} car.)",
                                        "Attached text (${noteContextText.length} chars)",
                                        "Aḍris yeddan (${noteContextText.length})"
                                    )
                                },
                                fontSize = 11.5.sp,
                                color = preset.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Quick Actions Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasNoteContext) {
                            AiActionChip(
                                label = tr("✨ لخّص", "Résumer", "Summarize", "Gzel"),
                                tint = preset.primary,
                                isDark = isDark,
                                testTag = "ai_chip_summarize"
                            ) {
                                runWithQuota {
                                    controller.submitPrompt(
                                        FluffyAiEngine.buildPresetPrompt(AiPresetAction.SUMMARIZE, noteContextText, isArabic),
                                        isArabic
                                    )
                                }
                            }
                            if (onAddChecklistItems != null) {
                                AiActionChip(
                                    label = tr("☑ استخرج مهام", "Extraire tâches", "Extract Tasks", "Kkes timahalin"),
                                    tint = Color(0xFF10B981),
                                    isDark = isDark,
                                    testTag = "ai_chip_checklist"
                                ) {
                                    runWithQuota {
                                        controller.runStructuredChecklist(noteContextText, isArabic) { items ->
                                            onAddChecklistItems(items)
                                        }
                                    }
                                }
                            } else {
                                AiActionChip(
                                    label = tr("☑ استخرج مهام", "Tâches", "Action Items", "Timahalin"),
                                    tint = Color(0xFF10B981),
                                    isDark = isDark,
                                    testTag = "ai_chip_action_items"
                                ) {
                                    runWithQuota {
                                        controller.submitPrompt(
                                            FluffyAiEngine.buildPresetPrompt(AiPresetAction.ACTION_ITEMS, noteContextText, isArabic),
                                            isArabic
                                        )
                                    }
                                }
                            }
                            AiActionChip(
                                label = tr("✍ حسّن الصياغة", "Améliorer", "Improve", "Seɣti"),
                                tint = Color(0xFF8B5CF6),
                                isDark = isDark,
                                testTag = "ai_chip_improve"
                            ) {
                                runWithQuota {
                                    controller.submitPrompt(
                                        FluffyAiEngine.buildPresetPrompt(AiPresetAction.IMPROVE_WRITING, noteContextText, isArabic),
                                        isArabic
                                    )
                                }
                            }
                            AiActionChip(
                                label = tr("🌐 ترجم", "Traduire", "Translate", "Suɣel"),
                                tint = Color(0xFF0EA5E9),
                                isDark = isDark,
                                testTag = "ai_chip_translate"
                            ) {
                                runWithQuota {
                                    controller.submitPrompt(
                                        FluffyAiEngine.buildPresetPrompt(AiPresetAction.TRANSLATE, noteContextText, isArabic),
                                        isArabic
                                    )
                                }
                            }
                            AiActionChip(
                                label = tr("💡 شرح مبسّط", "Simplifier", "Explain Simply", "Ssefhem"),
                                tint = Color(0xFFF59E0B),
                                isDark = isDark,
                                testTag = "ai_chip_explain"
                            ) {
                                runWithQuota {
                                    controller.submitPrompt(
                                        FluffyAiEngine.buildPresetPrompt(AiPresetAction.EXPLAIN_SIMPLY, noteContextText, isArabic),
                                        isArabic
                                    )
                                }
                            }
                        } else {
                            AiActionChip(
                                label = tr("📝 خطة يومية", "Plan du jour", "Daily Plan", "Aɣawas"),
                                tint = preset.primary,
                                isDark = isDark,
                                testTag = "ai_chip_daily_plan"
                            ) {
                                runWithQuota {
                                    controller.submitPrompt(
                                        if (isArabic) "اقترح عليّ قالب خطة يومية عملية ومنظمة لرفع الإنتاجية."
                                        else "Create a crisp, practical daily productivity plan template.",
                                        isArabic
                                    )
                                }
                            }
                            AiActionChip(
                                label = tr("🧠 أفكار جديدة", "Idées", "Brainstorm", "Tiktiwin"),
                                tint = Color(0xFF8B5CF6),
                                isDark = isDark,
                                testTag = "ai_chip_brainstorm"
                            ) {
                                runWithQuota {
                                    controller.submitPrompt(
                                        if (isArabic) "اعطني 5 تقنيات ذكية لتنظيم الملاحظات والدراسة الفعّالة."
                                        else "Share 5 smart techniques for organizing study and project notes.",
                                        isArabic
                                    )
                                }
                            }
                            AiActionChip(
                                label = tr("✉ صياغة رسالة", "Rédiger e-mail", "Draft Email", "Aru izen"),
                                tint = Color(0xFF10B981),
                                isDark = isDark,
                                testTag = "ai_chip_draft_email"
                            ) {
                                runWithQuota {
                                    controller.submitPrompt(
                                        if (isArabic) "ساعدني في كتابة رسالة بريدية احترافية ومختصرة."
                                        else "Help me draft a concise, professional email template.",
                                        isArabic
                                    )
                                }
                            }
                        }
                    }

                    // Prompt Input + Send/Stop
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customPrompt,
                            onValueChange = { customPrompt = it },
                            maxLines = 3,
                            placeholder = {
                                Text(
                                    text = if (hasNoteContext) {
                                        tr("اسأل المساعد عن هذه الملاحظة...", "Question sur cette note...", "Ask AI about this note...", "Seqsi ɣef tezmilt-a...")
                                    } else {
                                        tr("اكتب طلبك أو سؤالك للمساعد...", "Posez votre question...", "Ask the free AI anything...", "Aru asteqsi-inek...")
                                    },
                                    fontSize = 13.sp
                                )
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { sendCustomPrompt() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = preset.primary,
                                unfocusedBorderColor = preset.onSurfaceVariant.copy(alpha = 0.42f),
                                focusedTextColor = preset.onSurface,
                                unfocusedTextColor = preset.onSurface
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_prompt_input")
                        )

                        val isRunning = aiState is AiStreamState.Loading || aiState is AiStreamState.Streaming
                        Button(
                            onClick = {
                                if (isRunning) controller.cancel() else sendCustomPrompt()
                            },
                            enabled = isRunning || customPrompt.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRunning) Color(0xFFEF4444) else preset.primary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                                .testTag("ai_send_stop_btn")
                        ) {
                            Icon(
                                imageVector = if (isRunning) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                                contentDescription = if (isRunning) "Stop" else "Send",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Streaming / Result / Error Surface
                    when (val current = aiState) {
                        AiStreamState.Idle -> Unit
                        AiStreamState.Loading -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(preset.surfaceVariant.copy(alpha = if (isDark) 0.42f else 0.58f))
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.4.dp,
                                    color = preset.primary
                                )
                                Text(
                                    text = tr("جارٍ التفكير وصياغة الرد...", "Génération en cours...", "Thinking and drafting response...", "La yettxemmim..."),
                                    fontSize = 13.sp,
                                    color = preset.onSurfaceVariant
                                )
                            }
                        }
                        is AiStreamState.Streaming,
                        is AiStreamState.Success -> {
                            val responseText = when (current) {
                                is AiStreamState.Streaming -> current.text
                                is AiStreamState.Success -> current.text
                                else -> ""
                            }
                            val isComplete = current is AiStreamState.Success
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(preset.surfaceVariant.copy(alpha = if (isDark) 0.45f else 0.62f))
                                    .border(1.dp, preset.primary.copy(alpha = 0.30f), RoundedCornerShape(18.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 60.dp, max = 250.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    SelectionContainer {
                                        Text(
                                            text = responseText,
                                            fontSize = 13.5.sp,
                                            lineHeight = 20.sp,
                                            color = preset.onSurface,
                                            modifier = Modifier.testTag("ai_response_text")
                                        )
                                    }
                                }

                                if (isComplete) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("Fluffy AI", responseText))
                                                Toast.makeText(
                                                    context,
                                                    if (isArabic) "تم نسخ الرد ✓" else "Copied ✓",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                                        ) {
                                            Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text(tr("نسخ", "Copier", "Copy", "Nɣel"), fontSize = 12.sp)
                                        }

                                        if (onInsertToNote != null) {
                                            Button(
                                                onClick = {
                                                    onInsertToNote(responseText)
                                                    onDismiss()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = preset.primary),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 40.dp)
                                                    .testTag("ai_insert_to_note_btn")
                                            ) {
                                                Icon(Icons.Default.AddCircleOutline, null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text(tr("إدراج بالملاحظة", "Insérer", "Insert", "Sekcem"), fontSize = 12.sp)
                                            }
                                        }

                                        if (onReplaceNote != null) {
                                            OutlinedButton(
                                                onClick = {
                                                    onReplaceNote(responseText)
                                                    onDismiss()
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                                            ) {
                                                Icon(Icons.Default.SwapHoriz, null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text(tr("استبدال الصفحة", "Remplacer", "Replace Page", "Semselsi"), fontSize = 12.sp)
                                            }
                                        }

                                        if (onSaveAsNewNote != null) {
                                            Button(
                                                onClick = {
                                                    val suggestedTitle = contextTitle.takeIf { it.isNotBlank() }?.let {
                                                        if (isArabic) "AI: $it" else "AI: $it"
                                                    } ?: responseText.lineSequence().firstOrNull()?.take(50).orEmpty()
                                                    onSaveAsNewNote(suggestedTitle, responseText)
                                                    onDismiss()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 40.dp)
                                                    .testTag("ai_save_new_note_btn")
                                            ) {
                                                Icon(Icons.Default.NoteAdd, null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text(tr("حفظ كملاحظة", "Nouvelle note", "Save as Note", "Ḥfeḍ"), fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        is AiStreamState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFFEF4444).copy(alpha = 0.14f))
                                    .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.ErrorOutline, null, tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                                    Text(
                                        text = current.message,
                                        fontSize = 12.5.sp,
                                        color = preset.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (!current.diagnosticDetail.isNullOrBlank()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 110.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(preset.surface.copy(alpha = if (isDark) 0.55f else 0.72f))
                                            .verticalScroll(rememberScrollState())
                                            .padding(8.dp)
                                    ) {
                                        SelectionContainer {
                                            Text(
                                                text = current.diagnosticDetail,
                                                fontSize = 10.5.sp,
                                                lineHeight = 14.sp,
                                                color = preset.onSurfaceVariant,
                                                modifier = Modifier.testTag("ai_error_diagnostic_text")
                                            )
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { controller.retry(isArabic) },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(tr("إعادة المحاولة", "Réessayer", "Retry", "Ɛreḍ daɣen"), fontSize = 12.sp)
                                    }
                                    if (!current.diagnosticDetail.isNullOrBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("App Check Diagnostics", current.diagnosticDetail))
                                                Toast.makeText(
                                                    context,
                                                    if (isArabic) "تم نسخ تفاصيل التشخيص ✓" else "Diagnostics copied ✓",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("ai_copy_diagnostic_btn")
                                        ) {
                                            Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text(tr("نسخ التشخيص", "Copier", "Copy info", "Nɣel"), fontSize = 12.sp)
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
}

@Composable
private fun AiActionChip(
    label: String,
    tint: Color,
    isDark: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = if (isDark) 0.22f else 0.14f))
            .border(1.dp, tint.copy(alpha = 0.50f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = tint
        )
    }
}
