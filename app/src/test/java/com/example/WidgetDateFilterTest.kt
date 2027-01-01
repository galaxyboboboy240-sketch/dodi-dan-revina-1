package com.example

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.WidgetCacheStore
import com.example.data.model.Album
import com.example.data.model.Memory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetDateFilterTest {

    private fun makeTinyThumbDataUrl(): String {
        val bmp = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 70, out)
        bmp.recycle()
        return "data:image/jpeg;base64,${Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)}"
    }

    private fun millisFor(year: Int, month: Int, day: Int): Long {
        return Calendar.getInstance().apply {
            set(year, month - 1, day, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `only exact date and year match are returned and past or undated memories are excluded`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val thumb = makeTinyThumbDataUrl()
        val album = Album(id = "album1", title = "Our Memories", ownerUid = "u1")
        val todayMs = millisFor(2027, 1, 10)

        val memories = listOf(
            Memory(id = "past_day", title = "Kemarin", day = 9, month = 1, year = 2027, thumbDataUrl = thumb),
            Memory(id = "past_year", title = "Tahun Lalu", day = 10, month = 1, year = 2026, thumbDataUrl = thumb),
            Memory(id = "undated", title = "Tanpa Tanggal", day = 0, month = 1, year = 2027, thumbDataUrl = thumb),
            Memory(id = "today_1", title = "Hari Ini 1", day = 10, month = 1, year = 2027, thumbDataUrl = thumb),
            Memory(id = "today_2", title = "Hari Ini 2", day = 10, month = 1, year = 2027, thumbDataUrl = thumb),
            Memory(id = "future", title = "Bulan Depan", day = 14, month = 2, year = 2027, thumbDataUrl = thumb),
        )

        WidgetCacheStore.syncFromAppState(
            context = context,
            album = album,
            memories = memories,
            streak = null,
            widgetNote = null,
            currentUserId = "u1",
            nowMillis = todayMs,
        )

        val todayPool = WidgetCacheStore.readTodayMemoryPool(context, nowMillis = todayMs)
        assertEquals(listOf("today_1", "today_2"), todayPool.map { it.memoryId })

        // On the next day (2027-01-11), yesterday's photos must NOT be returned and must be pruned
        val nextDayMs = millisFor(2027, 1, 11)
        assertTrue(WidgetCacheStore.readTodayMemoryPool(context, nowMillis = nextDayMs).isEmpty())
        assertTrue(WidgetCacheStore.prunePastDateCache(context, nowMillis = nextDayMs))

        // On the scheduled future date & year (2027-02-14), the dormant photo activates automatically
        val futureMs = millisFor(2027, 2, 14)
        val futurePool = WidgetCacheStore.readTodayMemoryPool(context, nowMillis = futureMs)
        assertEquals(listOf("future"), futurePool.map { it.memoryId })

        // On the same day in a different year (2028-02-14), it must NOT show or scroll
        val wrongYearMs = millisFor(2028, 2, 14)
        assertTrue(WidgetCacheStore.readTodayMemoryPool(context, nowMillis = wrongYearMs).isEmpty())
    }
}
