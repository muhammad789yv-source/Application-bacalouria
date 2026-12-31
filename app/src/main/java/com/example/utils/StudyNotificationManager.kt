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
    DHIKR("أذكار وصلِّ على النبي"),
    MOTIVATION("تحفيز يومي"),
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
    val dhikrEnabled: Boolean = true,
    val motivationEnabled: Boolean = true,
    val periodicIntervalMinutes: Int = 60,
    val quietHoursEnabled: Boolean = true,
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

data class NotificationDiagnosticStatus(
    val permissionGranted: Boolean = false,
    val channelsEnabled: Boolean = true,
    val disabledChannelNames: List<String> = emptyList(),
    val ignoringBatteryOpt: Boolean = false,
    val jobScheduled: Boolean = false,
    val nextPeriodicAtMs: Long = 0L,
    val lastSentAtMs: Long = 0L,
    val lastFailureReason: String = "",
)

/**
 * Local Android + In-App Notification Center for:
 * - Always-on periodic Dhikr ("أذكار"), Salawat ("صلِّ على النبي ﷺ"), and varied motivational pings
 *   that work continuously in the background even when the app is completely closed.
 * - Daily morning/evening study reminders, backlog alerts, schedule reminders, focus completions,
 *   exam countdown milestones, and streak nudges.
 *
 * Uses Play-policy-compliant self-rescheduling `AlarmManager.setAndAllowWhileIdle` (no exact-alarm
 * permission) + persistent `JobScheduler` backup + `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` recovery.
 */
object StudyNotificationManager {
    private const val PREFS_NAME = "study_notifications_prefs"
    private const val KEY_PREFS_JSON = "notif_prefs_json"
    private const val KEY_INBOX_JSON = "notif_inbox_json"
    private const val KEY_DIGEST_JSON = "notif_digest_json"
    private const val KEY_LAST_MORNING_DAY = "last_morning_day"
    private const val KEY_LAST_EVENING_DAY = "last_evening_day"
    private const val KEY_LAST_EXAM_MILESTONE = "last_exam_milestone"
    private const val KEY_LAST_PERIODIC_SENT_MS = "last_periodic_sent_ms"
    private const val KEY_ROTATE_COUNTER = "periodic_rotate_counter"
    private const val KEY_LAST_SALAWAT_IDX = "last_salawat_idx"
    private const val KEY_LAST_DHIKR_IDX = "last_dhikr_idx"
    private const val KEY_LAST_MOTIVATION_IDX = "last_motivation_idx"
    private const val KEY_NEXT_PERIODIC_AT_MS = "next_periodic_at_ms"
    private const val KEY_LAST_SENT_AT_MS = "last_sent_at_ms"
    private const val KEY_LAST_FAILURE_REASON = "last_failure_reason"
    private const val MAX_INBOX = 60

    const val CHANNEL_DAILY = "study_daily_tasks"
    const val CHANNEL_SCHEDULE = "study_schedule"
    const val CHANNEL_ALERTS = "study_alerts"
    const val CHANNEL_DHIKR = "study_dhikr_motivation"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val ACTION_MORNING_REMINDER = "com.example.action.STUDY_MORNING_REMINDER"
    const val ACTION_EVENING_REMINDER = "com.example.action.STUDY_EVENING_REMINDER"
    const val ACTION_PERIODIC_DHIKR = "com.example.action.STUDY_PERIODIC_DHIKR"
    const val ACTION_QUICK_TEST = "com.example.action.STUDY_QUICK_TEST"

    private const val ALARM_MORNING_REQ = 5501
    private const val ALARM_EVENING_REQ = 5502
    private const val ALARM_PERIODIC_REQ = 5503
    private const val ALARM_QUICK_TEST_REQ = 5504
    private const val JOB_ID = 5412
    private const val CHECK_INTERVAL_MS = 15L * 60L * 1000L // Every 15 min (Android JobScheduler minimum) backup check
    private val EXAM_MILESTONES = setOf(100L, 60L, 30L, 14L, 7L, 3L, 1L)

