package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.GlassTint
import com.example.data.model.NoteTemplateOption
import com.example.data.model.NoteTemplatesCatalog
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.tr

@Composable
fun NoteTemplatesDialog(
    isDark: Boolean,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    onSelectTemplate: (NoteTemplateOption) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            isDark = isDark,
            tint = GlassTint.FROST,
            shape = RoundedCornerShape(26.dp),
            borderWidth = 1.2.dp,
            isOverlaySurface = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("note_templates_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = tr("قوالب ملاحظات جاهزة", "Modèles de notes", "Note Templates", "Imedyaten n tezmilin"),
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textColor
                        )
                        Text(
                            text = tr("ابدأ بتنظيم جاهز بضغطة واحدة", "Démarrez en un clic", "Start organized in one tap", "Bdu s yiwen usiti"),
                            fontSize = 11.5.sp,
                            color = metaColor
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = tr("إغلاق", "Fermer", "Close", "Mdel"),
                            tint = metaColor
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(NoteTemplatesCatalog.allTemplates, key = { it.id }) { tpl ->
                        val title = tpl.localizedTitle(lang)
                        val subtitle = tpl.localizedSubtitle(lang)
                        val tasksCount = tpl.localizedChecklist(lang).size
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 58.dp)
                                .adaptiveGlassButtonSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    isDark = isDark,
                                    accentTint = tpl.accent,
                                    fallbackBackground = if (isDark) Color(0x18FFFFFF) else Color(0x10000000),
                                    fallbackBorderColor = tpl.accent.copy(alpha = 0.28f)
                                )
                                .clickable {
                                    onSelectTemplate(tpl)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("template_option_${tpl.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(tpl.accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = tpl.icon,
                                    contentDescription = title,
                                    tint = tpl.accent,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textColor
                                )
                                Text(
                                    text = subtitle,
                                    fontSize = 11.5.sp,
                                    color = metaColor
                                )
                            }
                            if (tasksCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(tpl.accent.copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "✓ $tasksCount",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tpl.accent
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
