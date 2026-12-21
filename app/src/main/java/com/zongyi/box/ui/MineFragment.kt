package com.zongyi.box.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.zongyi.box.R
import com.zongyi.box.data.DownloadStore
import com.zongyi.box.data.Store
import com.zongyi.box.databinding.FragmentMineBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MineFragment : Fragment() {

    private var _b: FragmentMineBinding? = null
    private val b get() = _b!!
    private var showHistory = true
    private var showCache = false

    /** 最近一次列表结构快照（任务 key+状态 + 完成数），用于区分"仅进度变化"与"结构变化" */
    private var lastCacheSig = ""

    /** 缓存分组展开状态（跨 reload 保留） */
    private val expandedGroups = mutableSetOf<String>()

    private fun cacheSignature(): String {
        val t = com.zongyi.box.data.CacheManager.all().joinToString(",") { "${it.key}:${it.state}" }
        return "$t|${DownloadStore.list(requireContext()).size}"
    }

    /**
     * 缓存进度回调：结构变化（增删任务/状态切换）才重建列表；
     * 仅进度跳动时走适配器局部刷新，按钮全程不动。
     */
    /** 缓存监听器（同一实例用于注册与注销） */
    private val cacheListener = { onCacheChanged() }

    private fun onCacheChanged() {
        val v = _b ?: return
        if (!showCache) return
        val sig = cacheSignature()
        if (sig != lastCacheSig) {
            lastCacheSig = sig
            reload()
        } else {
            (v.rvMine.adapter as? CacheTabAdapter)?.updateProgress()
        }
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentMineBinding.inflate(i, c, false)
        return b.root
    }

    override fun onViewCreated(v: View, s: Bundle?) {
        b.rvMine.layoutManager = LinearLayoutManager(requireContext())
        com.zongyi.box.data.CacheManager.addListener(cacheListener)
        b.chipHistory.setOnClickListener {
            if (!b.chipHistory.isChecked) b.chipHistory.isChecked = true
            showHistory = true; showCache = false; reload()
        }
        b.chipFav.setOnClickListener {
            if (!b.chipFav.isChecked) b.chipFav.isChecked = true
            showHistory = false; showCache = false; reload()
        }
        b.chipCache.setOnClickListener {
            if (!b.chipCache.isChecked) b.chipCache.isChecked = true
            showHistory = false; showCache = true; reload()
        }
        b.btnClear.setOnClickListener {
            if (showCache) {
                // 清空缓存：删除所有任务 + 全部视频文件与记录，需二次确认
                androidx.appcompat.app.AlertDialog.Builder(requireContext(), R.style.Theme_ZongYiBox)
                    .setTitle("清空全部缓存")
                    .setMessage("将删除下载中/已暂停的任务和所有已缓存视频，确定继续？")
                    .setPositiveButton("删除") { _, _ ->
                        com.zongyi.box.data.CacheManager.all()
                            .forEach { com.zongyi.box.data.CacheManager.delete(requireContext(), it.key) }
                        DownloadStore.clearAll(requireContext())
                        reload()
                    }
                    .setNegativeButton("取消", null)
                    .show()
            } else if (showHistory) {
                Store.clearHistory(requireContext())
                reload()
            }
        }
        // AI 接入（appfunction）：开关本地桥接服务，展示端点与令牌
        b.rowAi.setOnClickListener { showAiBridgeDialog() }
        reload()
    }

    private fun aiStatusText(): String {
        val ctx = requireContext()
        return if (com.zongyi.box.data.AiBridge.isRunning()) {
            "运行中 :${com.zongyi.box.data.AiBridge.port(ctx)}"
        } else "未开启"
    }

    private fun refreshAiStatus() {
        b.tvAiStatus.text = aiStatusText()
    }

    /** AI 接入（appfunction）：开关 + 端点/令牌展示，AI 侧凭令牌经 HTTP 调用 app 功能 */
    private fun showAiBridgeDialog() {
        val ctx = requireContext()
        val switch = com.google.android.material.switchmaterial.SwitchMaterial(ctx).apply {
            isChecked = com.zongyi.box.data.AiBridge.isRunning()
            text = if (isChecked) "已开启，等待 AI 接入" else "已关闭"
        }
        val tvEndpoint = android.widget.TextView(ctx).apply {
            textSize = 13f
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.text_primary))
            setPadding(0, 24, 0, 4)
            text = "端点：${endpointText()}"
        }
        val tvToken = android.widget.TextView(ctx).apply {
            textSize = 12f
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.text_secondary))
            setPadding(0, 4, 0, 4)
            text = "令牌：${com.zongyi.box.data.AiBridge.token(ctx)}"
        }
        val tvTip = android.widget.TextView(ctx).apply {
            textSize = 12f
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.text_secondary))
            setPadding(0, 16, 0, 0)
            text = "开启后 AI（本机或局域网）可通过 HTTP 调用 app 的搜索、详情、播放、历史、收藏，" +
                "以及体育赛程、直播/录像播放与播放器控制（倍速/画面比例/侧栏/控制条/切线路）等功能：\n" +
                "GET /appfunction 功能清单 · POST /appfunction/call 调用\n鉴权：X-Api-Token 或 ?token="
        }
        val btnCopy = android.widget.TextView(ctx).apply {
            textSize = 13f
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.accent))
            setPadding(0, 20, 0, 0)
            text = "复制端点与令牌"
            setOnClickListener {
                val text = "端点：${endpointText()}\n令牌：${com.zongyi.box.data.AiBridge.token(ctx)}"
                ctx.getSystemService(android.content.ClipboardManager::class.java)
                    .setPrimaryClip(android.content.ClipData.newPlainText("appfunction", text))
                Toast.makeText(ctx, "已复制", Toast.LENGTH_SHORT).show()
            }
        }
        val box = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(56, 40, 56, 24)
            addView(switch)
            addView(tvEndpoint)
            addView(tvToken)
            addView(btnCopy)
            addView(tvTip)
        }
        androidx.appcompat.app.AlertDialog.Builder(ctx, R.style.Theme_ZongYiBox)
            .setTitle("AI 接入")
            .setView(box)
            .setPositiveButton("完成", null)
            .setOnDismissListener { refreshAiStatus() }
            .show()
        switch.setOnCheckedChangeListener { _, checked ->
            com.zongyi.box.data.AiBridge.setEnabled(ctx, checked)
            switch.text = if (checked) "已开启，等待 AI 接入" else "已关闭"
            if (checked) {
                tvEndpoint.text = "端点：${endpointText()}"
                Toast.makeText(ctx, "AI 接入已开启：${endpointText()}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun endpointText(): String {
        val ip = com.zongyi.box.data.AiBridge.lanIp() ?: "127.0.0.1"
        return "http://$ip:${com.zongyi.box.data.AiBridge.port(requireContext())}/appfunction"
    }

    override fun onResume() {
        super.onResume()
        if (_b != null) {
            reload()
            refreshAiStatus()
        }
    }

    private fun reload() {
        val ctx = requireContext()
        b.tvTitle.setText(
            when {
                showHistory -> R.string.history
                showCache -> R.string.downloads
                else -> R.string.favorites
            }
        )
        b.btnClear.visibility = if (showCache || showHistory) View.VISIBLE else View.GONE
        b.btnClear.text = if (showCache) "清空缓存" else "清空"

        when {
            showHistory -> {
                val list = Store.history(ctx)
                b.tvEmpty.text = getString(R.string.empty)
                b.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                b.rvMine.adapter = HistoryAdapter(list,
                    onOpen = { entry ->
                        ctx.startActivity(android.content.Intent(ctx, DetailActivity::class.java).apply {
                            putExtra("id", entry.vodId)
                            putExtra("title", entry.title)
                            putExtra("cover", entry.cover)
                            putExtra("src", entry.srcKey)
                        })
                    },
                    onRemove = { entry ->
                        Store.removeHistory(ctx, entry.vodId, entry.srcKey)
                        reload()
                    })
            }
            showCache -> {
                // 进行中/暂停/失败的任务在前，已完成的缓存按片名分组展示（同部剧收进同组，可展开看各集）。
                // 复用已挂载的适配器就地更新数据：进度回调很频繁，
                // 每次都重建适配器会导致 ViewHolder 全量刷新、吞掉按钮点击
                lastCacheSig = cacheSignature()
                val tasks = com.zongyi.box.data.CacheManager.all()
                val done = DownloadStore.list(ctx)
                // 分组：同 片名+来源+vodId 归一组，按最近缓存时间排序
                val groups = done
                    .groupBy { "${it.title}|${it.srcKey}|${it.vodId}" }
                    .map { (k, entries) ->
                        CacheGroup(
                            key = k,
                            title = entries.first().title,
                            cover = entries.first().cover,
                            srcKey = entries.first().srcKey,
                            entries = entries.sortedBy { it.createdAt }
                        )
                    }
                    .sortedByDescending { it.entries.maxOf { e -> e.createdAt } }
                b.tvEmpty.text = "暂无缓存\n播放页右上角「缓存」可下载本集，离线观看"
                b.tvEmpty.visibility = if (tasks.isEmpty() && groups.isEmpty()) View.VISIBLE else View.GONE
                val existing = b.rvMine.adapter as? CacheTabAdapter
                if (existing != null) {
                    existing.submit(tasks, groups, expandedGroups)
                } else {
                    b.rvMine.adapter = CacheTabAdapter(
                        tasks, groups, expandedGroups,
                        onPause = { com.zongyi.box.data.CacheManager.pause(it.key) },
                        onResume = { com.zongyi.box.data.CacheManager.resume(requireContext(), it.key) },
                        onDeleteTask = { com.zongyi.box.data.CacheManager.delete(requireContext(), it.key) },
                        onToggleGroup = { key ->
                            if (!expandedGroups.add(key)) expandedGroups.remove(key)
                            reload()
                        },
                        onOpen = { entry -> openOffline(ctx, entry) },
                        onRemove = { entry ->
                            DownloadStore.remove(ctx, entry)
                            reload()
                        })
                }
            }
            else -> {
                val list = Store.favorites(ctx).map { it.item }
                b.tvEmpty.text = getString(R.string.empty)
                b.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                b.rvMine.adapter = FavAdapter(list) { Nav.detail(ctx, it) }
            }
        }
    }

    /** 离线播放：本地缓存播放列表直接交给播放器，全程零网络 */
    private fun openOffline(ctx: android.content.Context, entry: DownloadStore.DownloadEntry) {
        ctx.startActivity(android.content.Intent(ctx, PlayerActivity::class.java).apply {
            putExtra("id", entry.vodId)
            putExtra("sid", entry.sid)
            putExtra("nid", entry.nid)
            putExtra("title", entry.title)
            putExtra("cover", entry.cover)
            putExtra("episodeName", entry.episodeName)
            putExtra("src", entry.srcKey)
            putExtra(
                "offlinePlaylist",
                DownloadStore.playlistOf(java.io.File(entry.dir)).absolutePath
            )
        })
    }

    override fun onDestroyView() {
        com.zongyi.box.data.CacheManager.removeListener(cacheListener)
        _b = null
        super.onDestroyView()
    }
}

private val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)

