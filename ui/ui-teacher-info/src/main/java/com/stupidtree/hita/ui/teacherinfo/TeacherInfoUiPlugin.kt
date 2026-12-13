package com.stupidtree.hita.ui.teacherinfo

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.stupidtree.hita.api.ComposeUiPlugin
import com.stupidtree.hita.api.PluginUiHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TeacherInfoUiPlugin : ComposeUiPlugin {
    override val id = "com.stupidtree.hita.ui.teacher.info"
    override val displayName = "教师与公告"
    override val requiresApi = 15

    override fun createView(context: Context, host: PluginUiHost): View = ComposeView(context).apply {
        setContent {
            val configuration = androidx.compose.ui.platform.LocalConfiguration.current
            val dark = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { DirectoryScreen { host.close() } }
            }
        }
    }
}

private sealed interface Fetch<out T> {
    data object Loading : Fetch<Nothing>
    data object Unavailable : Fetch<Nothing>
    data class Success<T>(val data: T) : Fetch<T>
}

private suspend fun <T> fetch(block: () -> T): Fetch<T> = try {
    Fetch.Success(withContext(Dispatchers.IO) { block() })
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    Fetch.Unavailable
}

private class SearchRequest(val text: String)

@Composable
private fun DirectoryScreen(onClose: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var request by remember { mutableStateOf<SearchRequest?>(null) }
    var searchResult by remember { mutableStateOf<Fetch<List<Teacher>>?>(null) }
    var teacher by remember { mutableStateOf<Teacher?>(null) }

    LaunchedEffect(request) {
        request?.let { request -> searchResult = fetch { CampusDirectory.search(request.text) } }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            TextButton(onClick = onClose) { Text("关闭") }
            Text("教师与公告", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleLarge)
        }
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("教师检索") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("校园公告") })
        }
        if (tab == 0) {
            val selected = teacher
            if (selected != null) {
                ProfileScreen(selected) { teacher = null }
            } else {
                val submit = {
                    if (query.isNotBlank()) {
                        searchResult = Fetch.Loading
                        request = SearchRequest(query.trim())
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp),
                ) {
                    item {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it.take(60) },
                            label = { Text("中文姓名或拼音") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item { Button(onClick = submit, enabled = query.isNotBlank()) { Text("搜索") } }
                    when (val result = searchResult) {
                        null -> item { Text("查询哈工大公开教师主页，无需登录。") }
                        Fetch.Loading -> item { Loading() }
                        Fetch.Unavailable -> item { Text("暂时无法连接教师主页，请稍后重试。") }
                        is Fetch.Success -> {
                            if (result.data.isEmpty()) item { Text("没有找到匹配的教师。") }
                            items(result.data) { person ->
                                Card(onClick = { teacher = person }, modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(person.name, style = MaterialTheme.typography.titleMedium)
                                        listOf(person.department, person.title).filter { it.isNotBlank() }.forEach { Text(it) }
                                    }
                                }
                            }
                        }
                    }
                    val lastSearch = request
                    if (lastSearch != null && searchResult != Fetch.Loading) {
                        item { OfficialLink("在浏览器查找", CampusDirectory.searchPage(lastSearch.text)) }
                    }
                }
            }
        } else {
            Announcements()
        }
    }
}

@Composable
private fun ProfileScreen(teacher: Teacher, onBack: () -> Unit) {
    var detail by remember(teacher) { mutableStateOf<Fetch<Profile>>(Fetch.Loading) }
    var retry by remember(teacher) { mutableStateOf(0) }
    LaunchedEffect(teacher, retry) { detail = fetch { CampusDirectory.profile(teacher) } }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp),
    ) {
        item { TextButton(onClick = onBack) { Text("返回结果") } }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(teacher.name, style = MaterialTheme.typography.headlineSmall)
                    val data = (detail as? Fetch.Success)?.data
                    val lines = listOf(
                        "学院" to (data?.department ?: teacher.department), "职称" to (data?.title ?: teacher.title),
                        "研究方向" to data?.research.orEmpty(), "公开邮箱" to data?.email.orEmpty(),
                    )
                    lines.filter { it.second.isNotBlank() }.forEach { (label, value) ->
                        Text(label, style = MaterialTheme.typography.labelLarge)
                        Text(value)
                    }
                    when (detail) {
                        Fetch.Loading -> Loading()
                        Fetch.Unavailable -> {
                            Text("详情暂不可用，仍可查看已有信息。")
                            TextButton(onClick = { detail = Fetch.Loading; retry++ }) { Text("重试") }
                        }
                        is Fetch.Success -> if (teacher.homepage == null) Text("没有可用的公开主页。")
                    }
                }
            }
        }
        teacher.homepage?.let { url -> item { OfficialLink("打开教师主页", url) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Announcements() {
    var category by remember { mutableStateOf(NoticeSection.TEACHING) }
    var retry by remember { mutableStateOf(0) }
    var result by remember { mutableStateOf<Fetch<List<Notice>>>(Fetch.Loading) }
    LaunchedEffect(category, retry) { result = fetch { CampusDirectory.notices(category) } }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NoticeSection.entries.forEach { section ->
                FilterChip(
                    selected = section == category,
                    onClick = {
                        if (category != section) {
                            result = Fetch.Loading
                            category = section
                        }
                    },
                    label = { Text(section.title) },
                )
            }
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp),
        ) {
            item {
                Text("仅展示无需登录的公开信息。", style = MaterialTheme.typography.bodySmall)
            }
            when (val feed = result) {
                Fetch.Loading -> item { Loading() }
                Fetch.Unavailable -> item {
                    Text("公告暂时无法加载。")
                    TextButton(onClick = { result = Fetch.Loading; retry++ }) { Text("重试") }
                }
                is Fetch.Success -> {
                    if (feed.data.isEmpty()) item { Text("当前没有可展示的公告。") }
                    items(feed.data, key = { it.url }) { notice ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text(notice.title, style = MaterialTheme.typography.titleMedium)
                                val label = if (category == NoticeSection.LECTURES) "讲座日期" else "发布时间"
                                Text("$label · ${notice.date}", style = MaterialTheme.typography.bodySmall)
                                OfficialLink("打开原文", notice.url)
                            }
                        }
                    }
                }
            }
            item { OfficialLink("访问官方网站", category.url) }
        }
    }
}

@Composable
private fun Loading() {
    Text("加载中…")
    LinearProgressIndicator(Modifier.fillMaxWidth())
}

@Composable
private fun OfficialLink(label: String, url: String) {
    val context = LocalContext.current
    var error by remember(url) { mutableStateOf(false) }
    Column {
        TextButton(onClick = {
            val approved = CampusDirectory.safeUrl(url, url)
            if (approved != null) {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(approved)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    error = false
                } catch (_: ActivityNotFoundException) {
                    error = true
                }
            }
        }) { Text(label) }
        if (error) Text("没有可用的浏览器。")
    }
}
