package com.stupidtree.hita.ui.next.life

import java.io.IOException
import java.net.URI
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

internal data class HttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val body: String? = null,
)

internal data class HttpResponse(
    val statusCode: Int,
    val headers: Map<String, List<String>>,
    val body: String,
) {
    fun firstHeaderIgnoreCase(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }
            ?.value
            ?.firstOrNull()

    fun allHeadersIgnoreCase(name: String): List<String> =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }
            ?.value
            .orEmpty()
}

internal interface HttpTransport {
    fun execute(request: HttpRequest): HttpResponse
}

internal class HttpsUrlConnectionTransport(
    private val connectTimeoutMs: Int = DEFAULT_CONNECT_TIMEOUT_MS,
    private val readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS,
) : HttpTransport {
    override fun execute(request: HttpRequest): HttpResponse {
        require(NextLifeHosts.isAllowedApiUrl(request.url)) {
            "禁止请求白名单之外的地址: ${request.url}"
        }
        val url = URL(request.url)
        val conn = (url.openConnection() as? HttpsURLConnection)
            ?: throw IOException("仅支持 HTTPS 连接")
        return try {
            conn.requestMethod = request.method
            conn.connectTimeout = connectTimeoutMs
            conn.readTimeout = readTimeoutMs
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            request.headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }

            if (request.body != null) {
                conn.doOutput = true
                val payload = request.body.toByteArray(Charsets.UTF_8)
                conn.outputStream.use { it.write(payload) }
            }

            val code = conn.responseCode
            val stream = if (code in 200..399) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val bodyText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val headerMap = LinkedHashMap<String, List<String>>()
            conn.headerFields?.forEach { (k, v) ->
                if (k != null && v != null) {
                    headerMap[k] = v
                }
            }
            HttpResponse(statusCode = code, headers = headerMap, body = bodyText)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val DEFAULT_CONNECT_TIMEOUT_MS = 8_000
        const val DEFAULT_READ_TIMEOUT_MS = 12_000
    }
}

internal class NextLifeAuthExpiredException(message: String) : IOException(message)

