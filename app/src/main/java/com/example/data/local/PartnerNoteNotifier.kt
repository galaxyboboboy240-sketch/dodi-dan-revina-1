package com.example.data.local

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.widget.OurMemoriesWidgetProvider
import com.example.widget.PartnerNoteWidgetProvider

/**
 * Local notification dispatcher for incoming partner widget notes and heart reactions.
 * Seeds silently on the first sync per album so old messages never spam the user,
 * and deduplicates strictly by stable message/reaction signatures.
 */
object PartnerNoteNotifier {
    private const val PREFS_NAME = "our_memories_partner_notifier"
    private const val KEY_ALBUM_ID = "lastNotifiedAlbumId"
    private const val KEY_NOTE_SIG = "lastNotifiedNoteSig"
    private const val KEY_REACTION_SIG = "lastNotifiedReactionSig"

    private const val CHANNEL_ID = "partner_widget_note"
    private const val NOTE_NOTIFICATION_ID = 202601
    private const val REACTION_NOTIFICATION_ID = 202602
    private const val OPEN_NOTE_REQUEST_CODE = 202611
    private const val OPEN_REACTION_REQUEST_CODE = 202612
    private const val HEART_ACTION_REQUEST_CODE = 202613

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pesan & Reaksi Pasangan",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Pemberitahuan saat pasangan mengirim pesan widget atau reaksi hati."
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun cancelPartnerNoteNotification(context: Context) {
        try {
            NotificationManagerCompat.from(context.applicationContext).cancel(NOTE_NOTIFICATION_ID)
        } catch (_: SecurityException) {
        }
    }

    /**
     * Evaluates the cached [WidgetSnapshot] and posts a notification only when a genuinely new
     * partner note or reaction arrives after the initial album baseline has been seeded.
     */
    fun maybeNotifyFromSnapshot(
        context: Context,
        suppressNotification: Boolean = false,
    ) {
        val appContext = context.applicationContext
        val snap = WidgetCacheStore.readSnapshot(appContext)
        if (snap.albumId.isBlank() || snap.currentUserId.isBlank()) return

        val noteSig = if (
            snap.noteMode == "note" &&
            snap.isNoteFromPartner &&
            (snap.noteMessage.isNotBlank() || snap.noteHasPhoto)
        ) {
            "${snap.noteSenderUid}|${snap.noteUpdatedAtMs}|${snap.noteMessage.hashCode()}|${if (snap.noteHasPhoto) 1 else 0}"
        } else {
            ""
        }

        val reactionSig = if (snap.hasPartnerReactionOnMyNote) {
            "${snap.noteSenderUid}|${snap.noteUpdatedAtMs}|${snap.noteReactedByUid}|${snap.noteReactionEmoji}|${snap.noteReactedAtMs}"
        } else {
            ""
        }

        val p = prefs(appContext)
        val prevAlbumId = p.getString(KEY_ALBUM_ID, "").orEmpty()

        // First observation for this album: seed baseline silently so old history never spams.
        if (prevAlbumId != snap.albumId) {
            p.edit()
                .putString(KEY_ALBUM_ID, snap.albumId)
                .putString(KEY_NOTE_SIG, noteSig)
                .putString(KEY_REACTION_SIG, reactionSig)
                .apply()
            return
        }

        val prevNoteSig = p.getString(KEY_NOTE_SIG, "").orEmpty()
        val prevReactionSig = p.getString(KEY_REACTION_SIG, "").orEmpty()

        var editor: android.content.SharedPreferences.Editor? = null

        if (noteSig != prevNoteSig) {
            editor = (editor ?: p.edit()).putString(KEY_NOTE_SIG, noteSig)
            if (noteSig.isNotBlank() && !suppressNotification && StreakReminderManager.hasNotificationPermission(appContext)) {
                showPartnerNoteNotification(appContext, snap)
            }
        }

        if (reactionSig != prevReactionSig) {
            editor = (editor ?: p.edit()).putString(KEY_REACTION_SIG, reactionSig)
            if (reactionSig.isNotBlank() && !suppressNotification && StreakReminderManager.hasNotificationPermission(appContext)) {
                showPartnerReactionNotification(appContext, snap)
            }
        }

        editor?.apply()
    }

    private fun showPartnerNoteNotification(context: Context, snap: WidgetSnapshot) {
        ensureChannel(context)
        val sender = snap.noteSenderName.ifBlank { snap.partnerNickname }.ifBlank { "Pasangan" }
        val body = when {
            snap.noteMessage.isNotBlank() -> snap.noteMessage
            snap.noteHasPhoto -> "Mengirim foto spesial untuk kamu ❤️"
            else -> "Mengirim pesan baru di widget."
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(OurMemoriesWidgetProvider.EXTRA_OPEN_WIDGET_COMPOSER, true)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            OPEN_NOTE_REQUEST_CODE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("💌 Pesan baru dari $sender")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)

        if (!snap.isNoteReactedByMe) {
            listOf("❤️", "🥰", "😂").forEachIndexed { idx, emoji ->
                val reactIntent = Intent(context, PartnerNoteWidgetProvider::class.java).apply {
                    action = PartnerNoteWidgetProvider.ACTION_SEND_HEART_REACTION
                    putExtra(PartnerNoteWidgetProvider.EXTRA_REACTION_EMOJI, emoji)
                }
                val reactPending = PendingIntent.getBroadcast(
                    context,
                    HEART_ACTION_REQUEST_CODE + idx,
                    reactIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                builder.addAction(0, emoji, reactPending)
            }
        }

        try {
            NotificationManagerCompat.from(context).notify(NOTE_NOTIFICATION_ID, builder.build())
        } catch (_: SecurityException) {
        }
    }

    private fun showPartnerReactionNotification(context: Context, snap: WidgetSnapshot) {
        ensureChannel(context)
        val reactor = snap.noteReactedByName.ifBlank { snap.partnerNickname }.ifBlank { "Pasangan" }
        val emoji = snap.noteReactionEmoji.ifBlank { "❤️" }
        val preview = snap.noteMessage.take(80).let {
            if (it.isNotBlank()) "Menyukai: \"$it\"" else "Menyukai foto widget yang kamu kirim."
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(OurMemoriesWidgetProvider.EXTRA_OPEN_WIDGET_COMPOSER, true)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            OPEN_REACTION_REQUEST_CODE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$emoji $reactor menyukai pesanmu")
            .setContentText(preview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(preview))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(REACTION_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }
}
