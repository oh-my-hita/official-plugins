package com.stupidtree.hita.ui.next.todo

import android.content.Context
import java.util.UUID

/**
 * 纯 Kotlin 无依赖编解码器：用于本地个人待办的轻量持久化与纯 JVM 单元测试。
 *
 * 格式：每行一条记录，6 列以 TAB (`\t`) 分隔，字段内部转义 `\`、`\t`、`\n`、`\r`。
 */
internal object LocalTodoCodec {

    fun encode(entries: List<NextTodoEntry>): String = buildString {
        entries.filter { it.origin == NextTodoOrigin.LOCAL }.forEachIndexed { index, entry ->
            if (index > 0) append('\n')
            append(escape(entry.rawId))
            append('\t')
            append(escape(entry.title))
            append('\t')
            append(escape(entry.courseTitle))
            append('\t')
            append(escape(entry.note))
            append('\t')
            append(entry.dueAt)
            append('\t')
            append(if (entry.completed) '1' else '0')
        }
    }

    fun decode(raw: String): List<NextTodoEntry> {
        if (raw.isBlank()) return emptyList()
        val result = mutableListOf<NextTodoEntry>()
        for (line in raw.split('\n')) {
            if (line.isBlank()) continue
            val parts = line.split('\t')
            if (parts.size < 6) continue
            val rawId = unescape(parts[0]).trim()
            val title = unescape(parts[1]).trim()
            if (rawId.isEmpty() || title.isEmpty()) continue
            val courseTitle = unescape(parts[2]).trim()
            val note = unescape(parts[3])
            val dueAt = parts[4].trim().toLongOrNull() ?: 0L
            val completed = parts[5].trim() == "1"
            result += NextTodoEntry(
                uid = "${NextTodoOrigin.LOCAL.name}/$rawId",
                rawId = rawId,
                origin = NextTodoOrigin.LOCAL,
                title = title,
                courseTitle = courseTitle,
                note = note,
                dueAt = dueAt,
                completed = completed,
            )
        }
        return result
    }

    private fun escape(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '\\' -> append("\\\\")
                '\t' -> append("\\t")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(ch)
            }
        }
    }

    private fun unescape(text: String): String = buildString(text.length) {
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == '\\' && i + 1 < text.length) {
                when (text[i + 1]) {
                    '\\' -> append('\\')
                    't' -> append('\t')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    else -> {
                        append('\\')
                        append(text[i + 1])
                    }
                }
                i += 2
            } else {
                append(ch)
                i += 1
            }
        }
    }
}

/**
 * 个人本地待办轻量存储（仅存插件私有 SharedPreferences，不含任何账号或 Cookie 凭据）。
 */
internal class LocalTodoStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): List<NextTodoEntry> {
        val raw = runCatching { prefs.getString(KEY_ITEMS, "") }.getOrNull().orEmpty()
        return LocalTodoCodec.decode(raw)
    }

    fun add(
        title: String,
        courseTitle: String,
        note: String,
        dueAt: Long,
    ): List<NextTodoEntry> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return load()
        val rawId = UUID.randomUUID().toString()
        val created = NextTodoEntry(
            uid = "${NextTodoOrigin.LOCAL.name}/$rawId",
            rawId = rawId,
            origin = NextTodoOrigin.LOCAL,
            title = cleanTitle,
            courseTitle = courseTitle.trim(),
            note = note.trim(),
            dueAt = dueAt.coerceAtLeast(0L),
            completed = false,
        )
        val updated = listOf(created) + load()
        save(updated)
        return updated
    }

    fun setCompleted(rawId: String, completed: Boolean): List<NextTodoEntry> {
        val updated = load().map { entry ->
            if (entry.rawId == rawId) entry.copy(completed = completed) else entry
        }
        save(updated)
        return updated
    }

    fun delete(rawId: String): List<NextTodoEntry> {
        val updated = load().filterNot { it.rawId == rawId }
        save(updated)
        return updated
    }

    private fun save(entries: List<NextTodoEntry>) {
        prefs.edit().putString(KEY_ITEMS, LocalTodoCodec.encode(entries)).apply()
    }

    companion object {
        private const val PREFS_NAME = "oh_my_hita_next_local_todos"
        private const val KEY_ITEMS = "items_v1"
    }
}
