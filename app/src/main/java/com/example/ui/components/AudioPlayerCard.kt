package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioPlaybackController
import com.example.data.model.GlassTint
import com.example.data.storage.AudioBookmark
import com.example.data.storage.AudioCloudPolicy
import com.example.data.storage.LocalDeviceStorageManager
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.theme.LocalAppearanceConfig
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun AudioPlayerCard(
    trackId: String,
    title: String,
    filePathOrUri: String,
    durationSec: Int,
    byteSize: Long,
    playbackController: AudioPlaybackController,
    isDark: Boolean,
    isArabic: Boolean,
    modifier: Modifier = Modifier,
    canDelete: Boolean = false,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val storageKey = remember(trackId, filePathOrUri) {
        filePathOrUri.ifBlank { trackId }
    }
    var bookmarks by remember(storageKey) {
        mutableStateOf(LocalDeviceStorageManager.loadAudioBookmarks(context, storageKey))
    }

    val isThisTrackActive = playbackController.activeTrackId == trackId
    val isPreparing = isThisTrackActive && playbackController.isPreparing
    val isPlaying = isThisTrackActive && playbackController.isPlaying
    val isOverCloudLimit = AudioCloudPolicy.isAudioOverCloudLimit(byteSize)
    val accentColor = if (isOverCloudLimit) Color(0xFFF59E0B) else Color(0xFFEC4899)
    val textColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val metaColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    val totalMs = if (isThisTrackActive && playbackController.totalDurationMs > 0L) {
        playbackController.totalDurationMs
    } else {
        (durationSec.coerceAtLeast(1)) * 1000L
    }
    val currentMs = if (isThisTrackActive) playbackController.currentPositionMs else 0L
    val progress = (currentMs.toFloat() / totalMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

    // Deterministic natural waveform envelope seeded from audio track identity
    val waveformBars = remember(storageKey, durationSec) {
        val seed = (storageKey.hashCode() xor (durationSec * 31)).toLong()
        List(36) { idx ->
            val phase = idx * 0.42f + ((seed and 0xFF).toFloat() * 0.05f)
            val harmonic = abs(sin(phase)) * 0.52f + abs(sin(phase * 1.9f + 1.1f)) * 0.34f
            (0.20f + harmonic).coerceIn(0.20f, 1.0f)
        }
    }

    fun seekToFraction(fraction: Float) {
        val targetMs = (fraction.coerceIn(0f, 1f) * totalMs).toLong()
        if (!isThisTrackActive && filePathOrUri.isNotBlank()) {
            playbackController.playOrToggle(
                trackId = trackId,
                sourcePathOrUri = filePathOrUri,
                fallbackDurationSec = durationSec
            )
        }
        playbackController.seekTo(targetMs)
    }

    LiquidGlassCard(
        isDark = isDark,
        tint = if (isOverCloudLimit) GlassTint.AMBER else GlassTint.ROSE,
        shape = RoundedCornerShape(18.dp),
        borderWidth = 1.2.dp,
        testTag = "audio_player_card_$trackId",
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    // Play / Pause Circular Control
                    val labEnabled = LocalAppearanceConfig.current.liquidGlassLab.enabled
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("audio_play_button_$trackId")
                            .adaptiveGlassButtonSurface(
                                shape = CircleShape,
                                isDark = isDark,
                                accentTint = accentColor,
                                fallbackBackground = accentColor
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true)
                            ) {
                                playbackController.playOrToggle(
                                    trackId = trackId,
                                    sourcePathOrUri = filePathOrUri,
                                    fallbackDurationSec = durationSec
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val iconTint = if (labEnabled && !isDark) textColor else Color.White
                        if (isPreparing) {
                            CircularProgressIndicator(
                                color = iconTint,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) {
                                    if (isArabic) "إيقاف مؤقت" else "Pause"
                                } else {
                                    if (isArabic) "تشغيل" else "Play"
                                },
                                tint = iconTint,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = title.ifBlank {
                                    if (isArabic) "تسجيل صوتي" else "Voice Recording"
                                },
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(3.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (byteSize > 0L) {
                                Text(
                                    text = AudioCloudPolicy.formatByteSize(byteSize, isArabic),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = metaColor
                                )
                            }

                            // Cloud rule status badge
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isOverCloudLimit) Color(0xFFF59E0B).copy(alpha = 0.16f)
                                        else Color(0xFF10B981).copy(alpha = 0.15f)
                                    )
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isOverCloudLimit) Icons.Default.CloudOff else Icons.Default.CloudDone,
                                    contentDescription = null,
                                    tint = if (isOverCloudLimit) Color(0xFFF59E0B) else Color(0xFF10B981),
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = if (isOverCloudLimit) {
                                        if (isArabic) "محلي فقط (> 900 م.ب)" else "Local Only (> 900 MB)"
                                    } else {
                                        if (isArabic) "متاح سحابياً" else "Cloud Eligible"
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isOverCloudLimit) Color(0xFFF59E0B) else Color(0xFF10B981)
                                )
                            }
                        }
                    }
                }

                // Speed Pill + Bookmark Trigger + Optional Delete Button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 34.dp, minHeight = 32.dp)
                            .adaptiveGlassButtonSurface(
                                shape = CircleShape,
                                isDark = isDark,
                                accentTint = accentColor,
                                fallbackBackground = accentColor.copy(alpha = 0.14f)
                            )
                            .clickable {
                                val nextBm = AudioBookmark(
                                    id = UUID.randomUUID().toString(),
                                    positionMs = currentMs,
                                    label = formatMillis(currentMs)
                                )
                                val updated = (bookmarks + nextBm).sortedBy { it.positionMs }
                                bookmarks = updated
                                LocalDeviceStorageManager.saveAudioBookmarks(context, storageKey, updated)
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("audio_add_bookmark_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BookmarkAdd,
                            contentDescription = if (isArabic) "حفظ علامة زمنية" else "Add Timestamp Bookmark",
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .adaptiveGlassButtonSurface(
                                shape = CircleShape,
                                isDark = isDark,
                                accentTint = accentColor,
                                fallbackBackground = accentColor.copy(alpha = 0.14f)
                            )
                            .clickable { playbackController.cyclePlaybackSpeed() }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val speedLabel = when (playbackController.playbackSpeed) {
                            1.5f -> "1.5x"
                            2.0f -> "2x"
                            else -> "1x"
                        }
                        Text(
                            text = speedLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }

                    if (canDelete && onDelete != null) {
                        IconButton(
                            onClick = {
                                if (isThisTrackActive) playbackController.stop()
                                onDelete()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (isArabic) "حذف التسجيل" else "Remove Recording",
                                tint = metaColor,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Interactive Scrubbable Waveform Canvas + Timestamp Bookmark Markers
            val inactiveColor = metaColor.copy(alpha = 0.28f)
            val bookmarkMarkerColor = Color(0xFFFBBF24)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .pointerInput(storageKey, totalMs, isThisTrackActive) {
                        detectTapGestures { offset ->
                            if (size.width > 0) {
                                seekToFraction(offset.x / size.width.toFloat())
                            }
                        }
                    }
                    .pointerInput(storageKey, totalMs, isThisTrackActive) {
                        detectHorizontalDragGestures { change, _ ->
                            if (size.width > 0) {
                                change.consume()
                                seekToFraction(change.position.x / size.width.toFloat())
                            }
                        }
                    }
                    .testTag("audio_waveform_canvas")
            ) {
                val count = waveformBars.size
                val slotW = size.width / count.toFloat()
                val barW = (slotW * 0.56f).coerceAtLeast(3.dp.toPx())
                val maxBarH = size.height * 0.78f
                val centerY = size.height * 0.46f

                waveformBars.forEachIndexed { idx, amp ->
                    val frac = idx.toFloat() / count.toFloat()
                    val isPlayed = frac <= progress
                    val barH = (maxBarH * amp).coerceAtLeast(4.dp.toPx())
                    val leftX = idx * slotW + (slotW - barW) / 2f
                    val topY = centerY - barH / 2f
                    drawRoundRect(
                        color = if (isPlayed) accentColor else inactiveColor,
                        topLeft = Offset(leftX, topY),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }

                // Draw bookmark dots along bottom edge
                bookmarks.forEach { bm ->
                    val bmFrac = (bm.positionMs.toFloat() / totalMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                    val cx = bmFrac * size.width
                    drawCircle(
                        color = bookmarkMarkerColor,
                        radius = 3.dp.toPx(),
                        center = Offset(cx.coerceIn(4.dp.toPx(), size.width - 4.dp.toPx()), size.height - 3.dp.toPx())
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatMillis(currentMs),
                    fontSize = 11.sp,
                    color = metaColor
                )
                Text(
                    text = formatMillis(totalMs),
                    fontSize = 11.sp,
                    color = metaColor
                )
            }

            // Timestamp Bookmark Chips Row
            if (bookmarks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    bookmarks.forEach { bm ->
                        Row(
                            modifier = Modifier
                                .adaptiveGlassButtonSurface(
                                    shape = CircleShape,
                                    isDark = isDark,
                                    accentTint = bookmarkMarkerColor,
                                    fallbackBackground = bookmarkMarkerColor.copy(alpha = if (isDark) 0.18f else 0.14f),
                                    fallbackBorderColor = bookmarkMarkerColor.copy(alpha = 0.45f),
                                    fallbackBorderWidth = 0.8.dp
                                )
                                .clickable {
                                    seekToFraction(bm.positionMs.toFloat() / totalMs.coerceAtLeast(1L).toFloat())
                                }
                                .padding(start = 9.dp, end = 5.dp, top = 4.dp, bottom = 4.dp)
                                .testTag("audio_bookmark_chip_${bm.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = bm.label.ifBlank { formatMillis(bm.positionMs) },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color(0xFFFDE68A) else Color(0xFF92400E)
                            )
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (isArabic) "حذف العلامة" else "Remove bookmark",
                                tint = metaColor,
                                modifier = Modifier
                                    .size(13.dp)
                                    .clickable {
                                        val updated = bookmarks.filterNot { it.id == bm.id }
                                        bookmarks = updated
                                        LocalDeviceStorageManager.saveAudioBookmarks(context, storageKey, updated)
                                    }
                                    .testTag("audio_bookmark_delete_${bm.id}")
                            )
                        }
                    }
                }
            }

            val errMsg = playbackController.lastError
            if (isThisTrackActive && errMsg != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when {
                        errMsg == "MISSING_FILE" -> if (isArabic) {
                            "ملف الصوت غير متوفر محلياً على هذا الجهاز"
                        } else {
                            "Audio file is not available locally on this device"
                        }
                        else -> if (isArabic) {
                            "تعذر تشغيل الصوت: $errMsg"
                        } else {
                            "Unable to play audio: $errMsg"
                        }
                    },
                    fontSize = 11.sp,
                    color = Color(0xFFF43F5E)
                )
            }
        }
    }
}

fun formatMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
