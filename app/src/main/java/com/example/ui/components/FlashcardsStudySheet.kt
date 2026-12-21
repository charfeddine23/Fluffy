package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.FluffyAiEngine
import com.example.data.model.ChecklistItem
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.PremiumPolicy
import com.example.data.model.RichTextCodec
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class FlashcardItem(
    val id: String,
    val front: String,
    val back: String
)

object FlashcardDeckParser {

    private val QA_QUESTION_REGEX = Regex("""^(?:q|question|س|سؤال)\s*[:：؟\-]\s*(.+)$""", RegexOption.IGNORE_CASE)
    private val QA_ANSWER_REGEX = Regex("""^(?:a|answer|ج|جواب|إجابة|اجابة)\s*[:：\-]\s*(.+)$""", RegexOption.IGNORE_CASE)
    private val HEADING_REGEX = Regex("""^#{1,3}\s+(.+)$""")

    fun parseFromNote(note: NoteEntity): List<FlashcardItem> {
        val rawPages = NotePagesCodec.decodeDraftPages(note.content, note.pagesJson)
        val combinedBody = rawPages.joinToString("\n\n") { page ->
            val cleanBody = RichTextCodec.stripFormattingForPreview(page.body)
            if (page.title.isNotBlank() && cleanBody.isNotBlank()) "${page.title}\n$cleanBody"
            else cleanBody.ifBlank { page.title }
        }
        val checklist = ChecklistItem.jsonToList(note.checklistJson)
        return parseFromText(note.title, combinedBody, checklist)
    }

    fun parseFromText(
        noteTitle: String,
        bodyText: String,
        checklist: List<ChecklistItem> = emptyList()
    ): List<FlashcardItem> {
        val lines = bodyText.lines()
        val cards = mutableListOf<FlashcardItem>()
        val seenKeys = HashSet<String>()

        fun addCard(front: String, back: String) {
            val f = front.trim()
            val b = back.trim()
            if (f.isNotEmpty() && b.isNotEmpty()) {
                val key = "${f.lowercase()}||${b.lowercase()}"
                if (seenKeys.add(key)) {
                    cards.add(FlashcardItem(id = "fc_${cards.size}", front = f, back = b))
                }
            }
        }

        // 1. Q: ... / A: ... or س: ... / ج: ... pairs (supports multi-line answer until next Q or blank line)
        var pendingQuestion: String? = null
        val pendingAnswer = StringBuilder()
        fun flushQa() {
            val q = pendingQuestion
            if (!q.isNullOrBlank() && pendingAnswer.isNotBlank()) {
                addCard(q, pendingAnswer.toString())
            }
            pendingQuestion = null
            pendingAnswer.clear()
        }

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            val qMatch = QA_QUESTION_REGEX.matchEntire(trimmed)
            if (qMatch != null) {
                flushQa()
                pendingQuestion = qMatch.groupValues[1].trim()
                continue
            }
            val aMatch = QA_ANSWER_REGEX.matchEntire(trimmed)
            if (aMatch != null && pendingQuestion != null) {
                if (pendingAnswer.isNotEmpty()) pendingAnswer.append('\n')
                pendingAnswer.append(aMatch.groupValues[1].trim())
                continue
            }
            if (pendingQuestion != null && pendingAnswer.isNotEmpty()) {
                if (trimmed.isEmpty()) {
                    flushQa()
                } else {
                    pendingAnswer.append('\n').append(trimmed)
                }
            }
        }
        flushQa()

