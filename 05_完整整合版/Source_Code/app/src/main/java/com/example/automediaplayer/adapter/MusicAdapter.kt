package com.example.automediaplayer.adapter

import android.media.browse.MediaBrowser
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.automediaplayer.databinding.ItemMusicBinding

/** 只展示服务端媒体项。公开读取方法，无反射，无Activity持有播放器。 */
class MusicAdapter(private val selected: (String) -> Unit) : RecyclerView.Adapter<MusicAdapter.Holder>() {
    private var items = emptyList<MediaBrowser.MediaItem>()
    private var currentId: String? = null
    class Holder(val binding: ItemMusicBinding) : RecyclerView.ViewHolder(binding.root)
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(ItemMusicBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    override fun getItemCount() = items.size
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val description = item.description
        holder.binding.rowTitle.text = description.title
        holder.binding.rowInfo.text = "${description.subtitle} · ${description.description}\n${formatTime(description.extras?.getLong("duration") ?: 0)}"
        holder.binding.root.isSelected = item.mediaId == currentId
        holder.binding.root.contentDescription = "${description.title}，${description.subtitle}，点击播放"
        holder.binding.root.setOnClickListener { item.mediaId?.let(selected) }
    }
    fun submit(list: List<MediaBrowser.MediaItem>) { items = list.toList(); notifyDataSetChanged() }
    fun highlight(id: String?): Int {
        if (id == currentId) return -1
        val previous = items.indexOfFirst { it.mediaId == currentId }
        currentId = id
        val current = items.indexOfFirst { it.mediaId == currentId }
        if(previous >= 0) notifyItemChanged(previous)
        if(current >= 0) notifyItemChanged(current)
        return current
    }
    companion object { fun formatTime(ms: Long): String = "%02d:%02d".format(ms.coerceAtLeast(0)/60000, ms.coerceAtLeast(0)/1000%60) }
}
