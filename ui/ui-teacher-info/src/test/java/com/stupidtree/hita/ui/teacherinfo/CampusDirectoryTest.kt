package com.stupidtree.hita.ui.teacherinfo

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import org.json.JSONException
import org.junit.Assert.*
import org.junit.Test

class CampusDirectoryTest {
    @Test fun rowsDecideWhetherSearchIsEmpty() {
        assertTrue(CampusDirectory.parseTeachers("""{"rows":[],"totalCount":13}""").isEmpty())
        assertThrows(JSONException::class.java) { CampusDirectory.parseTeachers("""{"error":"example"}""") }
    }

    @Test fun handlesMissingFieldsDuplicatesAndForeignTeacherLink() {
        val people = CampusDirectory.parseTeachers("""
            {"rows":[null,{},{"id":"fixture id","userName":"合成教师甲","url":"sample",
                       "department":"示例学院"},{"id":"fixture id","userName":"重复"},
                     {"id":"another","userName":"合成教师乙","url":"https://example.org/sample"}]}
        """.trimIndent())
        assertEquals(listOf("合成教师甲", "合成教师乙"), people.map { it.name })
        assertEquals("https://homepage.hit.edu.cn/sample?id=fixture+id", people.first().homepage)
        assertNull(people.last().homepage)
    }

    @Test fun profileReadsOnlyPublicContactAndStripsMarkup() {
        val p = CampusDirectory.parseProfile("""
            <span class="user-post">院长</span><span class="user-label">讲师</span>
            <div class="user-position">示例学院</div><div class="cont"><ul>
            <li>电话：不显示</li><li>邮箱：<a href="mailto:teacher@example.org">联系</a></li></ul></div>
            <ul><li data-class="tab2">研究方向</li></ul><div id="tab2"><table><tr><td>信号处理</td></tr></table></div>
        """.trimIndent())
        assertEquals(Profile("讲师", "示例学院", "信号处理", "teacher@example.org"), p)
        assertEquals(Profile("", "", "", ""), CampusDirectory.parseProfile("<not-a-profile>"))
    }

    @Test fun teachingNoticesResolveRelativeUrlsAndIgnoreNavigationOrBadRows() {
        val entries = CampusDirectory.parseNotices(NoticeSection.TEACHING, """
            <ul><li><a href="../index.htm">导航</a></li>
            <li><a class="list-main-more" href="../../info/1/2.htm"><span class="text-over">合成公告</span>
                <label>2026-01-03</label></a></li>
            <li><a class="list-main-more" href="//example.org/notice"><span class="text-over">跨站</span>
                <label>2026-01-04</label></a></li>
            <li><a class="list-main-more" href="../../info/3/4.htm"><span class="text-over">缺日期</span></a></li></ul>
        """.trimIndent())
        assertEquals(listOf(Notice("合成公告", "2026-01-03", "https://due.hitsz.edu.cn/info/1/2.htm")), entries)
    }

    @Test fun campusAndLectureCategoriesStaySeparate() {
        val html = """
            <div class="leture_right"><ul class="lecture_list"><li><div data-time="2026-01-02"></div>
            <a href="/news/lecture.htm">示例讲座</a></li></ul></div>
            <div class="itemlist_out"><div class="title_it">校区要闻</div><ul>
            <li><a class="title_i" href="/news/campus.htm">示例要闻</a><div class="date">2026-01-03</div></li>
            </ul></div><div class="itemlist_out"><div class="title_it">非目标栏目</div><ul>
            <li><a class="title_i" href="/news/other.htm">其他</a><div class="date">2026-01-04</div></li>
            </ul></div>
        """.trimIndent()
        assertEquals("示例讲座", CampusDirectory.parseNotices(NoticeSection.LECTURES, html).single().title)
        assertEquals("示例要闻", CampusDirectory.parseNotices(NoticeSection.CAMPUS_NEWS, html).single().title)
        assertTrue(CampusDirectory.parseNotices(NoticeSection.TEACHING, "<broken>").isEmpty())
    }

    @Test fun rejectsHttpCredentialsNondefaultPortsAndRedirectResponses() {
        val base = "https://homepage.hit.edu.cn/"
        for (link in listOf("http://homepage.hit.edu.cn/a", "https://homepage.hit.edu.cn:8443/a",
            "https://user@homepage.hit.edu.cn/a", "https://homepage.hit.edu.cn.example.org/a", "javascript:alert(1)")) {
            assertNull(link, CampusDirectory.safeUrl(base, link))
        }
        CampusDirectory.requireSuccess(200)
        for (code in listOf(301, 302, 403, 500)) {
            assertThrows(IOException::class.java) { CampusDirectory.requireSuccess(code) }
        }
    }

    @Test fun readCapAndTimeoutPropagateWithoutPartialResults() {
        assertEquals("样", CampusDirectory.readResponse(ByteArrayInputStream("样".toByteArray()), 3))
        assertThrows(IOException::class.java) { CampusDirectory.readResponse(ByteArrayInputStream(ByteArray(8)), 7) }
        val timeout = object : InputStream() {
            override fun read(): Int = throw SocketTimeoutException()
        }
        assertThrows(SocketTimeoutException::class.java) { CampusDirectory.readResponse(timeout) }
    }
}
