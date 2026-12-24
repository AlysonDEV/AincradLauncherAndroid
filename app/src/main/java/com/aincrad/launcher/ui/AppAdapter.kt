package com.aincrad.launcher.ui

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.aincrad.launcher.R
import com.aincrad.launcher.data.IconCache
import com.aincrad.launcher.data.PrefsStore
import com.aincrad.launcher.media.AppNotifSummary
import com.aincrad.launcher.model.AppEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed class AppListItem {
    data class Header(val letter: Char) : AppListItem()
    data class App(val entry: AppEntry) : AppListItem()
    data class Folder(val folder: PrefsStore.PopupFolder) : AppListItem()
}

class AppAdapter(
    private val scope: CoroutineScope,
    private val iconCache: IconCache,
    private val onClick: (AppEntry) -> Unit,
    private val onLongClick: (AppEntry) -> Unit,
    private val onFolderClick: ((PrefsStore.PopupFolder) -> Unit)? = null
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var items: List<AppListItem> = emptyList()
    private var favoriteKeys: Set<String> = emptySet()
    private var notifMap: Map<String, AppNotifSummary> = emptyMap()
    private var showInlinePreview: Boolean = false
    private var primaryTextColor: Int? = null
    private var secondaryTextColor: Int? = null
    private var accentColor: Int? = null
    private var themeTypeface: Typeface = Typeface.SANS_SERIF
    private var boldTypeface: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

    fun setThemeStyle(textColor: Int, secondaryColor: Int, accent: Int, typeface: Typeface) {
        if (primaryTextColor != textColor || secondaryTextColor != secondaryColor || accentColor != accent || themeTypeface != typeface) {
            primaryTextColor = textColor
            secondaryTextColor = secondaryColor
            accentColor = accent
            if (themeTypeface != typeface) {
                themeTypeface = typeface
                boldTypeface = Typeface.create(typeface, Typeface.BOLD)
            }
            notifyDataSetChanged()
        }
    }

    fun submitList(
        newItems: List<AppEntry>,
        favorites: Set<String>,
        notifications: Map<String, AppNotifSummary> = this.notifMap,
        showInline: Boolean = false
    ) {
        items = newItems.map { AppListItem.App(it) }
        favoriteKeys = favorites
        notifMap = notifications
        showInlinePreview = showInline
        notifyDataSetChanged()
    }

    fun submitDrawerItems(
        newItems: List<AppListItem>,
        favorites: Set<String>,
        notifications: Map<String, AppNotifSummary> = this.notifMap,
        showInline: Boolean = false
    ) {
        items = newItems
        favoriteKeys = favorites
        notifMap = notifications
        showInlinePreview = showInline
        notifyDataSetChanged()
    }

    fun updateNotifications(notifications: Map<String, AppNotifSummary>, showInline: Boolean) {
        notifMap = notifications
        showInlinePreview = showInline
        notifyDataSetChanged()
    }

    fun getItemAt(position: Int): AppListItem? = items.getOrNull(position)

    override fun getItemViewType(position: Int): Int {
        return when (items[position]) {
            is AppListItem.Header -> TYPE_HEADER
            is AppListItem.App -> TYPE_APP
            is AppListItem.Folder -> TYPE_FOLDER
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            TYPE_HEADER -> {
                val dp = parent.resources.displayMetrics.density
                val tv = TextView(parent.context).apply {
                    layoutParams = RecyclerView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    textSize = 13f
                    setPadding(
                        (4 * dp).toInt(),
                        (12 * dp).toInt(),
                        (8 * dp).toInt(),
                        (4 * dp).toInt()
                    )
                }
                HeaderViewHolder(tv)
            }
            TYPE_FOLDER -> {
                val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
                FolderViewHolder(view)
            }
            else -> {
                val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
                AppViewHolder(view)
            }
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        holder.itemView.animate().cancel()
        holder.itemView.alpha = 1f
        holder.itemView.translationY = 0f

        when (val item = items[position]) {
            is AppListItem.Header -> (holder as HeaderViewHolder).bind(item.letter)
            is AppListItem.App -> (holder as AppViewHolder).bind(
                item.entry,
                favoriteKeys.contains(item.entry.key)
            )
            is AppListItem.Folder -> (holder as FolderViewHolder).bind(item.folder)
        }
    }

    override fun onViewDetachedFromWindow(holder: RecyclerView.ViewHolder) {
        holder.itemView.animate().cancel()
        holder.itemView.alpha = 1f
        holder.itemView.translationY = 0f
        super.onViewDetachedFromWindow(holder)
    }

    override fun getItemCount(): Int = items.size

    inner class HeaderViewHolder(private val tv: TextView) : RecyclerView.ViewHolder(tv) {
        fun bind(letter: Char) {
            tv.text = letter.toString()
            tv.typeface = boldTypeface
            accentColor?.let { tv.setTextColor(it) }
        }
    }

    inner class AppViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivIcon: ImageView = itemView.findViewById(R.id.ivAppIcon)
        private val tvName: TextView = itemView.findViewById(R.id.tvAppName)
        private val tvNotifPreview: TextView = itemView.findViewById(R.id.tvAppNotifPreview)
        private val tvNotifBadge: TextView = itemView.findViewById(R.id.tvNotifBadge)
        private val vFavDot: View = itemView.findViewById(R.id.vFavDot)
        private var iconJob: Job? = null

        fun bind(entry: AppEntry, isFavorite: Boolean) {
            ivIcon.clearColorFilter()
            tvName.text = entry.label
            tvName.typeface = themeTypeface
            primaryTextColor?.let { tvName.setTextColor(it) }
            accentColor?.let { vFavDot.setBackgroundColor(it) }

            val notif = notifMap[entry.packageName]
            if (showInlinePreview && notif != null && notif.preview.isNotEmpty()) {
                tvNotifPreview.text = notif.preview
                tvNotifPreview.typeface = themeTypeface
                secondaryTextColor?.let { tvNotifPreview.setTextColor(it) }
                tvNotifPreview.visibility = View.VISIBLE
            } else {
                tvNotifPreview.visibility = View.GONE
            }

            if (notif != null && notif.count > 0) {
                tvNotifBadge.text = if (notif.count > 9) "9+" else notif.count.toString()
                accentColor?.let { tvNotifBadge.backgroundTintList = ColorStateList.valueOf(it) }
                tvNotifBadge.visibility = View.VISIBLE
                vFavDot.visibility = View.GONE
            } else {
                tvNotifBadge.visibility = View.GONE
                vFavDot.visibility = if (isFavorite) View.VISIBLE else View.GONE
            }

            iconJob?.cancel()
            val cached = iconCache.getCached(entry.key)
            if (cached != null) {
                ivIcon.setImageBitmap(cached)
            } else {
                ivIcon.setImageDrawable(null)
                iconJob = scope.launch {
                    val bmp = iconCache.loadIcon(entry.key, entry.activityInfo)
                    if (bmp != null) {
                        ivIcon.setImageBitmap(bmp)
                    }
                }
            }

            itemView.setOnClickListener { onClick(entry) }
            itemView.setOnLongClickListener {
                onLongClick(entry)
                true
            }
        }
    }

    inner class FolderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivIcon: ImageView = itemView.findViewById(R.id.ivAppIcon)
        private val tvName: TextView = itemView.findViewById(R.id.tvAppName)
        private val tvNotifPreview: TextView = itemView.findViewById(R.id.tvAppNotifPreview)
        private val tvNotifBadge: TextView = itemView.findViewById(R.id.tvNotifBadge)
        private val vFavDot: View = itemView.findViewById(R.id.vFavDot)

        fun bind(folder: PrefsStore.PopupFolder) {
            tvName.text = "${folder.name} (${folder.appKeys.size})"
            tvName.typeface = themeTypeface
            primaryTextColor?.let { tvName.setTextColor(it) }
            accentColor?.let {
                ivIcon.setColorFilter(it)
                vFavDot.setBackgroundColor(it)
            }
            ivIcon.setImageResource(R.drawable.ic_folder)
            tvNotifPreview.visibility = View.GONE
            tvNotifBadge.visibility = View.GONE
            vFavDot.visibility = View.VISIBLE

            itemView.setOnClickListener { onFolderClick?.invoke(folder) }
            itemView.setOnLongClickListener {
                onFolderClick?.invoke(folder)
                true
            }
        }
    }

    companion object {
        const val TYPE_HEADER = 0
        const val TYPE_APP = 1
        const val TYPE_FOLDER = 2
    }
}