        // 2. term :: definition lines
        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            val sepIdx = trimmed.indexOf("::")
            if (sepIdx > 0 && sepIdx + 2 < trimmed.length) {
                val term = trimmed.substring(0, sepIdx).trim()
                val def = trimmed.substring(sepIdx + 2).trim()
                if (term.isNotEmpty() && def.isNotEmpty()) {
                    addCard(term, def)
                }
            }
        }

        // 3. Markdown ## Heading + body fallback if no Q&A / :: cards were found
        if (cards.isEmpty()) {
            var currentHeading: String? = null
            val currentBody = StringBuilder()
            fun flushHeading() {
                val h = currentHeading
                if (!h.isNullOrBlank() && currentBody.isNotBlank()) {
                    addCard(h, currentBody.toString())
                }
                currentHeading = null
                currentBody.clear()
            }
            for (rawLine in lines) {
                val trimmed = rawLine.trim()
                val hMatch = HEADING_REGEX.matchEntire(trimmed)
                if (hMatch != null) {
                    flushHeading()
                    currentHeading = hMatch.groupValues[1].trim()
                } else if (currentHeading != null && trimmed.isNotEmpty()) {
                    if (currentBody.isNotEmpty()) currentBody.append('\n')
                    currentBody.append(trimmed)
                }
            }
            flushHeading()
        }

        // 4. Checklist fallback (noteTitle -> item list or per-page summary if multi-paragraph)
        if (cards.isEmpty() && checklist.isNotEmpty()) {
            val cleanTasks = checklist.map { it.text.trim() }.filter { it.isNotEmpty() }
            if (cleanTasks.isNotEmpty()) {
                val qTitle = noteTitle.ifBlank { "Checklist Review" }
                addCard(qTitle, cleanTasks.joinToString("\n") { "• $it" })
            }
        }

        return cards
    }

    fun buildSourceTextForAi(note: NoteEntity): String {
        val sb = StringBuilder()
        if (note.title.isNotBlank()) sb.append(note.title).append("\n\n")
        NotePagesCodec.decodeDraftPages(note.content, note.pagesJson).forEach { page ->
            if (page.title.isNotBlank()) sb.append(page.title).append('\n')
            val clean = RichTextCodec.stripFormattingForPreview(page.body).trim()
            if (clean.isNotBlank()) sb.append(clean).append("\n\n")
        }
        val tasks = ChecklistItem.jsonToList(note.checklistJson).filter { it.text.isNotBlank() }
        if (tasks.isNotEmpty()) {
            tasks.forEach { sb.append("- ").append(it.text).append('\n') }
        }
        return sb.toString().trim()
    }
}

