package com.stupidtree.hita.ui.next.life

import android.content.Context
import android.content.SharedPreferences

/**
 * 「生活」插件私有会话与常用宿舍房间配置存储：
 * - 支持「私有存储持久化（Context.MODE_PRIVATE）」与「仅内存临时保留」双策略；
 * - 严禁持久化或记录 `voucher`、`barcode`、`idNumber`、`mobile`、`bankCard` 等敏感信息。
 */
internal class NextLifeSessionStore(context: Context) {
    private val prefs: SharedPreferences? = runCatching {
        val targetContext = context.applicationContext ?: context
        targetContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }.getOrNull()

    private var memorySession: NextLifeSession? = null

    fun loadPolicy(): NextLifeSessionPolicy {
        val raw = prefs?.getString(KEY_POLICY, null)
        return NextLifeSessionPolicy.entries.firstOrNull { it.name == raw }
            ?: NextLifeSessionPolicy.PRIVATE_PERSISTENT
    }

    fun savePolicy(policy: NextLifeSessionPolicy) {
        prefs?.edit()?.putString(KEY_POLICY, policy.name)?.apply()
        if (!policy.persistToDisk) {
            // 切换到仅内存策略时立即擦除磁盘凭据，仅保留内存快照
            if (memorySession == null) {
                memorySession = loadSessionFromPrefs()
            }
            clearSessionPrefsOnly()
        } else {
            val current = memorySession
            if (current != null && current.mode != NextLifeSessionMode.DEMO) {
                persistSessionToPrefs(current)
            }
        }
    }

    fun loadSession(): NextLifeSession {
        val mem = memorySession
        if (mem != null && mem.mode != NextLifeSessionMode.DEMO) {
            return mem
        }
        val policy = loadPolicy()
        if (!policy.persistToDisk) {
            return mem ?: NextLifeSession()
        }
        return loadSessionFromPrefs().also { loaded ->
            if (loaded.mode != NextLifeSessionMode.DEMO) {
                memorySession = loaded
            }
        }
    }

    fun saveSession(session: NextLifeSession, policy: NextLifeSessionPolicy = loadPolicy()) {
        val sanitized = session.copy(
            accessToken = NextLifeSecurity.sanitizeTokenInput(session.accessToken),
            sportsCookie = session.sportsCookie.trim(),
        )
        memorySession = sanitized
        prefs?.edit()?.putString(KEY_POLICY, policy.name)?.apply()
        if (policy.persistToDisk && sanitized.mode != NextLifeSessionMode.DEMO) {
            persistSessionToPrefs(sanitized)
        } else {
            clearSessionPrefsOnly()
        }
    }

    fun clearAllSessions() {
        memorySession = NextLifeSession()
        clearSessionPrefsOnly()
    }

    fun loadSavedRoom(): SavedUtilityRoom? {
        val p = prefs ?: return null
        val feeItemId = p.getString(KEY_ROOM_FEE_ID, "")?.trim().orEmpty()
        val building = p.getString(KEY_ROOM_BUILDING, "")?.trim().orEmpty()
        val floor = p.getString(KEY_ROOM_FLOOR, "")?.trim().orEmpty()
        val room = p.getString(KEY_ROOM_CODE, "")?.trim().orEmpty()
        val displayName = p.getString(KEY_ROOM_DISPLAY, "")?.trim().orEmpty()
        if (feeItemId.isEmpty() || room.isEmpty()) return null
        return SavedUtilityRoom(
            feeItemId = feeItemId,
            building = building,
            floor = floor,
            room = room,
            displayName = displayName.ifEmpty { room },
        )
    }

    fun saveRoom(room: SavedUtilityRoom) {
        prefs?.edit()
            ?.putString(KEY_ROOM_FEE_ID, room.feeItemId)
            ?.putString(KEY_ROOM_BUILDING, room.building)
            ?.putString(KEY_ROOM_FLOOR, room.floor)
            ?.putString(KEY_ROOM_CODE, room.room)
            ?.putString(KEY_ROOM_DISPLAY, room.displayName)
            ?.apply()
    }

    fun clearSavedRoom() {
        prefs?.edit()
            ?.remove(KEY_ROOM_FEE_ID)
            ?.remove(KEY_ROOM_BUILDING)
            ?.remove(KEY_ROOM_FLOOR)
            ?.remove(KEY_ROOM_CODE)
            ?.remove(KEY_ROOM_DISPLAY)
            ?.apply()
    }

    private fun loadSessionFromPrefs(): NextLifeSession {
        val p = prefs ?: return NextLifeSession()
        val access = p.getString(KEY_ACCESS_CRED, "")?.trim().orEmpty()
        val cookie = p.getString(KEY_SPORTS_CRED, "")?.trim().orEmpty()
        val modeName = p.getString(KEY_MODE, "")?.trim().orEmpty()
        val mode = NextLifeSessionMode.entries.firstOrNull { it.name == modeName }
            ?: if (access.isNotEmpty() || cookie.isNotEmpty()) NextLifeSessionMode.MANUAL else NextLifeSessionMode.DEMO
        return if (access.isEmpty() && cookie.isEmpty()) {
            NextLifeSession()
        } else {
            NextLifeSession(accessToken = access, sportsCookie = cookie, mode = mode)
        }
    }

    private fun persistSessionToPrefs(session: NextLifeSession) {
        prefs?.edit()
            ?.putString(KEY_ACCESS_CRED, session.accessToken)
            ?.putString(KEY_SPORTS_CRED, session.sportsCookie)
            ?.putString(KEY_MODE, session.mode.name)
            ?.apply()
    }

    private fun clearSessionPrefsOnly() {
        prefs?.edit()
            ?.remove(KEY_ACCESS_CRED)
            ?.remove(KEY_SPORTS_CRED)
            ?.remove(KEY_MODE)
            ?.apply()
    }

    companion object {
        private const val PREFS_NAME = "ui_next_life_store"
        private const val KEY_POLICY = "session_policy"
        private const val KEY_ACCESS_CRED = "ykt_auth_cred"
        private const val KEY_SPORTS_CRED = "wtt_cookie_cred"
        private const val KEY_MODE = "session_mode"

        private const val KEY_ROOM_FEE_ID = "utility_fee_item_id"
        private const val KEY_ROOM_BUILDING = "utility_building"
        private const val KEY_ROOM_FLOOR = "utility_floor"
        private const val KEY_ROOM_CODE = "utility_room"
        private const val KEY_ROOM_DISPLAY = "utility_display"
    }
}
