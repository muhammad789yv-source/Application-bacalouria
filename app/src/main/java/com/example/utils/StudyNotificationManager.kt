package com.example.utils

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

enum class StudyNotifCategory(val labelAr: String) {
    TASK("مهام يومية"),
    SCHEDULE("الجدول"),
    EXAM("الامتحان"),
    FOCUS("التركيز"),
    STREAK("سلسلة المذاكرة"),
    SYSTEM("النظام"),
}

data class StudyNotificationItem(
    val id: String,
    val title: String,
    val body: String,
    val category: StudyNotifCategory,
    val timestampMs: Long,
    val isRead: Boolean = false,
    val targetTabName: String = "HOME",
)

data class StudyNotificationPrefs(
    val dailyEnabled: Boolean = true,
    val morningHour: Int = 8,
    val eveningEnabled: Boolean = true,
    val eveningHour: Int = 20,
    val backlogEnabled: Boolean = true,
    val scheduleEnabled: Boolean = true,
    val examCountdownEnabled: Boolean = true,
    val streakEnabled: Boolean = true,
    val focusCompleteEnabled: Boolean = true,
)

data class StudyDigestSnapshot(
    val displayName: String = "طالب بكالوريا",
    val pendingCount: Int = 0,
    val highPriorityCount: Int = 0,
    val todaySessionsCount: Int = 0,
    val doneTodaySessionsCount: Int = 0,
    val todayFocusMinutes: Long = 0L,
    val dailyGoalMinutes: Long = 180L,
    val streakDays: Long = 0L,
    val examDaysLeft: Long = 150L,
    val nextTaskTitle: String = "",
)

/**
 * Local Android + In-App Notification Center for daily student tasks, backlog alerts,
 * schedule reminders, focus timer completions, exam countdown milestones, and streak nudges.
 *
 * Uses Play-policy-compliant `JobScheduler` (no exact alarm permissions) and respects
 * Android 13+ runtime `POST_NOTIFICATIONS` permission gracefully.
 */
object StudyNotificationManager {
    private const val PREFS_NAME = "study_notifications_prefs"
    private const val KEY_PREFS_JSON = "notif_prefs_json"
    private const val KEY_INBOX_JSON = "notif_inbox_json"
    private const val KEY_DIGEST_JSON = "notif_digest_json"
    private const val KEY_LAST_MORNING_DAY = "last_morning_day"
    private const val KEY_LAST_EVENING_DAY = "last_evening_day"
    private const val KEY_LAST_EXAM_MILESTONE = "last_exam_milestone"
    private const val MAX_INBOX = 40

    const val CHANNEL_DAILY = "study_daily_tasks"
    const val CHANNEL_SCHEDULE = "study_schedule"
    const val CHANNEL_ALERTS = "study_alerts"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val ACTION_MORNING_REMINDER = "com.example.action.STUDY_MORNING_REMINDER"
    const val ACTION_EVENING_REMINDER = "com.example.action.STUDY_EVENING_REMINDER"

    private const val ALARM_MORNING_REQ = 5501
    private const val ALARM_EVENING_REQ = 5502
    private const val JOB_ID = 5412
    private const val CHECK_INTERVAL_MS = 2L * 60L * 60L * 1000L // Every 2 hours backup
    private val EXAM_MILESTONES = setOf(100L, 60L, 30L, 14L, 7L, 3L, 1L)

    private val _prefs = MutableStateFlow(StudyNotificationPrefs())
    val prefs: StateFlow<StudyNotificationPrefs> = _prefs.asStateFlow()

    private val _inbox = MutableStateFlow<List<StudyNotificationItem>>(emptyList())
    val inbox: StateFlow<List<StudyNotificationItem>> = _inbox.asStateFlow()

