package com.example.widget

import android.app.job.JobParameters
import android.app.job.JobService
import com.example.data.local.PartnerNoteNotifier
import com.example.data.local.WidgetCacheStore
import com.example.data.remote.AlbumRepository
import com.example.data.remote.FirestoreProvider
import com.example.data.util.evaluateStreak
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Battery-friendly JobService that only runs when at least one Home Screen widget is active.
 * Fetches the single tiny widgetNote/current & streak/current docs with zero background polling
 * and releases immediately via jobFinished().
 */
class WidgetSyncJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        val appContext = applicationContext
        val snapshot = WidgetCacheStore.readSnapshot(appContext)
        val user = Firebase.auth.currentUser
        if (snapshot.albumId.isBlank() || user == null) {
            return false
        }

        serviceScope.launch {
            try {
                val dateChanged = WidgetCacheStore.prunePastDateCache(appContext)
                val repo = AlbumRepository(FirestoreProvider.getInstance(appContext))
                val latestNote = repo.fetchWidgetNoteOnce(snapshot.albumId)
                val latestStreak = repo.fetchStreakOnce(snapshot.albumId)
                val evaluatedStreak = latestStreak?.let {
                    evaluateStreak(it, isPartnerJoined = true)
                }
                val noteChanged = if (latestNote != null) {
                    WidgetCacheStore.updateNoteOnlyFromSync(
                        context = appContext,
                        note = latestNote,
                        streakCount = evaluatedStreak?.activeCount,
                        streakMood = evaluatedStreak?.mood?.name,
                        currentUserId = user.uid,
                    )
                } else {
                    false
                }
                if (noteChanged) {
                    PartnerNoteNotifier.maybeNotifyFromSnapshot(appContext)
                }
                if (dateChanged || noteChanged) {
                    OurMemoriesWidgetProvider.updateAllWidgets(
                        appContext,
                        refreshFlipperData = dateChanged,
                    )
                }
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        serviceScope.cancel()
        return true
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
