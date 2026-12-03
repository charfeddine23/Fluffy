package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.AppLanguage

data class NoteTemplateOption(
    val id: String,
    val icon: ImageVector,
    val accent: Color,
    val category: String,
    val tint: GlassTint,
    val localizedTitle: (AppLanguage) -> String,
    val localizedSubtitle: (AppLanguage) -> String,
    val localizedBody: (AppLanguage) -> String,
    val localizedChecklist: (AppLanguage) -> List<ChecklistItem> = { emptyList() }
)

object NoteTemplatesCatalog {

    val allTemplates: List<NoteTemplateOption> = listOf(
        NoteTemplateOption(
            id = "daily_journal",
            icon = Icons.Rounded.WbSunny,
            accent = Color(0xFFF59E0B),
            category = "شخصي",
            tint = GlassTint.AMBER,
            localizedTitle = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "مذكرة اليوم وأهم الأولويات"
                    AppLanguage.FRENCH -> "Journal du jour & Priorités"
                    AppLanguage.TAMAZIGHT -> "Aɣmis n wass & tizwarin"
                    AppLanguage.ENGLISH -> "Daily Reflection & Priorities"
                }
            },
            localizedSubtitle = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "التركيز اليومي، الامتنان، وقائمة مهام"
                    AppLanguage.FRENCH -> "Focus quotidien, gratitude et tâches"
                    AppLanguage.TAMAZIGHT -> "Asdukkel n wass d timahalin"
                    AppLanguage.ENGLISH -> "Daily focus, gratitude & starter tasks"
                }
            },
            localizedBody = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "# أهداف اليوم #يوميات #أولويات\n\n> ما الشيء الواحد الذي سيجعل هذا اليوم ناجحاً؟\n\n## الامتنان والملاحظات\n- \n\n## تقييم اليوم\n[BAR:70|الإنجاز]\n"
                    AppLanguage.FRENCH -> "# Objectifs du jour #journal #priorités\n\n> Quelle est l'action clé qui rendra cette journée réussie ?\n\n## Gratitude & Réflexions\n- \n\n## Bilan\n[BAR:70|Progrès]\n"
                    AppLanguage.TAMAZIGHT -> "# Iswiyen n wass #aɣmis\n\n> D acu ara yessiwḍen ass-a ɣer rrbeḥ ?\n\n## Tizmilin\n- \n"
                    AppLanguage.ENGLISH -> "# Today's Focus #daily #priorities\n\n> What single win will make today meaningful?\n\n## Gratitude & Reflections\n- \n\n## Daily Progress\n[BAR:70|Momentum]\n"
                }
            },
            localizedChecklist = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> listOf(
                        ChecklistItem(text = "أهم مهمة في الصباح", isDone = false),
                        ChecklistItem(text = "جلسة تركيز 25 دقيقة", isDone = false),
                        ChecklistItem(text = "مراجعة ختام اليوم", isDone = false)
                    )
                    AppLanguage.FRENCH -> listOf(
                        ChecklistItem(text = "Tâche prioritaire du matin", isDone = false),
                        ChecklistItem(text = "Session Focus 25 min", isDone = false),
                        ChecklistItem(text = "Revue de fin de journée", isDone = false)
                    )
                    AppLanguage.TAMAZIGHT -> listOf(
                        ChecklistItem(text = "Tamahalt tamezwarut", isDone = false),
                        ChecklistItem(text = "Asdukkel 25 min", isDone = false)
                    )
                    AppLanguage.ENGLISH -> listOf(
                        ChecklistItem(text = "Top morning priority", isDone = false),
                        ChecklistItem(text = "25-minute deep focus block", isDone = false),
                        ChecklistItem(text = "Evening wrap-up review", isDone = false)
                    )
                }
            }
        ),
        NoteTemplateOption(
            id = "meeting_notes",
            icon = Icons.Rounded.Groups,
            accent = Color(0xFF38BDF8),
            category = "عمل",
            tint = GlassTint.CYAN,
            localizedTitle = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "محضر اجتماع وخطوات العمل"
                    AppLanguage.FRENCH -> "Compte-rendu de réunion"
                    AppLanguage.TAMAZIGHT -> "Aneqqis n temlilit"
                    AppLanguage.ENGLISH -> "Meeting Minutes & Actions"
                }
            },
            localizedSubtitle = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "الحضور، جدول الأعمال، القرارات والمهام"
                    AppLanguage.FRENCH -> "Participants, décisions et actions"
                    AppLanguage.TAMAZIGHT -> "Imttekkiyen, iɣtasen d timahalin"
                    AppLanguage.ENGLISH -> "Attendees, agenda, decisions & tasks"
                }
            },
            localizedBody = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "# محضر الاجتماع #عمل #اجتماع\n\n## المشاركون\n- \n\n## نقاط النقاش\n1. \n2. \n\n## القرارات المتخذة\n💡 \n"
                    AppLanguage.FRENCH -> "# Compte-rendu #travail #réunion\n\n## Participants\n- \n\n## Ordre du jour\n1. \n2. \n\n## Décisions clés\n💡 \n"
                    AppLanguage.TAMAZIGHT -> "# Aneqqis n temlilit #amahil\n\n## Imttekkiyen\n- \n\n## Iɣtasen\n💡 \n"
                    AppLanguage.ENGLISH -> "# Meeting Summary #work #meeting\n\n## Attendees\n- \n\n## Agenda & Discussion\n1. \n2. \n\n## Key Decisions\n💡 \n"
                }
            },
            localizedChecklist = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> listOf(
                        ChecklistItem(text = "إرسال الملخص للفريق", isDone = false),
                        ChecklistItem(text = "متابعة المهام المسندة", isDone = false)
                    )
                    AppLanguage.FRENCH -> listOf(
                        ChecklistItem(text = "Partager le résumé à l'équipe", isDone = false),
                        ChecklistItem(text = "Suivre les actions assignées", isDone = false)
                    )
                    AppLanguage.TAMAZIGHT -> listOf(
                        ChecklistItem(text = "Azen agzul i terbaɛt", isDone = false)
                    )
                    AppLanguage.ENGLISH -> listOf(
                        ChecklistItem(text = "Send recap to team", isDone = false),
                        ChecklistItem(text = "Follow up on assigned action items", isDone = false)
                    )
                }
            }
        ),
        NoteTemplateOption(
            id = "project_brief",
            icon = Icons.Rounded.RocketLaunch,
            accent = Color(0xFFA855F7),
            category = "عمل",
            tint = GlassTint.AMETHYST,
            localizedTitle = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "خطة مشروع ومراحل التنفيذ"
                    AppLanguage.FRENCH -> "Plan de projet & Jalons"
                    AppLanguage.TAMAZIGHT -> "Aɣawas n usenfar"
                    AppLanguage.ENGLISH -> "Project Blueprint & Milestones"
                }
            },
            localizedSubtitle = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "الرؤية، جدول المراحل، والموارد المرتبطة"
                    AppLanguage.FRENCH -> "Vision, tableau des étapes et liens"
                    AppLanguage.TAMAZIGHT -> "Iswiyen d tifelwiyin n usenfar"
                    AppLanguage.ENGLISH -> "Scope, milestone table & linked notes"
                }
            },
            localizedBody = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "# نظرة عامة #مشروع #خطة\n\n## الجدول الزمني\n| المرحلة | الحالة | المسؤول |\n| --- | --- | --- |\n| التخطيط | قيد التنفيذ | الفريق |\n| الإطلاق | قريباً | الجميع |\n\n## ملاحظات مرتبطة\n- \n"
                    AppLanguage.FRENCH -> "# Vue d'ensemble #projet #plan\n\n## Calendrier\n| Étape | Statut | Responsable |\n| --- | --- | --- |\n| Conception | En cours | Équipe |\n| Lancement | Prévu | Tous |\n"
                    AppLanguage.TAMAZIGHT -> "# Asenfar #aɣawas\n\n| Asurif | Addad | Amasay |\n| --- | --- | --- |\n| Aheggi | Yetteddu | Tarbaɛt |\n"
                    AppLanguage.ENGLISH -> "# Project Overview #project #roadmap\n\n## Milestones\n| Phase | Status | Owner |\n| --- | --- | --- |\n| Discovery | Active | Core |\n| Launch | Planned | Team |\n\n## Linked Notes\n- \n"
                }
            },
            localizedChecklist = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> listOf(
                        ChecklistItem(text = "تحديد المتطلبات الأساسية", isDone = false),
                        ChecklistItem(text = "مراجعة التصميم النهائي", isDone = false)
                    )
                    AppLanguage.FRENCH -> listOf(
                        ChecklistItem(text = "Définir les spécifications clés", isDone = false),
                        ChecklistItem(text = "Valider le design final", isDone = false)
                    )
                    AppLanguage.TAMAZIGHT -> listOf(
                        ChecklistItem(text = "Sbadu iswiyen igejdanen", isDone = false)
                    )
                    AppLanguage.ENGLISH -> listOf(
                        ChecklistItem(text = "Define core requirements", isDone = false),
                        ChecklistItem(text = "Review final prototype", isDone = false)
                    )
                }
            }
        ),
        NoteTemplateOption(
            id = "study_cornell",
            icon = Icons.Rounded.MenuBook,
            accent = Color(0xFF10B981),
            category = "أفكار",
            tint = GlassTint.EMERALD,
            localizedTitle = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "ملخص دراسي (طريقة كورنيل)"
                    AppLanguage.FRENCH -> "Notes d'étude (Méthode Cornell)"
                    AppLanguage.TAMAZIGHT -> "Tizmilin n tɣuri (Cornell)"
                    AppLanguage.ENGLISH -> "Cornell Study Notes"
                }
            },
            localizedSubtitle = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "أسئلة رئيسية، مفاهيم، وخلاصة الدرس"
                    AppLanguage.FRENCH -> "Questions clés, concepts et synthèse"
                    AppLanguage.TAMAZIGHT -> "Isteqsiyen d wegzul n temsirt"
                    AppLanguage.ENGLISH -> "Key questions, notes & bottom summary"
                }
            },
            localizedBody = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "# الموضوع #دراسة #تعلم\n\n## الأسئلة الرئيسية والمفاهيم\n- ما الفكرة الجوهرية؟\n\n## شرح الدرس\n- \n\n## الخلاصة السريعة\n💡 \n"
                    AppLanguage.FRENCH -> "# Sujet #études #révision\n\n## Questions clés & Concepts\n- Quelle est l'idée centrale ?\n\n## Notes détaillées\n- \n\n## Synthèse\n💡 \n"
                    AppLanguage.TAMAZIGHT -> "# Asentel #taɣuri\n\n## Isteqsiyen igejdanen\n- \n\n## Agzul\n💡 \n"
                    AppLanguage.ENGLISH -> "# Topic #study #learning\n\n## Key Cues & Questions\n- What is the core principle?\n\n## Detailed Notes\n- \n\n## Quick Summary\n💡 \n"
                }
            }
        ),
        NoteTemplateOption(
            id = "reading_book",
            icon = Icons.Rounded.AutoStories,
            accent = Color(0xFFEC4899),
            category = "أفكار",
            tint = GlassTint.ROSE,
            localizedTitle = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "ملخص كتاب واقتباسات"
                    AppLanguage.FRENCH -> "Fiche de lecture & Citations"
                    AppLanguage.TAMAZIGHT -> "Agzul n udlis d tefyar"
                    AppLanguage.ENGLISH -> "Book & Article Takeaways"
                }
            },
            localizedSubtitle = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "المؤلف، التقييم بالنجوم، وأبرز الاقتباسات"
                    AppLanguage.FRENCH -> "Auteur, note et meilleures citations"
                    AppLanguage.TAMAZIGHT -> "Ameskar, aktazal d tefyar"
                    AppLanguage.ENGLISH -> "Author, star rating & favorite quotes"
                }
            },
            localizedBody = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "# عنوان الكتاب #قراءة #كتب\n\n**المؤلف:** \n★★★★☆\n\n## أبرز الاقتباسات\n> \n\n## ما تعلمته\n- \n"
                    AppLanguage.FRENCH -> "# Titre du livre #lecture #livres\n\n**Auteur :** \n★★★★☆\n\n## Citations marquantes\n> \n\n## Points retenus\n- \n"
                    AppLanguage.TAMAZIGHT -> "# Adlis #taɣuri\n\n**Ameskar:** \n★★★★☆\n\n> \n"
                    AppLanguage.ENGLISH -> "# Book Title #reading #books\n\n**Author:** \n★★★★☆\n\n## Favorite Quotes\n> \n\n## Key Takeaways\n- \n"
                }
            }
        ),
        NoteTemplateOption(
            id = "weekly_sprint",
            icon = Icons.Rounded.Checklist,
            accent = Color(0xFF14B8A6),
            category = "شخصي",
            tint = GlassTint.EMERALD,
            localizedTitle = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "مخطط الأسبوع والعادات"
                    AppLanguage.FRENCH -> "Planificateur & Habitudes"
                    AppLanguage.TAMAZIGHT -> "Aɣawas n yimalas"
                    AppLanguage.ENGLISH -> "Weekly Sprint & Habits"
                }
            },
            localizedSubtitle = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "أهداف الأسبوع ومتابعة العادات اليومية"
                    AppLanguage.FRENCH -> "Objectifs de semaine et suivi quotidien"
                    AppLanguage.TAMAZIGHT -> "Iswiyen n yimalas d tmeddurt"
                    AppLanguage.ENGLISH -> "Weekly milestones & habit tracker"
                }
            },
            localizedBody = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> "# خطة الأسبوع #إنتاجية #أسبوعي\n\n[BAR:40|تقدم الأسبوع]\n\n## ملاحظات التحسين\n- \n"
                    AppLanguage.FRENCH -> "# Semaine #productivité #hebdo\n\n[BAR:40|Avancement]\n\n## Notes d'amélioration\n- \n"
                    AppLanguage.TAMAZIGHT -> "# Imalas #afares\n\n[BAR:40|Afara]\n"
                    AppLanguage.ENGLISH -> "# Weekly Sprint #productivity #weekly\n\n[BAR:40|Weekly Progress]\n\n## Adjustments\n- \n"
                }
            },
            localizedChecklist = { lang ->
                when (lang) {
                    AppLanguage.ARABIC -> listOf(
                        ChecklistItem(text = "إنجاز الهدف رقم 1", isDone = false),
                        ChecklistItem(text = "تنظيم الملاحظات والملفات", isDone = false),
                        ChecklistItem(text = "تحديث التقدم يوم الجمعة", isDone = false)
                    )
                    AppLanguage.FRENCH -> listOf(
                        ChecklistItem(text = "Atteindre l'objectif #1", isDone = false),
                        ChecklistItem(text = "Organiser notes & dossiers", isDone = false),
                        ChecklistItem(text = "Bilan du vendredi", isDone = false)
                    )
                    AppLanguage.TAMAZIGHT -> listOf(
                        ChecklistItem(text = "Aweḍ ɣer yiswi #1", isDone = false),
                        ChecklistItem(text = "Sdukkel tizmilin", isDone = false)
                    )
                    AppLanguage.ENGLISH -> listOf(
                        ChecklistItem(text = "Complete primary weekly goal", isDone = false),
                        ChecklistItem(text = "Organize workspace & notes", isDone = false),
                        ChecklistItem(text = "Friday progress review", isDone = false)
                    )
                }
            }
        )
    )
}