    private val _digest = MutableStateFlow(StudyDigestSnapshot())
    val digest: StateFlow<StudyDigestSnapshot> = _digest.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val app = context.applicationContext
            createChannels(app)
            val sp = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _prefs.value = decodePrefs(sp.getString(KEY_PREFS_JSON, null))
            _inbox.value = decodeInbox(sp.getString(KEY_INBOX_JSON, null))
            _digest.value = decodeDigest(sp.getString(KEY_DIGEST_JSON, null))
            initialized = true
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
            }
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val daily = NotificationChannel(
            CHANNEL_DAILY,
            "المهام اليومية والمذاكرة",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "تذكيرات الصباح والمساء بالمهام اليومية والدروس المتراكمة"
        }
        val schedule = NotificationChannel(
            CHANNEL_SCHEDULE,
            "مواعيد الجدول والدروس",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "تنبيهات حصص جدول المذاكرة وسلسلة الاستمرار"
        }
        val alerts = NotificationChannel(
            CHANNEL_ALERTS,
            "التركيز والامتحانات",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "إشعار انتهاء مؤقت التركيز والعد التنازلي للامتحان"
        }
        mgr.createNotificationChannels(listOf(daily, schedule, alerts))
    }

    fun updatePrefs(context: Context, transform: (StudyNotificationPrefs) -> StudyNotificationPrefs) {
        ensureInitialized(context)
        val updated = transform(_prefs.value)
        _prefs.value = updated
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_PREFS_JSON, encodePrefs(updated).toString())
            .apply()
        schedulePeriodicReminders(context)
    }

    fun syncLiveDigest(context: Context, snapshot: StudyDigestSnapshot) {
        ensureInitialized(context)
        _digest.value = snapshot
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_DIGEST_JSON, encodeDigest(snapshot).toString())
            .apply()
        // Keep a fresh daily task card inside the in-app inbox once per day.
        maybeSeedDailyInAppDigest(context, snapshot)
    }

    private fun maybeSeedDailyInAppDigest(context: Context, snapshot: StudyDigestSnapshot) {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val todayStamp = todayKey()
        if (sp.getString("last_inbox_seed_day", "") == todayStamp) return
        if (snapshot.pendingCount == 0 && snapshot.todaySessionsCount == 0) return

        val (title, body) = buildMorningMessage(snapshot)
        addInboxItem(
            context = context,
            title = title,
            body = body,
            category = StudyNotifCategory.TASK,
            targetTabName = if (snapshot.pendingCount > 0) "BACKLOG" else "SCHEDULE",
        )
        sp.edit().putString("last_inbox_seed_day", todayStamp).apply()
    }

    fun markAllRead(context: Context) {
        ensureInitialized(context)
        val updated = _inbox.value.map { it.copy(isRead = true) }
        _inbox.value = updated
        persistInbox(context, updated)
    }

    fun markRead(context: Context, id: String) {
        ensureInitialized(context)
        val updated = _inbox.value.map { if (it.id == id) it.copy(isRead = true) else it }
        _inbox.value = updated
        persistInbox(context, updated)
    }

    fun removeItem(context: Context, id: String) {
        ensureInitialized(context)
        val updated = _inbox.value.filterNot { it.id == id }
        _inbox.value = updated
        persistInbox(context, updated)
    }

    fun clearInbox(context: Context) {
        ensureInitialized(context)
        _inbox.value = emptyList()
        persistInbox(context, emptyList())
    }

    private fun addInboxItem(
        context: Context,
        title: String,
        body: String,
        category: StudyNotifCategory,
        targetTabName: String,
    ) {
        val item = StudyNotificationItem(
            id = UUID.randomUUID().toString(),
            title = title,
            body = body,
            category = category,
            timestampMs = System.currentTimeMillis(),
            isRead = false,
            targetTabName = targetTabName,
        )
        val updated = (listOf(item) + _inbox.value).take(MAX_INBOX)
        _inbox.value = updated
        persistInbox(context, updated)
    }

    private fun postSystemNotification(
        context: Context,
        channelId: String,
        notifId: Int,
        title: String,
        body: String,
        targetTabName: String,
        highPriority: Boolean = false,
    ): Boolean {
        createChannels(context)
        if (!hasNotificationPermission(context)) return false
        return runCatching {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TAB, targetTabName)
            }
            val pending = PendingIntent.getActivity(
                context,
                notifId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val smallIconRes = R.mipmap.ic_launcher
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(smallIconRes)
                .setColor(0xFF3730A3.toInt())
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(if (highPriority) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                return@runCatching false
            }
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        }.getOrDefault(false)
    }

    fun notifyFocusComplete(context: Context, subject: String, minutes: Long) {
        ensureInitialized(context)
        val title = "أحسنت! اكتملت جلسة التركيز"
        val body = "أنجزت $minutes دقيقة تركيز في مادة $subject. خذ استراحة قصيرة ثم واصل!"
        addInboxItem(context, title, body, StudyNotifCategory.FOCUS, "FOCUS")
        if (_prefs.value.focusCompleteEnabled) {
            postSystemNotification(
                context = context,
                channelId = CHANNEL_ALERTS,
                notifId = 6001,
                title = title,
                body = body,
                targetTabName = "FOCUS",
                highPriority = true,
            )
        }
    }

    fun sendTodaySummaryNow(context: Context): Boolean {
        ensureInitialized(context)
        val d = _digest.value
        val (title, body) = buildMorningMessage(d)
        addInboxItem(context, title, body, StudyNotifCategory.TASK, "BACKLOG")
        return postSystemNotification(
            context = context,
            channelId = CHANNEL_DAILY,
            notifId = 6002,
            title = title,
            body = body,
            targetTabName = "BACKLOG",
        )
    }

    fun sendTestNotification(context: Context): Boolean {
        ensureInitialized(context)
        val title = "إشعارات التطبيق تعمل بنجاح"
        val body = "سنذكّرك يومياً بمهامك الدراسية وحصص جدولك ومؤقت التركيز والعد التنازلي للامتحان."
        addInboxItem(context, title, body, StudyNotifCategory.SYSTEM, "HOME")
        return postSystemNotification(
            context = context,
            channelId = CHANNEL_ALERTS,
            notifId = 6099,
            title = title,
            body = body,
            targetTabName = "HOME",
            highPriority = true,
        )
    }

    fun buildMorningMessage(d: StudyDigestSnapshot): Pair<String, String> {
        val parts = mutableListOf<String>()
        if (d.highPriorityCount > 0) parts += "${d.highPriorityCount} درس أولوية عالية"
        else if (d.pendingCount > 0) parts += "${d.pendingCount} درس متراكم"
        if (d.todaySessionsCount > 0) parts += "${d.todaySessionsCount} حصة في جدولك اليوم"
        if (d.nextTaskTitle.isNotBlank()) parts += "ابدأ بـ «${d.nextTaskTitle}»"
        val summary = if (parts.isEmpty()) {
            "جدولك هادئ اليوم — فرصة ممتازة للمراجعة السريعة أو اختبار AI قصير!"
        } else {
            parts.joinToString(" • ") + ". هدفك اليومي: ${d.dailyGoalMinutes} دقيقة."
        }
        return "صباح الخير ${d.displayName}! مهامك اليوم" to summary
    }

    fun buildEveningMessage(d: StudyDigestSnapshot): Pair<String, String> {
        val remaining = (d.dailyGoalMinutes - d.todayFocusMinutes).coerceAtLeast(0L)
        val body = when {
            remaining == 0L -> "رائع! حققت هدفك اليومي (${d.todayFocusMinutes} د). حافظ على سلسلة ${d.streakDays} يوم."
            d.streakDays > 0 -> "تبقّى لك $remaining دقيقة لتحقيق هدفك اليومي وحماية سلسلتك (${d.streakDays} يوم)!"
            else -> "تبقّى $remaining دقيقة على هدفك اليومي (${d.todayFocusMinutes}/${d.dailyGoalMinutes} د). جلسة بومودورو واحدة تكفي الآن!"
        }
        return "مراجعة المساء لمذاكرتك" to body
    }

    /** Schedules Doze-safe daily alarms (no exact-alarm permission) plus periodic JobScheduler backup. */
    fun schedulePeriodicReminders(context: Context) {
        ensureInitialized(context)
        val app = context.applicationContext
        val p = _prefs.value
        scheduleDailyAlarms(app, p)
        runCatching {
            val scheduler = app.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            if (scheduler.getPendingJob(JOB_ID) != null) return
            val component = ComponentName(app, StudyNotificationJobService::class.java)
            val job = JobInfo.Builder(JOB_ID, component)
                .setPeriodic(CHECK_INTERVAL_MS)
                .setPersisted(true)
                .build()
            scheduler.schedule(job)
        }
    }

    private fun scheduleDailyAlarms(context: Context, prefs: StudyNotificationPrefs) {
        val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        scheduleSingleWindowAlarm(
            context = context,
            alarmMgr = alarmMgr,
            action = ACTION_MORNING_REMINDER,
            reqCode = ALARM_MORNING_REQ,
            hourOfDay = prefs.morningHour,
            enabled = prefs.dailyEnabled,
        )
        scheduleSingleWindowAlarm(
            context = context,
            alarmMgr = alarmMgr,
            action = ACTION_EVENING_REMINDER,
            reqCode = ALARM_EVENING_REQ,
            hourOfDay = prefs.eveningHour,
            enabled = prefs.eveningEnabled || prefs.streakEnabled,
        )
    }

    private fun scheduleSingleWindowAlarm(
        context: Context,
        alarmMgr: AlarmManager,
        action: String,
        reqCode: Int,
        hourOfDay: Int,
        enabled: Boolean,
    ) {
        val intent = Intent(context, StudyReminderReceiver::class.java).apply {
            this.action = action
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (!enabled) {
            alarmMgr.cancel(pi)
            return
        }
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(0, 23))
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis + 60_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        runCatching {
            alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pi)
        }
    }

    /** Called by [StudyNotificationJobService] or [StudyReminderReceiver] to dispatch due reminders. */
    fun evaluateAndDispatchDueReminders(context: Context, forcedAction: String? = null) {
        ensureInitialized(context)
        val p = _prefs.value
        val d = _digest.value
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val today = todayKey()

        // 1. Morning daily tasks + backlog reminder
        val morningDue = forcedAction == ACTION_MORNING_REMINDER || hour in p.morningHour..(p.morningHour + 4)
        if (p.dailyEnabled && morningDue) {
            if (sp.getString(KEY_LAST_MORNING_DAY, "") != today) {
                val (title, body) = buildMorningMessage(d)
                addInboxItem(context, title, body, StudyNotifCategory.TASK, "BACKLOG")
                postSystemNotification(
                    context = context,
                    channelId = CHANNEL_DAILY,
                    notifId = 6101,
                    title = title,
                    body = body,
                    targetTabName = "BACKLOG",
                )
                sp.edit().putString(KEY_LAST_MORNING_DAY, today).apply()
            }
        }

        // 2. Evening progress + streak saver reminder
        val eveningDue = forcedAction == ACTION_EVENING_REMINDER || hour in p.eveningHour..(p.eveningHour + 3)
        if ((p.eveningEnabled || p.streakEnabled) && eveningDue) {
            if (sp.getString(KEY_LAST_EVENING_DAY, "") != today) {
                val (title, body) = buildEveningMessage(d)
                addInboxItem(context, title, body, StudyNotifCategory.STREAK, "FOCUS")
                postSystemNotification(
                    context = context,
                    channelId = CHANNEL_SCHEDULE,
                    notifId = 6102,
                    title = title,
                    body = body,
                    targetTabName = "FOCUS",
                )
                sp.edit().putString(KEY_LAST_EVENING_DAY, today).apply()
            }
        }

        // 3. Exam countdown milestone reminder
        if (p.examCountdownEnabled && d.examDaysLeft in EXAM_MILESTONES) {
            if (sp.getLong(KEY_LAST_EXAM_MILESTONE, -1L) != d.examDaysLeft) {
                val title = "متبقي ${d.examDaysLeft} يوم على الامتحان!"
                val body = "ركّز اليوم على الدروس ذات الأولوية العالية (${d.highPriorityCount} درس). كل ساعة اليوم تصنع فرقاً!"
                addInboxItem(context, title, body, StudyNotifCategory.EXAM, "BACKLOG")
                postSystemNotification(
                    context = context,
                    channelId = CHANNEL_ALERTS,
                    notifId = 6103,
                    title = title,
                    body = body,
                    targetTabName = "BACKLOG",
                    highPriority = true,
                )
                sp.edit().putLong(KEY_LAST_EXAM_MILESTONE, d.examDaysLeft).apply()
            }
        }
    }

    class StudyReminderReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            val action = intent?.action ?: return
            val app = context.applicationContext
            when (action) {
                Intent.ACTION_BOOT_COMPLETED -> schedulePeriodicReminders(app)
                ACTION_MORNING_REMINDER, ACTION_EVENING_REMINDER -> {
                    evaluateAndDispatchDueReminders(app, forcedAction = action)
                    schedulePeriodicReminders(app) // Re-arm next day's window
                }
            }
        }
    }

    class StudyNotificationJobService : JobService() {
        override fun onStartJob(params: JobParameters?): Boolean {
            val app = applicationContext
            Thread {
                runCatching { evaluateAndDispatchDueReminders(app) }
                jobFinished(params, false)
            }.start()
            return true
        }

        override fun onStopJob(params: JobParameters?): Boolean = true
    }

    private fun todayKey(): String {
        val c = Calendar.getInstance()
        return "${c.get(Calendar.YEAR)}-${c.get(Calendar.MONTH) + 1}-${c.get(Calendar.DAY_OF_MONTH)}"
    }

    private fun persistInbox(context: Context, items: List<StudyNotificationItem>) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_INBOX_JSON, encodeInbox(items).toString())
            .apply()
    }

    private fun encodePrefs(p: StudyNotificationPrefs): JSONObject = JSONObject().apply {
        put("dailyEnabled", p.dailyEnabled)
        put("morningHour", p.morningHour)
        put("eveningEnabled", p.eveningEnabled)
        put("eveningHour", p.eveningHour)
        put("backlogEnabled", p.backlogEnabled)
        put("scheduleEnabled", p.scheduleEnabled)
        put("examCountdownEnabled", p.examCountdownEnabled)
        put("streakEnabled", p.streakEnabled)
        put("focusCompleteEnabled", p.focusCompleteEnabled)
    }

    private fun decodePrefs(raw: String?): StudyNotificationPrefs {
        if (raw.isNullOrBlank()) return StudyNotificationPrefs()
        return runCatching {
            val j = JSONObject(raw)
            StudyNotificationPrefs(
                dailyEnabled = j.optBoolean("dailyEnabled", true),
                morningHour = j.optInt("morningHour", 8).coerceIn(5, 12),
                eveningEnabled = j.optBoolean("eveningEnabled", true),
                eveningHour = j.optInt("eveningHour", 20).coerceIn(16, 23),
                backlogEnabled = j.optBoolean("backlogEnabled", true),
                scheduleEnabled = j.optBoolean("scheduleEnabled", true),
                examCountdownEnabled = j.optBoolean("examCountdownEnabled", true),
                streakEnabled = j.optBoolean("streakEnabled", true),
                focusCompleteEnabled = j.optBoolean("focusCompleteEnabled", true),
            )
        }.getOrDefault(StudyNotificationPrefs())
    }

    private fun encodeDigest(d: StudyDigestSnapshot): JSONObject = JSONObject().apply {
        put("displayName", d.displayName)
        put("pendingCount", d.pendingCount)
        put("highPriorityCount", d.highPriorityCount)
        put("todaySessionsCount", d.todaySessionsCount)
        put("doneTodaySessionsCount", d.doneTodaySessionsCount)
        put("todayFocusMinutes", d.todayFocusMinutes)
        put("dailyGoalMinutes", d.dailyGoalMinutes)
        put("streakDays", d.streakDays)
        put("examDaysLeft", d.examDaysLeft)
        put("nextTaskTitle", d.nextTaskTitle)
    }

    private fun decodeDigest(raw: String?): StudyDigestSnapshot {
        if (raw.isNullOrBlank()) return StudyDigestSnapshot()
        return runCatching {
            val j = JSONObject(raw)
            StudyDigestSnapshot(
                displayName = j.optString("displayName", "طالب بكالوريا"),
                pendingCount = j.optInt("pendingCount", 0),
                highPriorityCount = j.optInt("highPriorityCount", 0),
                todaySessionsCount = j.optInt("todaySessionsCount", 0),
                doneTodaySessionsCount = j.optInt("doneTodaySessionsCount", 0),
                todayFocusMinutes = j.optLong("todayFocusMinutes", 0L),
                dailyGoalMinutes = j.optLong("dailyGoalMinutes", 180L),
                streakDays = j.optLong("streakDays", 0L),
                examDaysLeft = j.optLong("examDaysLeft", 150L),
                nextTaskTitle = j.optString("nextTaskTitle", ""),
            )
        }.getOrDefault(StudyDigestSnapshot())
    }

    private fun encodeInbox(items: List<StudyNotificationItem>): JSONArray = JSONArray().apply {
        items.forEach { item ->
            put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("body", item.body)
                    put("category", item.category.name)
                    put("timestampMs", item.timestampMs)
                    put("isRead", item.isRead)
                    put("targetTabName", item.targetTabName)
                },
            )
        }
    }

    private fun decodeInbox(raw: String?): List<StudyNotificationItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val cat = StudyNotifCategory.entries.firstOrNull { it.name == o.optString("category") }
                        ?: StudyNotifCategory.SYSTEM
                    add(
                        StudyNotificationItem(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            title = o.optString("title"),
                            body = o.optString("body"),
                            category = cat,
                            timestampMs = o.optLong("timestampMs", System.currentTimeMillis()),
                            isRead = o.optBoolean("isRead", false),
                            targetTabName = o.optString("targetTabName", "HOME"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
