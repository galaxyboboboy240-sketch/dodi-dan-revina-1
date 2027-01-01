package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.PartnerNoteNotifier
import com.example.data.local.WidgetCacheStore
import com.example.data.remote.AlbumRepository
import com.example.data.remote.FirestoreProvider
import com.example.data.util.evaluateStreak
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Separate Home Screen widget strictly for receiving notes and photos from your partner.
 * Never shows messages sent by the current device user.
 */
class PartnerNoteWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        OurMemoriesWidgetProvider.ensurePeriodicSyncScheduled(context)
        appWidgetIds.forEach { id -> updateSingleWidget(context, appWidgetManager, id) }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        OurMemoriesWidgetProvider.ensurePeriodicSyncScheduled(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        if (!OurMemoriesWidgetProvider.hasAnyActiveWidget(context)) {
            OurMemoriesWidgetProvider.cancelPeriodicSync(context)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH_PARTNER_NOTE -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val snapshot = WidgetCacheStore.readSnapshot(context)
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
                        OurMemoriesWidgetProvider.updateAllWidgets(context, refreshFlipperData = false)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_SEND_HEART_REACTION -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val snap = WidgetCacheStore.readSnapshot(context)
                        val currentUser = Firebase.auth.currentUser
                        val currentUid = currentUser?.uid
                        if (
                            currentUid == null ||
                            snap.albumId.isBlank() ||
                            snap.noteMode != "note" ||
                            !snap.isNoteFromPartner ||
                            snap.isNoteReactedByMe
                        ) {
                            return@launch
                        }

                        val prevEmoji = snap.noteReactionEmoji
                        val prevUid = snap.noteReactedByUid
                        val prevName = snap.noteReactedByName
                        val prevAtMs = snap.noteReactedAtMs

                        val reactorName = snap.currentUserNickname
                            .ifBlank { currentUser.displayName?.takeIf { it.isNotBlank() } ?: "" }
                            .ifBlank { snap.ownerNickname }
                            .ifBlank { "Pasangan" }
                        val nowMs = System.currentTimeMillis().coerceAtLeast(1L)

                        val reactionEmoji = intent.getStringExtra(EXTRA_REACTION_EMOJI)
                            ?.takeIf { it.isNotBlank() }
                            ?.take(16)
                            ?: HEART_REACTION_EMOJI

                        // Optimistic immediate UI update so the tap feels instant on the Home Screen
                        WidgetCacheStore.applyCurrentNoteReaction(
                            context = context,
                            emoji = reactionEmoji,
                            reactedByUid = currentUid,
                            reactedByName = reactorName,
                            reactedAtMs = nowMs,
                        )
                        PartnerNoteNotifier.cancelPartnerNoteNotification(context)
                        updatePartnerWidgetsOnly(context)

                        val repo = AlbumRepository(FirestoreProvider.getInstance(context))
                        val result = repo.reactToWidgetNote(
                            albumId = snap.albumId,
                            reactorName = reactorName,
                            emoji = reactionEmoji,
                        )
                        if (result.isFailure) {
                            // Roll back honestly if offline or write failed so the user can retry
                            WidgetCacheStore.applyCurrentNoteReaction(
                                context = context,
                                emoji = prevEmoji,
                                reactedByUid = prevUid,
                                reactedByName = prevName,
                                reactedAtMs = prevAtMs,
                            )
                            updatePartnerWidgetsOnly(context)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_PARTNER_NOTE = "com.example.widget.ACTION_REFRESH_PARTNER_NOTE"
        const val ACTION_SEND_HEART_REACTION = "com.example.widget.ACTION_SEND_HEART_REACTION"
        const val EXTRA_REACTION_EMOJI = "extra_reaction_emoji"
        private const val HEART_REACTION_EMOJI = "❤️"

        private fun updatePartnerWidgetsOnly(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(
                android.content.ComponentName(appContext, PartnerNoteWidgetProvider::class.java)
            )
            ids.forEach { id -> updateSingleWidget(appContext, manager, id) }
        }

        internal fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ) {
            val snap = WidgetCacheStore.readSnapshot(context)
            val views = RemoteViews(context.packageName, R.layout.widget_partner_note)

            val hasPartnerNote = snap.noteMode == "note" &&
                snap.isNoteFromPartner &&
                (snap.noteMessage.isNotBlank() || snap.noteHasPhoto)

            // Tap card -> open Widget Composer dialog directly
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(OurMemoriesWidgetProvider.EXTRA_OPEN_WIDGET_COMPOSER, true)
            }
            val openPending = PendingIntent.getActivity(
                context,
                appWidgetId + 2000,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            if (hasPartnerNote) {
                val fromLabel = if (snap.noteSenderName.isNotBlank()) {
                    "💌 Dari ${snap.noteSenderName}"
                } else {
                    "💌 Pesan Pasangan"
                }
                views.setTextViewText(R.id.widget_badge, fromLabel)
                views.setTextViewText(
                    R.id.widget_title,
                    snap.noteMessage.ifBlank { "Foto spesial untuk kamu ❤️" },
                )

                val alreadyReacted = snap.isNoteReactedByMe
                views.setViewVisibility(R.id.widget_heart_button, View.VISIBLE)
                if (alreadyReacted) {
                    val sentEmoji = snap.noteReactionEmoji.ifBlank { HEART_REACTION_EMOJI }
                    views.setTextViewText(R.id.widget_heart_button, "$sentEmoji Terkirim")
                    views.setTextColor(R.id.widget_heart_button, 0xFF42684A.toInt())
                    views.setInt(R.id.widget_heart_button, "setBackgroundResource", R.drawable.widget_btn_heart_sent)
                    views.setContentDescription(R.id.widget_heart_button, "Reaksi $sentEmoji sudah terkirim")
                    views.setOnClickPendingIntent(R.id.widget_heart_button, openPending)
                    views.setViewVisibility(R.id.widget_react_love_button, View.GONE)
                    views.setViewVisibility(R.id.widget_react_laugh_button, View.GONE)
                    views.setTextViewText(R.id.widget_subtitle, "Ketuk balas")
                } else {
                    fun reactionPendingIntent(emoji: String, offset: Int): PendingIntent {
                        val reactIntent = Intent(context, PartnerNoteWidgetProvider::class.java).apply {
                            action = ACTION_SEND_HEART_REACTION
                            putExtra(EXTRA_REACTION_EMOJI, emoji)
                        }
                        return PendingIntent.getBroadcast(
                            context,
                            appWidgetId + 5000 + offset,
                            reactIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        )
                    }
                    views.setTextViewText(R.id.widget_heart_button, "❤️")
                    views.setTextColor(R.id.widget_heart_button, 0xFFFFFFFF.toInt())
                    views.setInt(R.id.widget_heart_button, "setBackgroundResource", R.drawable.widget_btn_heart)
                    views.setContentDescription(R.id.widget_heart_button, "Kirim reaksi hati tanpa membuka aplikasi")
                    views.setOnClickPendingIntent(R.id.widget_heart_button, reactionPendingIntent("❤️", 0))

                    views.setViewVisibility(R.id.widget_react_love_button, View.VISIBLE)
                    views.setTextViewText(R.id.widget_react_love_button, "🥰")
                    views.setOnClickPendingIntent(R.id.widget_react_love_button, reactionPendingIntent("🥰", 100))

                    views.setViewVisibility(R.id.widget_react_laugh_button, View.VISIBLE)
                    views.setTextViewText(R.id.widget_react_laugh_button, "😂")
                    views.setOnClickPendingIntent(R.id.widget_react_laugh_button, reactionPendingIntent("😂", 200))

                    views.setTextViewText(R.id.widget_subtitle, "Balas")
                }
            } else {
                val targetName = snap.partnerNickname.ifBlank { "Pasangan" }
                views.setTextViewText(R.id.widget_badge, "💌 Pesan Pasangan")
                views.setTextViewText(R.id.widget_title, "Belum ada pesan baru dari $targetName")
                views.setViewVisibility(R.id.widget_heart_button, View.GONE)
                views.setViewVisibility(R.id.widget_react_love_button, View.GONE)
                views.setViewVisibility(R.id.widget_react_laugh_button, View.GONE)
                views.setTextViewText(R.id.widget_subtitle, "Ketuk untuk kirim pesan atau foto")
            }

            views.setTextViewText(
                R.id.widget_anniversary_pill,
                "💞 ${WidgetCacheStore.anniversaryBadgeText(snap.anniversaryDate)}",
            )
            views.setTextViewText(
                R.id.widget_streak_pill,
                WidgetCacheStore.streakPillText(snap.streakCount, snap.streakMood),
            )

            val bitmap = if (hasPartnerNote && snap.noteHasPhoto) {
                WidgetCacheStore.loadActiveBitmap(context, preferNote = true)
            } else {
                null
            }
            if (bitmap != null) {
                val radiusPx = OurMemoriesWidgetProvider.PHOTO_CORNER_RADIUS_DP *
                    context.resources.displayMetrics.density
                val rounded = OurMemoriesWidgetProvider.toRoundedCenterCropBitmap(
                    bitmap,
                    OurMemoriesWidgetProvider.PHOTO_TARGET_PX,
                    radiusPx,
                )
                bitmap.recycle()
                views.setImageViewBitmap(R.id.widget_photo, rounded)
                views.setViewVisibility(R.id.widget_photo, View.VISIBLE)
                views.setViewVisibility(R.id.widget_photo_placeholder, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_photo, View.GONE)
                views.setViewVisibility(R.id.widget_photo_placeholder, View.VISIBLE)
            }

            // Tap refresh -> check latest partner message & reactions from cloud
            val refreshIntent = Intent(context, PartnerNoteWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_PARTNER_NOTE
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                appWidgetId + 3000,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_refresh_button, refreshPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
