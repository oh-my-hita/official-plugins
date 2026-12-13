package com.stupidtree.hita.ui.teacherinfo

import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject
import org.jsoup.Jsoup

private const val TEACHER = "https://homepage.hit.edu.cn"
private const val DUE = "https://due.hitsz.edu.cn"
private const val CAMPUS = "https://www.hitsz.edu.cn"
private val allowedHosts = setOf("homepage.hit.edu.cn", "due.hitsz.edu.cn", "www.hitsz.edu.cn")
private val datePattern = Regex("""(?<!\d)\d{4}-\d{2}-\d{2}(?!\d)""")
private val emailPattern = Regex("""[A-Z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Z0-9.-]+\.[A-Z]{2,}""", RegexOption.IGNORE_CASE)

internal enum class NoticeSection(val title: String, val url: String) {
    TEACHING("教务", "$DUE/index/tzggqb/jwxw.htm"),
    LECTURES("讲座", "$CAMPUS/news/main.htm"),
    CAMPUS_NEWS("校区要闻", "$CAMPUS/news/main.htm"),
}

internal data class Teacher(
    val id: String,
    val name: String,
    val department: String,
    val title: String,
    val homepage: String?,
)

internal data class Profile(val title: String, val department: String, val research: String, val email: String)
internal data class Notice(val title: String, val date: String, val url: String)

internal object CampusDirectory {
    fun search(raw: String): List<Teacher> {
        val query = raw.trim().take(60)
        if (query.isBlank()) return emptyList()
        // The public phonetic search page calls this same endpoint.
        return parseTeachers(fetch("$TEACHER/hompage/findTeachersByName.do?userName=${encode(query)}", ajax = true))
    }

    fun searchPage(raw: String) = "$TEACHER/search-teacher-by-phoneticize?condition=${encode(raw.trim().take(60))}"

    fun profile(teacher: Teacher): Profile {
        val homepage = teacher.homepage ?: return Profile(teacher.title, teacher.department, "", "")
        val frame = parseProfile(fetch(homepage))
        val research = if (teacher.id.isNotBlank() && frame.research.isBlank()) {
            try {
                parseResearch(fetch("$TEACHER/TeacherHome/teacherBody.do", form = "id=${encode(teacher.id)}"))
            } catch (_: IOException) {
                // The tabs are supplemental. Keep the public profile usable if they are unavailable.
                ""
            }
        } else frame.research
        return frame.copy(
            title = frame.title.ifBlank { teacher.title },
            department = frame.department.ifBlank { teacher.department },
            research = research,
        )
    }

    fun notices(section: NoticeSection): List<Notice> = parseNotices(section, fetch(section.url))

    fun parseTeachers(json: String): List<Teacher> {
        val data = JSONObject(json)
        val rows = data.getJSONArray("rows")
        val unique = LinkedHashMap<String, Teacher>()
        for (index in 0 until minOf(rows.length(), 100)) {
            val row = rows.optJSONObject(index) ?: continue
            val name = row.field("userName", "englishName").take(120)
            if (name.isBlank()) continue
            val id = row.field("id").take(128)
            val slug = row.field("url")
            val url = if (slug.isBlank()) null else safeUrl("$TEACHER/", slug, "homepage.hit.edu.cn")
            val homepage = try {
                if (url == null || id.isBlank() || URI(url).rawQuery != null || URI(url).rawFragment != null) url
                else "$url?id=${encode(id)}"
            } catch (_: IllegalArgumentException) { null }
            val department = row.field("department", "deptName", "departName").take(120)
            val title = row.field("userTitle", "title").take(120)
            val key = id.ifBlank { "$name|$department|$homepage" }
            if (key !in unique) unique[key] = Teacher(id, name, department, title, homepage)
        }
        return unique.values.take(30)
    }

    fun parseProfile(html: String): Profile {
        val doc = Jsoup.parse(html)
        val title = (doc.selectFirst(".user-label") ?: doc.selectFirst(".user-post"))?.text().orEmpty().take(120)
        val department = doc.selectFirst(".user-position")?.text().orEmpty().take(120)
        val email = doc.select(".cont li").asSequence()
            .filter { "邮箱" in it.text() || "mail" in it.text().lowercase() || it.selectFirst("a[href^=mailto:]") != null }
            .mapNotNull { emailPattern.find(it.text())?.value
                ?: emailPattern.find(it.selectFirst("a[href^=mailto:]")?.attr("href").orEmpty())?.value }
            .firstOrNull().orEmpty()
        return Profile(title, department, parseResearch(html), email)
    }

