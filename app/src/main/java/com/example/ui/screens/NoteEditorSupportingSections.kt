package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChecklistItem
import com.example.data.model.GlassTint
import com.example.data.model.NoteBackgroundCanvas
import com.example.data.model.NoteBackgroundCatalog
import com.example.data.model.NoteBackgroundPreset
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.NoteSurfaceColors
import com.example.utils.AppLockSuppression
import kotlin.math.roundToInt

@Composable
internal fun EditorCanvasBackgroundLayer(
    activeBgPreset: NoteBackgroundPreset?,
    customColorArgb: Long,
    selectedTint: GlassTint,
    isDark: Boolean,
    surfaceColors: NoteSurfaceColors
) {
    if (activeBgPreset != null) {
        NoteBackgroundCanvas(
            preset = activeBgPreset,
            modifier = Modifier.fillMaxSize()
        )
    } else if (customColorArgb != 0L) {
        val baseDocColor = Color(customColorArgb.toInt())
        val deepShade = if (surfaceColors.effectiveDark) {
            Color(0xFF020617).copy(alpha = 0.28f)
        } else {
            Color.White.copy(alpha = 0.16f)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(baseDocColor, baseDocColor)
                    )
                )
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, deepShade)
                    )
                )
        )
    } else if (selectedTint != GlassTint.FROST) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    selectedTint.accentColor.copy(alpha = if (isDark) 0.14f else 0.12f)
                )
        )
    }
}

