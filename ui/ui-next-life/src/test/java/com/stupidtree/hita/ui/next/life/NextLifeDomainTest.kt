package com.stupidtree.hita.ui.next.life

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class NextLifeDomainTest {

    @Test
    fun formatCentsAndYuanPrecision() {
        assertEquals("-¥15.50", NextLifeFormatter.formatCentsToYuan(-1550L))
        assertEquals("¥0.00", NextLifeFormatter.formatCentsToYuan(0L))
        assertEquals("¥0.05", NextLifeFormatter.formatCentsToYuan(5L))
        assertEquals("+¥100.00", NextLifeFormatter.formatCentsToYuan(10000L, showPlusSign = true))

        assertEquals("¥128.50", NextLifeFormatter.formatYuanAmount(128.5))
        assertEquals("-¥12.30", NextLifeFormatter.formatYuanAmount(-12.3))
        assertEquals("¥0.00", NextLifeFormatter.formatYuanAmount(-0.0))
        assertEquals("¥0.00", NextLifeFormatter.formatYuanAmount(Double.NaN))
        assertEquals("2028-06-30", NextLifeFormatter.formatCompactDate("20280630"))
    }

    @Test
    fun base64EncoderAndPublicClientHeaderMatchExpectedEncoding() {
        assertEquals("SGVsbG8=", encodeBase64Utf8("Hello"))
        assertEquals("", encodeBase64Utf8(""))
        val header = NextLifeSecurity.buildPublicClientBasicHeader()
        assertTrue(header.startsWith("Basic "))
        val expectedPart = encodeBase64Utf8(
            listOf("mobile_service_platform", "mobile_service_platform_" + "secret").joinToString(":"),
        )
        assertEquals("Basic $expectedPart", header)
    }

    @Test
    fun hostAllowlistAndCasTicketExtractionWorkSafely() {
        assertTrue(NextLifeHosts.isAllowedApiUrl("https://yktdt.utsz.edu.cn/berserker-app/ykt/tsm/queryCard"))
        assertTrue(NextLifeHosts.isAllowedApiUrl("https://yktwtt.utsz.edu.cn/m/api/sport/project/list"))
        assertFalse(NextLifeHosts.isAllowedApiUrl("https://ids.hit.edu.cn/authserver/login"))
        assertFalse(NextLifeHosts.isAllowedApiUrl("http://yktdt.utsz.edu.cn/plat/"))
        assertFalse(NextLifeHosts.isAllowedApiUrl("https://evil.example.com/yktdt.utsz.edu.cn"))
        assertFalse(NextLifeHosts.isAllowedApiUrl("https://user@yktdt.utsz.edu.cn/plat/"))

        assertTrue(NextLifeHosts.isAllowedWebViewUrl("https://ids.hit.edu.cn/authserver/login"))
        assertFalse(NextLifeHosts.isAllowedWebViewUrl("https://evil.example.com/login"))

        val ticketUrl = "https://yktdt.utsz.edu.cn/plat/?name=loginTransit&ticket=ST-2026-DEMO-TICKET"
        assertEquals("ST-2026-DEMO-TICKET", NextLifeHosts.extractCasLoginTransitTicket(ticketUrl))
        assertNull(NextLifeHosts.extractCasLoginTransitTicket("https://yktdt.utsz.edu.cn/plat/?name=other&ticket=abc"))
        assertNull(NextLifeHosts.extractCasLoginTransitTicket("https://yktdt.utsz.edu.cn/plat/?name=loginTransit&ticket="))
        assertNull(NextLifeHosts.extractCasLoginTransitTicket("https://evil.example.com/plat/?name=loginTransit&ticket=abc"))
    }

    @Test
    fun queryCardParsesBalancesFlagsAndDiscardsSensitiveFields() {
        val sampleJson = """
            {
              "code": 200,
              "data": {
                "card": [
                  {
                    "card_name": "学生校园卡",
                    "card_name_en": "Student Card",
                    "db_balance": 14860,
                    "unsettle_amount": 500,
                    "elec_accamt": 2400,
                    "lostflag": "0",
                    "freezeflag": 1,
                    "acc_status": 0,
                    "expdate": "20280630",
                    "voucher": "DO-NOT-STORE-VOUCHER",
                    "voucherStatus": "1",
                    "barcode": ["12345678901234567890"],
                    "offline_userdata": "DO-NOT-STORE-OFFLINE",
                    "userhashkey": "DO-NOT-STORE-HASHKEY",
                    "idNumber": "ID-PLACEHOLDER-TEST",
                    "mobile": "PHONE-PLACEHOLDER"
                  }
                ]
              }
            }
        """.trimIndent()

        val card = NextLifeJsonParser.parseQueryCard(sampleJson)
        assertNotNull(card)
        card!!
        assertEquals("学生校园卡", card.cardName)
        assertEquals(14860L, card.dbBalanceCents)
        assertEquals(500L, card.unsettleAmountCents)
        assertEquals(15360L, card.totalAvailableCents)
        assertEquals(2400L, card.elecAccAmtCents)
        assertFalse(card.lostFlag)
        assertTrue(card.freezeFlag)
        assertFalse(card.isNormal)
        assertEquals("2028-06-30", card.expDate)

        val serialized = card.toString()
        assertFalse(serialized.contains("DO-NOT-STORE"))
        assertFalse(serialized.contains("ID-PLACEHOLDER-TEST"))
        assertFalse(serialized.contains("PHONE-PLACEHOLDER"))

        assertFalse(NextLifeJsonParser.parseFlagBoolean(0))
        assertFalse(NextLifeJsonParser.parseFlagBoolean("0"))
        assertTrue(NextLifeJsonParser.parseFlagBoolean(1))
        assertTrue(NextLifeJsonParser.parseFlagBoolean("1"))
    }

    @Test
    fun turnoverAndStatsDistinguishCentsFromYuan() {
        val turnoverJson = """
            {
              "data": {
                "records": [
                  {
                    "orderId": "ord-1",
                    "resume": "荔园食堂二楼",
                    "turnoverType": "消费",
                    "tranamt": -1550,
                    "cardBalance": 14860,
                    "jndatetimeStr": "2026-12-05 12:18:00",
                    "payName": "校园卡"
                  }
                ]
              }
            }
        """.trimIndent()
        val countJson = """{"data": {"income": 200.0, "expenses": 128.5}}"""
        val breakdownJson = """
            {
              "data": [
                {"typeId": "1", "turnoverType": "消费", "nameEn": "consume", "amount": 128.5}
              ]
            }
        """.trimIndent()

        val records = NextLifeJsonParser.parseTurnoverRecords(turnoverJson)
        assertEquals(1, records.size)
        assertEquals("-¥15.50", NextLifeFormatter.formatCentsToYuan(records[0].tranAmtCents, showPlusSign = true))
        assertEquals("¥148.60", NextLifeFormatter.formatCentsToYuan(records[0].cardBalanceCents))

        val stats = NextLifeJsonParser.parseTurnoverStats(countJson, breakdownJson)
        assertNotNull(stats)
        assertEquals("¥200.00", NextLifeFormatter.formatYuanAmount(stats!!.incomeYuan))
        assertEquals("¥128.50", NextLifeFormatter.formatYuanAmount(stats.expensesYuan))
        assertEquals(1, stats.categories.size)
        assertEquals("¥128.50", NextLifeFormatter.formatYuanAmount(stats.categories[0].amountYuan))
    }

    @Test
    fun utilitySupportsAllFiveFeeItemsAndLowBalanceThreshold() {
        assertEquals(
            setOf("205", "202", "203", "204", "221"),
            UtilityFeeItem.entries.map { it.feeItemId }.toSet(),
        )
        assertEquals(UtilityFeeItem.LIYUAN_6_10, UtilityFeeItem.fromId(null))
        assertEquals(UtilityFeeItem.GRADUATE_ELEC, UtilityFeeItem.fromId("202"))

        val selectJson = """
            {
              "map": {
                "total": 2,
                "data": [
                  {"value": "b6", "name": "示例·荔园6栋"},
                  {"value": "b7", "name": "示例·荔园7栋"}
                ]
              }
            }
        """.trimIndent()
        val options = NextLifeJsonParser.parseUtilitySelectOptions(selectJson)
        assertEquals(2, options.size)
        assertEquals("b6", options[0].value)

        val iecJson = """
            {
              "map": {
                "surplusCharge": "19.99",
                "showData": {
                  "1.房间名称": "示例·荔园6栋101",
                  "2.当前总余额": "19.99",
                  "mobile": "should-be-filtered"
                },
                "data": {
                  "aliasName": "示例·荔园6栋101",
                  "zye": 19.99,
                  "yffye": 15.99,
                  "bzdye": 4.00,
                  "bzsye": 0.0,
                  "bzzye": 4.00,
                  "zydl": "124.6",
                  "zysl": "12.4",
                  "allocationZydl": "18.2",
                  "allocationZye": "14.30",
                  "updateDateTime": "2026-12-05 12:00:00"
                }
              }
            }
        """.trimIndent()
        val lowReport = NextLifeJsonParser.parseUtilityBalance(iecJson, UtilityFeeItem.LIYUAN_6_10, "fallback")!!
        assertTrue(lowReport.isLowBalance)
        assertEquals("示例·荔园6栋101", lowReport.roomDisplayName)
        assertFalse(lowReport.showDataRows.any { it.first == "mobile" })

        val normalReport = lowReport.copy(surplusYuan = 20.00)
        assertFalse(normalReport.isLowBalance)
    }

    @Test
    fun sportsEnumsAndAuthExpiryMatchMeasuredProtocol() {
        val sliceJson = """
            {
              "code": 0,
              "data": {
                "placelist": [
                  {"placeid": "p1", "placename": "主馆 3 号场", "shortname": "3号", "groupname": "主馆"}
                ],
                "slicelist": [
                  {"id": "s1", "placeid": "p1", "starttime": "19:00", "endtime": "20:00", "finalunitpricey": 2000, "status": 200, "stocknum": 1, "freetype": 0, "closememo": ""},
                  {"id": "s2", "placeid": "p1", "starttime": "20:00", "endtime": "21:00", "finalunitpricey": 2000, "status": 300, "stocknum": 0, "freetype": 0, "closememo": ""},
                  {"id": "s3", "placeid": "p1", "starttime": "21:00", "endtime": "22:00", "finalunitpricey": 2000, "status": 200, "stocknum": 0, "freetype": 0, "closememo": "锁定"}
                ]
              }
            }
        """.trimIndent()

        val (places, slices) = NextLifeJsonParser.parseSportsSlices(sliceJson)
        assertEquals(1, places.size)
        assertEquals(3, slices.size)
        assertEquals(SportsSlotStatus.AVAILABLE, slices[0].slotStatus)
        assertTrue(slices[0].isAvailable)
        assertEquals("¥20.00", NextLifeFormatter.formatCentsToYuan(slices[0].priceCents))

        assertEquals(SportsSlotStatus.OCCUPIED, slices[1].slotStatus)
        assertFalse(slices[1].isAvailable)
        assertEquals(SportsSlotStatus.OCCUPIED, slices[2].slotStatus)
        assertFalse(slices[2].isAvailable)

        assertTrue(NextLifeJsonParser.isSportsAuthExpired(403, ""))
        assertTrue(NextLifeJsonParser.isSportsAuthExpired(200, """{"code": 100000, "msg": "未登录"}"""))
        assertFalse(NextLifeJsonParser.isSportsAuthExpired(200, """{"code": 0}"""))
    }

    @Test
    fun clientFollowsWhitelistedRedirectsWithoutLeakingCardAuthToSportsHost() {
        val recordedRequests = mutableListOf<HttpRequest>()
        val mockTransport = object : HttpTransport {
            override fun execute(request: HttpRequest): HttpResponse {
                recordedRequests.add(request)
                return when {
                    request.url.startsWith("https://yktdt.utsz.edu.cn/berserker-auth/oauth/token") ->
                        HttpResponse(200, emptyMap(), """{"access_token":"sample-access-val","token_type":"bearer"}""")

                    request.url.startsWith("https://yktdt.utsz.edu.cn/berserker-auth/oauth/authorize") ->
                        HttpResponse(
                            302,
                            mapOf("Location" to listOf("https://yktwtt.utsz.edu.cn/oauth/authorize?from=&code=abc&state=1")),
                            "",
                        )

                    request.url.startsWith("https://yktwtt.utsz.edu.cn/oauth/authorize") ->
                        HttpResponse(
                            200,
                            mapOf("Set-Cookie" to listOf("WTT_SID=sample-cookie-val; Path=/; HttpOnly")),
                            "{}",
                        )

                    request.url.startsWith("https://yktwtt.utsz.edu.cn/m/api/sport/project/list") ->
                        HttpResponse(200, emptyMap(), """{"code":100000}""")

                    else -> HttpResponse(404, emptyMap(), "{}")
                }
            }
        }

        val client = NextLifeClient(transport = mockTransport)
        val exchanged = client.exchangeCasTicket("ST-DEMO-1")
        assertEquals("sample-access-val", exchanged)

        val cookie = client.exchangeSportsCookie(exchanged)
        assertEquals("WTT_SID=sample-cookie-val", cookie)

        val yktdtAuthorizeReq = recordedRequests.first { it.url.contains("/berserker-auth/oauth/authorize") }
        assertEquals("bearer sample-access-val", yktdtAuthorizeReq.headers["synjones-auth"])

        val yktwttAuthorizeReq = recordedRequests.first { it.url.startsWith("https://yktwtt.utsz.edu.cn/oauth/authorize") }
        assertFalse(yktwttAuthorizeReq.headers.containsKey("synjones-auth"))

        try {
            client.fetchSportsProjects(cookie, SportsProjectType.COURT)
            fail("Expected NextLifeAuthExpiredException for code=100000")
        } catch (expected: NextLifeAuthExpiredException) {
            // expected
        }
        val sportsReq = recordedRequests.last()
        assertEquals(NextLifeHosts.SPORTS_CONSOLE_APPTYPE, sportsReq.headers["Console-Apptype"])
        assertEquals(NextLifeHosts.SPORTS_CONSOLE_HOST, sportsReq.headers["Console-Host"])
        assertEquals(NextLifeHosts.SPORTS_CONSOLE_APPID, sportsReq.headers["Console-Appid"])
    }

    @Test
    fun clientBlocksEvilRedirectAndNeverLeaksHeaders() {
        val evilRedirectTransport = object : HttpTransport {
            override fun execute(request: HttpRequest): HttpResponse {
                return HttpResponse(
                    302,
                    mapOf("Location" to listOf("https://evil.example.com/steal")),
                    "",
                )
            }
        }
        val client = NextLifeClient(transport = evilRedirectTransport)
        assertEquals("", client.exchangeSportsCookie("sample-access-val"))
    }

    @Test
    fun demoDataIsCompleteAndFictional() {
        val demo = NextLifeDemoData.demoSnapshot
        assertNotNull(demo.cardSummary)
        assertTrue(demo.cardSummary!!.cardName.contains("2026000001"))
        assertTrue(demo.turnovers.isNotEmpty())
        assertNotNull(demo.turnoverStats)
        assertNotNull(demo.utilityReport)
        assertEquals("示例·荔园6栋101", demo.utilityReport!!.roomDisplayName)
        assertTrue(demo.utilityReport!!.isLowBalance)
        assertTrue(demo.sportsProjects.isNotEmpty())
        assertTrue(demo.sportsCalendar.isNotEmpty())
        assertTrue(demo.sportsSlices.any { it.isAvailable })
        assertTrue(demo.sportsSlices.any { !it.isAvailable })
        assertTrue(demo.sportsTickets.isNotEmpty())
    }
}
