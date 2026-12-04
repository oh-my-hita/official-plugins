package com.stupidtree.hita.ui.testing

import com.stupidtree.hita.api.ComposeUiPlugin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.io.File

/**
 * 已解析的 `src/main/assets/plugin.json` v2 关键字段快照。
 */
data class ParsedPluginManifest(
    val schema: Int,
    val id: String,
    val type: String,
    val name: String,
    val version: String,
    val entryClass: String,
    val requiresApi: Int,
    val composeVersion: String,
    val capabilities: List<String>,
    val provides: List<String>,
    val dependencyCount: Int,
)

/**
 * 纯 JVM 可运行的 UI 插件入口契约与 `plugin.json` 一致性断言集合。
 */
object PluginContractAssertions {

    /**
     * 校验 [ComposeUiPlugin] 的基础入口契约（`id`、`displayName`、`requiresApi`）。
     */
    fun assertEntryContract(
        plugin: ComposeUiPlugin,
        expectedId: String,
        minRequiresApi: Int = 1,
        maxRequiresApi: Int = 15,
    ) {
        assertEquals("Plugin id mismatch", expectedId, plugin.id)
        assertTrue("Plugin displayName must not be blank", plugin.displayName.isNotBlank())
        assertTrue(
            "Plugin requiresApi (${plugin.requiresApi}) must be within $minRequiresApi..$maxRequiresApi",
            plugin.requiresApi in minRequiresApi..maxRequiresApi,
        )
    }

    /**
     * 校验 [ComposeUiPlugin] 与模块 `src/main/assets/plugin.json` 清单一致且满足 v2 门禁：
     * - `schema == 2`, `type == "ui"`, `composeVersion` 非空；
     * - `manifest.id == plugin.id` 且 `manifest.entryClass == plugin::class.java.name`；
     * - 若声明了 `dependencies`，则 `manifest.requiresApi >= 15`；
     * - `plugin.requiresApi` 不高于 `manifest.requiresApi`（若 [strictRequiresApiMatch] 为 `true` 则要求严格相等）。
     */
    fun assertManifestConsistency(
        plugin: ComposeUiPlugin,
        manifestFile: File = File("src/main/assets/plugin.json"),
        strictRequiresApiMatch: Boolean = false,
    ): ParsedPluginManifest {
        assertTrue(
            "plugin.json not found at ${manifestFile.absolutePath}",
            manifestFile.isFile,
        )
        val manifest = parseManifest(manifestFile.readText(Charsets.UTF_8))

        assertEquals("plugin.json schema must be 2", 2, manifest.schema)
        assertEquals("plugin.json type must be 'ui'", "ui", manifest.type)
        assertEquals("plugin.json id must match plugin.id", plugin.id, manifest.id)
        assertEquals(
            "plugin.json entryClass must match plugin class name",
            plugin::class.java.name,
            manifest.entryClass,
        )
        assertTrue("plugin.json name must not be blank", manifest.name.isNotBlank())
        assertTrue("plugin.json version must not be blank", manifest.version.isNotBlank())
        assertTrue("plugin.json composeVersion must not be blank", manifest.composeVersion.isNotBlank())
        assertFalse(
            "plugin.json must declare at least one provides or capabilities entry",
            manifest.provides.isEmpty() && manifest.capabilities.isEmpty(),
        )
        if (manifest.dependencyCount > 0) {
            assertTrue(
                "v2 gate: UI plugin declaring dependencies must require requiresApi >= 15, got ${manifest.requiresApi}",
                manifest.requiresApi >= 15,
            )
        }
        if (strictRequiresApiMatch) {
            assertEquals(
                "plugin.requiresApi must equal manifest.requiresApi",
                manifest.requiresApi,
                plugin.requiresApi,
            )
        } else {
            assertTrue(
                "plugin.requiresApi (${plugin.requiresApi}) must be within 1..${manifest.requiresApi}",
                plugin.requiresApi in 1..manifest.requiresApi,
            )
        }
        return manifest
    }

