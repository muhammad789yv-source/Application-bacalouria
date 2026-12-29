package com.example.utils

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * خدمة خلفية لمؤقت التركيز (بومودورو) تضمن استمرار المؤقت وإظهار العد التنازلي الحي
 * في شريط الإشعارات حتى لو خرج الطالب من التطبيق أو أغلق الشاشة، مع أزرار تحكم فورية
 * وتنبيه تلقائي عند الانتهاء.
 */
class FocusTimerService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val completionRunnable = Runnable {
        handleTimerFinished(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel(this)
        when (intent?.action) {
            ACTION_PAUSE -> {
                val cur = FocusTimerStore.hydrate(this)
                if (cur.running) {
                    val rem = cur.effectiveRemainingMs()
                    val paused = cur.copy(
                        running = false,
                        endAtMs = 0L,
                        remainingMsPaused = rem,
                    )
                    FocusTimerStore.save(this, paused)
                    cancelFinishAlarm(this)
                    handler.removeCallbacks(completionRunnable)
                    updateForegroundNotification(paused)
                }
            }

            ACTION_RESUME -> {
                val cur = FocusTimerStore.hydrate(this)
                val rem = cur.effectiveRemainingMs().takeIf { it > 1_000L } ?: cur.totalMs
                val endAt = System.currentTimeMillis() + rem
                val resumed = cur.copy(
                    running = true,
                    endAtMs = endAt,
                    remainingMsPaused = rem,
                )
                FocusTimerStore.save(this, resumed)
                scheduleFinishAlarm(this, endAt)
                armHandler(rem)
                updateForegroundNotification(resumed)
            }

            ACTION_STOP -> {
                val cur = FocusTimerStore.hydrate(this)
                FocusTimerStore.save(
                    this,
                    cur.copy(
                        running = false,
                        endAtMs = 0L,
                        remainingMsPaused = cur.totalMs,
                    ),
                )
                cancelFinishAlarm(this)
                handler.removeCallbacks(completionRunnable)
                stopSelfClean()
                return START_NOT_STICKY
            }

            else -> {
                val cur = FocusTimerStore.hydrate(this)
                if (!cur.running || cur.endAtMs <= 0L) {
                    cancelFinishAlarm(this)
                    handler.removeCallbacks(completionRunnable)
                    stopSelfClean()
                    return START_NOT_STICKY
                }
                val rem = cur.effectiveRemainingMs()
                if (rem <= 0L) {
                    handleTimerFinished(this)
                    return START_NOT_STICKY
                }
                scheduleFinishAlarm(this, cur.endAtMs)
                armHandler(rem)
                updateForegroundNotification(cur)
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val cur = FocusTimerStore.hydrate(this)
        if (cur.running && cur.endAtMs > System.currentTimeMillis()) {
            scheduleFinishAlarm(this, cur.endAtMs)
            updateForegroundNotification(cur)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(completionRunnable)
        super.onDestroy()
    }

    private fun armHandler(remainingMs: Long) {
        handler.removeCallbacks(completionRunnable)
        handler.postDelayed(completionRunnable, remainingMs.coerceAtLeast(250L))
    }

    private fun updateForegroundNotification(state: FocusTimerStore.State) {
        val notification = buildOngoingNotification(this, state)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIF_ID_ONGOING,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NOTIF_ID_ONGOING, notification)
            }
        }.onFailure {
            // Fallback to posting a regular notification if FGS start is restricted by OEM policy.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                runCatching {
                    NotificationManagerCompat.from(this).notify(NOTIF_ID_ONGOING, notification)
                }
            }
        }
    }

    private fun stopSelfClean() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        runCatching { NotificationManagerCompat.from(this).cancel(NOTIF_ID_ONGOING) }
        stopSelf()
    }

    class FinishReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            if (intent?.action == ACTION_TIMER_FINISHED) {
                handleTimerFinished(context)
            }
        }
    }

    class ActionReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            when (intent?.action) {
                ACTION_PAUSE -> pause(context)
                ACTION_RESUME -> resume(context)
                ACTION_STOP -> stopAndReset(context)
            }
        }
    }

    companion object {
        const val CHANNEL_FOCUS_LIVE = "focus_timer_live"
        const val NOTIF_ID_ONGOING = 6101
        private const val ALARM_REQ_FINISH = 6102

        const val ACTION_START = "com.example.action.FOCUS_START"
        const val ACTION_PAUSE = "com.example.action.FOCUS_PAUSE"
        const val ACTION_RESUME = "com.example.action.FOCUS_RESUME"
        const val ACTION_STOP = "com.example.action.FOCUS_STOP"
        const val ACTION_TIMER_FINISHED = "com.example.action.FOCUS_FINISHED"

        fun start(context: Context, state: FocusTimerStore.State) {
            FocusTimerStore.save(context, state)
            scheduleFinishAlarm(context, state.endAtMs)
            dispatchService(context, ACTION_START)
        }

        fun pause(context: Context) {
            val cur = FocusTimerStore.load(context)
            val rem = cur.effectiveRemainingMs()
            val paused = cur.copy(running = false, endAtMs = 0L, remainingMsPaused = rem)
            FocusTimerStore.save(context, paused)
            cancelFinishAlarm(context)
            dispatchService(context, ACTION_PAUSE)
        }

        fun resume(context: Context) {
            val cur = FocusTimerStore.load(context)
            val rem = cur.effectiveRemainingMs().takeIf { it > 1_000L } ?: cur.totalMs
            val resumed = cur.copy(
                running = true,
                endAtMs = System.currentTimeMillis() + rem,
                remainingMsPaused = rem,
            )
            FocusTimerStore.save(context, resumed)
            scheduleFinishAlarm(context, resumed.endAtMs)
            dispatchService(context, ACTION_RESUME)
        }

        fun stopAndReset(context: Context, mode: FocusTimerMode? = null, minutes: Int? = null) {
            val cur = FocusTimerStore.load(context)
            val targetMode = mode ?: cur.mode
            val targetMinutes = (minutes ?: cur.minutes).coerceIn(1, 180)
            FocusTimerStore.save(
                context,
                cur.copy(
                    running = false,
                    endAtMs = 0L,
                    mode = targetMode,
                    minutes = targetMinutes,
                    remainingMsPaused = targetMinutes * 60_000L,
                ),
            )
            cancelFinishAlarm(context)
            runCatching {
                context.applicationContext.stopService(
                    Intent(context.applicationContext, FocusTimerService::class.java),
                )
            }
            runCatching {
                NotificationManagerCompat.from(context.applicationContext).cancel(NOTIF_ID_ONGOING)
            }
        }

        fun syncOnAppForeground(context: Context) {
            val cur = FocusTimerStore.hydrate(context)
            if (cur.running && cur.endAtMs > 0L) {
                if (System.currentTimeMillis() >= cur.endAtMs) {
                    handleTimerFinished(context)
                } else {
                    scheduleFinishAlarm(context, cur.endAtMs)
                    dispatchService(context, ACTION_START)
                }
            }
        }

        fun rearmAlarmIfRunning(context: Context) {
            val cur = FocusTimerStore.hydrate(context)
            if (!cur.running || cur.endAtMs <= 0L) return
            if (System.currentTimeMillis() >= cur.endAtMs) {
                handleTimerFinished(context)
            } else {
                scheduleFinishAlarm(context, cur.endAtMs)
            }
        }

        private fun dispatchService(context: Context, action: String) {
            val app = context.applicationContext
            val intent = Intent(app, FocusTimerService::class.java).apply {
                this.action = action
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    (action == ACTION_START || action == ACTION_RESUME)
                ) {
                    ContextCompat.startForegroundService(app, intent)
                } else {
                    app.startService(intent)
                }
            }
        }

        fun handleTimerFinished(context: Context) {
            val app = context.applicationContext
            val cur = FocusTimerStore.hydrate(app)
            if (cur.endAtMs <= 0L && !cur.running) return
            if (cur.endAtMs > 0L && cur.endAtMs == cur.lastCompletedEndAtMs) return

            val finishedEndAt = cur.endAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
            val shouldLogFocus = cur.mode == FocusTimerMode.FOCUS
            val subject = cur.subject.ifBlank { "عام" }
            val minutes = cur.minutes.toLong().coerceAtLeast(1L)

            FocusTimerStore.save(
                app,
                cur.copy(
                    running = false,
                    endAtMs = 0L,
                    remainingMsPaused = cur.totalMs,
                    lastCompletedEndAtMs = finishedEndAt,
                    pendingLogReady = shouldLogFocus,
                    pendingLogSubject = if (shouldLogFocus) subject else "",
                    pendingLogMinutes = if (shouldLogFocus) minutes else 0L,
                    pendingLogLesson = if (shouldLogFocus) cur.lesson else "",
                ),
            )
            cancelFinishAlarm(app)
            runCatching {
                NotificationManagerCompat.from(app).cancel(NOTIF_ID_ONGOING)
            }
            runCatching {
                app.stopService(Intent(app, FocusTimerService::class.java))
            }

            if (shouldLogFocus) {
                StudyNotificationManager.notifyFocusComplete(app, subject, minutes)
            } else {
                notifyBreakFinished(app, cur.mode)
            }
        }

        private fun notifyBreakFinished(context: Context, mode: FocusTimerMode) {
            StudyNotificationManager.createChannels(context)
            if (!StudyNotificationManager.hasNotificationPermission(context)) return
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(StudyNotificationManager.EXTRA_OPEN_TAB, "FOCUS")
            }
            val openPending = PendingIntent.getActivity(
                context,
                6109,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, StudyNotificationManager.CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_baccalaureate)
                .setColor(0xFF0F766E.toInt())
                .setContentTitle("انتهت ${mode.labelAr}")
                .setContentText("حان وقت العودة لجلسة تركيز جديدة!")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openPending)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            runCatching { NotificationManagerCompat.from(context).notify(6109, notification) }
        }

        private fun scheduleFinishAlarm(context: Context, endAtMs: Long) {
            if (endAtMs <= System.currentTimeMillis()) return
            val app = context.applicationContext
            val alarm = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pending = finishPendingIntent(app)
            runCatching {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAtMs, pending)
            }
        }

        private fun cancelFinishAlarm(context: Context) {
            val app = context.applicationContext
            val alarm = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            runCatching { alarm.cancel(finishPendingIntent(app)) }
        }

        private fun finishPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, FinishReceiver::class.java).apply {
                action = ACTION_TIMER_FINISHED
            }
            return PendingIntent.getBroadcast(
                context,
                ALARM_REQ_FINISH,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_FOCUS_LIVE,
                "مؤقت التركيز المباشر",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "إشعار دائم يعرض العد التنازلي أثناء تشغيل مؤقت التركيز في الخلفية"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            mgr.createNotificationChannel(channel)
        }

        private fun buildOngoingNotification(
            context: Context,
            state: FocusTimerStore.State,
        ): Notification {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(StudyNotificationManager.EXTRA_OPEN_TAB, "FOCUS")
            }
            val openPending = PendingIntent.getActivity(
                context,
                6103,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val toggleAction = if (state.running) ACTION_PAUSE else ACTION_RESUME
            val toggleIntent = Intent(context, ActionReceiver::class.java).apply {
                action = toggleAction
            }
            val togglePending = PendingIntent.getBroadcast(
                context,
                if (state.running) 6104 else 6105,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val stopIntent = Intent(context, ActionReceiver::class.java).apply {
                action = ACTION_STOP
            }
            val stopPending = PendingIntent.getBroadcast(
                context,
                6106,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val subjectText = state.subject.ifBlank { state.mode.labelAr }
            val title = when {
                state.running && state.mode == FocusTimerMode.FOCUS -> "جلسة تركيز • $subjectText"
                state.running -> "${state.mode.labelAr} جارية"
                else -> "المؤقت متوقف مؤقتاً • $subjectText"
            }
            val remSec = (state.effectiveRemainingMs() / 1000L).toInt().coerceAtLeast(0)
            val body = if (state.lesson.isNotBlank()) {
                state.lesson
            } else if (state.running) {
                "المؤقت مستمر في الخلفية وسيصلك تنبيه عند الانتهاء"
            } else {
                "المتبقي: %02d:%02d".format(remSec / 60, remSec % 60)
            }

            val builder = NotificationCompat.Builder(context, CHANNEL_FOCUS_LIVE)
                .setSmallIcon(R.drawable.ic_stat_baccalaureate)
                .setColor(
                    if (state.mode == FocusTimerMode.FOCUS) 0xFF3730A3.toInt()
                    else 0xFF0F766E.toInt(),
                )
                .setContentTitle(title)
                .setContentText(body)
                .setOngoing(state.running)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(openPending)
                .addAction(
                    0,
                    if (state.running) "إيقاف مؤقت" else "استئناف",
                    togglePending,
                )
                .addAction(0, "إنهاء", stopPending)

            if (state.running && state.endAtMs > System.currentTimeMillis()) {
                builder
                    .setShowWhen(true)
                    .setWhen(state.endAtMs)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
            } else {
                builder.setShowWhen(false)
            }
            return builder.build()
        }
    }
}