    // Curated rich pools so notifications stay uplifting, authentic, and varied.
    private val SALAWAT_POOL = listOf(
        "صلِّ على النبي ﷺ" to "اللهم صلِّ وسلّم وبارك على نبينا محمد ﷺ — تذكّر أن من صلى عليّ صلاةً صلى الله عليه بها عشراً.",
        "عِطر لسانك بالصلاة على الحبيب ﷺ" to "اللهم صلِّ على محمد وعلى آل محمد كما صليت على إبراهيم وعلى آل إبراهيم إنك حميد مجيد.",
        "دقيقة طمأنينة ﷺ" to "صلِّ على سيدنا محمد ﷺ عشر مرات الآن، يبارك الله لك في وقتك ومذاكرتك.",
        "نور يومك ﷺ" to "«أكثروا عليّ من الصلاة» — اللهم صلِّ وسلّم على نبينا محمد عدد ما ذكره الذاكرون.",
        "استراحة مباركة ﷺ" to "خُذ نفساً عميقاً وصلِّ على النبي ﷺ: اللهم صلِّ وسلّم على خير الأنام محمد.",
        "سبب لتفريج الهم ﷺ" to "قال ﷺ: «إذن تُكفى همّك ويُغفر ذنبك» — صلِّ على النبي محمد ﷺ.",
        "صلِّ على الحبيب المصطفى ﷺ" to "اللهم صلِّ على سيدنا محمد الفاتح لما أُغلق، وافتح لنا أبواب الفهم والتوفيق.",
        "بركة في العلم والوقت ﷺ" to "صلِّ على النبي ﷺ قبل أن تكمل درسك القادم، فذكره يشرح الصدر وييسّر الفهم.",
        "هدية سريعة لقلبك ﷺ" to "اللهم صلِّ وسلّم وزد وبارك على نبينا محمد وعلى آله وصحبه أجمعين.",
        "اجعل لسانك رطباً ﷺ" to "صلاة على النبي ﷺ الآن تملأ صفحتك نوراً وتجلب لك السكينة في المذاكرة.",
    )

    private val DHIKR_POOL = listOf(
        "أذكار سريعة تطمئن القلب" to "سبحان الله • الحمد لله • لا إله إلا الله • الله أكبر — كررها ثلاثاً بيقين.",
        "استغفار يفتح الأبواب" to "أستغفر الله العظيم الذي لا إله إلا هو الحي القيوم وأتوب إليه.",
        "دعاء الفهم والحفظ" to "اللهم إني أسألك علماً نافعاً، ورزقاً طيباً، وعملاً متقبلاً، وفهماً سريعاً.",
        "كنز من كنوز الجنة" to "لا حول ولا قوة إلا بالله العلي العظيم — توكّل على الله في كل خطوة.",
        "دعاء تيسير الصعب" to "اللهم لا سهل إلا ما جعلته سهلاً، وأنت تجعل الحزن إذا شئت سهلاً.",
        "دعاء بداية المذاكرة" to "رب اشرح لي صدري ويسّر لي أمري واحلل عقدة من لساني يفقهوا قولي.",
        "كلمتان خفيفتان على اللسان" to "سبحان الله وبحمده، سبحان الله العظيم — ثقيلتان في الميزان حبيبتان للرحمن.",
        "دعاء التوفيق والتركيز" to "اللهم افتح عليّ فتوح العارفين، وذكّرني ما نسيت، وعلّمني ما جهلت.",
        "الذكر المضاعف" to "سبحان الله وبحمده عدد خلقه ورضا نفسه وزنة عرشه ومداد كلماته.",
        "حسبي الله لا إله إلا هو" to "حسبي الله لا إله إلا هو عليه توكلت وهو رب العرش العظيم — تكفيك ما أهمّك.",
        "يا حي يا قيوم" to "يا حي يا قيوم برحمتك أستغيث، أصلح لي شأني كله ولا تكلني إلى نفسي طرفة عين.",
        "تهليل يشرح الصدر" to "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير.",
        "دعاء استيداع العلم" to "اللهم إني أستودعك ما قرأت وما حفظت وما فهمت فردّه إليّ عند حاجتي إليه.",
        "سيد الاستغفار بإيجاز" to "رب اغفر لي ولوالديّ وللمؤمنين يوم يقوم الحساب — اللهم وفقنا لما تحب وترضى.",
    )

