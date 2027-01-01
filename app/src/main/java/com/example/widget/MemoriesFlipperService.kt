package com.example.widget

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.R
import com.example.data.local.WidgetCacheStore
import com.example.data.local.WidgetMemoryItem
import com.example.data.util.todayKey

/**
 * Feeds strictly today's exact-date memory slides into the personal Home Screen AdapterViewFlipper.
 * This service is only bound when 2 or more memories match today's exact real date and year;
 * otherwise the widget stays static with zero flipper overhead and minimal RAM usage.
 */
class MemoriesFlipperService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return MemoriesFlipperFactory(applicationContext)
    }
}

private class MemoriesFlipperFactory(
    private val context: Context,
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<WidgetMemoryItem> = emptyList()
    private var albumTitle: String = "Our Memories"
    private var coupleSubtitle: String = "Our Memories"

    override fun onCreate() {
        reloadMetadata()
    }

    override fun onDataSetChanged() {
        reloadMetadata()
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val item = items.getOrNull(position)
            ?: return RemoteViews(context.packageName, R.layout.widget_memory_flip_item)

        val views = RemoteViews(context.packageName, R.layout.widget_memory_flip_item)

        // Guard against midnight race so previous-date slides can never render
        val isStillToday = item.dateKey == todayKey()
        if (!isStillToday) {
            views.setTextViewText(R.id.widget_item_badge, "📅 $albumTitle")
            views.setTextViewText(R.id.widget_item_title, "Belum ada foto hari ini")
            views.setTextViewText(R.id.widget_item_subtitle, coupleSubtitle)
            views.setViewVisibility(R.id.widget_item_photo, View.GONE)
            views.setViewVisibility(R.id.widget_item_photo_placeholder, View.VISIBLE)
            views.setOnClickFillInIntent(R.id.widget_item_root, Intent())
            return views
        }

        val badge = "✨ Hari Ini · $albumTitle"
        val datePart = item.dateLabel.ifBlank { coupleSubtitle }
        val subtitle = if (items.size > 1) {
            "$datePart · ${position + 1}/${items.size}"
        } else {
            datePart
        }

        views.setTextViewText(R.id.widget_item_badge, badge)
        views.setTextViewText(R.id.widget_item_title, item.title)
        views.setTextViewText(R.id.widget_item_subtitle, subtitle)

        // Decode tightly bounded RGB_565 source and round in a single pass (~160KB across Binder)
        val raw = WidgetCacheStore.loadPoolBitmap(context, item.index, FLIP_PHOTO_TARGET_PX)
        if (raw != null) {
            val radiusPx = OurMemoriesWidgetProvider.PHOTO_CORNER_RADIUS_DP *
                context.resources.displayMetrics.density
            val rounded = OurMemoriesWidgetProvider.toRoundedCenterCropBitmap(
                src = raw,
                targetSize = FLIP_PHOTO_TARGET_PX,
                radiusPx = radiusPx,
            )
            raw.recycle()
            views.setImageViewBitmap(R.id.widget_item_photo, rounded)
            views.setViewVisibility(R.id.widget_item_photo, View.VISIBLE)
            views.setViewVisibility(R.id.widget_item_photo_placeholder, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_item_photo, View.GONE)
            views.setViewVisibility(R.id.widget_item_photo_placeholder, View.VISIBLE)
        }

        views.setOnClickFillInIntent(R.id.widget_item_root, Intent())
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = items.getOrNull(position)?.index?.toLong() ?: position.toLong()

    override fun hasStableIds(): Boolean = true

    private fun reloadMetadata() {
        val snap = WidgetCacheStore.readSnapshot(context)
        albumTitle = snap.albumTitle.ifBlank { "Our Memories" }
        coupleSubtitle = "${snap.ownerNickname} & ${snap.partnerNickname}"
        items = WidgetCacheStore.readTodayMemoryPool(context)
    }

    companion object {
        // 200px keeps the 112dp frame crisp while cutting Binder bitmap memory ~30% vs 240px
        private const val FLIP_PHOTO_TARGET_PX = 200
    }
}
