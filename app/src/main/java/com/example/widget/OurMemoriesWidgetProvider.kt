package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.PartnerNoteNotifier
import com.example.data.local.WidgetCacheStore
import com.example.data.local.WidgetMemoryItem
import com.example.data.model.Album
import com.example.data.model.Memory
import com.example.data.model.StreakState
import com.example.data.model.WidgetNote
import com.example.data.remote.AlbumRepository
import com.example.data.remote.FirestoreProvider
import com.example.data.util.evaluateStreak
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Dedicated personal Home Screen widget for Our Memories.
 * Strictly flips ONLY when 2 or more memories match today's exact real date and year.
 * On dates with 0 or 1 matching memories, it uses a lightweight static layout with NO
 * AdapterViewFlipper and NO RemoteViewsService bound so RAM and battery overhead stay near zero.
 */
class OurMemoriesWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        ensurePeriodicSyncScheduled(context)
        ensureMidnightRefreshScheduled(context)
        WidgetCacheStore.prunePastDateCache(context)
        val todayCount = WidgetCacheStore.readTodayMemoryPool(context).size
        if (todayCount > 1) {
            WidgetCacheStore.rotateToNextTodayMemory(context, random = true)
        }
        appWidgetIds.forEach { appWidgetId ->
            updateSingleWidget(context, appWidgetManager, appWidgetId, refreshFlipperData = todayCount > 1)
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        ensurePeriodicSyncScheduled(context)
        ensureMidnightRefreshScheduled(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelMidnightRefresh(context)
        if (!hasAnyActiveWidget(context)) {
            cancelPeriodicSync(context)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH_WIDGET -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        WidgetCacheStore.prunePastDateCache(context)
                        val snapshot = WidgetCacheStore.readSnapshot(context)
                        val todayCount = WidgetCacheStore.readTodayMemoryPool(context).size
                        if (todayCount > 1) {
                            WidgetCacheStore.rotateToNextTodayMemory(context, random = true)
                        }
                        // Also refresh streak status from cloud if signed in
                        val currentUid = Firebase.auth.currentUser?.uid
                        if (snapshot.albumId.isNotBlank() && currentUid != null) {
                            val repo = AlbumRepository(FirestoreProvider.getInstance(context))
                            val latestNote = repo.fetchWidgetNoteOnce(snapshot.albumId)
                            val latestStreak = repo.fetchStreakOnce(snapshot.albumId)
                            val evaluated = latestStreak?.let { evaluateStreak(it, true) }
                            if (latestNote != null) {
                                WidgetCacheStore.updateNoteOnlyFromSync(
                                    context = context,
                                    note = latestNote,
                                    streakCount = evaluated?.activeCount,
                                    streakMood = evaluated?.mood?.name,
                                    currentUserId = currentUid,
                                )
                                PartnerNoteNotifier.maybeNotifyFromSnapshot(context)
                            }
                        }
                        ensureMidnightRefreshScheduled(context)
                        updateAllWidgets(context, refreshFlipperData = todayCount > 1)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_MIDNIGHT_REFRESH,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        WidgetCacheStore.prunePastDateCache(context)
                        val todayCount = WidgetCacheStore.readTodayMemoryPool(context).size
                        ensureMidnightRefreshScheduled(context)
                        updateAllWidgets(context, refreshFlipperData = todayCount > 1)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.example.widget.ACTION_REFRESH_WIDGET"
        const val ACTION_MIDNIGHT_REFRESH = "com.example.widget.ACTION_MIDNIGHT_REFRESH"
        const val EXTRA_OPEN_WIDGET_COMPOSER = "extra_open_widget_composer"
        private const val SYNC_JOB_ID = 774201
        private const val MIDNIGHT_ALARM_REQUEST_CODE = 774202
        private const val SYNC_INTERVAL_MS = 15L * 60L * 1000L // 15 min minimum JobScheduler periodic window
        internal const val PHOTO_CORNER_RADIUS_DP = 14f
        internal const val PHOTO_TARGET_PX = 220

        fun hasAnyActiveWidget(context: Context): Boolean {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val memIds = manager.getAppWidgetIds(ComponentName(appContext, OurMemoriesWidgetProvider::class.java))
            val partnerIds = manager.getAppWidgetIds(ComponentName(appContext, PartnerNoteWidgetProvider::class.java))
            return memIds.isNotEmpty() || partnerIds.isNotEmpty()
        }

        fun hasActivePersonalWidget(context: Context): Boolean {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            return manager.getAppWidgetIds(ComponentName(appContext, OurMemoriesWidgetProvider::class.java)).isNotEmpty()
        }

        fun updateAllWidgets(context: Context, refreshFlipperData: Boolean = true) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val memIds = manager.getAppWidgetIds(ComponentName(appContext, OurMemoriesWidgetProvider::class.java))
            val partnerIds = manager.getAppWidgetIds(ComponentName(appContext, PartnerNoteWidgetProvider::class.java))
            if (memIds.isEmpty() && partnerIds.isEmpty()) return
            ensurePeriodicSyncScheduled(appContext)
            if (memIds.isNotEmpty()) {
                ensureMidnightRefreshScheduled(appContext)
                memIds.forEach { id -> updateSingleWidget(appContext, manager, id, refreshFlipperData) }
            }
            partnerIds.forEach { id -> PartnerNoteWidgetProvider.updateSingleWidget(appContext, manager, id) }
        }

        fun syncAndUpdateFromApp(
            context: Context,
            album: Album,
            memories: List<Memory>,
            streak: StreakState?,
            widgetNote: WidgetNote?,
            currentUserId: String,
        ) {
            val appContext = context.applicationContext
            val result = WidgetCacheStore.syncFromAppStateWithStatus(
                context = appContext,
                album = album,
                memories = memories,
                streak = streak,
                widgetNote = widgetNote,
                currentUserId = currentUserId,
            )
            if (result.poolChanged || result.uiChanged) {
                updateAllWidgets(appContext, refreshFlipperData = result.poolChanged)
            }
        }

        fun requestPinWidget(context: Context): Boolean =
            requestPinForProvider(context, OurMemoriesWidgetProvider::class.java)

        fun requestPinPartnerWidget(context: Context): Boolean =
            requestPinForProvider(context, PartnerNoteWidgetProvider::class.java)

        private fun requestPinForProvider(context: Context, providerClass: Class<*>): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            val provider = ComponentName(context, providerClass)
            return manager.requestPinAppWidget(provider, null, null)
        }

        fun ensurePeriodicSyncScheduled(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            val existing = scheduler.getPendingJob(SYNC_JOB_ID)
            if (existing != null && existing.intervalMillis == SYNC_INTERVAL_MS) return
            val component = ComponentName(context, WidgetSyncJobService::class.java)
            val jobInfo = JobInfo.Builder(SYNC_JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(SYNC_INTERVAL_MS)
                .setPersisted(true)
                .build()
            try {
                scheduler.schedule(jobInfo)
            } catch (_: Exception) {
            }
        }

        fun cancelPeriodicSync(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            scheduler.cancel(SYNC_JOB_ID)
        }

        /**
         * Schedules a single non-exact, non-wakeup RTC alarm for just after local midnight so
         * expired photos stop scrolling and scheduled future photos activate automatically
         * without waking the phone while the screen is off.
         */
        fun ensureMidnightRefreshScheduled(context: Context) {
            val appContext = context.applicationContext
            if (!hasActivePersonalWidget(appContext)) return
            val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
            val nextMidnight = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 5)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val pending = midnightPendingIntent(appContext)
            try {
                alarmManager.set(AlarmManager.RTC, nextMidnight, pending)
            } catch (_: Exception) {
            }
        }

        fun cancelMidnightRefresh(context: Context) {
            val appContext = context.applicationContext
            val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
            alarmManager.cancel(midnightPendingIntent(appContext))
        }

        private fun midnightPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, OurMemoriesWidgetProvider::class.java).apply {
                action = ACTION_MIDNIGHT_REFRESH
            }
            return PendingIntent.getBroadcast(
                context,
                MIDNIGHT_ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        @Suppress("DEPRECATION")
        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            refreshFlipperData: Boolean,
        ) {
            val snap = WidgetCacheStore.readSnapshot(context)
            val todayItems = WidgetCacheStore.readTodayMemoryPool(context)
            val annivText = "💞 ${WidgetCacheStore.anniversaryBadgeText(snap.anniversaryDate)}"
            val streakText = WidgetCacheStore.streakPillText(snap.streakCount, snap.streakMood)

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val refreshIntent = Intent(context, OurMemoriesWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                appWidgetId + 1000,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            // Only bind AdapterViewFlipper + RemoteViewsService when 2+ memories match TODAY's exact date & year
            if (todayItems.size >= 2) {
                val views = RemoteViews(context.packageName, R.layout.widget_our_memories_flipper)
                views.setTextViewText(R.id.widget_empty_badge, "📅 ${WidgetCacheStore.formatTodayLabel()}")
                views.setTextViewText(
                    R.id.widget_empty_subtitle,
                    "Ketuk untuk buka galeri ${snap.ownerNickname} & ${snap.partnerNickname}",
                )
                views.setTextViewText(R.id.widget_anniversary_pill, annivText)
                views.setTextViewText(R.id.widget_streak_pill, streakText)

                val adapterIntent = Intent(context, MemoriesFlipperService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                }
                views.setRemoteAdapter(R.id.widget_memory_flipper, adapterIntent)
                views.setEmptyView(R.id.widget_memory_flipper, R.id.widget_empty_view)

                val openTemplateFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val openTemplatePending = PendingIntent.getActivity(
                    context,
                    appWidgetId,
                    openAppIntent,
                    openTemplateFlags,
                )
                views.setPendingIntentTemplate(R.id.widget_memory_flipper, openTemplatePending)

                val openImmutablePending = PendingIntent.getActivity(
                    context,
                    appWidgetId + 4000,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.widget_empty_view, openImmutablePending)
                views.setOnClickPendingIntent(R.id.widget_pills_row, openImmutablePending)
                views.setOnClickPendingIntent(R.id.widget_refresh_button, refreshPending)

                appWidgetManager.updateAppWidget(appWidgetId, views)
                if (refreshFlipperData) {
                    appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_memory_flipper)
                }
            } else {
                // Static lightweight layout: ZERO AdapterViewFlipper, ZERO RemoteViewsService, ZERO flip timer
                val views = buildStaticPersonalWidget(
                    context = context,
                    snap = snap,
                    singleItem = todayItems.firstOrNull(),
                    annivText = annivText,
                    streakText = streakText,
                    openAppPending = PendingIntent.getActivity(
                        context,
                        appWidgetId + 4000,
                        openAppIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                    refreshPending = refreshPending,
                )
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        private fun buildStaticPersonalWidget(
            context: Context,
            snap: com.example.data.local.WidgetSnapshot,
            singleItem: WidgetMemoryItem?,
            annivText: String,
            streakText: String,
            openAppPending: PendingIntent,
            refreshPending: PendingIntent,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_our_memories)
            views.setTextViewText(R.id.widget_anniversary_pill, annivText)
            views.setTextViewText(R.id.widget_streak_pill, streakText)

            if (singleItem != null) {
                views.setTextViewText(R.id.widget_badge, "✨ Hari Ini · ${snap.albumTitle}")
                views.setTextViewText(R.id.widget_title, singleItem.title)
                views.setTextViewText(R.id.widget_subtitle, singleItem.dateLabel)

                val raw = WidgetCacheStore.loadPoolBitmap(context, singleItem.index, PHOTO_TARGET_PX)
                if (raw != null) {
                    val radiusPx = PHOTO_CORNER_RADIUS_DP * context.resources.displayMetrics.density
                    val rounded = toRoundedCenterCropBitmap(raw, PHOTO_TARGET_PX, radiusPx)
                    raw.recycle()
                    views.setImageViewBitmap(R.id.widget_photo, rounded)
                    views.setViewVisibility(R.id.widget_photo, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_photo_placeholder, View.GONE)
                } else {
                    views.setViewVisibility(R.id.widget_photo, View.GONE)
                    views.setViewVisibility(R.id.widget_photo_placeholder, View.VISIBLE)
                }
            } else {
                views.setTextViewText(R.id.widget_badge, "📅 ${WidgetCacheStore.formatTodayLabel()}")
                views.setTextViewText(R.id.widget_title, "Belum ada foto hari ini")
                views.setTextViewText(R.id.widget_subtitle, "Hanya bergulir sesuai tanggal & tahun nyata")
                views.setViewVisibility(R.id.widget_photo, View.GONE)
                views.setViewVisibility(R.id.widget_photo_placeholder, View.VISIBLE)
            }

            views.setOnClickPendingIntent(R.id.widget_root, openAppPending)
            views.setOnClickPendingIntent(R.id.widget_refresh_button, refreshPending)
            return views
        }

        /**
         * Single-pass center-crop rounded bitmap using Matrix + BitmapShader.
         * Avoids allocating intermediate square and scaled Bitmaps to keep peak RAM low.
         */
        internal fun toRoundedCenterCropBitmap(
            src: Bitmap,
            targetSize: Int,
            radiusPx: Float,
        ): Bitmap {
            val output = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val scale = maxOf(
                targetSize.toFloat() / src.width.toFloat(),
                targetSize.toFloat() / src.height.toFloat(),
            )
            val dx = (targetSize - src.width * scale) * 0.5f
            val dy = (targetSize - src.height * scale) * 0.5f
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(dx, dy)
            }
            val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(matrix)
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = shader
            }
            canvas.drawRoundRect(
                RectF(0f, 0f, targetSize.toFloat(), targetSize.toFloat()),
                radiusPx,
                radiusPx,
                paint,
            )
            return output
        }
    }
}
