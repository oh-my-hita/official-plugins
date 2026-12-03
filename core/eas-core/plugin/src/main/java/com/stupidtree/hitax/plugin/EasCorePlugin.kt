package com.stupidtree.hitax.plugin

import android.app.Application
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.stupidtree.component.data.DataState
import com.stupidtree.hita.api.CourseCatalogService
import com.stupidtree.hita.api.EasAccountService
import com.stupidtree.hita.api.EasAuthService
import com.stupidtree.hita.api.EasSessionService
import com.stupidtree.hita.api.EmptyClassroomService
import com.stupidtree.hita.api.ExamService
import com.stupidtree.hita.api.HostEnvironmentService
import com.stupidtree.hita.api.Plugin
import com.stupidtree.hita.api.PluginContext
import com.stupidtree.hita.api.ScoreService
import com.stupidtree.hita.api.TrainingPlanService
import com.stupidtree.hita.api.dto.EasAccountDto
import com.stupidtree.hita.api.dto.EasReimportResultDto
import com.stupidtree.hitax.data.model.eas.EASToken
import com.stupidtree.hitax.data.repository.EASRepository
import com.stupidtree.hitax.data.source.preference.EasPreferenceSource
import com.stupidtree.hitax.eas.EasRuntime
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

/**
 * T1 EAS core. Uses the headless EAS AAR (no UI classes) and exposes auth,
 * account, session, scores, exams, classrooms, training-plan and course-catalog services.
 */
class EasCorePlugin : Plugin {
    override val id = "com.stupidtree.hitax.eas"
    override val displayName = "教务核心"
    override val requiresApi = 14

    override fun install(ctx: PluginContext) {
        EasRuntime.ctx = ctx
        val app = (ctx.service(HostEnvironmentService.KEY)?.applicationContext as? Application)
            ?: error("缺少宿主 applicationContext")
        ctx.provide(EasAuthService.KEY, EasAuthImpl(app))
        ctx.provide(EasAccountService.KEY, EasAccountImpl(app))
        ctx.provide(EasSessionService.KEY, EasSessionImpl(app))
        ctx.provide(ScoreService.KEY, impl<ScoreService>("com.stupidtree.hitax.eas.ScoreServiceImpl", app))
        ctx.provide(EmptyClassroomService.KEY, impl<EmptyClassroomService>("com.stupidtree.hitax.eas.EmptyClassroomServiceImpl", app))
        ctx.provide(TrainingPlanService.KEY, impl<TrainingPlanService>("com.stupidtree.hitax.eas.TrainingPlanServiceImpl", app))
        ctx.provide(CourseCatalogService.KEY, impl<CourseCatalogService>("com.stupidtree.hitax.eas.CourseCatalogServiceImpl", app))
        ctx.provide(ExamService.KEY, object : ExamService {
            override fun exams(): LiveData<DataState<List<com.stupidtree.hitax.data.model.eas.ExamItem>>> =
                EASRepository.getInstance(app).getExamInfo()
        })
    }

    override fun uninstall(ctx: PluginContext) {
        EasRuntime.ctx = null
    }

    override fun purgeData() = Unit

    @Suppress("UNCHECKED_CAST")
    private fun <T> impl(name: String, app: Application): T =
        Class.forName(name).getConstructor(Application::class.java).newInstance(app) as T
}

private class EasAccountImpl(private val application: Application) : EasAccountService {
    private val repo get() = EASRepository.getInstance(application)

    override fun account(): EasAccountDto {
        val token = repo.getEasToken()
        if (!token.isLogin()) return EasAccountDto(schemaVersion = 1, loggedIn = false, hasApiToken = false)
        val display = token.name?.ifBlank { null } ?: token.username?.ifBlank { null }
        val stuId = token.stuId?.ifBlank { null }
        val sub = stuId ?: token.username?.ifBlank { null }
        return EasAccountDto(
            schemaVersion = 1,
            loggedIn = true,
            hasApiToken = !token.accessToken.isNullOrBlank(),
            displayName = display,
            subtitle = sub,
            studentId = stuId,
            avatarUrl = token.picture?.ifBlank { null },
            studentType = token.stutype.name,
            school = token.school?.ifBlank { null },
            major = token.major?.ifBlank { null },
            grade = token.grade?.ifBlank { null },
        )
    }
}

private class EasSessionImpl(private val application: Application) : EasSessionService {
    private val repo get() = EASRepository.getInstance(application)

    override fun logout() = repo.logout()

    override fun autoReimportIfDue() {
        val token = repo.getEasToken()
        if (!token.isLogin()) return
        startAutoReimport { }
    }

