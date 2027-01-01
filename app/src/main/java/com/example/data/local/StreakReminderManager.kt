package com.example.data.local

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.util.todayKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

object StreakReminderManager {
    private const val CHANNEL_ID = "streak_daily_reminder"
    private const val NOTIFICATION_ID = 202501
    private const val PRIMARY_ALARM_REQUEST_CODE = 202502
    private const val LATE_ALARM_REQUEST_CODE = 202503
    private const val CONTENT_INTENT_REQUEST_CODE = 202504
    private const val ACTION_UPLOAD_REQUEST_CODE = 202505

    const val EXTRA_OPEN_UPLOAD = "extra_open_upload_from_reminder"
    const val EXTRA_IS_LATE_ALARM = "extra_is_late_alarm"
    const val LATE_ALARM_HOUR = 22
    const val LATE_ALARM_MINUTE = 30

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pengingat Api Streak",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Pengingat harian supaya api streak kenangan berdua tetap menyala."
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canScheduleLateAlarm(hour: Int, minute: Int): Boolean =
        hour < LATE_ALARM_HOUR || (hour == LATE_ALARM_HOUR && minute < 15)

    fun scheduleDaily(
        context: Context,
        hour: Int,
        minute: Int,
        secondEnabled: Boolean = true,
    ) {
        val appContext = context.applicationContext
        ensureChannel(appContext)
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return

        scheduleRepeatingAt(
            alarmManager = alarmManager,
            pendingIntent = buildAlarmPendingIntent(appContext, PRIMARY_ALARM_REQUEST_CODE, isLateAlarm = false),
            hour = hour,
            minute = minute,
        )

        val latePendingIntent = buildAlarmPendingIntent(appContext, LATE_ALARM_REQUEST_CODE, isLateAlarm = true)
        if (secondEnabled && canScheduleLateAlarm(hour, minute)) {
            scheduleRepeatingAt(
                alarmManager = alarmManager,
                pendingIntent = latePendingIntent,
                hour = LATE_ALARM_HOUR,
                minute = LATE_ALARM_MINUTE,
            )
        } else {
            alarmManager.cancel(latePendingIntent)
        }
    }

    fun syncSchedule(context: Context, prefs: LocalPrefsState) {
        if (prefs.reminderEnabled && hasNotificationPermission(context)) {
            scheduleDaily(
                context = context,
                hour = prefs.reminderHour,
                minute = prefs.reminderMinute,
                secondEnabled = prefs.reminderSecondEnabled,
            )
        } else if (!prefs.reminderEnabled) {
            cancel(context)
        }
    }

    private fun scheduleRepeatingAt(
        alarmManager: AlarmManager,
        pendingIntent: PendingIntent,
        hour: Int,
        minute: Int,
    ) {
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        // Inexact daily repeat requires zero restricted exact-alarm permissions (Play policy friendly)
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            next.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent,
        )
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(buildAlarmPendingIntent(appContext, PRIMARY_ALARM_REQUEST_CODE, isLateAlarm = false))
        alarmManager.cancel(buildAlarmPendingIntent(appContext, LATE_ALARM_REQUEST_CODE, isLateAlarm = true))
    }

    fun showReminderNotification(
        context: Context,
        isTest: Boolean = false,
        isLateAlarm: Boolean = false,
        streakCount: Int = 0,
        partnerName: String = "",
    ) {
        val appContext = context.applicationContext
        if (!hasNotificationPermission(appContext)) return
        ensureChannel(appContext)

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            appContext,
            CONTENT_INTENT_REQUEST_CODE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val uploadIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_UPLOAD, true)
        }
        val uploadActionIntent = PendingIntent.getActivity(
            appContext,
            ACTION_UPLOAD_REQUEST_CODE,
            uploadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val partnerSuffix = if (partnerName.isNotBlank()) " bersama $partnerName" else ""
        val title = when {
            isTest -> "Pengingat Streak Aktif 🔥"
            isLateAlarm && streakCount > 0 -> "Tinggal sebentar lagi! Api $streakCount hari hampir padam"
            isLateAlarm -> "Pengingat Malam · Jaga Streak Berdua"
            streakCount > 0 -> "Jangan padamkan $streakCount hari streak! 🔥"
            else -> "Jaga Api Streak Berdua 🔥"
        }
        val body = when {
            isTest -> "Pengingat harian sudah siap menjaga api streak$partnerSuffix agar tetap menyala."
            isLateAlarm -> "Sudah hampir tengah malam! Yuk unggah 1 momen kecil$partnerSuffix supaya api streak tetap utuh."
            else -> "Belum mencatat momen hari ini? Yuk abadikan 1 foto kenangan$partnerSuffix sebelum hari berganti."
        }

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (isLateAlarm) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addAction(0, "Unggah Sekarang", uploadActionIntent)
            .build()

        try {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked at runtime
        }
    }

    private fun buildAlarmPendingIntent(
        context: Context,
        requestCode: Int,
        isLateAlarm: Boolean,
    ): PendingIntent {
        val intent = Intent(context, StreakReminderReceiver::class.java).apply {
            putExtra(EXTRA_IS_LATE_ALARM, isLateAlarm)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class StreakReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val isLateAlarm = intent?.getBooleanExtra(StreakReminderManager.EXTRA_IS_LATE_ALARM, false) ?: false
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PinPreferences(appContext).getSnapshot()
                if (!prefs.reminderEnabled) return@launch
                if (prefs.reminderSkipIfDone && prefs.cachedLastUploadDate == todayKey()) {
                    // User already recorded a moment today — stay quiet!
                    return@launch
                }
                StreakReminderManager.showReminderNotification(
                    context = appContext,
                    isTest = false,
                    isLateAlarm = isLateAlarm,
                    streakCount = prefs.cachedStreakCount,
                    partnerName = prefs.cachedPartnerName,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class StreakReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PinPreferences(context.applicationContext).getSnapshot()
                if (prefs.reminderEnabled) {
                    StreakReminderManager.scheduleDaily(
                        context = context.applicationContext,
                        hour = prefs.reminderHour,
                        minute = prefs.reminderMinute,
                        secondEnabled = prefs.reminderSecondEnabled,
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
