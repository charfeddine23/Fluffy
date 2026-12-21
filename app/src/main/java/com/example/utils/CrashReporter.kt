package com.example.utils

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.example.data.model.CrashReportItem
import com.example.data.model.CrashReportStatus
import com.example.data.repository.FirebaseSyncRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

object CrashReporter {
    private const val TAG = "FluffyCrashReporter"
    private const val PREFS_NAME = "fluffy_crash_reports_queue"
    private const val KEY_PENDING_JSON = "pending_reports_json"
    private const val MAX_QUEUED_REPORTS = 25
    private const val DEDUPE_WINDOW_MS = 8_000L

    private val installed = AtomicBoolean(false)
    private val inProgress = ThreadLocal<Boolean>()
    private val flushMutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentFingerprints = ConcurrentHashMap<String, Long>()

    @Volatile
    private var appContextRef: Context? = null

    @VisibleForTesting
    internal var customDispatcher: (suspend (Context, CrashReportItem) -> Result<Unit>)? = null

    private val _pendingQueue = MutableStateFlow<List<CrashReportItem>>(emptyList())
    val pendingQueue: StateFlow<List<CrashReportItem>> = _pendingQueue.asStateFlow()

    internal fun appContextOrNull(): Context? = appContextRef

    fun installGlobalHandler(context: Context) {
        val appCtx = context.applicationContext ?: context
        appContextRef = appCtx
        _pendingQueue.value = readQueueFromPrefs(appCtx)

        if (!installed.compareAndSet(false, true)) return
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        lateinit var handler: Thread.UncaughtExceptionHandler
        handler = Thread.UncaughtExceptionHandler { thread, throwable ->
            try {
                captureUncaughtCrash(appCtx, thread, throwable)
            } catch (t: Throwable) {
                Log.e(TAG, "Failed capturing uncaught crash", t)
            } finally {
                if (previousHandler != null && previousHandler !== handler) {
                    previousHandler.uncaughtException(thread, throwable)
                }
            }
        }
        Thread.setDefaultUncaughtExceptionHandler(handler)
    }

    internal fun captureUncaughtCrash(
        context: Context,
        thread: Thread,
        throwable: Throwable
    ) {
        val appCtx = context.applicationContext ?: context
        val report = buildReport(
            context = appCtx,
            throwable = throwable,
            screenTag = "uncaught:${thread.name.take(64)}",
            fatal = true,
            customMessage = null
        )
        enqueueSync(appCtx, report)

        // Best-effort immediate upload before OS terminates the process
        val uploaded = runCatching {
            val worker = Thread {
                runBlocking {
                    withTimeoutOrNull(1800L) {
                        flushPendingReports(appCtx)
                    }
                }
            }.apply {
                name = "fluffy-crash-flush"
                isDaemon = true
            }
            worker.start()
            worker.join(1900L)
            true
        }.getOrDefault(false)
        if (!uploaded) {
            Log.w(TAG, "Queued fatal crash report ${report.reportId} for launch flush")
        }
    }