    internal fun parseManifest(jsonText: String): ParsedPluginManifest {
        val root = MiniJsonParser(jsonText).parseValue() as? Map<*, *>
            ?: error("plugin.json root must be a JSON object")
        return ParsedPluginManifest(
            schema = (root["schema"] as? Number)?.toInt() ?: 0,
            id = root["id"] as? String ?: "",
            type = root["type"] as? String ?: "",
            name = root["name"] as? String ?: "",
            version = root["version"] as? String ?: "",
            entryClass = root["entryClass"] as? String ?: "",
            requiresApi = (root["requiresApi"] as? Number)?.toInt() ?: 0,
            composeVersion = root["composeVersion"] as? String ?: "",
            capabilities = (root["capabilities"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
            provides = (root["provides"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
            dependencyCount = (root["dependencies"] as? List<*>)?.size ?: 0,
        )
    }
}

/**
 * 极简零依赖 JSON 解析器（仅服务于测试清单校验），避免在纯 JVM 与 Android `org.json` 间产生差异。
 */
private class MiniJsonParser(private val src: String) {
    private var idx: Int = 0

    fun parseValue(): Any? {
        skipWhitespace()
        if (idx >= src.length) error("Unexpected end of JSON")
        return when (val c = src[idx]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> consumeLiteral("true", true)
            'f' -> consumeLiteral("false", false)
            'n' -> consumeLiteral("null", null)
            '-', in '0'..'9' -> parseNumber()
            else -> error("Unexpected JSON token '$c' at index $idx")
        }
    }

    private fun parseObject(): Map<String, Any?> {
        idx++ // '{'
        val result = LinkedHashMap<String, Any?>()
        skipWhitespace()
        if (peek() == '}') {
            idx++
            return result
        }
        while (true) {
            skipWhitespace()
            val key = parseString()
            skipWhitespace()
            expect(':')
            val value = parseValue()
            result[key] = value
            skipWhitespace()
            when (peek()) {
                ',' -> idx++
                '}' -> {
                    idx++
                    return result
                }
                else -> error("Expected ',' or '}' at index $idx")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        idx++ // '['
        val result = mutableListOf<Any?>()
        skipWhitespace()
        if (peek() == ']') {
            idx++
            return result
        }
        while (true) {
            result += parseValue()
            skipWhitespace()
            when (peek()) {
                ',' -> idx++
                ']' -> {
                    idx++
                    return result
                }
                else -> error("Expected ',' or ']' at index $idx")
            }
        }
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (idx < src.length) {
            val c = src[idx++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (idx >= src.length) error("Unterminated escape in JSON string")
                    when (val esc = src[idx++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            val hex = src.substring(idx, idx + 4)
                            idx += 4
                            sb.append(hex.toInt(16).toChar())
                        }
                        else -> error("Invalid escape '\\$esc' at index $idx")
                    }
                }
                else -> sb.append(c)
            }
        }
        error("Unterminated JSON string")
    }

    private fun parseNumber(): Number {
        val start = idx
        if (peek() == '-') idx++
        while (idx < src.length && src[idx] in '0'..'9') idx++
        var isFloat = false
        if (peek() == '.') {
            isFloat = true
            idx++
            while (idx < src.length && src[idx] in '0'..'9') idx++
        }
        if (peek() == 'e' || peek() == 'E') {
            isFloat = true
            idx++
            if (peek() == '+' || peek() == '-') idx++
            while (idx < src.length && src[idx] in '0'..'9') idx++
        }
        val raw = src.substring(start, idx)
        return if (isFloat) raw.toDouble() else raw.toLong()
    }

    private fun <T> consumeLiteral(literal: String, value: T): T {
        if (!src.startsWith(literal, idx)) {
            error("Expected '$literal' at index $idx")
        }
        idx += literal.length
        return value
    }

    private fun skipWhitespace() {
        while (idx < src.length && src[idx] in charArrayOf(' ', '\t', '\r', '\n')) {
            idx++
        }
    }

    private fun peek(): Char? = if (idx < src.length) src[idx] else null

    private fun expect(expected: Char) {
        if (idx >= src.length || src[idx] != expected) {
            error("Expected '$expected' at index $idx")
        }
        idx++
    }
}
