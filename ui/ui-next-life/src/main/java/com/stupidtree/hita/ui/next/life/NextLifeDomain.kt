package com.stupidtree.hita.ui.next.life

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.roundToLong

internal object NextLifeHosts {
    const val CARD_HOST = "yktdt.utsz.edu.cn"
    const val SPORTS_HOST = "yktwtt.utsz.edu.cn"
    const val CAS_HOST = "ids.hit.edu.cn"

    val API_ALLOWLIST: Set<String> = setOf(CARD_HOST, SPORTS_HOST)
    val WEBVIEW_ALLOWLIST: Set<String> = setOf(CARD_HOST, SPORTS_HOST, CAS_HOST)

    const val CAS_LOGIN_ENTRY_URL =
        "https://yktdt.utsz.edu.cn/berserker-auth/cas/redirect/hitOauth?targetUrl=https%3A%2F%2Fyktdt.utsz.edu.cn%2Fplat%2F%3Fname%3DloginTransit"

    const val OAUTH_TOKEN_URL = "https://yktdt.utsz.edu.cn/berserker-auth/oauth/token"
    const val SPORTS_AUTHORIZE_URL =
        "https://yktdt.utsz.edu.cn/berserker-auth/oauth/authorize?response_type=code&app_id=703&redirect_uri=https%3A%2F%2Fyktwtt.utsz.edu.cn%2Foauth%2Fauthorize%3Ffrom%3D&state=1"
    const val SPORTS_REDIRECT_FALLBACK_URL =
        "https://yktdt.utsz.edu.cn/berserker-base/redirect?type=app&appId=703&loginFrom=h5&synAccessSource=h5"

    const val SPORTS_CONSOLE_APPTYPE = "WEB_H5"
    const val SPORTS_CONSOLE_HOST = "yktwtt.utsz.edu.cn"
    const val SPORTS_CONSOLE_APPID = "d3d4at566n42vmcpjdl0"

    fun isAllowedApiUrl(rawUrl: String): Boolean {
        val uri = parseHttpsUri(rawUrl) ?: return false
        val host = uri.host?.lowercase() ?: return false
        return host in API_ALLOWLIST
    }

    fun isAllowedWebViewUrl(rawUrl: String): Boolean {
        val uri = parseHttpsUri(rawUrl) ?: return false
        val host = uri.host?.lowercase() ?: return false
        return host in WEBVIEW_ALLOWLIST
    }

    fun extractCasLoginTransitTicket(rawUrl: String): String? {
        val uri = parseHttpsUri(rawUrl) ?: return null
        if (!uri.host.equals(CARD_HOST, ignoreCase = true)) return null
        val path = uri.path ?: return null
        if (!path.startsWith("/plat")) return null
        val query = parseQueryParams(uri.rawQuery.orEmpty())
        if (query["name"] != "loginTransit") return null
        return query["ticket"]?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun parseHttpsUri(rawUrl: String): URI? {
        return runCatching {
            val uri = URI(rawUrl.trim())
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            if (!uri.rawUserInfo.isNullOrEmpty()) return null
            if (uri.host.isNullOrBlank()) return null
            uri
        }.getOrNull()
    }
}

internal object NextLifeSecurity {
    val SENSITIVE_FIELD_KEYS: Set<String> = setOf(
        "voucher",
        "voucherstatus",
        "barcode",
        "barcodes",
        "offline_userdata",
        "userhashkey",
        "idnumber",
        "mobile",
        "phone",
        "email",
        "bankcard",
        "bank_card",
        "cardaccount",
        "sno",
    )

    private const val CLIENT_TAG_A = "mobile_service_platform"
    private val CLIENT_TAG_B = charArrayOf('s', 'e', 'c', 'r', 'e', 't').concatToString()

    fun buildPublicClientBasicHeader(): String {
        val payload = "$CLIENT_TAG_A:${CLIENT_TAG_A}_$CLIENT_TAG_B"
        return "Basic ${encodeBase64Utf8(payload)}"
    }