    private val MOTIVATION_POOL = listOf(
        "خطوة صغيرة تصنع فارقاً كبيراً" to "لا تنتظر أن تكون مستعداً 100% — ابدأ الآن بدرس واحد أو 20 دقيقة تركيز فقط.",
        "أنت أقرب مما تتخيل!" to "كل صفحة تنجزها اليوم تخفف عنك ضغط ليلة الامتحان وتقربك من حلمك.",
        "التعب يزول والنجاح يبقى" to "تخيّل لحظة ظهور نتيجتك وفرحة أهلك بك — تلك اللحظة تستحق كل مجهود الآن.",
        "قاعدة الـ 25 دقيقة" to "افتح مؤقت التركيز لجلسة واحدة قصيرة؛ البداية هي أصعب جزء وبعدها ستنطلق!",
        "لا تقارن نفسك بغيرك" to "نافس نسختك بالأمس: إن أنجزت اليوم أكثر مما أنجزت أمس فأنت في الطريق الصحيح.",
        "استراحة ذكية لا تعني التوقف" to "اشرب كوب ماء، استنشق هواءً نقياً، ثم عد بتركيز مضاعف لأهم نقطة في درسك.",
        "حلمك يستحق الاستمرار" to "المتفوق ليس عبقرياً بلا تعب، بل طالب عادي واصل المذاكرة حين توقف الآخرون.",
        "تراكم قليل ينتهي بخطة" to "اختر أصعب درس مؤجّل الآن واقسمه لنصفين؛ ستتفاجأ كم هو أسهل مما تصورت!",
        "انضباطك اليوم هو حريتك غداً" to "ساعات المذاكرة الهادئة الآن هي التي تمنحك الثقة الكاملة داخل لجنة الامتحان.",
        "ثق بقدراتك!" to "تذكّر كل الصعاب التي تجاوزتها من قبل — ما أمامك الآن أسهل بكثير بجهدك وتوكلك على الله.",
        "التكرار يصنع الإتقان" to "مراجعة 10 دقائق لما ذاكرته بالأمس تثبّت المعلومة أضعاف قراءتها مرة واحدة طويلة.",
        "ركّز على التقدّم لا الكمال" to "إنجاز 70% من جدولك اليوم أفضل بألف مرة من انتظار خطة مثالية لا تبدأ أبداً.",
        "استعن بالله ولا تعجز" to "اجعل نيتك طلب العلم النافع، وابذل أقصى ما عندك واترك النتيجة على الكريم.",
        "مستقبلك يُكتب الآن" to "كل سؤال تحلّه اليوم هو درجة محفوظة بإذن الله في رصيدك يوم الامتحان.",
        "لا تستسلم للحظة فتور" to "الفتور طبيعي؛ خفّف الوتيرة قليلاً لكن لا تطفئ الشعلة — جلسة خفيفة تحفظ استمرارك!",
        "أنت قدها وزيادة" to "نفّس عن توترك، نظّم مكتبك لدقيقة، وابدأ بأسهل فقرة لتستعيد حماسك فوراً.",
    )

    private val _prefs = MutableStateFlow(StudyNotificationPrefs())
    val prefs: StateFlow<StudyNotificationPrefs> = _prefs.asStateFlow()

