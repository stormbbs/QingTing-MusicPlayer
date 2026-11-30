package com.tom.musicplayer.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * 每首歌各自的 A/B 复听点。
 *
 * 听英文资料时，一段反复听的位置往往比「上次听到哪儿」更值钱：今天标了 01:23–02:10，
 * 明天打开同一份资料还该在那儿。所以按 [FavoritesStore.keyOf] 的统一身份存，
 * 在线版和下载版算同一首，换设备前也能靠备份思路迁移。
 *
 * 写入非常低频（用户点一下才写一次），直接整份重写即可；用临时文件 + 重命名，
 * 避免写到一半被杀进程留下半截 JSON。
 */
object AbRepeatStore {

    private const val FILE = "ab_repeat.json"
    /** 只留最近标过的这些首，防止听得多以后文件无限膨胀。 */
    private const val MAX_ENTRIES = 300

    data class Entry(val aMs: Long, val bMs: Long, val enabled: Boolean) {
        val valid: Boolean get() = aMs >= 0L && bMs > aMs
    }

    @Volatile
    private var memory: LinkedHashMap<String, Entry>? = null

    @Synchronized
    private fun map(context: Context): LinkedHashMap<String, Entry> {
        memory?.let { return it }
        val loaded = LinkedHashMap<String, Entry>()
        runCatching {
            val text = File(context.filesDir, FILE).readText()
            if (text.isNotBlank()) {
                val root = JSONObject(text)
                root.keys().forEach { key ->
                    val o = root.optJSONObject(key) ?: return@forEach
                    val a = o.optLong("a", -1L)
                    val b = o.optLong("b", -1L)
                    if (a >= 0L && b > a) {
                        loaded[key] = Entry(a, b, o.optBoolean("enabled", true))
                    }
                }
            }
        }
        memory = loaded
        return loaded
    }

    @Synchronized
    fun get(context: Context, key: String): Entry? = map(context)[key]

    @Synchronized
    fun save(context: Context, key: String, entry: Entry) {
        val data = map(context)
        data.remove(key)
        data[key] = entry
        while (data.size > MAX_ENTRIES) {
            val oldest = data.keys.firstOrNull() ?: break
            data.remove(oldest)
        }
        flushSnapshot(context, data)
    }

    @Synchronized
    fun remove(context: Context, key: String) {
        val data = map(context)
        data.remove(key)
        flushSnapshot(context, data)
    }

    /** 全量导出用：备份 / 排查时能一次拿到所有标过的点。 */
    @Synchronized
    fun all(context: Context): Map<String, Entry> = LinkedHashMap(map(context))

    @Synchronized
    fun replaceAll(context: Context, entries: Map<String, Entry>) {
        val data = LinkedHashMap<String, Entry>()
        entries.forEach { (key, entry) -> if (entry.valid) data[key] = entry }
        memory = data
        flushSnapshot(context, data)
    }

    private fun flushSnapshot(context: Context, data: LinkedHashMap<String, Entry>) {
        runCatching {
            val root = JSONObject()
            data.forEach { (key, entry) ->
                root.put(
                    key,
                    JSONObject()
                        .put("a", entry.aMs)
                        .put("b", entry.bMs)
                        .put("enabled", entry.enabled)
                )
            }
            val target = File(context.filesDir, FILE)
            val tmp = File(context.filesDir, "$FILE.tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(target)) tmp.copyTo(target, overwrite = true)
        }
    }
}