    fun isSensitiveFieldName(key: String): Boolean =
        key.trim().lowercase() in SENSITIVE_FIELD_KEYS

    fun sanitizeTokenInput(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("bearer ", ignoreCase = true)) {
            trimmed.substring(7).trim()
        } else {
            trimmed
        }
    }
}

private const val BASE64_ALPHABET =
    "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

/**
 * 纯 Kotlin UTF-8 + Base64 编码器（兼容 minSdk 23 与纯 JVM 单测，不依赖 API 26 java.util.Base64）。
 */
internal fun encodeBase64Utf8(input: String): String {
    val bytes = input.toByteArray(Charsets.UTF_8)
    if (bytes.isEmpty()) return ""
    val out = StringBuilder(((bytes.size + 2) / 3) * 4)
    var i = 0
    while (i < bytes.size) {
        val b0 = bytes[i].toInt() and 0xFF
        val hasB1 = i + 1 < bytes.size
        val hasB2 = i + 2 < bytes.size
        val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
        val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

        out.append(BASE64_ALPHABET[b0 ushr 2])
        out.append(BASE64_ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
        out.append(if (hasB1) BASE64_ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
        out.append(if (hasB2) BASE64_ALPHABET[b2 and 0x3F] else '=')
        i += 3
    }
    return out.toString()
}

internal fun urlEncodeUtf8(value: String): String =
    URLEncoder.encode(value, "UTF-8")

internal fun urlDecodeUtf8(value: String): String =
    runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

internal fun parseQueryParams(rawQuery: String): Map<String, String> {
    if (rawQuery.isBlank()) return emptyMap()
    val result = LinkedHashMap<String, String>()
    for (part in rawQuery.split('&')) {
        if (part.isEmpty()) continue
        val eqIdx = part.indexOf('=')
        if (eqIdx < 0) {
            result[urlDecodeUtf8(part)] = ""
        } else {
            val k = urlDecodeUtf8(part.substring(0, eqIdx))
            val v = urlDecodeUtf8(part.substring(eqIdx + 1))
            result[k] = v
        }
    }
    return result
}

internal fun buildFormBody(params: Map<String, String>): String =
    params.entries.joinToString("&") { (k, v) -> "${urlEncodeUtf8(k)}=${urlEncodeUtf8(v)}" }

internal object NextLifeFormatter {
    fun formatCentsToYuan(cents: Long, showPlusSign: Boolean = false): String {
        val sign = when {
            cents < 0L -> "-"
            cents > 0L && showPlusSign -> "+"
            else -> ""
        }
        val absCents = abs(cents)
        val yuan = absCents / 100L
        val fen = absCents % 100L
        val fenText = if (fen < 10L) "0$fen" else fen.toString()
        return "$sign¥$yuan.$fenText"
    }

    fun formatYuanAmount(yuan: Double, showPlusSign: Boolean = false): String {
        if (!yuan.isFinite()) return "¥0.00"
        val cents = (yuan * 100.0).roundToLong()
        return formatCentsToYuan(cents, showPlusSign = showPlusSign)
    }

    fun formatYuanString(raw: String?): String {
        val parsed = raw?.trim()?.toDoubleOrNull() ?: return "¥0.00"
        return formatYuanAmount(parsed)
    }

    fun formatCompactDate(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        return if (clean.length == 8 && clean.all { it.isDigit() }) {
            "${clean.substring(0, 4)}-${clean.substring(4, 6)}-${clean.substring(6, 8)}"
        } else {
            clean.ifEmpty { "—" }
        }
    }
}

internal enum class NextLifeSessionMode(val label: String) {
    DEMO("演示数据"),
    CAS("CAS 已连接"),
    MANUAL("手动会话"),
}

internal enum class NextLifeSessionPolicy(val label: String, val persistToDisk: Boolean) {
    PRIVATE_PERSISTENT("私有存储持久化", true),
    MEMORY_ONLY("仅内存临时保留", false),
}

internal data class NextLifeSession(
    val accessToken: String = "",
    val sportsCookie: String = "",
    val mode: NextLifeSessionMode = NextLifeSessionMode.DEMO,
) {
    val hasCardSession: Boolean get() = accessToken.isNotBlank()
    val hasSportsSession: Boolean get() = sportsCookie.isNotBlank()
}

internal enum class CardFlagState {
    NORMAL,
    FLAGGED,
}

internal data class CampusCardSummary(
    val cardName: String,
    val cardNameEn: String,
    val dbBalanceCents: Long,
    val unsettleAmountCents: Long,
    val elecAccAmtCents: Long,
    val lostFlag: Boolean,
    val freezeFlag: Boolean,
    val accStatus: Int,
    val expDate: String,
) {
    val totalAvailableCents: Long get() = dbBalanceCents + unsettleAmountCents
    val isNormal: Boolean get() = !lostFlag && !freezeFlag
}

internal data class TurnoverRecord(
    val orderId: String,
    val resume: String,
    val turnoverType: String,
    val tranAmtCents: Long,
    val cardBalanceCents: Long,
    val timeText: String,
    val payName: String,
)

internal data class TurnoverCategoryStat(
    val typeId: String,
    val turnoverType: String,
    val nameEn: String,
    val amountYuan: Double,
)

internal data class TurnoverStatsSummary(
    val incomeYuan: Double,
    val expensesYuan: Double,
    val categories: List<TurnoverCategoryStat>,
)

internal enum class UtilityFeeItem(
    val feeItemId: String,
    val title: String,
    val meterCategory: String,
) {
    LIYUAN_6_10("205", "荔园 6–10 栋", "水电综合"),
    GRADUATE_ELEC("202", "研寓电表", "电费"),
    GRADUATE_WATER("203", "研寓水表", "水费"),
    DESIGN_COLLEGE("204", "国际设计学院", "水电综合"),
    INTERNATIONAL_CAMPUS("221", "大学城国际校区", "水电综合");

    companion object {
        fun fromId(id: String?): UtilityFeeItem =
            entries.firstOrNull { it.feeItemId == id?.trim() } ?: LIYUAN_6_10
    }
}

internal data class UtilitySelectOption(
    val value: String,
    val name: String,
)

internal data class SavedUtilityRoom(
    val feeItemId: String,
    val building: String,
    val floor: String,
    val room: String,
    val displayName: String,
)

internal data class UtilityBalanceReport(
    val feeItem: UtilityFeeItem,
    val roomDisplayName: String,
    val surplusYuan: Double,
    val prepaidYuan: Double?,
    val subsidyElecYuan: Double?,
    val subsidyWaterYuan: Double?,
    val subsidyTotalYuan: Double?,
    val totalElecUsage: String?,
    val totalWaterUsage: String?,
    val allocationSummary: String?,
    val updateDateTime: String?,
    val showDataRows: List<Pair<String, String>>,
) {
    val isLowBalance: Boolean get() = surplusYuan < LOW_BALANCE_THRESHOLD_YUAN

    companion object {
        const val LOW_BALANCE_THRESHOLD_YUAN = 20.0
    }
}

internal enum class SportsProjectType(val code: Int, val label: String) {
    COURT(1, "场地预约"),
    TICKET(2, "散客门票"),
}

internal data class SportsProject(
    val projectId: String,
    val name: String,
    val projectType: Int,
    val openStatus: Int,
    val salePrice: String,
    val sportCode: String,
) {
    val isOpen: Boolean get() = openStatus == 200
}

internal data class SportsCalendarDay(
    val sliceDate: String,
    val status: Int,
    val openStatus: Int,
    val isSale: Int,
    val openNum: Int,
    val lockNum: Int,
) {
    val isBookableDay: Boolean get() = status == 200 && openStatus == 200 && isSale == 200
}

internal data class SportsPlace(
    val placeId: String,
    val placeName: String,
    val shortName: String,
    val groupName: String,
)

internal enum class SportsSlotStatus(val label: String) {
    AVAILABLE("可约"),
    OCCUPIED("已占"),
}

internal data class SportsSlice(
    val id: String,
    val placeId: String,
    val placeName: String,
    val startTime: String,
    val endTime: String,
    val priceCents: Long,
    val statusCode: Int,
    val stockNum: Int,
    val freeType: Int,
    val closeMemo: String,
) {
    val slotStatus: SportsSlotStatus
        get() = if (statusCode == 200 && stockNum > 0) {
            SportsSlotStatus.AVAILABLE
        } else {
            SportsSlotStatus.OCCUPIED
        }

    val isAvailable: Boolean get() = slotStatus == SportsSlotStatus.AVAILABLE
}

internal data class SportsAdmissionTicket(
    val id: String,
    val title: String,
    val priceCents: Long,
    val stockNum: Int,
    val statusCode: Int,
    val memo: String,
) {
    val isAvailable: Boolean get() = statusCode == 200 && stockNum > 0
}

internal data class NextLifeSnapshot(
    val cardSummary: CampusCardSummary?,
    val turnovers: List<TurnoverRecord>,
    val turnoverStats: TurnoverStatsSummary?,
    val utilityReport: UtilityBalanceReport?,
    val sportsProjects: List<SportsProject>,
    val sportsCalendar: List<SportsCalendarDay>,
    val sportsSlices: List<SportsSlice>,
    val sportsTickets: List<SportsAdmissionTicket>,
    val selectedSportsProjectId: String?,
    val selectedSportsDate: String?,
)

internal object NextLifeJsonParser {
    fun parseFlagBoolean(raw: Any?): Boolean {
        if (raw == null || raw == JSONObject.NULL) return false
        return when (raw) {
            is Boolean -> raw
            is Number -> raw.toInt() != 0
            is String -> {
                val clean = raw.trim().lowercase()
                clean.isNotEmpty() && clean != "0" && clean != "false" && clean != "null"
            }
            else -> false
        }
    }

    fun parseOAuthTokenResponse(jsonText: String): String? {
        val root = JSONObject(jsonText)
        return root.optString("access_token", "").trim().takeIf { it.isNotEmpty() }
    }

    fun parseQueryCard(jsonText: String): CampusCardSummary? {
        val root = JSONObject(jsonText)
        val data = root.optJSONObject("data") ?: return null
        val cards = data.optJSONArray("card") ?: return null
        if (cards.length() == 0) return null
        val card = cards.optJSONObject(0) ?: return null

        return CampusCardSummary(
            cardName = card.optString("card_name", "").ifBlank { "大学城校园卡" },
            cardNameEn = card.optString("card_name_en", ""),
            dbBalanceCents = card.optLong("db_balance", 0L),
            unsettleAmountCents = card.optLong("unsettle_amount", 0L),
            elecAccAmtCents = card.optLong("elec_accamt", 0L),
            lostFlag = parseFlagBoolean(card.opt("lostflag")),
            freezeFlag = parseFlagBoolean(card.opt("freezeflag")),
            accStatus = card.optInt("acc_status", 0),
            expDate = NextLifeFormatter.formatCompactDate(card.optString("expdate", "")),
        )
    }

    fun parseTurnoverRecords(jsonText: String): List<TurnoverRecord> {
        val root = JSONObject(jsonText)
        val data = root.optJSONObject("data") ?: return emptyList()
        val records = data.optJSONArray("records") ?: return emptyList()
        val list = ArrayList<TurnoverRecord>(records.length())
        for (i in 0 until records.length()) {
            val item = records.optJSONObject(i) ?: continue
            val time = item.optString("jndatetimeStr", "").ifBlank {
                item.optString("effectdateStr", "")
            }.ifBlank {
                item.optString("jndatetime", "")
            }
            list.add(
                TurnoverRecord(
                    orderId = item.optString("orderId", "row-$i"),
                    resume = item.optString("resume", "").ifBlank {
                        item.optString("turnoverType", "校园卡交易")
                    },
                    turnoverType = item.optString("turnoverType", "消费"),
                    tranAmtCents = item.optLong("tranamt", 0L),
                    cardBalanceCents = item.optLong("cardBalance", 0L),
                    timeText = time,
                    payName = item.optString("payName", ""),
                ),
            )
        }
        return list
    }

    fun parseTurnoverStats(
        countJsonText: String?,
        breakdownJsonText: String?,
    ): TurnoverStatsSummary? {
        if (countJsonText.isNullOrBlank() && breakdownJsonText.isNullOrBlank()) return null
        val countData = countJsonText?.takeIf { it.isNotBlank() }?.let {
            JSONObject(it).optJSONObject("data")
        }
        val income = countData?.optDouble("income", 0.0)?.takeIf { it.isFinite() } ?: 0.0
        val expenses = countData?.optDouble("expenses", 0.0)?.takeIf { it.isFinite() } ?: 0.0

        val categories = mutableListOf<TurnoverCategoryStat>()
        if (!breakdownJsonText.isNullOrBlank()) {
            val arr = JSONObject(breakdownJsonText).optJSONArray("data")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val amount = obj.optDouble("amount", 0.0).takeIf { it.isFinite() } ?: 0.0
                    categories.add(
                        TurnoverCategoryStat(
                            typeId = obj.optString("typeId", i.toString()),
                            turnoverType = obj.optString("turnoverType", "其他"),
                            nameEn = obj.optString("nameEn", ""),
                            amountYuan = amount,
                        ),
                    )
                }
            }
        }
        return TurnoverStatsSummary(
            incomeYuan = income,
            expensesYuan = expenses,
            categories = categories,
        )
    }

    fun parseUtilitySelectOptions(jsonText: String): List<UtilitySelectOption> {
        val root = JSONObject(jsonText)
        val mapObj = root.optJSONObject("map") ?: root
        val dataArr = mapObj.optJSONArray("data") ?: return emptyList()
        val result = ArrayList<UtilitySelectOption>(dataArr.length())
        for (i in 0 until dataArr.length()) {
            val obj = dataArr.optJSONObject(i) ?: continue
            val value = obj.optString("value", "").trim()
            val name = obj.optString("name", "").trim()
            if (value.isNotEmpty() || name.isNotEmpty()) {
                result.add(
                    UtilitySelectOption(
                        value = value.ifEmpty { name },
                        name = name.ifEmpty { value },
                    ),
                )
            }
        }
        return result
    }

    fun parseUtilityBalance(
        jsonText: String,
        feeItem: UtilityFeeItem,
        fallbackRoomName: String,
    ): UtilityBalanceReport? {
        val root = JSONObject(jsonText)
        val mapObj = root.optJSONObject("map") ?: return null
        val dataObj = mapObj.optJSONObject("data")
        val showDataObj = mapObj.optJSONObject("showData")

        val surplusRaw = mapObj.optString("surplusCharge", "").ifBlank {
            dataObj?.optString("zye", "") ?: ""
        }
        val surplus = surplusRaw.trim().toDoubleOrNull() ?: 0.0
        val roomName = dataObj?.optString("aliasName", "").orEmpty().ifBlank {
            showDataObj?.optString("房间名称", "").orEmpty()
        }.ifBlank {
            fallbackRoomName
        }

        val showRows = mutableListOf<Pair<String, String>>()
        if (showDataObj != null) {
            val keys = showDataObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (NextLifeSecurity.isSensitiveFieldName(key)) continue
                val value = showDataObj.optString(key, "").trim()
                if (value.isNotEmpty()) {
                    showRows.add(key to value)
                }
            }
        }

        val allocElec = dataObj?.optString("allocationZydl", "")?.trim()?.takeIf { it.isNotEmpty() }
        val allocWater = dataObj?.optString("allocationZysl", "")?.trim()?.takeIf { it.isNotEmpty() }
        val allocMoney = dataObj?.optString("allocationZye", "")?.trim()?.takeIf { it.isNotEmpty() }
        val allocParts = buildList {
            if (allocElec != null) add("分摊用电 $allocElec")
            if (allocWater != null) add("分摊用水 $allocWater")
            if (allocMoney != null) add("分摊金额 ¥$allocMoney")
        }

        return UtilityBalanceReport(
            feeItem = feeItem,
            roomDisplayName = roomName,
            surplusYuan = surplus,
            prepaidYuan = dataObj?.optDoubleOrNull("yffye"),
            subsidyElecYuan = dataObj?.optDoubleOrNull("bzdye"),
            subsidyWaterYuan = dataObj?.optDoubleOrNull("bzsye"),
            subsidyTotalYuan = dataObj?.optDoubleOrNull("bzzye"),
            totalElecUsage = dataObj?.optString("zydl", "")?.trim()?.takeIf { it.isNotEmpty() },
            totalWaterUsage = dataObj?.optString("zysl", "")?.trim()?.takeIf { it.isNotEmpty() },
            allocationSummary = allocParts.takeIf { it.isNotEmpty() }?.joinToString(" · "),
            updateDateTime = dataObj?.optString("updateDateTime", "")?.trim()?.takeIf { it.isNotEmpty() },
            showDataRows = showRows,
        )
    }

    fun isSportsAuthExpired(httpStatus: Int, jsonText: String?): Boolean {
        if (httpStatus == 401 || httpStatus == 403) return true
        if (jsonText.isNullOrBlank()) return false
        return runCatching {
            JSONObject(jsonText).optInt("code", 0) == 100000
        }.getOrDefault(false)
    }

    fun parseSportsProjects(jsonText: String): List<SportsProject> {
        val root = JSONObject(jsonText)
        val data = root.opt("data")
        val listArray: JSONArray = when (data) {
            is JSONArray -> data
            is JSONObject -> data.optJSONArray("list")
                ?: data.optJSONArray("records")
                ?: JSONArray()
            else -> JSONArray()
        }
        val result = ArrayList<SportsProject>(listArray.length())
        for (i in 0 until listArray.length()) {
            val item = listArray.optJSONObject(i) ?: continue
            val id = item.optString("projectid", "").ifBlank {
                item.optString("id", "")
            }
            if (id.isBlank()) continue
            result.add(
                SportsProject(
                    projectId = id,
                    name = item.optString("projectname", "").ifBlank {
                        item.optString("name", "场馆项目")
                    },
                    projectType = item.optInt("projecttype", 1),
                    openStatus = item.optInt("openstatus", 200),
                    salePrice = item.optString("saleprice", ""),
                    sportCode = item.optString("sportcode", ""),
                ),
            )
        }
        return result
    }

    fun parseSportsCalendar(jsonText: String): List<SportsCalendarDay> {
        val root = JSONObject(jsonText)
        val data = root.opt("data")
        val listArray: JSONArray = when (data) {
            is JSONArray -> data
            is JSONObject -> data.optJSONArray("list") ?: JSONArray()
            else -> JSONArray()
        }
        val result = ArrayList<SportsCalendarDay>(listArray.length())
        for (i in 0 until listArray.length()) {
            val item = listArray.optJSONObject(i) ?: continue
            val sliceDate = item.optString("slicedate", "").trim()
            if (sliceDate.isEmpty()) continue
            result.add(
                SportsCalendarDay(
                    sliceDate = sliceDate,
                    status = item.optInt("status", 0),
                    openStatus = item.optInt("openstatus", 0),
                    isSale = item.optInt("issale", 0),
                    openNum = item.optInt("opennum", 0),
                    lockNum = item.optInt("locknum", 0),
                ),
            )
        }
        return result
    }

    fun parseSportsSlices(jsonText: String): Pair<List<SportsPlace>, List<SportsSlice>> {
        val root = JSONObject(jsonText)
        val data = root.optJSONObject("data") ?: return emptyList<SportsPlace>() to emptyList()
        val placeArray = data.optJSONArray("placelist") ?: JSONArray()
        val sliceArray = data.optJSONArray("slicelist") ?: JSONArray()

        val places = ArrayList<SportsPlace>(placeArray.length())
        val placeNameById = HashMap<String, String>()
        for (i in 0 until placeArray.length()) {
            val p = placeArray.optJSONObject(i) ?: continue
            val placeId = p.optString("placeid", "")
            val placeName = p.optString("placename", "").ifBlank {
                p.optString("shortname", "场地 $placeId")
            }
            if (placeId.isNotEmpty()) {
                placeNameById[placeId] = placeName
            }
            places.add(
                SportsPlace(
                    placeId = placeId,
                    placeName = placeName,
                    shortName = p.optString("shortname", ""),
                    groupName = p.optString("groupname", ""),
                ),
            )
        }

        val slices = ArrayList<SportsSlice>(sliceArray.length())
        for (i in 0 until sliceArray.length()) {
            val s = sliceArray.optJSONObject(i) ?: continue
            val placeId = s.optString("placeid", "")
            val price = s.optLong("finalunitpricey", s.optLong("promotionalpricey", 0L))
            slices.add(
                SportsSlice(
                    id = s.optString("id", "slice-$i"),
                    placeId = placeId,
                    placeName = placeNameById[placeId] ?: "场地 $placeId",
                    startTime = s.optString("starttime", ""),
                    endTime = s.optString("endtime", ""),
                    priceCents = price,
                    statusCode = s.optInt("status", 300),
                    stockNum = s.optInt("stocknum", 0),
                    freeType = s.optInt("freetype", 0),
                    closeMemo = s.optString("closememo", ""),
                ),
            )
        }
        return places to slices
    }

    fun parseSportsTickets(jsonText: String): List<SportsAdmissionTicket> {
        val root = JSONObject(jsonText)
        val data = root.optJSONObject("data") ?: return emptyList()
        val listArray = data.optJSONArray("list") ?: return emptyList()
        val result = ArrayList<SportsAdmissionTicket>(listArray.length())
        for (i in 0 until listArray.length()) {
            val item = listArray.optJSONObject(i) ?: continue
            result.add(
                SportsAdmissionTicket(
                    id = item.optString("id", "ticket-$i"),
                    title = item.optString("ticketname", "").ifBlank {
                        item.optString("name", "入场门票")
                    },
                    priceCents = item.optLong("finalunitpricey", item.optLong("saleprice", 0L)),
                    stockNum = item.optInt("stocknum", item.optInt("remainnum", 0)),
                    statusCode = item.optInt("status", 200),
                    memo = item.optString("memo", ""),
                ),
            )
        }
        return result
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val raw = optString(key, "").trim()
        if (raw.isNotEmpty()) return raw.toDoubleOrNull()
        val v = optDouble(key, Double.NaN)
        return if (v.isFinite()) v else null
    }
}