    override fun startAutoReimport(listener: (EasReimportResultDto) -> Unit) {
        val finished = AtomicBoolean(false)
        fun finish(result: EasReimportResultDto) {
            if (finished.compareAndSet(false, true)) listener(result)
        }

        val token = repo.getEasToken()
        if (!token.isLogin()) {
            finish(
                EasReimportResultDto(
                    success = false,
                    errorCode = "NOT_LOGGED_IN",
                    finishedAt = System.currentTimeMillis(),
                ),
            )
            return
        }

        runCatching {
            repo.startAutoImportCurrentTimetable(token.stutype == EASToken.TYPE.UNDERGRAD) { ok ->
                finish(
                    EasReimportResultDto(
                        success = ok,
                        errorCode = if (ok) null else "IMPORT_FAILED",
                        finishedAt = System.currentTimeMillis(),
                    ),
                )
            }
        }.onFailure { err ->
            finish(
                EasReimportResultDto(
                    success = false,
                    errorCode = "IMPORT_EXCEPTION",
                    message = err.message,
                    finishedAt = System.currentTimeMillis(),
                ),
            )
        }
    }
}

private class EasAuthImpl(private val application: Application) : EasAuthService {
    private val repo get() = EASRepository.getInstance(application)
    override fun isLogin(): Boolean = repo.getEasToken().isLogin()
    override fun hasApiToken(): Boolean = !repo.getEasToken().accessToken.isNullOrBlank()
    override fun accountName(): String? = repo.getEasToken().name?.ifBlank { repo.getEasToken().username }
    override fun accountSubtitle(): String? = repo.getEasToken().stuId?.ifBlank { repo.getEasToken().username }
    override fun login(username: String, password: String): LiveData<DataState<Boolean>> = repo.login(username, password)

    override fun loginWithWebSession(
        cookies: Map<String, String>,
        webBaseUrl: String?,
    ): LiveData<DataState<Boolean>> {
        val result = MutableLiveData<DataState<Boolean>>()
        Thread {
            runCatching {
                val pref = EasPreferenceSource.getInstance(application)
                val token = pref.getEasToken()
                token.webCookies.clear()
                token.webCookies.putAll(cookies)
                token.webBaseUrl = webBaseUrl
                val body = fetchWebProfile(cookies, webBaseUrl)
                fun field(vararg keys: String): String? {
                    keys.forEach { key ->
                        Regex("\"$key\"\\s*:\\s*\"([^\"]*)\"").find(body)?.groupValues?.get(1)
                            ?.takeIf { it.isNotBlank() }?.let { return it }
                    }
                    return null
                }
                field("XM", "xm")?.let { token.name = it }
                field("XH", "xh")?.let { token.stuId = it }
                field("YXMC", "yxmc")?.let { token.school = it }
                field("ZYMC", "zymc")?.let { token.major = it }
                field("NJDM", "njdm", "NJMC", "njmc")?.let { token.grade = it }
                token.username = token.username?.takeIf { it.isNotBlank() }
                    ?: token.stuId
                    ?: "web"
                pref.saveEasToken(token)
                DataState(true, DataState.STATE.SUCCESS)
            }.onSuccess { result.postValue(it) }
                .onFailure { err ->
                    val failed = DataState<Boolean>(DataState.STATE.FETCH_FAILED)
                    failed.message = err.message ?: "Web 登录失败"
                    result.postValue(failed)
                }
        }.start()
        return result
    }

    private fun fetchWebProfile(cookies: Map<String, String>, webBaseUrl: String?): String =
        runCatching {
            val jwHost = "https://jw.hitsz.edu.cn"
            val jwProxy = "https://jw-hitsz-edu-cn.hitsz.edu.cn"
            val cleanedBase = webBaseUrl?.trimEnd('/')?.takeIf { it == jwHost || it == jwProxy }
            val proxySession = !cookies["SESSION"].isNullOrBlank() && cookies["JSESSIONID"].isNullOrBlank()
            val base = cleanedBase ?: if (proxySession) jwProxy else jwHost
            val conn = (URL("$base/UserManager/queryxsxx").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Accept", "*/*")
                setRequestProperty("Origin", base)
                setRequestProperty("Referer", "$base/authentication/main")
                setRequestProperty("X-Requested-With", "XMLHttpRequest")
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                setRequestProperty("Cookie", cookies.entries.joinToString("; ") { "${it.key}=${it.value}" })
            }
            conn.outputStream.use { it.write(ByteArray(0)) }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            conn.disconnect()
            text
        }.getOrDefault("")

    override fun logout() = repo.logout()
}
