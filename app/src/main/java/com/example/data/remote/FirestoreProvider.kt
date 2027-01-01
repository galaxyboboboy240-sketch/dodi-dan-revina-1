package com.example.data.remote

import android.content.Context
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings

/**
 * Shared Firestore entry point configured with an expanded persistent offline cache (250 MB vs
 * the 100 MB default) so years of memory thumbnails stay cached locally on-device instead of
 * getting evicted and re-downloaded over mobile data.
 */
object FirestoreProvider {
    private const val PERSISTENT_CACHE_SIZE_BYTES = 250L * 1024L * 1024L

    @Volatile
    private var instance: FirebaseFirestore? = null

    fun getInstance(context: Context): FirebaseFirestore {
        instance?.let { return it }
        return synchronized(this) {
            instance?.let { return@synchronized it }
            val appContext = context.applicationContext
            val dbId = appContext.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(dbId)
            try {
                db.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(PERSISTENT_CACHE_SIZE_BYTES)
                            .build()
                    )
                }
            } catch (_: IllegalStateException) {
                // Firestore was already started in this process; reuse the existing instance.
            }
            instance = db
            db
        }
    }
}