class HistoryAdapter(
    private val items: List<com.zongyi.box.data.HistoryEntry>,
    private val onOpen: (com.zongyi.box.data.HistoryEntry) -> Unit,
    private val onRemove: (com.zongyi.box.data.HistoryEntry) -> Unit
) : RecyclerView.Adapter<HistoryAdapter.VH>() {

    inner class VH(val b: com.zongyi.box.databinding.ItemMineRowBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(com.zongyi.box.databinding.ItemMineRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val item = items[pos]
        h.b.imgCover.load(item.cover) { crossfade(true) }
        h.b.tvTitle.text = item.title
        h.b.tvSub.text = item.episodeName.ifBlank { "第${item.nid}集" }
        val tag = if (item.srcKey == com.zongyi.box.data.Src.JUZI.key) ""
        else "[${com.zongyi.box.data.Src.of(item.srcKey).label}] "
        val pct = if (item.durationMs > 0) " · 已看 ${item.positionMs * 100 / item.durationMs}%" else ""
        h.b.tvTime.text = tag + fmt.format(Date(item.updatedAt)) + pct
        h.b.btnRemove.setOnClickListener { onRemove(item) }
        h.b.root.setOnClickListener { onOpen(item) }
    }
}

class FavAdapter(
    private val items: List<com.zongyi.box.data.VodItem>,
    private val onOpen: (com.zongyi.box.data.VodItem) -> Unit
) : RecyclerView.Adapter<FavAdapter.VH>() {

    inner class VH(val b: com.zongyi.box.databinding.ItemMineRowBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(com.zongyi.box.databinding.ItemMineRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val item = items[pos]
        h.b.imgCover.load(item.cover) { crossfade(true) }
        h.b.tvTitle.text = item.title
        h.b.tvSub.text = item.actors.ifBlank { item.remark }
        h.b.tvTime.visibility = android.view.View.GONE
        h.b.btnRemove.visibility = android.view.View.GONE
        h.b.root.setOnClickListener { onOpen(item) }
    }
}

/** 已完成缓存的剧分组：同 片名+来源+vodId 归一组 */
data class CacheGroup(
    val key: String,
    val title: String,
    val cover: String,
    val srcKey: String,
    val entries: List<DownloadStore.DownloadEntry>
) {
    val totalSizeBytes: Long get() = entries.sumOf { it.sizeBytes }
}

/**
 * 缓存页适配器（分组版）：
 * - 顶部平铺：进行中/暂停/失败任务（进度条 + 暂停/继续/删除）
 * - 下方按片名分组：组头显示剧名 + 集数 + 总大小，点击展开/收起各集
 * - 展开的集行：点击离线播放，删除按钮删该集文件；组头长按删整部剧
 */
class CacheTabAdapter(
    private var tasks: List<com.zongyi.box.data.CacheManager.Task>,
    private var groups: List<CacheGroup>,
    private var expanded: MutableSet<String>,
    private val onPause: (com.zongyi.box.data.CacheManager.Task) -> Unit,
    private val onResume: (com.zongyi.box.data.CacheManager.Task) -> Unit,
    private val onDeleteTask: (com.zongyi.box.data.CacheManager.Task) -> Unit,
    private val onToggleGroup: (String) -> Unit,
    private val onOpen: (DownloadStore.DownloadEntry) -> Unit,
    private val onRemove: (DownloadStore.DownloadEntry) -> Unit
) : RecyclerView.Adapter<CacheTabAdapter.VH>() {

    companion object {
        /** 局部刷新标记：只更新进度条/文字，不重绑按钮 */
        const val PAYLOAD_PROGRESS = "progress"
        const val TYPE_TASK = 0
        const val TYPE_GROUP = 1
        const val TYPE_ENTRY = 2
    }

    /** 行模型：任务 / 分组头 / 组内单集 */
    private data class Row(
        val type: Int,
        val task: com.zongyi.box.data.CacheManager.Task? = null,
        val group: CacheGroup? = null,
        val entry: DownloadStore.DownloadEntry? = null
    )

    /** 由 tasks + groups + expanded 展开状态推导扁平行列表 */
    private var rows: List<Row> = emptyList()

    private fun rebuildRows() {
        val r = mutableListOf<Row>()
        r.addAll(tasks.map { Row(TYPE_TASK, task = it) })
        for (g in groups) {
            r.add(Row(TYPE_GROUP, group = g))
            if (g.key in expanded) {
                g.entries.forEach { r.add(Row(TYPE_ENTRY, entry = it)) }
            }
        }
        rows = r
    }

    // 构造函数传入 tasks/groups 后立即构建 rows，否则首次进入缓存页 rows 为空 → 列表全空
    init { rebuildRows() }

    inner class VH(val b: com.zongyi.box.databinding.ItemMineRowBinding) : RecyclerView.ViewHolder(b.root)

    /** 就地更新列表数据（任务增减/状态切换用），不重建适配器 */
    fun submit(
        newTasks: List<com.zongyi.box.data.CacheManager.Task>,
        newGroups: List<CacheGroup>,
        newExpanded: MutableSet<String>
    ) {
        tasks = newTasks
        groups = newGroups
        expanded = newExpanded
        rebuildRows()
        notifyDataSetChanged()
    }

    /**
     * 仅刷新进行中任务的进度条与文字（payload 局部重绑），
     * 按钮不重设监听——解决"下载中按钮点不动"的问题
     */
    fun updateProgress() {
        for (i in rows.indices) {
            if (rows[i].type == TYPE_TASK) notifyItemChanged(i, PAYLOAD_PROGRESS)
        }
    }

    override fun getItemViewType(pos: Int) = rows[pos].type

    override fun onBindViewHolder(h: VH, pos: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_PROGRESS)) {
            val task = rows.getOrNull(pos)?.task
            if (task == null || task.state != com.zongyi.box.data.CacheManager.State.RUNNING) {
                onBindViewHolder(h, pos)  // 行已非任务/状态变了，退回全量绑定
                return
            }
            h.b.pbTask.isIndeterminate = task.total <= 0
            h.b.pbTask.progress = task.progressPct
            h.b.tvTime.text =
                if (task.total > 0) "缓存中 ${task.progressPct}%（${task.done}/${task.total} 段）" else "准备中…"
            return  // 只更新进度视图，按钮保持原样
        }
        super.onBindViewHolder(h, pos, payloads)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(com.zongyi.box.databinding.ItemMineRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = rows.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val row = rows.getOrNull(pos) ?: return
        when (row.type) {
            TYPE_TASK -> row.task?.let { bindTask(h, it) }
            TYPE_GROUP -> row.group?.let { bindGroup(h, it) }
            TYPE_ENTRY -> row.entry?.let { bindEntry(h, it) }
        }
    }

    private fun bindTask(h: VH, task: com.zongyi.box.data.CacheManager.Task) {
        h.b.imgCover.load(task.cover) { crossfade(true) }
        h.b.tvTitle.text = task.title
        h.b.tvSub.text = task.episodeName.ifBlank { "第${task.nid}集" }
        h.b.pbTask.visibility = View.VISIBLE
        when (task.state) {
            com.zongyi.box.data.CacheManager.State.RUNNING -> {
                h.b.pbTask.isIndeterminate = task.total <= 0
                h.b.pbTask.progress = task.progressPct
                h.b.tvTime.text = if (task.total > 0) "缓存中 ${task.progressPct}%（${task.done}/${task.total} 段）" else "准备中…"
                h.b.btnAction.visibility = View.VISIBLE
                h.b.btnAction.setImageResource(R.drawable.ic_pause)
                h.b.btnAction.setOnClickListener { onPause(task) }
            }
            com.zongyi.box.data.CacheManager.State.PAUSED -> {
                h.b.pbTask.isIndeterminate = false
                h.b.pbTask.progress = task.progressPct
                h.b.tvTime.text = "已暂停 · ${task.progressPct}%"
                h.b.btnAction.visibility = View.VISIBLE
                h.b.btnAction.setImageResource(R.drawable.ic_play)
                h.b.btnAction.setOnClickListener { onResume(task) }
            }
            com.zongyi.box.data.CacheManager.State.FAILED -> {
                h.b.pbTask.isIndeterminate = false
                h.b.tvTime.text = "缓存失败：${task.error ?: "未知错误"}"
                h.b.btnAction.visibility = View.VISIBLE
                h.b.btnAction.setImageResource(R.drawable.ic_play)  // 重试
                h.b.btnAction.setOnClickListener { onResume(task) }
            }
            else -> h.b.btnAction.visibility = View.GONE
        }
        // 删除任务：取消/移除队列 + 删已下载分片；根视图不响应点击（任务未完成不可播）
        h.b.btnRemove.setOnClickListener { onDeleteTask(task) }
        h.b.root.setOnClickListener(null)
        h.b.root.isClickable = false
    }

    /** 分组头：剧名 + 集数 + 总大小，点击展开/收起；长按或删除按钮 = 删整部剧 */
    private fun bindGroup(h: VH, g: CacheGroup) {
        h.b.imgCover.load(g.cover) { crossfade(true) }
        h.b.tvTitle.text = g.title
        h.b.tvSub.text = "共 ${g.entries.size} 集 · %.1f MB".format(g.totalSizeBytes / 1048576f)
        h.b.pbTask.visibility = View.GONE
        h.b.btnAction.visibility = View.GONE
        val tag = if (g.srcKey == com.zongyi.box.data.Src.JUZI.key) ""
        else "[${com.zongyi.box.data.Src.of(g.srcKey).label}] "
        h.b.tvTime.text = "${tag}${if (g.key in expanded) "点击收起各集" else "点击展开各集"}"
        h.b.root.setOnClickListener { onToggleGroup(g.key) }
        // 长按组头 = 删除整部剧
        h.b.root.setOnLongClickListener {
            android.app.AlertDialog.Builder(h.b.root.context, R.style.Theme_ZongYiBox)
                .setTitle("删除《${g.title}》")
                .setMessage("将删除该剧全部 ${g.entries.size} 集的缓存文件，确定继续？")
                .setPositiveButton("删除") { _, _ ->
                    g.entries.forEach { onRemove(it) }
                }
                .setNegativeButton("取消", null)
                .show()
            true
        }
        h.b.btnRemove.setOnClickListener {
            g.entries.forEach { onRemove(it) }
        }
    }

    /** 组内单集行：点击离线播放，删除按钮删该集；左缩进体现层级 */
    private fun bindEntry(h: VH, item: DownloadStore.DownloadEntry) {
        h.b.imgCover.load(item.cover) { crossfade(true) }
        h.b.tvTitle.text = item.episodeName.ifBlank { "第${item.nid}集" }
        h.b.tvSub.text = "第${item.nid}集"
        h.b.pbTask.visibility = View.GONE
        h.b.btnAction.visibility = View.GONE
        h.b.tvTime.text = "已缓存 · %.1f MB".format(item.sizeBytes / 1048576f)
        h.b.root.setPadding(
            h.b.root.paddingLeft + 24,
            h.b.root.paddingTop, h.b.root.paddingRight, h.b.root.paddingBottom
        )
        h.b.btnRemove.setOnClickListener { onRemove(item) }
        h.b.root.setOnClickListener { onOpen(item) }
    }
}
