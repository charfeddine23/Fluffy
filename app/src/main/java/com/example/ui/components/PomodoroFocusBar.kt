package com.example.ui.components

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GlassTint
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr
import kotlinx.coroutines.delay

enum class PomodoroPreset(val minutes: Int) {
    FOCUS_25(25),
    SHORT_BREAK_5(5),
    DEEP_45(45)
}

@Composable
fun PomodoroFocusBar(
    isDark: Boolean,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var preset by rememberSaveable { mutableStateOf(PomodoroPreset.FOCUS_25) }
    var remainingSec by rememberSaveable { mutableIntStateOf(PomodoroPreset.FOCUS_25.minutes * 60) }
    var isRunning by rememberSaveable { mutableStateOf(false) }
    var completedCount by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(isRunning, preset) {
        if (!isRunning) return@LaunchedEffect
        while (isRunning && remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
        }
        if (isRunning && remainingSec <= 0) {
            isRunning = false
            completedCount += 1
            runCatching {
                val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
                tone.startTone(ToneGenerator.TONE_PROP_ACK, 300)
            }
            remainingSec = preset.minutes * 60
        }
    }

    val totalSec = (preset.minutes * 60).coerceAtLeast(1)
    val progress = 1f - (remainingSec.toFloat() / totalSec.toFloat())
    val mins = remainingSec / 60
    val secs = remainingSec % 60
    val formattedTime = String.format(java.util.Locale.US, "%02d:%02d", mins, secs)

    LiquidGlassCard(
        isDark = isDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(18.dp),
        borderWidth = 1.dp,
        isOverlaySurface = true,
        modifier = modifier
            .fillMaxWidth()
            .testTag("pomodoro_focus_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = formattedTime,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textColor,
                            modifier = Modifier.testTag("pomodoro_time_text")
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = tr(
                                    "$completedCount جلسة مكتملة",
                                    "$completedCount sessions",
                                    "$completedCount completed",
                                    "$completedCount n tɣimit"
                                ),
                                fontSize = 10.5.sp,
                                color = metaColor
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val labEnabled = LocalAppearanceConfig.current.liquidGlassLab.enabled
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .adaptiveGlassButtonSurface(
                                shape = CircleShape,
                                isDark = isDark,
                                accentTint = accentColor,
                                fallbackBackground = accentColor
                            )
                            .clickable { isRunning = !isRunning }
                            .testTag("pomodoro_play_pause_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isRunning) "Pause" else "Start",
                            tint = if (labEnabled && !isDark) textColor else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .adaptiveGlassButtonSurface(
                                shape = CircleShape,
                                isDark = isDark,
                                fallbackBackground = if (isDark) Color(0x22FFFFFF) else Color(0x12000000),
                                isOutlined = true
                            )
                            .clickable {
                                isRunning = false
                                remainingSec = preset.minutes * 60
                            }
                            .testTag("pomodoro_reset_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset",
                            tint = textColor,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .adaptiveGlassButtonSurface(
                                shape = CircleShape,
                                isDark = isDark,
                                fallbackBackground = Color.Transparent,
                                isOutlined = true
                            )
                            .clickable {
                                isRunning = false
                                onClose()
                            }
                            .testTag("pomodoro_close_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close timer",
                            tint = metaColor,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape),
                color = accentColor,
                trackColor = if (isDark) Color(0x24FFFFFF) else Color(0x18000000)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PomodoroPreset.entries.forEach { option ->
                    val selected = preset == option
                    val label = when (option) {
                        PomodoroPreset.FOCUS_25 -> tr("تركيز 25د", "Focus 25m", "Focus 25m", "Fokus 25m")
                        PomodoroPreset.SHORT_BREAK_5 -> tr("استراحة 5د", "Pause 5m", "Break 5m", "Asteɛfu 5m")
                        PomodoroPreset.DEEP_45 -> tr("عميق 45د", "Long 45m", "Deep 45m", "Lqaq 45m")
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 32.dp)
                            .adaptiveGlassButtonSurface(
                                shape = RoundedCornerShape(10.dp),
                                isDark = isDark,
                                accentTint = if (selected) accentColor else null,
                                fallbackBackground = if (selected) accentColor.copy(alpha = 0.20f) else Color.Transparent,
                                fallbackBorderColor = if (selected) accentColor else (if (isDark) Color(0x28FFFFFF) else Color(0x1E000000)),
                                isOutlined = !selected
                            )
                            .clickable {
                                isRunning = false
                                preset = option
                                remainingSec = option.minutes * 60
                            }
                            .padding(vertical = 5.dp)
                            .testTag("pomodoro_preset_${option.minutes}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) accentColor else metaColor
                        )
                    }
                }
            }
        }
    }
}