@Composable
internal fun EditorTagsAndBacklinksStrip(
    detectedTags: List<String>,
    resolvedOutgoing: List<Pair<String, NoteEntity?>>,
    incomingBacklinks: List<NoteEntity>,
    effectiveDark: Boolean,
    accentColor: Color,
    metaColor: Color,
    pillFill: Color,
    onFilterByTag: (String) -> Unit,
    onOpenLinkedNote: (NoteEntity) -> Unit
) {
    if (detectedTags.isEmpty() && resolvedOutgoing.isEmpty() && incomingBacklinks.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 6.dp)
            .horizontalScroll(rememberScrollState())
            .testTag("editor_tags_backlinks_strip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        detectedTags.forEach { tag ->
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 28.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = if (effectiveDark) 0.20f else 0.12f))
                    .border(0.8.dp, accentColor.copy(alpha = 0.42f), CircleShape)
                    .clickable { onFilterByTag(tag) }
                    .padding(horizontal = 9.dp, vertical = 4.dp)
                    .testTag("editor_tag_chip_$tag"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Tag,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = tag,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    maxLines = 1
                )
            }
        }

        resolvedOutgoing.forEach { (linkTitle, targetNote) ->
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 28.dp)
                    .clip(CircleShape)
                    .background(
                        if (targetNote != null) Color(0xFF0EA5E9).copy(alpha = if (effectiveDark) 0.20f else 0.12f)
                        else pillFill.copy(alpha = 0.55f)
                    )
                    .border(
                        width = 0.8.dp,
                        color = if (targetNote != null) Color(0xFF0EA5E9).copy(alpha = 0.45f) else metaColor.copy(alpha = 0.25f),
                        shape = CircleShape
                    )
                    .clickable(enabled = targetNote != null) {
                        targetNote?.let(onOpenLinkedNote)
                    }
                    .padding(horizontal = 9.dp, vertical = 4.dp)
                    .testTag("editor_outgoing_backlink_$linkTitle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Link,
                    contentDescription = null,
                    tint = if (targetNote != null) Color(0xFF38BDF8) else metaColor,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = linkTitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (targetNote != null) Color(0xFF38BDF8) else metaColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        incomingBacklinks.forEach { sourceNote ->
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 28.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFA855F7).copy(alpha = if (effectiveDark) 0.20f else 0.12f))
                    .border(0.8.dp, Color(0xFFA855F7).copy(alpha = 0.42f), CircleShape)
                    .clickable { onOpenLinkedNote(sourceNote) }
                    .padding(horizontal = 9.dp, vertical = 4.dp)
                    .testTag("editor_incoming_backlink_${sourceNote.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "← ${sourceNote.title}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFC084FC),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun EditorBacklinkAutocompleteBar(
    matchingBacklinkNotes: List<NoteEntity>,
    effectiveDark: Boolean,
    textColor: Color,
    onSelectCandidate: (NoteEntity) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (effectiveDark) Color(0xFF0F172A).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.95f))
            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("backlink_autocomplete_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(matchingBacklinkNotes, key = { it.id }) { candidate ->
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 34.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF38BDF8).copy(alpha = if (effectiveDark) 0.18f else 0.12f))
                    .border(0.8.dp, Color(0xFF38BDF8).copy(alpha = 0.4f), CircleShape)
                    .clickable { onSelectCandidate(candidate) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("backlink_suggestion_${candidate.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Link,
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = candidate.title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun EditorPageChecklistSection(
    checklistItems: MutableList<ChecklistItem>,
    isEditMode: Boolean,
    isArabic: Boolean,
    writingFontSizeSp: Float,
    textPayloadBytes: Long,
    selectedTint: GlassTint,
    textColor: Color,
    metaColor: Color,
    onTriggerLimitWarning: (Boolean) -> Unit
) {
    if (checklistItems.isEmpty()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
    ) {
        checklistItems.forEachIndexed { index, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (item.isDone) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = if (isArabic) "تحديد المهمة" else "Toggle checklist item",
                    tint = if (item.isDone) selectedTint.accentColor else metaColor,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(enabled = isEditMode) {
                            checklistItems[index] = item.copy(isDone = !item.isDone)
                        }
                )

                Spacer(modifier = Modifier.width(8.dp))

                if (isEditMode) {
                    BasicTextField(
                        value = item.text,
                        onValueChange = { newText ->
                            val curItemBytes = NotePagesCodec.utf8ByteLength(item.text)
                            val budget = (NotePagesCodec.MAX_NOTE_BYTES - (textPayloadBytes - curItemBytes) - 8L).coerceAtLeast(0L)
                            val (fitted, truncated) = NotePagesCodec.fitWithinByteBudget(newText, budget)
                            checklistItems[index] = item.copy(text = fitted)
                            if (truncated) onTriggerLimitWarning(false)
                        },
                        modifier = Modifier.weight(1f),
                        textStyle = TextStyle(
                            fontSize = (writingFontSizeSp - 1f).coerceIn(11f, 30f).sp,
                            color = if (item.isDone) metaColor else textColor,
                            textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        cursorBrush = SolidColor(selectedTint.accentColor),
                        decorationBox = { inner ->
                            if (item.text.isEmpty()) {
                                Text(
                                    text = if (isArabic) "عنصر مهمة..." else "Checklist item...",
                                    fontSize = (writingFontSizeSp - 1f).coerceIn(11f, 30f).sp,
                                    color = metaColor.copy(alpha = 0.55f)
                                )
                            }
                            inner()
                        }
                    )

                    IconButton(
                        onClick = { checklistItems.removeAt(index) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isArabic) "إزالة العنصر" else "Remove",
                            tint = metaColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    Text(
                        text = item.text,
                        modifier = Modifier.weight(1f),
                        style = TextStyle(
                            fontSize = (writingFontSizeSp - 1f).coerceIn(11f, 30f).sp,
                            color = if (item.isDone) metaColor else textColor,
                            textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                        )
                    )
                }
            }
        }

        if (isEditMode) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        if (textPayloadBytes + 32L <= NotePagesCodec.MAX_NOTE_BYTES) {
                            checklistItems.add(ChecklistItem(text = "", isDone = false))
                        } else {
                            onTriggerLimitWarning(false)
                        }
                    }
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = selectedTint.accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isArabic) "عنصر جديد" else "List item",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = selectedTint.accentColor
                )
            }
        }
    }
}

internal fun shareNoteText(
    context: Context,
    title: String,
    pages: List<String>,
    checklist: List<ChecklistItem>,
    isArabic: Boolean
) {
    val body = NotePagesCodec.buildShareableDraftText(title, pages, checklist, isArabic)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    AppLockSuppression.markExternalSystemFlow()
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Share note via").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }.onFailure {
        AppLockSuppression.clearOnResume()
    }
}

internal fun decodeScaledBitmapFromUri(context: Context, uri: Uri, maxDim: Int = 2048): Bitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val largest = maxOf(w, h)
                if (largest > maxDim && largest > 0) {
                    val ratio = maxDim.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (w * ratio).roundToInt().coerceAtLeast(1),
                        (h * ratio).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }
    }.getOrNull()
}