@Composable
fun FlashcardsStudySheet(
    visible: Boolean,
    note: NoteEntity?,
    isDark: Boolean,
    isArabic: Boolean,
    isPremium: Boolean = false,
    remainingFreeAiQuota: Int = PremiumPolicy.FREE_DAILY_AI_LIMIT,
    onConsumeAiQuota: () -> Boolean = { true },
    onRequestPremiumUpgrade: () -> Unit = {},
    onDismiss: () -> Unit
) {
    if (!visible || note == null) return

    val preset = LocalAppThemePreset.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()

    val initialCards = remember(note.id, note.content, note.pagesJson, note.checklistJson) {
        FlashcardDeckParser.parseFromNote(note)
    }

    val deck = remember(note.syncId.ifBlank { note.id.toString() }) {
        mutableStateListOf<FlashcardItem>().apply { addAll(initialCards) }
    }
    var currentIndex by remember(note.syncId) { mutableIntStateOf(0) }
    var isFlipped by remember(note.syncId) { mutableStateOf(false) }
    val knownIds = remember(note.syncId) { mutableStateListOf<String>() }
    val reviewAgainIds = remember(note.syncId) { mutableStateListOf<String>() }
    var isGeneratingAi by remember(note.syncId) { mutableStateOf(false) }
    var aiError by remember(note.syncId) { mutableStateOf<String?>(null) }

    val totalCount = deck.size
    val isFinished = totalCount > 0 && currentIndex >= totalCount
    val activeCard = if (totalCount > 0 && currentIndex in 0 until totalCount) deck[currentIndex] else null

    val flipRotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 360),
        label = "flashcard_flip"
    )

    fun restartDeck(cards: List<FlashcardItem>) {
        deck.clear()
        deck.addAll(cards)
        currentIndex = 0
        isFlipped = false
        knownIds.clear()
        reviewAgainIds.clear()
    }

    val emptyNoteErrMsg = tr(
        "الملاحظة فارغة — أضف نصاً أولاً لتوليد بطاقات المراجعة.",
        "Note vide — ajoutez du texte d'abord.",
        "Note is empty — add text first to generate flashcards.",
        "Tazmilt d tilemt."
    )
    val noCardsErrMsg = tr(
        "لم يتم توليد بطاقات. حاول إضافة تفاصيل أكثر في الملاحظة.",
        "Aucune carte générée.",
        "No flashcards were generated. Try adding more detail to the note.",
        "Ur d-tlul ara."
    )
    val aiGenerateErrMsg = tr(
        "تعذر توليد البطاقات عبر AI.",
        "Erreur lors de la génération IA.",
        "Failed to generate AI flashcards.",
        "Tuccḍa di AI."
    )

    fun generateWithFreeAi() {
        val sourceText = FlashcardDeckParser.buildSourceTextForAi(note)
        if (sourceText.isBlank()) {
            aiError = emptyNoteErrMsg
            return
        }
        if (!isPremium && (remainingFreeAiQuota <= 0 || !onConsumeAiQuota())) {
            onRequestPremiumUpgrade()
            return
        }
        aiError = null
        isGeneratingAi = true
        scope.launch {
            try {
                val pairs = FluffyAiEngine.generateFlashcards(sourceText, isArabic)
                if (pairs.isEmpty()) {
                    aiError = noCardsErrMsg
                } else {
                    val generated = pairs.mapIndexed { idx, (f, b) ->
                        FlashcardItem(id = "ai_${System.currentTimeMillis()}_$idx", front = f, back = b)
                    }
                    restartDeck(generated)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val customMsg = if (e.message.orEmpty().contains("app check", ignoreCase = true)) {
                    com.example.ai.buildAppCheckFailureDiagnostics(
                        com.example.utils.CrashReporter.appContextOrNull(),
                        e.localizedMessage ?: e.message
                    )
                } else {
                    null
                }
                com.example.utils.CrashReporter.reportNonFatal(
                    throwable = e,
                    screenTag = "ai_flashcards",
                    customMessage = customMsg
                )
                aiError = e.localizedMessage ?: aiGenerateErrMsg
            } finally {
                isGeneratingAi = false
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.FROST,
                shape = RoundedCornerShape(26.dp),
                borderWidth = 1.5.dp,
                isOverlaySurface = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("flashcards_study_dialog")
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
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.School, null, tint = preset.primary, modifier = Modifier.size(22.dp))
                            Column {
                                Text(
                                    text = tr("بطاقات المراجعة", "Cartes mémoire", "Flashcards Study", "Tikarḍiwin n ulmad"),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = preset.onSurface
                                )
                                if (note.title.isNotBlank()) {
                                    Text(
                                        text = note.title,
                                        fontSize = 11.5.sp,
                                        color = preset.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (totalCount > 1) {
                            IconButton(
                                onClick = {
                                    restartDeck(deck.toList().shuffled())
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Shuffle, tr("خلط", "Mélanger", "Shuffle", "Sserwi"), tint = preset.primary)
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("flashcards_close_btn")
                        ) {
                            Icon(Icons.Default.Close, tr("إغلاق", "Fermer", "Close", "Mdel"), tint = preset.onSurface)
                        }
                    }

                    // Progress Bar + Counter
                    if (totalCount > 0) {
                        val shownIdx = currentIndex.coerceAtMost(totalCount)
                        val progress = shownIdx.toFloat() / totalCount.toFloat()
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${shownIdx.coerceAtLeast(if (isFinished) totalCount else 1)} / $totalCount",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = preset.primary
                                )
                                Text(
                                    text = tr(
                                        "متقنة: ${knownIds.size}  •  مراجعة: ${reviewAgainIds.size}",
                                        "Acquises : ${knownIds.size}  •  À revoir : ${reviewAgainIds.size}",
                                        "Known: ${knownIds.size}  •  Again: ${reviewAgainIds.size}",
                                        "Tessneḍ: ${knownIds.size}  •  Ɛiwed: ${reviewAgainIds.size}"
                                    ),
                                    fontSize = 11.5.sp,
                                    color = preset.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { if (isFinished) 1f else ((currentIndex + 1).toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) },
                                color = preset.primary,
                                trackColor = preset.onSurfaceVariant.copy(alpha = 0.25f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }

                    // Main Deck Body
                    if (isGeneratingAi) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(preset.surfaceVariant.copy(alpha = if (isDark) 0.45f else 0.58f)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(color = preset.primary)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = tr("جارٍ توليد بطاقات ذكية من ملاحظتك...", "Génération IA des cartes...", "Generating smart flashcards...", "La d-xeddmen tikarḍiwin..."),
                                fontSize = 13.sp,
                                color = preset.onSurfaceVariant
                            )
                        }
                    } else if (totalCount == 0) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(preset.surfaceVariant.copy(alpha = if (isDark) 0.42f else 0.58f))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = tr(
                                    "لم يتم العثور على بطاقات منسّقة تلقائياً.\nاستخدم صيغ مثل (س: ... / ج: ...) أو (مصطلح :: تعريف) أو ## عناوين، أو ولّد بطاقات مباشرة بالـ AI المجاني.",
                                    "Aucune carte détectée automatiquement. Utilisez Q:/A:, terme :: définition, ## titres, ou générez avec l'IA gratuite.",
                                    "No pre-formatted cards detected. Write Q:/A:, term :: definition, or ## headings — or generate cards with Free AI.",
                                    "Ulac tikarḍiwin. Seqdec Q:/A: neɣ AI baṭel."
                                ),
                                fontSize = 12.5.sp,
                                color = preset.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else if (isFinished) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(0xFF10B981).copy(alpha = if (isDark) 0.18f else 0.12f))
                                .border(1.2.dp, Color(0xFF10B981).copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = tr("أحسنت! أنهيت الجولة 🎉", "Bravo ! Session terminée 🎉", "Well done! Deck complete 🎉", "Ayuz! Tkemmleḍ 🎉"),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = preset.onSurface
                            )
                            Text(
                                text = tr(
                                    "متقنة: ${knownIds.size}  •  تحتاج مراجعة: ${reviewAgainIds.size}",
                                    "Acquises : ${knownIds.size}  •  À revoir : ${reviewAgainIds.size}",
                                    "Mastered: ${knownIds.size}  •  Needs review: ${reviewAgainIds.size}",
                                    "Tessneḍ: ${knownIds.size}  •  Ad tɛiwdeḍ: ${reviewAgainIds.size}"
                                ),
                                fontSize = 13.sp,
                                color = preset.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { restartDeck(deck.toList()) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Replay, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(tr("إعادة الكل", "Tout revoir", "Restart All", "Ɛiwed"))
                                }
                                if (reviewAgainIds.isNotEmpty()) {
                                    val missedCards = deck.filter { it.id in reviewAgainIds }
                                    Button(
                                        onClick = { restartDeck(missedCards) },
                                        colors = ButtonDefaults.buttonColors(containerColor = preset.primary),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(tr("مراجعة الصعبة", "À revoir", "Study Missed", "Imucaɛen"))
                                    }
                                }
                            }
                        }
                    } else if (activeCard != null) {
                        val showingBack = flipRotation > 90f
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 210.dp, max = 280.dp)
                                .graphicsLayer {
                                    rotationY = flipRotation
                                    cameraDistance = 12f * density
                                }
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    if (showingBack) preset.primary.copy(alpha = if (isDark) 0.24f else 0.14f)
                                    else preset.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.72f)
                                )
                                .border(
                                    width = 1.4.dp,
                                    color = if (showingBack) preset.primary else preset.onSurfaceVariant.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(24.dp)
                                )
                                .clickable { isFlipped = !isFlipped }
                                .padding(20.dp)
                                .testTag("flashcard_surface"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        rotationY = if (showingBack) 180f else 0f
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Flip, null, tint = preset.primary, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = if (showingBack) {
                                            tr("الإجابة — اضغط للقلب", "Réponse — toucher", "Answer — tap to flip", "Tiririt")
                                        } else {
                                            tr("السؤال / المصطلح — اضغط للقلب", "Question — toucher", "Question / Term — tap to flip", "Asteqsi")
                                        },
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = preset.primary
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 190.dp)
                                        .verticalScroll(rememberScrollState()),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (showingBack) activeCard.back else activeCard.front,
                                        fontSize = if (showingBack) 15.sp else 17.sp,
                                        fontWeight = if (showingBack) FontWeight.Medium else FontWeight.Bold,
                                        lineHeight = 23.sp,
                                        color = preset.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        // Answer Evaluation Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (activeCard.id !in reviewAgainIds) reviewAgainIds.add(activeCard.id)
                                    knownIds.remove(activeCard.id)
                                    isFlipped = false
                                    currentIndex += 1
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("flashcard_again_btn")
                            ) {
                                Icon(Icons.Default.Refresh, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr("أعد المراجعة", "À revoir", "Review Again", "Ɛiwed"))
                            }

                            Button(
                                onClick = {
                                    if (activeCard.id !in knownIds) knownIds.add(activeCard.id)
                                    reviewAgainIds.remove(activeCard.id)
                                    isFlipped = false
                                    currentIndex += 1
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("flashcard_know_btn")
                            ) {
                                Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr("أعرفها ✓", "Acquise ✓", "Know ✓", "Ssneɣ ✓"), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (!aiError.isNullOrBlank()) {
                        Text(
                            text = aiError.orEmpty(),
                            fontSize = 12.sp,
                            color = Color(0xFFEF4444)
                        )
                    }

                    // AI Card Generator Footer Button (Free daily quota or Unlimited Premium)
                    val quotaExhausted = !isPremium && remainingFreeAiQuota <= 0
                    val aiAccent = if (quotaExhausted) Color(0xFFF59E0B) else preset.primary
                    OutlinedButton(
                        onClick = {
                            if (quotaExhausted) onRequestPremiumUpgrade() else generateWithFreeAi()
                        },
                        enabled = !isGeneratingAi,
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            width = 1.2.dp,
                            color = aiAccent.copy(alpha = 0.65f)
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 46.dp)
                            .testTag("flashcard_generate_ai_btn")
                    ) {
                        Icon(
                            imageVector = if (quotaExhausted) Icons.Default.WorkspacePremium else Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = aiAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                isPremium -> tr(
                                    "توليد بطاقات بالـ AI (غير محدود 👑)",
                                    "Générer avec IA (Illimité 👑)",
                                    "Generate Flashcards with AI (Unlimited 👑)",
                                    "Xdem s AI (War tilisa 👑)"
                                )
                                quotaExhausted -> tr(
                                    "انتهت الحصة المجانية (8/8) — ترقية 👑",
                                    "Quota atteint (8/8) — Passer à Premium 👑",
                                    "Daily Free AI Limit Reached — Upgrade 👑",
                                    "Tfuk tazmert n wass — Rnu Premium 👑"
                                )
                                else -> tr(
                                    "توليد بطاقات بالـ AI (متبقي $remainingFreeAiQuota/${PremiumPolicy.FREE_DAILY_AI_LIMIT})",
                                    "Générer avec IA ($remainingFreeAiQuota/${PremiumPolicy.FREE_DAILY_AI_LIMIT} restants)",
                                    "Generate with AI ($remainingFreeAiQuota/${PremiumPolicy.FREE_DAILY_AI_LIMIT} left)",
                                    "Xdem s AI ($remainingFreeAiQuota/${PremiumPolicy.FREE_DAILY_AI_LIMIT})"
                                )
                            },
                            fontWeight = FontWeight.SemiBold,
                            color = aiAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