internal class NextLifeClient(
    private val transport: HttpTransport = HttpsUrlConnectionTransport(),
) {
    /**
     * 使用 CAS loginTransit 回调的 ticket 换取 `synjones-auth` Bearer Token。
     */
    fun exchangeCasTicket(ticket: String): String {
        val cleanTicket = ticket.trim()
        require(cleanTicket.isNotEmpty()) { "CAS ticket 不能为空" }

        val form = buildFormBody(
            linkedMapOf(
                "username" to cleanTicket,
                "password" to cleanTicket,
                "grant_type" to "password",
                "scope" to "all",
                "loginFrom" to "h5",
                "logintype" to "sso",
                "device_token" to "h5",
            ),
        )
        val response = executeAllowed(
            HttpRequest(
                method = "POST",
                url = NextLifeHosts.OAUTH_TOKEN_URL,
                headers = mapOf(
                    "Content-Type" to "application/x-www-form-urlencoded",
                    "Authorization" to NextLifeSecurity.buildPublicClientBasicHeader(),
                    "synAccessSource" to "h5",
                ),
                body = form,
            ),
        )
        if (response.statusCode == 401 || response.statusCode == 403) {
            throw NextLifeAuthExpiredException("CAS 换签未通过，请重新登录")
        }
        if (response.statusCode !in 200..299) {
            throw IOException("CAS 换签失败 (HTTP ${response.statusCode})")
        }
        return NextLifeJsonParser.parseOAuthTokenResponse(response.body)
            ?: throw IOException("CAS 换签响应缺少 access_token")
    }

    /**
     * 携带 `synjones-auth` 访问 OAuth/authorize 跳板，在白名单域内跟踪 302 捕获体育中心 Cookie。
     */
    fun exchangeSportsCookie(accessToken: String): String {
        val cleanToken = NextLifeSecurity.sanitizeTokenInput(accessToken)
        if (cleanToken.isEmpty()) return ""

        val primaryCookie = runCatching {
            followAuthorizeRedirects(NextLifeHosts.SPORTS_AUTHORIZE_URL, cleanToken)
        }.getOrDefault("")
        if (primaryCookie.isNotEmpty()) return primaryCookie

        return runCatching {
            followAuthorizeRedirects(NextLifeHosts.SPORTS_REDIRECT_FALLBACK_URL, cleanToken)
        }.getOrDefault("")
    }

    private fun followAuthorizeRedirects(startUrl: String, cleanToken: String): String {
        val cookiesByHost = HashMap<String, LinkedHashMap<String, String>>()
        var currentUrl = startUrl

        for (hop in 0 until MAX_REDIRECT_HOPS) {
            if (!NextLifeHosts.isAllowedApiUrl(currentUrl)) {
                throw SecurityException("拦截到非白名单域名跳转: $currentUrl")
            }
            val currentUri = URI(currentUrl)
            val host = currentUri.host.lowercase()
            val headers = LinkedHashMap<String, String>()
            if (host == NextLifeHosts.CARD_HOST) {
                headers["synjones-auth"] = "bearer $cleanToken"
                headers["synAccessSource"] = "h5"
            }
            val cookieHeader = formatHostCookies(cookiesByHost[host])
            if (cookieHeader.isNotEmpty()) {
                headers["Cookie"] = cookieHeader
            }

            val response = executeAllowed(HttpRequest(method = "GET", url = currentUrl, headers = headers))
            captureSetCookies(host, response.allHeadersIgnoreCase("Set-Cookie"), cookiesByHost)

            if (response.statusCode in 300..399) {
                val location = response.firstHeaderIgnoreCase("Location")?.trim().orEmpty()
                if (location.isEmpty()) break
                val resolved = resolveRedirectUrl(currentUri, location)
                if (!NextLifeHosts.isAllowedApiUrl(resolved)) {
                    throw SecurityException("拒绝重定向至受信任域外: $resolved")
                }
                currentUrl = resolved
            } else {
                break
            }
        }
        return formatHostCookies(cookiesByHost[NextLifeHosts.SPORTS_HOST])
    }

    fun fetchCampusCardSummary(accessToken: String): CampusCardSummary {
        val response = getCardApi(
            url = "https://${NextLifeHosts.CARD_HOST}/berserker-app/ykt/tsm/queryCard",
            accessToken = accessToken,
        )
        return NextLifeJsonParser.parseQueryCard(response.body)
            ?: throw IOException("未解析到校园卡账户信息")
    }

    fun fetchTurnovers(accessToken: String, size: Int = 15): List<TurnoverRecord> {
        val response = getCardApi(
            url = "https://${NextLifeHosts.CARD_HOST}/berserker-search/search/personal/turnover?current=1&size=$size",
            accessToken = accessToken,
        )
        return NextLifeJsonParser.parseTurnoverRecords(response.body)
    }

    fun fetchMonthlyStats(
        accessToken: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): TurnoverStatsSummary? {
        val (fromDate, toDate) = currentMonthDateRange(nowMillis)
        val countResp = runCatching {
            getCardApi(
                url = "https://${NextLifeHosts.CARD_HOST}/berserker-search/statistics/turnover/count" +
                    "?timeFrom=${urlEncodeUtf8(fromDate)}&timeTo=${urlEncodeUtf8(toDate)}",
                accessToken = accessToken,
            ).body
        }.getOrNull()

        val breakdownResp = runCatching {
            getCardApi(
                url = "https://${NextLifeHosts.CARD_HOST}/berserker-search/statistics/turnover" +
                    "?timeFrom=${urlEncodeUtf8(fromDate)}&timeTo=${urlEncodeUtf8(toDate)}&type=2",
                accessToken = accessToken,
            ).body
        }.getOrNull()

        return NextLifeJsonParser.parseTurnoverStats(countResp, breakdownResp)
    }

    fun fetchUtilitySelectOptions(
        accessToken: String,
        feeItemId: String,
        level: Int,
        building: String = "",
        floor: String = "",
    ): List<UtilitySelectOption> {
        val params = linkedMapOf(
            "feeitemid" to feeItemId,
            "type" to "select",
            "level" to level.toString(),
        )
        if (building.isNotBlank()) params["building"] = building
        if (floor.isNotBlank()) params["floor"] = floor

        val response = postCardFormApi(
            url = "https://${NextLifeHosts.CARD_HOST}/charge/feeitem/getThirdData",
            accessToken = accessToken,
            formParams = params,
        )
        return NextLifeJsonParser.parseUtilitySelectOptions(response.body)
    }

    fun fetchUtilityBalance(
        accessToken: String,
        room: SavedUtilityRoom,
    ): UtilityBalanceReport {
        val params = linkedMapOf(
            "feeitemid" to room.feeItemId,
            "type" to "IEC",
            "level" to "3",
            "building" to room.building,
            "floor" to room.floor,
            "room" to room.room,
        )
        val response = postCardFormApi(
            url = "https://${NextLifeHosts.CARD_HOST}/charge/feeitem/getThirdData",
            accessToken = accessToken,
            formParams = params,
        )
        val feeItem = UtilityFeeItem.fromId(room.feeItemId)
        return NextLifeJsonParser.parseUtilityBalance(
            jsonText = response.body,
            feeItem = feeItem,
            fallbackRoomName = room.displayName,
        ) ?: throw IOException("未解析到宿舍水电余额信息")
    }

    fun fetchSportsProjects(
        sportsCookie: String,
        projectType: SportsProjectType,
    ): List<SportsProject> {
        val response = getSportsApi(
            url = "https://${NextLifeHosts.SPORTS_HOST}/m/api/sport/project/list?projecttype=${projectType.code}&page=1&pagesize=20",
            sportsCookie = sportsCookie,
        )
        return NextLifeJsonParser.parseSportsProjects(response.body)
    }

    fun fetchSportsCalendar(
        sportsCookie: String,
        projectId: String,
    ): List<SportsCalendarDay> {
        val response = getSportsApi(
            url = "https://${NextLifeHosts.SPORTS_HOST}/m/api/sport/calendar/list?projectid=${urlEncodeUtf8(projectId)}",
            sportsCookie = sportsCookie,
        )
        return NextLifeJsonParser.parseSportsCalendar(response.body)
    }

    fun fetchSportsSlices(
        sportsCookie: String,
        projectId: String,
        sliceDate: String,
    ): Pair<List<SportsPlace>, List<SportsSlice>> {
        val response = getSportsApi(
            url = "https://${NextLifeHosts.SPORTS_HOST}/m/api/sport/slice/list" +
                "?projectid=${urlEncodeUtf8(projectId)}&slicedate=${urlEncodeUtf8(sliceDate)}&paytype=2&scene=11",
            sportsCookie = sportsCookie,
        )
        return NextLifeJsonParser.parseSportsSlices(response.body)
    }

    fun fetchSportsTickets(
        sportsCookie: String,
        projectId: String,
    ): List<SportsAdmissionTicket> {
        val response = getSportsApi(
            url = "https://${NextLifeHosts.SPORTS_HOST}/m/api/admission/ticket/list" +
                "?projectid=${urlEncodeUtf8(projectId)}&page=1&pagesize=100",
            sportsCookie = sportsCookie,
        )
        return NextLifeJsonParser.parseSportsTickets(response.body)
    }

    private fun getCardApi(url: String, accessToken: String): HttpResponse {
        val cleanToken = NextLifeSecurity.sanitizeTokenInput(accessToken)
        if (cleanToken.isEmpty()) throw NextLifeAuthExpiredException("尚未连接校园卡会话")
        val response = executeAllowed(
            HttpRequest(
                method = "GET",
                url = url,
                headers = mapOf(
                    "synjones-auth" to "bearer $cleanToken",
                    "synAccessSource" to "h5",
                ),
            ),
        )
        if (response.statusCode == 401 || response.statusCode == 403) {
            throw NextLifeAuthExpiredException("校园卡会话已过期，请重新 CAS 登录")
        }
        if (response.statusCode !in 200..299) {
            throw IOException("校园卡服务返回异常 (HTTP ${response.statusCode})")
        }
        return response
    }

    private fun postCardFormApi(
        url: String,
        accessToken: String,
        formParams: Map<String, String>,
    ): HttpResponse {
        val cleanToken = NextLifeSecurity.sanitizeTokenInput(accessToken)
        if (cleanToken.isEmpty()) throw NextLifeAuthExpiredException("尚未连接校园卡会话")
        val response = executeAllowed(
            HttpRequest(
                method = "POST",
                url = url,
                headers = mapOf(
                    "Content-Type" to "application/x-www-form-urlencoded",
                    "synjones-auth" to "bearer $cleanToken",
                    "synAccessSource" to "h5",
                ),
                body = buildFormBody(formParams),
            ),
        )
        if (response.statusCode == 401 || response.statusCode == 403) {
            throw NextLifeAuthExpiredException("校园卡会话已过期，请重新 CAS 登录")
        }
        if (response.statusCode !in 200..299) {
            throw IOException("水电服务返回异常 (HTTP ${response.statusCode})")
        }
        return response
    }

    private fun getSportsApi(url: String, sportsCookie: String): HttpResponse {
        val cleanCookie = sportsCookie.trim()
        if (cleanCookie.isEmpty()) throw NextLifeAuthExpiredException("体育中心会话未就绪")
        val response = executeAllowed(
            HttpRequest(
                method = "GET",
                url = url,
                headers = mapOf(
                    "Cookie" to cleanCookie,
                    "Console-Apptype" to NextLifeHosts.SPORTS_CONSOLE_APPTYPE,
                    "Console-Host" to NextLifeHosts.SPORTS_CONSOLE_HOST,
                    "Console-Appid" to NextLifeHosts.SPORTS_CONSOLE_APPID,
                ),
            ),
        )
        if (NextLifeJsonParser.isSportsAuthExpired(response.statusCode, response.body)) {
            throw NextLifeAuthExpiredException("体育中心会话已过期，请重新 CAS 登录")
        }
        if (response.statusCode !in 200..299) {
            throw IOException("体育中心返回异常 (HTTP ${response.statusCode})")
        }
        return response
    }

    private fun executeAllowed(request: HttpRequest): HttpResponse {
        if (!NextLifeHosts.isAllowedApiUrl(request.url)) {
            throw SecurityException("禁止访问白名单之外的地址: ${request.url}")
        }
        return transport.execute(request)
    }

    companion object {
        private const val MAX_REDIRECT_HOPS = 8

        internal fun resolveRedirectUrl(baseUri: URI, location: String): String {
            return if (location.startsWith("https://", ignoreCase = true) ||
                location.startsWith("http://", ignoreCase = true)
            ) {
                location
            } else {
                baseUri.resolve(location).toString()
            }
        }

        internal fun captureSetCookies(
            host: String,
            setCookieHeaders: List<String>,
            store: MutableMap<String, LinkedHashMap<String, String>>,
        ) {
            if (setCookieHeaders.isEmpty()) return
            val map = store.getOrPut(host) { LinkedHashMap() }
            for (header in setCookieHeaders) {
                val firstPart = header.substringBefore(';').trim()
                val eq = firstPart.indexOf('=')
                if (eq > 0) {
                    val name = firstPart.substring(0, eq).trim()
                    val value = firstPart.substring(eq + 1).trim()
                    if (name.isNotEmpty()) {
                        map[name] = value
                    }
                }
            }
        }

        internal fun formatHostCookies(cookies: Map<String, String>?): String {
            if (cookies.isNullOrEmpty()) return ""
            return cookies.entries.joinToString("; ") { (k, v) -> "$k=$v" }
        }

        internal fun currentMonthDateRange(nowMillis: Long): Pair<String, String> {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val cal = Calendar.getInstance()
            cal.timeInMillis = nowMillis
            val toDate = fmt.format(Date(cal.timeInMillis))
            cal.set(Calendar.DAY_OF_MONTH, 1)
            val fromDate = fmt.format(Date(cal.timeInMillis))
            return fromDate to toDate
        }
    }
}