    fun parseResearch(html: String): String {
        val doc = Jsoup.parse(html)
        val tab = doc.select("li[data-class]").firstOrNull {
            "研究方向" in it.text() || "research interest" in it.text().lowercase()
        }?.attr("data-class")?.removePrefix("#")
        return (tab?.let { doc.getElementById(it)?.text() }.orEmpty()
            .ifBlank { doc.selectFirst(".research-interests, #research-interests")?.text().orEmpty() }).take(500)
    }

    fun parseNotices(section: NoticeSection, html: String): List<Notice> {
        val doc = Jsoup.parse(html, section.url)
        val selector = when (section) {
            NoticeSection.TEACHING -> "li a.list-main-more[href]"
            NoticeSection.LECTURES -> ".leture_right .lecture_list li a[href]"
            NoticeSection.CAMPUS_NEWS -> ".itemlist_out:has(.title_it:matchesOwn(^校区要闻$)) a.title_i[href]"
        }
        val host = URI(section.url).host
        val entries = doc.select(selector).mapNotNull { link ->
            val url = safeUrl(section.url, link.attr("href"), host) ?: return@mapNotNull null
            val row = link.closest("li") ?: return@mapNotNull null
            val dateText = when (section) {
                NoticeSection.TEACHING -> link.selectFirst("label")?.text()
                NoticeSection.LECTURES -> row.selectFirst("[data-time]")?.attr("data-time")
                NoticeSection.CAMPUS_NEWS -> row.selectFirst(".date")?.text()
            }
            val date = datePattern.find(dateText.orEmpty())?.value ?: return@mapNotNull null
            val title = when (section) {
                NoticeSection.TEACHING -> link.selectFirst(".text-over")?.text()
                else -> link.attr("title").ifBlank { link.text() }
            }.orEmpty().take(240)
            if (title.isBlank()) null else Notice(title, date, url)
        }
        return entries.distinctBy { it.url }.sortedByDescending { it.date }.take(20)
    }

    fun safeUrl(base: String, href: String, host: String = URI(base).host): String? = try {
        require(href.isNotBlank() && !href.startsWith("#"))
        val uri = URI(base).resolve(href.trim()).normalize()
        uri.takeIf { it.scheme == "https" && it.host == host && it.host in allowedHosts &&
            it.rawUserInfo == null && (it.port == -1 || it.port == 443) }?.toASCIIString()
    } catch (_: Exception) { null }

    fun requireSuccess(status: Int) {
        if (status !in 200..299) throw IOException("Public upstream unavailable")
    }

    private fun fetch(url: String, ajax: Boolean = false, form: String? = null): String {
        val validated = safeUrl(url, url) ?: throw IOException("Unapproved URL")
        val conn = URI(validated).toURL().openConnection() as HttpsURLConnection
        return try {
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 5000
            conn.readTimeout = 6500
            conn.useCaches = false
            // Use a descriptive app UA. The teaching site serves an empty mobile shell to Dalvik.
            conn.setRequestProperty("User-Agent", "HITA-TeacherInfo/0.1")
            if (ajax || form != null) conn.setRequestProperty("X-Requested-With", "XMLHttpRequest")
            if (form != null) {
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                val body = form.toByteArray(Charsets.UTF_8)
                conn.setFixedLengthStreamingMode(body.size)
                conn.outputStream.use { it.write(body) }
            }
            requireSuccess(conn.responseCode)
            conn.inputStream.use(::readResponse)
        } finally {
            conn.disconnect()
        }
    }

    fun readResponse(input: InputStream, limit: Int = 768 * 1024): String {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (output.size() + count > limit) throw IOException("Public response too large")
            output.write(buffer, 0, count)
        }
        return output.toString("UTF-8")
    }

    private fun JSONObject.field(vararg names: String): String = names.asSequence()
        .filter { !isNull(it) }.map { optString(it).trim() }.firstOrNull { it.isNotBlank() }.orEmpty()

    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")
}