    fun reportNonFatal(
        context: Context? = appContextRef,
        throwable: Throwable,
        screenTag: String = "runtime",
        customMessage: String? = null
    ) {
        if (throwable is CancellationException) return
        val ctx = (context ?: appContextRef)?.applicationContext ?: return
        if (inProgress.get() == true) return
        inProgress.set(true)
        try {
            val report = buildReport(
                context = ctx,
                throwable = throwable,
                screenTag = screenTag,
                fatal = false,
                customMessage = customMessage
            )
            val fingerprint = "${report.errorType}|${report.message.take(120)}|${report.screenTag}"
            val now = System.currentTimeMillis()
            val lastSeen = recentFingerprints[fingerprint]
            if (lastSeen != null && (now - lastSeen) < DEDUPE_WINDOW_MS) {
                return
            }
            recentFingerprints[fingerprint] = now
            enqueueSync(ctx, report)
            scope.launch {
                flushPendingReports(ctx)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed reporting non-fatal error", t)
        } finally {
            inProgress.set(false)
        }
    }

    suspend fun flushPendingReports(context: Context = requireNotNull(appContextRef)) {
        val appCtx = context.applicationContext ?: context
        flushMutex.withLock {
            val queue = readQueueFromPrefs(appCtx)
            if (queue.isEmpty()) {
                _pendingQueue.value = emptyList()
                return
            }

            val dispatcher = customDispatcher
            val remaining = mutableListOf<CrashReportItem>()
            for (item in queue) {
                val result = if (dispatcher != null) {
                    runCatching { dispatcher.invoke(appCtx, item) }.getOrElse { Result.failure(it) }
                } else {
                    FirebaseSyncRepository.submitCrashReport(appCtx, item)
                }
                if (result.isFailure) {
                    remaining.add(item)
                }
            }
            writeQueueToPrefs(appCtx, remaining)
            _pendingQueue.value = remaining
        }
    }

    @VisibleForTesting
    internal fun clearQueueForTests(context: Context) {
        val appCtx = context.applicationContext ?: context
        recentFingerprints.clear()
        writeQueueToPrefs(appCtx, emptyList())
        _pendingQueue.value = emptyList()
    }

    internal fun buildReport(
        context: Context,
        throwable: Throwable,
        screenTag: String,
        fatal: Boolean,
        customMessage: String?
    ): CrashReportItem {
        val now = System.currentTimeMillis()
        val user = runCatching { FirebaseSyncRepository.currentUser(context) }.getOrNull()
        val rawId = "crash_${now}_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val errorClass = throwable::class.java.simpleName.ifBlank { throwable::class.java.name }
            .ifBlank { "Throwable" }
            .take(160)
        val cleanMessage = (customMessage?.takeIf { it.isNotBlank() } ?: throwable.localizedMessage ?: throwable.message ?: errorClass)
            .trim()
            .take(2000)
        val fullTrace = Log.getStackTraceString(throwable)
            .ifBlank { throwable.stackTraceToString() }
            .take(24000)

        val deviceLabel = listOf(Build.MANUFACTURER, Build.MODEL)
            .mapNotNull { it?.trim()?.takeIf { s -> s.isNotEmpty() } }
            .distinct()
            .joinToString(" ")
            .ifBlank { "Android Device" }
            .take(120)

        val osLabel = "Android ${Build.VERSION.RELEASE ?: "?"} (API ${Build.VERSION.SDK_INT})".take(64)
        val appVersion = resolveAppVersion(context).take(64)

        return CrashReportItem(
            reportId = rawId.take(128),
            userId = user?.uid.orEmpty().take(128),
            userEmail = user?.email.orEmpty().trim().take(320),
            displayName = user?.displayName.orEmpty().trim().take(120),
            errorType = errorClass,
            message = cleanMessage,
            stackTrace = fullTrace,
            screenTag = screenTag.trim().ifBlank { "app" }.take(120),
            deviceModel = deviceLabel,
            androidVersion = osLabel,
            appVersion = appVersion,
            fatal = fatal,
            status = CrashReportStatus.OPEN.id,
            createdAt = now,
            updatedAt = now
        )
    }

    private fun resolveAppVersion(context: Context): String {
        return runCatching {
            val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val versionName = pkgInfo.versionName ?: "1.0"
            @Suppress("DEPRECATION")
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                pkgInfo.versionCode.toLong()
            }
            "$versionName ($versionCode)"
        }.getOrDefault("1.0")
    }

    @Synchronized
    private fun enqueueSync(context: Context, item: CrashReportItem) {
        val current = readQueueFromPrefs(context).toMutableList()
        current.add(0, item)
        val trimmed = current.take(MAX_QUEUED_REPORTS)
        writeQueueToPrefs(context, trimmed)
        _pendingQueue.value = trimmed
    }

    private fun readQueueFromPrefs(context: Context): List<CrashReportItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PENDING_JSON, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val reportId = obj.optString("reportId", "")
                    if (reportId.isBlank()) continue
                    add(
                        CrashReportItem(
                            reportId = reportId,
                            userId = obj.optString("userId", ""),
                            userEmail = obj.optString("userEmail", ""),
                            displayName = obj.optString("displayName", ""),
                            errorType = obj.optString("errorType", "Exception"),
                            message = obj.optString("message", ""),
                            stackTrace = obj.optString("stackTrace", ""),
                            screenTag = obj.optString("screenTag", "app"),
                            deviceModel = obj.optString("deviceModel", ""),
                            androidVersion = obj.optString("androidVersion", ""),
                            appVersion = obj.optString("appVersion", ""),
                            fatal = obj.optBoolean("fatal", false),
                            status = obj.optString("status", CrashReportStatus.OPEN.id),
                            createdAt = obj.optLong("createdAt", 0L),
                            updatedAt = obj.optLong("updatedAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeQueueToPrefs(context: Context, items: List<CrashReportItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("reportId", item.reportId)
                    put("userId", item.userId)
                    put("userEmail", item.userEmail)
                    put("displayName", item.displayName)
                    put("errorType", item.errorType)
                    put("message", item.message)
                    put("stackTrace", item.stackTrace)
                    put("screenTag", item.screenTag)
                    put("deviceModel", item.deviceModel)
                    put("androidVersion", item.androidVersion)
                    put("appVersion", item.appVersion)
                    put("fatal", item.fatal)
                    put("status", item.status)
                    put("createdAt", item.createdAt)
                    put("updatedAt", item.updatedAt)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_JSON, arr.toString())
            .commit()
    }
}