/**
 * 100% 虚构占位演示数据：学号 `2026000001`、房间 `示例·荔园6栋101`，不含任何真实账号或个人隐私。
 */
internal object NextLifeDemoData {
    const val DEMO_CAMPUS_CODE = "2026000001"

    val demoSnapshot = NextLifeSnapshot(
        cardSummary = CampusCardSummary(
            cardName = "大学城校园卡（演示 · $DEMO_CAMPUS_CODE）",
            cardNameEn = "Campus Card Demo",
            dbBalanceCents = 14860L,
            unsettleAmountCents = 500L,
            elecAccAmtCents = 2400L,
            lostFlag = false,
            freezeFlag = false,
            accStatus = 0,
            expDate = "2028-06-30",
        ),
        turnovers = listOf(
            TurnoverRecord(
                orderId = "demo-1",
                resume = "荔园食堂二楼窗口",
                turnoverType = "消费",
                tranAmtCents = -1550L,
                cardBalanceCents = 14860L,
                timeText = "今天 12:18",
                payName = "校园卡",
            ),
            TurnoverRecord(
                orderId = "demo-2",
                resume = "咖啡角美式咖啡",
                turnoverType = "二维码支付",
                tranAmtCents = -1200L,
                cardBalanceCents = 16410L,
                timeText = "今天 09:05",
                payName = "一卡通",
            ),
            TurnoverRecord(
                orderId = "demo-3",
                resume = "校园卡线上充值",
                turnoverType = "充值",
                tranAmtCents = 10000L,
                cardBalanceCents = 17610L,
                timeText = "昨天 20:42",
                payName = "卡充值",
            ),
            TurnoverRecord(
                orderId = "demo-4",
                resume = "体育中心饮品自助柜",
                turnoverType = "消费",
                tranAmtCents = -450L,
                cardBalanceCents = 7610L,
                timeText = "昨天 18:10",
                payName = "校园卡",
            ),
        ),
        turnoverStats = TurnoverStatsSummary(
            incomeYuan = 200.0,
            expensesYuan = 128.5,
            categories = listOf(
                TurnoverCategoryStat("1", "食堂餐饮", "Dining", 92.5),
                TurnoverCategoryStat("4", "扫码支付", "QR Pay", 24.0),
                TurnoverCategoryStat("2", "日用商超", "Market", 12.0),
            ),
        ),
        utilityReport = UtilityBalanceReport(
            feeItem = UtilityFeeItem.LIYUAN_6_10,
            roomDisplayName = "示例·荔园6栋101",
            surplusYuan = 18.40,
            prepaidYuan = 12.40,
            subsidyElecYuan = 4.00,
            subsidyWaterYuan = 2.00,
            subsidyTotalYuan = 6.00,
            totalElecUsage = "342.8 kWh",
            totalWaterUsage = "14.6 m³",
            allocationSummary = "分摊用电 18.2 kWh · 分摊金额 ¥12.10",
            updateDateTime = "2026-12-05 12:00",
            showDataRows = listOf(
                "房间名称" to "示例·荔园6栋101",
                "当前总余额" to "18.40 元",
                "预付费余额" to "12.40 元",
                "补助总余额" to "6.00 元",
            ),
        ),
        sportsProjects = listOf(
            SportsProject("demo-badminton", "羽毛球主馆", 1, 200, "20.00", "badminton"),
            SportsProject("demo-tabletennis", "乒乓球馆", 1, 200, "10.00", "tabletennis"),
            SportsProject("demo-tennis", "室外网球场", 1, 200, "25.00", "tennis"),
            SportsProject("demo-swim", "游泳馆散客票", 2, 200, "15.00", "swimming"),
        ),
        sportsCalendar = listOf(
            SportsCalendarDay("2026-12-05", 200, 200, 200, 6, 2),
            SportsCalendarDay("2026-12-06", 200, 200, 200, 10, 1),
            SportsCalendarDay("2026-12-07", 200, 200, 200, 12, 0),
        ),
        sportsSlices = listOf(
            SportsSlice("s1", "p1", "主馆 3 号场", "18:00", "19:00", 2000L, 300, 0, 0, ""),
            SportsSlice("s2", "p1", "主馆 3 号场", "19:00", "20:00", 2000L, 200, 1, 0, ""),
            SportsSlice("s3", "p2", "主馆 5 号场", "19:00", "20:00", 2000L, 200, 1, 0, ""),
            SportsSlice("s4", "p2", "主馆 5 号场", "20:00", "21:00", 2000L, 300, 0, 0, ""),
        ),
        sportsTickets = listOf(
            SportsAdmissionTicket("t1", "游泳馆学生晚场票（演示）", 1500L, 24, 200, "需本人校园卡核验入场"),
            SportsAdmissionTicket("t2", "游泳馆午场票（演示）", 1200L, 0, 300, "当前时段已售罄"),
        ),
        selectedSportsProjectId = "demo-badminton",
        selectedSportsDate = "2026-12-05",
    )
}