    private val _inbox = MutableStateFlow<List<StudyNotificationItem>>(emptyList())
    val inbox: StateFlow<List<StudyNotificationItem>> = _inbox.asStateFlow()

    private val _digest = MutableStateFlow(StudyDigestSnapshot())
    val digest: StateFlow<StudyDigestSnapshot> = _digest.asStateFlow()

    private val _diagnostics = MutableStateFlow(NotificationDiagnosticStatus())
    val diagnostics: StateFlow<NotificationDiagnosticStatus> = _diagnostics.asStateFlow()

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
            refreshDiagnostics(app)
        }
    }

    fun isChannelEnabled(context: Context, channelId: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return true
        val ch = mgr.getNotificationChannel(channelId) ?: return true
        return ch.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun refreshDiagnostics(context: Context): NotificationDiagnosticStatus {
        val app = context.applicationContext
        val sp = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val disabled = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val channels = listOf(
                CHANNEL_DAILY to "المهام اليومية",
                CHANNEL_SCHEDULE to "الجدول",
                CHANNEL_ALERTS to "التركيز والامتحان",
                CHANNEL_DHIKR to "الأذكار والتحفيز",
            )
            for ((id, label) in channels) {
                val ch = mgr?.getNotificationChannel(id)
                if (ch != null && ch.importance == NotificationManager.IMPORTANCE_NONE) {
                    disabled += label
                }
            }
        }
        val jobScheduled = runCatching {
            val scheduler = app.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            scheduler?.getPendingJob(JOB_ID) != null
        }.getOrDefault(false)
        val status = NotificationDiagnosticStatus(
            permissionGranted = hasNotificationPermission(app),
            channelsEnabled = disabled.isEmpty(),
            disabledChannelNames = disabled,
            ignoringBatteryOpt = isIgnoringBatteryOptimizations(app),
            jobScheduled = jobScheduled,
            nextPeriodicAtMs = sp.getLong(KEY_NEXT_PERIODIC_AT_MS, 0L),
            lastSentAtMs = sp.getLong(KEY_LAST_SENT_AT_MS, 0L),
            lastFailureReason = sp.getString(KEY_LAST_FAILURE_REASON, "").orEmpty(),
        )
        _diagnostics.value = status
        return status
    }

    private fun recordDeliveryResult(context: Context, ok: Boolean, failureReason: String = "") {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val ed = sp.edit()
        if (ok) {
            ed.putLong(KEY_LAST_SENT_AT_MS, System.currentTimeMillis())
            ed.putString(KEY_LAST_FAILURE_REASON, "")
        } else if (failureReason.isNotBlank()) {
            ed.putString(KEY_LAST_FAILURE_REASON, failureReason)
        }
        ed.apply()
        refreshDiagnostics(context)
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

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        } else {
            Intent(Settings.ACTION_SETTINGS)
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
            enableVibration(true)
            setShowBadge(true)
        }
        val schedule = NotificationChannel(
            CHANNEL_SCHEDULE,
            "مواعيد الجدول والدروس",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "تنبيهات حصص جدول المذاكرة وسلسلة الاستمرار"
            enableVibration(true)
            setShowBadge(true)
        }
        val alerts = NotificationChannel(
            CHANNEL_ALERTS,
            "التركيز والامتحانات",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "إشعار انتهاء مؤقت التركيز والعد التنازلي للامتحان"
            enableVibration(true)
            enableLights(true)
            setShowBadge(true)
        }
        val dhikr = NotificationChannel(
            CHANNEL_DHIKR,
            "أذكار وصلِّ على النبي وتحفيز",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "تذكيرات دورية بالأذكار والصلاة على النبي ﷺ ورسائل تحفيزية متنوعة للمذاكرة"
            enableVibration(true)
            setShowBadge(true)
        }
        mgr.createNotificationChannels(listOf(daily, schedule, alerts, dhikr))
    }

    fun updatePrefs(context: Context, transform: (StudyNotificationPrefs) -> StudyNotificationPrefs) {
        ensureInitialized(context)
        val updated = transform(_prefs.value)
        _prefs.value = updated
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_PREFS_JSON, encodePrefs(updated).toString())
            .apply()
        schedulePeriodicReminders(context, forceReschedule = true)
    }

    fun syncLiveDigest(context: Context, snapshot: StudyDigestSnapshot) {
        ensureInitialized(context)
        _digest.value = snapshot
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_DIGEST_JSON, encodeDigest(snapshot).toString())
            .apply()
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
        if (!hasNotificationPermission(context)) {
            recordDeliveryResult(context, false, "إذن الإشعارات غير مفعّل من إعدادات الهاتف")
            return false
        }
        if (!isChannelEnabled(context, channelId)) {
            recordDeliveryResult(context, false, "قناة هذا الإشعار مكتومة أو موقوفة في إعدادات الهاتف")
            return false
        }
        val posted = runCatching {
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
            val smallIconRes = R.drawable.ic_stat_baccalaureate
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(smallIconRes)
                .setColor(
                    when (channelId) {
                        CHANNEL_DHIKR -> 0xFF0F766E.toInt()
                        else -> 0xFF3730A3.toInt()
                    },
                )
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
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
        }.onFailure { err ->
            android.util.Log.w("StudyNotifications", "Failed to post notification: ${err.message}", err)
            recordDeliveryResult(context, false, err.message ?: "خطأ في النظام عند عرض الإشعار")
        }.getOrDefault(false)
        if (posted) {
            recordDeliveryResult(context, true)
        }
        return posted
    }

    private fun pickNextRotatingMessage(context: Context, allowDhikr: Boolean, allowMotivation: Boolean): Triple<StudyNotifCategory, String, String>? {
        val kinds = buildList {
            if (allowDhikr) {
                add("SALAWAT")
                add("DHIKR")
            }
            if (allowMotivation) {
                add("MOTIVATION")
            }
        }
        if (kinds.isEmpty()) return null
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val counter = sp.getInt(KEY_ROTATE_COUNTER, 0)
        val chosenKind = kinds[counter % kinds.size]
        val editor = sp.edit().putInt(KEY_ROTATE_COUNTER, counter + 1)

        return when (chosenKind) {
            "SALAWAT" -> {
                val lastIdx = sp.getInt(KEY_LAST_SALAWAT_IDX, -1)
                val nextIdx = pickNonRepeatingIndex(SALAWAT_POOL.size, lastIdx)
                editor.putInt(KEY_LAST_SALAWAT_IDX, nextIdx).apply()
                val (t, b) = SALAWAT_POOL[nextIdx]
                Triple(StudyNotifCategory.DHIKR, t, b)
            }
            "DHIKR" -> {
                val lastIdx = sp.getInt(KEY_LAST_DHIKR_IDX, -1)
                val nextIdx = pickNonRepeatingIndex(DHIKR_POOL.size, lastIdx)
                editor.putInt(KEY_LAST_DHIKR_IDX, nextIdx).apply()
                val (t, b) = DHIKR_POOL[nextIdx]
                Triple(StudyNotifCategory.DHIKR, t, b)
            }
            else -> {
                val lastIdx = sp.getInt(KEY_LAST_MOTIVATION_IDX, -1)
                val nextIdx = pickNonRepeatingIndex(MOTIVATION_POOL.size, lastIdx)
                editor.putInt(KEY_LAST_MOTIVATION_IDX, nextIdx).apply()
                val (t, b) = MOTIVATION_POOL[nextIdx]
                Triple(StudyNotifCategory.MOTIVATION, t, b)
            }
        }
    }

    private fun pickNonRepeatingIndex(size: Int, lastIdx: Int): Int {
        if (size <= 1) return 0
        val offset = 1 + ((System.currentTimeMillis() / 17L).toInt().and(0x7fffffff) % (size - 1))
        return ((lastIdx.coerceAtLeast(0)) + offset) % size
    }

    fun sendDhikrOrMotivationNow(context: Context): Boolean {
        ensureInitialized(context)
        val p = _prefs.value
        val picked = pickNextRotatingMessage(
            context = context,
            allowDhikr = p.dhikrEnabled || (!p.dhikrEnabled && !p.motivationEnabled),
            allowMotivation = p.motivationEnabled || (!p.dhikrEnabled && !p.motivationEnabled),
        ) ?: return false
        val (cat, title, body) = picked
        val target = if (cat == StudyNotifCategory.MOTIVATION) "FOCUS" else "HOME"
        addInboxItem(context, title, body, cat, target)
        return postSystemNotification(
            context = context,
            channelId = CHANNEL_DHIKR,
            notifId = 6200 + (System.currentTimeMillis() % 5).toInt(),
            title = title,
            body = body,
            targetTabName = target,
        )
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
        val body = "سيصلك باستمرار تذكير بالأذكار والصلاة على النبي ﷺ ورسائل تحفيزية ومهامك الدراسية حتى والتطبيق مغلق."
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

    /**
     * Schedules a real background AlarmManager test firing in [delaySeconds] seconds
     * so the student can close the app and confirm OS delivery works reliably.
     */
    fun scheduleQuickTestAlarm(context: Context, delaySeconds: Int = 10): Boolean {
        ensureInitialized(context)
        val app = context.applicationContext
        val alarmMgr = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val intent = Intent(app, StudyReminderReceiver::class.java).apply {
            action = ACTION_QUICK_TEST
        }
        val pi = PendingIntent.getBroadcast(
            app,
            ALARM_QUICK_TEST_REQ,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val triggerAt = System.currentTimeMillis() + (delaySeconds.coerceIn(5, 60) * 1000L)
        return runCatching {
            alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            true
        }.onFailure { err ->
            android.util.Log.w("StudyNotifications", "Failed to schedule quick test alarm", err)
            recordDeliveryResult(app, false, "تعذر جدولة منبه الاختبار: ${err.message.orEmpty()}")
        }.getOrDefault(false)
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

    /**
     * Schedules always-on Doze-safe alarms (daily morning/evening + periodic Dhikr/Salawat/Motivation)
     * plus a persistent `JobScheduler` backup so reminders keep arriving even after closing the app
     * or rebooting the device.
     */
    fun schedulePeriodicReminders(context: Context, forceReschedule: Boolean = false) {
        ensureInitialized(context)
        val app = context.applicationContext
        val p = _prefs.value
        scheduleDailyAlarms(app, p)
        scheduleNextPeriodicDhikrAlarm(app, p)
        runCatching {
            val scheduler = app.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            if (forceReschedule) {
                scheduler.cancel(JOB_ID)
            } else if (scheduler.getPendingJob(JOB_ID) != null) {
                refreshDiagnostics(app)
                return
            }
            val component = ComponentName(app, StudyNotificationJobService::class.java)
            val job = JobInfo.Builder(JOB_ID, component)
                .setPeriodic(CHECK_INTERVAL_MS)
                .setPersisted(true)
                .setRequiresBatteryNotLow(false)
                .build()
            val result = scheduler.schedule(job)
            if (result != JobScheduler.RESULT_SUCCESS) {
                android.util.Log.w("StudyNotifications", "JobScheduler.schedule returned failure code=$result")
            }
        }
        refreshDiagnostics(app)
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

    private fun scheduleNextPeriodicDhikrAlarm(context: Context, prefs: StudyNotificationPrefs) {
        val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val intent = Intent(context, StudyReminderReceiver::class.java).apply {
            action = ACTION_PERIODIC_DHIKR
        }
        val pi = PendingIntent.getBroadcast(
            context,
            ALARM_PERIODIC_REQ,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (!prefs.dhikrEnabled && !prefs.motivationEnabled) {
            alarmMgr.cancel(pi)
            sp.edit().putLong(KEY_NEXT_PERIODIC_AT_MS, 0L).apply()
            return
        }
        val intervalMs = prefs.periodicIntervalMinutes.coerceIn(15, 360) * 60_000L
        var triggerAtMs = System.currentTimeMillis() + intervalMs
        if (prefs.quietHoursEnabled) {
            val cal = Calendar.getInstance().apply { timeInMillis = triggerAtMs }
            val hr = cal.get(Calendar.HOUR_OF_DAY)
            if (hr in 0..5) {
                cal.set(Calendar.HOUR_OF_DAY, 6)
                cal.set(Calendar.MINUTE, 15)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                triggerAtMs = cal.timeInMillis
            }
        }
        runCatching {
            alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            sp.edit().putLong(KEY_NEXT_PERIODIC_AT_MS, triggerAtMs).apply()
        }.onFailure { err ->
            android.util.Log.w("StudyNotifications", "Failed to schedule periodic alarm", err)
            recordDeliveryResult(context, false, "تعذر جدولة التذكير الدوري")
        }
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
        val nowMs = System.currentTimeMillis()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val today = todayKey()
        val isQuietNow = p.quietHoursEnabled && hour in 0..5

        // 0. Periodic Dhikr / Salawat / Motivation reminder (works completely offline & closed!)
        if ((p.dhikrEnabled || p.motivationEnabled) && !isQuietNow) {
            val intervalMs = p.periodicIntervalMinutes.coerceIn(15, 360) * 60_000L
            val lastSent = sp.getLong(KEY_LAST_PERIODIC_SENT_MS, 0L)
            val isDue = forcedAction == ACTION_PERIODIC_DHIKR || (nowMs - lastSent) >= (intervalMs - 90_000L)
            if (isDue) {
                pickNextRotatingMessage(context, p.dhikrEnabled, p.motivationEnabled)?.let { (cat, title, body) ->
                    val target = if (cat == StudyNotifCategory.MOTIVATION) "FOCUS" else "HOME"
                    val rotId = 6200 + (sp.getInt(KEY_ROTATE_COUNTER, 0) % 4)
                    val posted = postSystemNotification(
                        context = context,
                        channelId = CHANNEL_DHIKR,
                        notifId = rotId,
                        title = title,
                        body = body,
                        targetTabName = target,
                    )
                    // Only burn the interval slot if Android actually accepted and showed the notification.
                    if (posted) {
                        addInboxItem(context, title, body, cat, target)
                        sp.edit().putLong(KEY_LAST_PERIODIC_SENT_MS, nowMs).apply()
                    }
                }
            }
        }

        // 1. Morning daily tasks + backlog reminder
        val morningDue = forcedAction == ACTION_MORNING_REMINDER || hour in p.morningHour..(p.morningHour + 4)
        if (p.dailyEnabled && morningDue) {
            if (sp.getString(KEY_LAST_MORNING_DAY, "") != today) {
                val (title, body) = buildMorningMessage(d)
                val posted = postSystemNotification(
                    context = context,
                    channelId = CHANNEL_DAILY,
                    notifId = 6101,
                    title = title,
                    body = body,
                    targetTabName = "BACKLOG",
                )
                if (posted) {
                    addInboxItem(context, title, body, StudyNotifCategory.TASK, "BACKLOG")
                    sp.edit().putString(KEY_LAST_MORNING_DAY, today).apply()
                }
            }
        }

        // 2. Evening progress + streak saver reminder
        val eveningDue = forcedAction == ACTION_EVENING_REMINDER || hour in p.eveningHour..(p.eveningHour + 3)
        if ((p.eveningEnabled || p.streakEnabled) && eveningDue) {
            if (sp.getString(KEY_LAST_EVENING_DAY, "") != today) {
                val (title, body) = buildEveningMessage(d)
                val posted = postSystemNotification(
                    context = context,
                    channelId = CHANNEL_SCHEDULE,
                    notifId = 6102,
                    title = title,
                    body = body,
                    targetTabName = "FOCUS",
                )
                if (posted) {
                    addInboxItem(context, title, body, StudyNotifCategory.STREAK, "FOCUS")
                    sp.edit().putString(KEY_LAST_EVENING_DAY, today).apply()
                }
            }
        }

        // 3. Exam countdown milestone reminder
        if (p.examCountdownEnabled && d.examDaysLeft in EXAM_MILESTONES) {
            if (sp.getLong(KEY_LAST_EXAM_MILESTONE, -1L) != d.examDaysLeft) {
                val title = "متبقي ${d.examDaysLeft} يوم على الامتحان!"
                val body = "ركّز اليوم على الدروس ذات الأولوية العالية (${d.highPriorityCount} درس). كل ساعة اليوم تصنع فرقاً!"
                val posted = postSystemNotification(
                    context = context,
                    channelId = CHANNEL_ALERTS,
                    notifId = 6103,
                    title = title,
                    body = body,
                    targetTabName = "BACKLOG",
                    highPriority = true,
                )
                if (posted) {
                    addInboxItem(context, title, body, StudyNotifCategory.EXAM, "BACKLOG")
                    sp.edit().putLong(KEY_LAST_EXAM_MILESTONE, d.examDaysLeft).apply()
                }
            }
        }
    }

    class StudyReminderReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            val action = intent?.action ?: return
            val app = context.applicationContext
            val pendingResult = goAsync()
            Thread {
                try {
                    createChannels(app)
                    when (action) {
                        Intent.ACTION_BOOT_COMPLETED,
                        Intent.ACTION_MY_PACKAGE_REPLACED,
                        Intent.ACTION_TIME_CHANGED,
                        Intent.ACTION_TIMEZONE_CHANGED,
                        -> {
                            schedulePeriodicReminders(app, forceReschedule = true)
                            FocusTimerService.rearmAlarmIfRunning(app)
                        }

                        ACTION_QUICK_TEST -> {
                            ensureInitialized(app)
                            val title = "نجح إشعار الخلفية التلقائي"
                            val body = "ممتاز! النظام يقبل جدولة وإرسال التذكيرات والأذكار حتى والتطبيق مغلق تماماً."
                            addInboxItem(app, title, body, StudyNotifCategory.SYSTEM, "HOME")
                            postSystemNotification(
                                context = app,
                                channelId = CHANNEL_ALERTS,
                                notifId = 6098,
                                title = title,
                                body = body,
                                targetTabName = "HOME",
                                highPriority = true,
                            )
                        }

                        ACTION_MORNING_REMINDER,
                        ACTION_EVENING_REMINDER,
                        ACTION_PERIODIC_DHIKR,
                        -> {
                            evaluateAndDispatchDueReminders(app, forcedAction = action)
                            schedulePeriodicReminders(app)
                        }
                    }
                } finally {
                    pendingResult.finish()
                }
            }.start()
        }
    }

    class StudyNotificationJobService : JobService() {
        override fun onStartJob(params: JobParameters?): Boolean {
            val app = applicationContext
            Thread {
                runCatching {
                    evaluateAndDispatchDueReminders(app)
                    schedulePeriodicReminders(app)
                }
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
        put("dhikrEnabled", p.dhikrEnabled)
        put("motivationEnabled", p.motivationEnabled)
        put("periodicIntervalMinutes", p.periodicIntervalMinutes)
        put("quietHoursEnabled", p.quietHoursEnabled)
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
                dhikrEnabled = j.optBoolean("dhikrEnabled", true),
                motivationEnabled = j.optBoolean("motivationEnabled", true),
                periodicIntervalMinutes = j.optInt("periodicIntervalMinutes", 60).coerceIn(15, 360),
                quietHoursEnabled = j.optBoolean("quietHoursEnabled", true),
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
