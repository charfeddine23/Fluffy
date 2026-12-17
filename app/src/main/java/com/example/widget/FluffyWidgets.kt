package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.FluffyDatabase
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

object FluffyWidgetIntentContract {
    const val EXTRA_WIDGET_ACTION = "com.example.widget.EXTRA_ACTION"
    const val EXTRA_WIDGET_NOTE_ID = "com.example.widget.EXTRA_NOTE_ID"

    const val ACTION_OPEN_NOTE = "open_note"
    const val ACTION_NEW_NOTE = "new_note"
    const val ACTION_NEW_CHECKLIST = "new_checklist"
    const val ACTION_VOICE_MEMO = "voice_memo"
    const val ACTION_SCANNER = "scanner"
}

data class WidgetNoteSnapshot(
    val id: Long,
    val title: String,
    val bodySnippet: String,
    val isPinned: Boolean,
    val checklist: List<ChecklistItem>
)

object FluffyWidgetCache {
    private const val PREFS_NAME = "fluffy_widget_cache"
    private const val KEY_NOTES_JSON = "cached_notes_json"
    private const val KEY_SELECTED_INDEX = "selected_note_index"

    fun syncFromNotes(context: Context, notes: List<NoteEntity>) {
        val active = notes
            .filter { !it.isDeleted && !it.isArchived }
            .sortedWith(compareByDescending<NoteEntity> { it.isPinned }.thenByDescending { it.updatedAt })
            .take(12)

        val arr = JSONArray()
        active.forEach { note ->
            val obj = JSONObject().apply {
                put("id", note.id)
                put("title", note.title)
                put("snippet", if (note.isLocked) "🔒 Content protected" else NotePagesCodec.plainTextSnippet(note).take(200))
                put("isPinned", note.isPinned)
                put("checklistJson", if (note.isLocked) "" else note.checklistJson)
            }
            arr.put(obj)
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NOTES_JSON, arr.toString())
            .apply()

        notifyAllWidgets(context)
    }

    fun loadCachedNotes(context: Context): List<WidgetNoteSnapshot> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_NOTES_JSON, null)
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        WidgetNoteSnapshot(
                            id = obj.optLong("id", 0L),
                            title = obj.optString("title", ""),
                            bodySnippet = obj.optString("snippet", ""),
                            isPinned = obj.optBoolean("isPinned", false),
                            checklist = ChecklistItem.jsonToList(obj.optString("checklistJson", ""))
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun getSelectedIndex(context: Context, totalSize: Int): Int {
        if (totalSize <= 0) return 0
        val idx = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_SELECTED_INDEX, 0)
        return ((idx % totalSize) + totalSize) % totalSize
    }

    fun shiftSelectedIndex(context: Context, delta: Int) {
        val total = loadCachedNotes(context).size
        if (total <= 0) return
        val current = getSelectedIndex(context, total)
        val next = (((current + delta) % total) + total) % total
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SELECTED_INDEX, next)
            .apply()
    }

    fun notifyAllWidgets(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val pinnedIds = manager.getAppWidgetIds(ComponentName(appContext, FluffyPinnedWidgetProvider::class.java))
        if (pinnedIds.isNotEmpty()) {
            FluffyPinnedWidgetProvider.updateWidgets(appContext, manager, pinnedIds)
        }
        val quickIds = manager.getAppWidgetIds(ComponentName(appContext, FluffyQuickCaptureWidgetProvider::class.java))
        if (quickIds.isNotEmpty()) {
            FluffyQuickCaptureWidgetProvider.updateWidgets(appContext, manager, quickIds)
        }
    }
}

class FluffyPinnedWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PREV_NOTE -> {
                FluffyWidgetCache.shiftSelectedIndex(context, -1)
                FluffyWidgetCache.notifyAllWidgets(context)
            }
            ACTION_NEXT_NOTE -> {
                FluffyWidgetCache.shiftSelectedIndex(context, +1)
                FluffyWidgetCache.notifyAllWidgets(context)
            }
            ACTION_TOGGLE_TASK -> {
                val noteId = intent.getLongExtra(EXTRA_NOTE_ID, -1L)
                val taskIndex = intent.getIntExtra(EXTRA_TASK_INDEX, -1)
                if (noteId > 0L && taskIndex >= 0) {
                    val pendingResult = goAsync()
                    widgetScope.launch {
                        try {
                            val dao = FluffyDatabase.getDatabase(context).noteDao()
                            val note = dao.getNoteByIdOnce(noteId)
                            if (note != null && !note.isLocked) {
                                val items = ChecklistItem.jsonToList(note.checklistJson).toMutableList()
                                if (taskIndex in items.indices) {
                                    val target = items[taskIndex]
                                    items[taskIndex] = target.copy(isDone = !target.isDone)
                                    val updated = note.copy(
                                        checklistJson = ChecklistItem.listToJson(items),
                                        updatedAt = System.currentTimeMillis()
                                    )
                                    dao.updateNote(updated)
                                    val fresh = dao.getAllNotesOnce()
                                    FluffyWidgetCache.syncFromNotes(context, fresh)
                                }
                            }
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
        }
    }

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private const val ACTION_PREV_NOTE = "com.example.widget.ACTION_PREV_NOTE"
        private const val ACTION_NEXT_NOTE = "com.example.widget.ACTION_NEXT_NOTE"
        private const val ACTION_TOGGLE_TASK = "com.example.widget.ACTION_TOGGLE_TASK"
        private const val EXTRA_NOTE_ID = "widget_note_id"
        private const val EXTRA_TASK_INDEX = "widget_task_index"

        private val TASK_ROW_IDS = intArrayOf(
            R.id.widget_task_0,
            R.id.widget_task_1,
            R.id.widget_task_2,
            R.id.widget_task_3
        )

        fun updateWidgets(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
            val notes = FluffyWidgetCache.loadCachedNotes(context)
            val idx = FluffyWidgetCache.getSelectedIndex(context, notes.size)
            val note = notes.getOrNull(idx)

            widgetIds.forEach { appWidgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_pinned_note)

                if (note == null) {
                    views.setTextViewText(R.id.widget_pinned_badge, "📌 Fluffy")
                    views.setTextViewText(R.id.widget_note_counter, "")
                    views.setTextViewText(R.id.widget_note_title, context.getString(R.string.widget_empty_title))
                    views.setTextViewText(R.id.widget_note_body, context.getString(R.string.widget_empty_subtitle))
                    views.setViewVisibility(R.id.widget_note_body, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_checklist_container, View.GONE)

                    val openNewPi = createMainLaunchPendingIntent(
                        context = context,
                        requestCode = 1000 + appWidgetId,
                        action = FluffyWidgetIntentContract.ACTION_NEW_NOTE
                    )
                    views.setOnClickPendingIntent(R.id.widget_pinned_root, openNewPi)
                } else {
                    views.setTextViewText(
                        R.id.widget_pinned_badge,
                        if (note.isPinned) "📌 Pinned" else "📝 Note"
                    )
                    views.setTextViewText(
                        R.id.widget_note_counter,
                        if (notes.size > 1) "${idx + 1}/${notes.size}" else ""
                    )
                    views.setTextViewText(
                        R.id.widget_note_title,
                        note.title.ifBlank { context.getString(R.string.widget_empty_title) }
                    )

                    if (note.checklist.isNotEmpty()) {
                        views.setViewVisibility(R.id.widget_checklist_container, View.VISIBLE)
                        views.setViewVisibility(R.id.widget_note_body, if (note.bodySnippet.isNotBlank()) View.VISIBLE else View.GONE)
                        views.setTextViewText(R.id.widget_note_body, note.bodySnippet)

                        TASK_ROW_IDS.forEachIndexed { rowIdx, viewId ->
                            val item = note.checklist.getOrNull(rowIdx)
                            if (item != null && item.text.isNotBlank()) {
                                val box = if (item.isDone) "☑ " else "☐ "
                                views.setViewVisibility(viewId, View.VISIBLE)
                                views.setTextViewText(viewId, box + item.text)

                                val toggleIntent = Intent(context, FluffyPinnedWidgetProvider::class.java).apply {
                                    action = ACTION_TOGGLE_TASK
                                    putExtra(EXTRA_NOTE_ID, note.id)
                                    putExtra(EXTRA_TASK_INDEX, rowIdx)
                                }
                                val togglePi = PendingIntent.getBroadcast(
                                    context,
                                    (note.id.toInt() * 31) + rowIdx + 5000,
                                    toggleIntent,
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                )
                                views.setOnClickPendingIntent(viewId, togglePi)
                            } else {
                                views.setViewVisibility(viewId, View.GONE)
                            }
                        }
                    } else {
                        views.setViewVisibility(R.id.widget_checklist_container, View.GONE)
                        views.setViewVisibility(R.id.widget_note_body, View.VISIBLE)
                        views.setTextViewText(
                            R.id.widget_note_body,
                            note.bodySnippet.ifBlank { context.getString(R.string.widget_empty_subtitle) }
                        )
                    }

                    val openNotePi = createMainLaunchPendingIntent(
                        context = context,
                        requestCode = 2000 + appWidgetId,
                        action = FluffyWidgetIntentContract.ACTION_OPEN_NOTE,
                        noteId = note.id
                    )
                    views.setOnClickPendingIntent(R.id.widget_note_title, openNotePi)
                    views.setOnClickPendingIntent(R.id.widget_note_body, openNotePi)
                }

                val prevPi = PendingIntent.getBroadcast(
                    context,
                    3000 + appWidgetId,
                    Intent(context, FluffyPinnedWidgetProvider::class.java).apply { action = ACTION_PREV_NOTE },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val nextPi = PendingIntent.getBroadcast(
                    context,
                    4000 + appWidgetId,
                    Intent(context, FluffyPinnedWidgetProvider::class.java).apply { action = ACTION_NEXT_NOTE },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_prev_btn, prevPi)
                views.setOnClickPendingIntent(R.id.widget_next_btn, nextPi)

                manager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}

class FluffyQuickCaptureWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateWidgets(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
            widgetIds.forEach { appWidgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_quick_capture)

                views.setOnClickPendingIntent(
                    R.id.widget_quick_note_btn,
                    createMainLaunchPendingIntent(context, 7100 + appWidgetId, FluffyWidgetIntentContract.ACTION_NEW_NOTE)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_quick_checklist_btn,
                    createMainLaunchPendingIntent(context, 7200 + appWidgetId, FluffyWidgetIntentContract.ACTION_NEW_CHECKLIST)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_quick_voice_btn,
                    createMainLaunchPendingIntent(context, 7300 + appWidgetId, FluffyWidgetIntentContract.ACTION_VOICE_MEMO)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_quick_scan_btn,
                    createMainLaunchPendingIntent(context, 7400 + appWidgetId, FluffyWidgetIntentContract.ACTION_SCANNER)
                )

                manager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}

private fun createMainLaunchPendingIntent(
    context: Context,
    requestCode: Int,
    action: String,
    noteId: Long = -1L
): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(FluffyWidgetIntentContract.EXTRA_WIDGET_ACTION, action)
        if (noteId > 0L) {
            putExtra(FluffyWidgetIntentContract.EXTRA_WIDGET_NOTE_ID, noteId)
        }
    }
    return PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
