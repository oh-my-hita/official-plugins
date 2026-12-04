package com.stupidtree.hita.ui.score

import android.content.Context
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stupidtree.component.data.DataState
import com.stupidtree.hita.api.ComposeUiPlugin
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.hita.api.ScoreEntry
import com.stupidtree.hita.api.ScoreReport
import com.stupidtree.hita.api.ScoreService
import com.stupidtree.hitax.data.model.eas.TermItem

/**
 * 成绩查询与分析运行时界面插件。
 *
 * 视觉层级与交互对齐上游 HITA_L 成绩查询页（学期/考试类型切换、统计概览卡片、
 * 分组圆角成绩列表与底部详情弹窗），并适配宿主 Material3 深浅色主题。
 * 严格遵循 API 15 `ScoreService.KEY` 契约，不持有任何额外数据层或敏感信息。
 */
class ScoreUiPlugin : ComposeUiPlugin {
    override val id = "com.stupidtree.hita.ui.score"
    override val displayName = "成绩分析"
    override val requiresApi = 7

    override fun createView(context: Context, host: PluginUiHost): View {
        return ComposeView(context).apply {
            setContent {
                ScorePluginTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        val service = remember(host) { host.service(ScoreService.KEY) }
                        if (service == null) {
                            ServiceUnavailableState(onClose = { host.close() })
                        } else {
                            ScoreInquiryScreen(service = service)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreInquiryScreen(service: ScoreService) {
    var termsRefreshNonce by remember { mutableIntStateOf(0) }
    var reportRefreshNonce by remember { mutableIntStateOf(0) }
    var selectedTerm by remember { mutableStateOf<TermItem?>(null) }
    var includeResit by remember { mutableStateOf(false) }

    var showTermPicker by remember { mutableStateOf(false) }
    var showTypePicker by remember { mutableStateOf(false) }
    var detailEntry by remember { mutableStateOf<ScoreEntry?>(null) }

    val termsLive = remember(service, termsRefreshNonce) { service.terms() }
    val termsState by key(termsLive) {
        termsLive.observeAsState(initial = null)
    }
    val terms = remember(termsState) {
        if (termsState?.state == DataState.STATE.SUCCESS) {
            termsState?.data.orEmpty()
        } else {
            emptyList()
        }
    }

    LaunchedEffect(terms) {
        if (terms.isNotEmpty()) {
            selectedTerm = resolveTargetTerm(terms, selectedTerm)
        }
    }

    val activeTerm = remember(terms, selectedTerm) {
        resolveTargetTerm(terms, selectedTerm)
    }

    val reportLive = remember(service, activeTerm, includeResit, reportRefreshNonce) {
        activeTerm?.let { service.report(it, includeResit) }
    }
    val reportState by key(reportLive) {
        reportLive?.observeAsState(initial = null)
            ?: remember { mutableStateOf<DataState<ScoreReport>?>(null) }
    }

    val isTermsLoading = termsState == null || termsState?.state == DataState.STATE.NOTHING
    val isReportLoading = activeTerm != null &&
        (reportState == null || reportState?.state == DataState.STATE.NOTHING)
    val isBusy = isTermsLoading || isReportLoading

    val isAuthRequired = termsState?.state == DataState.STATE.NOT_LOGGED_IN ||
        termsState?.state == DataState.STATE.TOKEN_INVALID ||
        reportState?.state == DataState.STATE.NOT_LOGGED_IN ||
        reportState?.state == DataState.STATE.TOKEN_INVALID
    val isTokenExpired = termsState?.state == DataState.STATE.TOKEN_INVALID ||
        reportState?.state == DataState.STATE.TOKEN_INVALID

    fun reloadAll() {
        termsRefreshNonce += 1
        reportRefreshNonce += 1
    }

    fun reloadReportOrAll() {
        if (terms.isEmpty()) {
            reloadAll()
        } else {
            reportRefreshNonce += 1
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (terms.isNotEmpty() && !isAuthRequired) {
            ScoreFilterBar(
                termLabel = activeTerm?.let(::formatTermDisplayName) ?: "-",
                includeResit = includeResit,
                isLoading = isBusy,
                onPickTerm = { showTermPicker = true },
                onPickType = { showTypePicker = true },
                onRefresh = { reloadReportOrAll() },
            )
        }

        when {
            isAuthRequired -> {
                StatusMessageView(
                    title = if (isTokenExpired) "教务登录已失效" else "尚未登录教务系统",
                    message = "请先在宿主侧边栏完成教务登录，返回此页后点击下方按钮重新加载成绩。",
                    primaryActionLabel = "重新加载",
                    onPrimaryAction = { reloadAll() },
                    isError = false,
                )
            }

            isTermsLoading -> {
                LoadingStateView(message = "正在加载学期列表…")
            }

            termsState?.state == DataState.STATE.FETCH_FAILED -> {
                StatusMessageView(
                    title = "学期列表加载失败",
                    message = termsState?.message?.takeIf { it.isNotBlank() }
                        ?: "网络连接异常或教务服务暂不可用，请稍后重试。",
                    primaryActionLabel = "重试",
                    onPrimaryAction = { reloadAll() },
                    isError = true,
                )
            }

            activeTerm == null -> {
                StatusMessageView(
                    title = "暂无学期数据",
                    message = "当前教务账号未返回可查询的学期列表。",
                    primaryActionLabel = "刷新",
                    onPrimaryAction = { reloadAll() },
                    isError = false,
                )
            }

            isReportLoading -> {
                LoadingStateView(message = "正在查询 ${formatTermDisplayName(activeTerm)} 成绩…")
            }

            reportState?.state == DataState.STATE.FETCH_FAILED -> {
                StatusMessageView(
                    title = "成绩加载失败",
                    message = reportState?.message?.takeIf { it.isNotBlank() }
                        ?: "教务接口返回异常，请检查网络或稍后重试。",
                    primaryActionLabel = "重试",
                    onPrimaryAction = { reloadReportOrAll() },
                    isError = true,
                )
            }

            else -> {
                val report = reportState?.data
                val metrics = remember(report) { computeScoreOverview(report) }
                val entries = report?.entries.orEmpty()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (entries.isNotEmpty() || metrics.hasOfficialSummary) {
                        item(key = "summary") {
                            ScoreOverviewCard(
                                termName = formatTermDisplayName(activeTerm),
                                includeResit = includeResit,
                                metrics = metrics,
                            )
                        }
                    }

                    if (entries.isEmpty()) {
                        item(key = "empty") {
                            EmptyScoresCard(
                                includeResit = includeResit,
                                onSwitchToAll = { includeResit = true },
                                onRefresh = { reloadReportOrAll() },
                            )
                        }
                    } else {
                        item(key = "section_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "成绩明细",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "共 ${entries.size} 门 · 点击查看详情",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        item(key = "score_list_card") {
                            ScoreEntriesCard(
                                entries = entries,
                                activeTermName = formatTermDisplayName(activeTerm),
                                onEntryClick = { detailEntry = it },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTermPicker && terms.isNotEmpty()) {
        TermPickerSheet(
            terms = terms,
            selected = activeTerm,
            onDismiss = { showTermPicker = false },
            onSelect = { term ->
                selectedTerm = term
                showTermPicker = false
            },
        )
    }

    if (showTypePicker) {
        ScoreTypePickerSheet(
            includeResit = includeResit,
            onDismiss = { showTypePicker = false },
            onSelect = { nextIncludeResit ->
                includeResit = nextIncludeResit
                showTypePicker = false
            },
        )
    }

    val currentDetail = detailEntry
    if (currentDetail != null && activeTerm != null) {
        ScoreDetailSheet(
            entry = currentDetail,
            fallbackTermName = formatTermDisplayName(activeTerm),
            includeResit = includeResit,
            onDismiss = { detailEntry = null },
        )
    }
}

@Composable
private fun ScoreFilterBar(
    termLabel: String,
    includeResit: Boolean,
    isLoading: Boolean,
    onPickTerm: () -> Unit,
    onPickType: () -> Unit,
    onRefresh: () -> Unit,
) {
    val palette = LocalScorePalette.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1.35f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onPickTerm)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = termLabel,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(6.dp))
                ExpandChevronIcon(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    size = 13.dp,
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(palette.subtleDivider),
            )

            Row(
                modifier = Modifier
                    .weight(0.75f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onPickType)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = if (includeResit) "全部" else "正考",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Spacer(Modifier.width(6.dp))
                ExpandChevronIcon(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    size = 13.dp,
                )
            }

            Spacer(Modifier.width(4.dp))

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(palette.chipContainer)
                    .clickable(enabled = !isLoading, onClick = onRefresh),
                contentAlignment = Alignment.Center,
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    RefreshIcon(
                        color = MaterialTheme.colorScheme.primary,
                        size = 17.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoreOverviewCard(
    termName: String,
    includeResit: Boolean,
    metrics: ScoreOverviewMetrics,
) {
    val palette = LocalScorePalette.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = termName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.heroAccentBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = if (includeResit) "全部 · 含补考" else "正考成绩",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HeroMetricBlock(
                    label = "学期 GPA",
                    value = metrics.officialGpa,
                    accent = metrics.officialGpa != "-",
                    modifier = Modifier.weight(1f),
                )
                HeroMetricBlock(
                    label = "专业排名",
                    value = metrics.officialRank,
                    accent = false,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = palette.subtleDivider)
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SubMetricItem(
                    label = "加权均分",
                    value = metrics.weightedAverage,
                    modifier = Modifier.weight(1f),
                )
                SubMetricItem(
                    label = "修读学分",
                    value = if (metrics.courseCount > 0) "${metrics.totalCredits}" else "-",
                    footnote = if (metrics.failedCount > 0) "已获 ${metrics.passedCredits}" else null,
                    modifier = Modifier.weight(1f),
                )
                SubMetricItem(
                    label = "通过课程",
                    value = metrics.passSummary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HeroMetricBlock(
    label: String,
    value: String,
    accent: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            fontSize = if (accent) 26.sp else 22.sp,
            fontWeight = FontWeight.Bold,
            color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SubMetricItem(
    label: String,
    value: String,
    footnote: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!footnote.isNullOrBlank()) {
            Text(
                text = footnote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ScoreEntriesCard(
    entries: List<ScoreEntry>,
    activeTermName: String,
    onEntryClick: (ScoreEntry) -> Unit,
) {
    val palette = LocalScorePalette.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            entries.forEachIndexed { index, entry ->
                ScoreListRow(
                    entry = entry,
                    activeTermName = activeTermName,
                    onClick = { onEntryClick(entry) },
                )
                if (index < entries.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = palette.subtleDivider,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoreListRow(
    entry: ScoreEntry,
    activeTermName: String,
    onClick: () -> Unit,
) {
    val palette = LocalScorePalette.current
    val tier = classifyScoreTier(entry.score)
    val tierStyle = palette.styleFor(tier)
    val entryTerm = entry.termName?.trim().orEmpty()
    val showTermChip = entryTerm.isNotEmpty() && entryTerm != activeTermName

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = entryDisplayName(entry),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MetadataPill(
                    text = "${entry.credits} 学分",
                    containerColor = palette.chipContainer,
                    contentColor = palette.chipContent,
                )
                MetadataPill(
                    text = tier.label,
                    containerColor = tierStyle.container,
                    contentColor = tierStyle.content,
                )
                if (showTermChip) {
                    MetadataPill(
                        text = entryTerm,
                        containerColor = palette.chipContainer,
                        contentColor = palette.chipContent,
                    )
                }
            }
        }

        ScorePillBadge(
            score = entry.score,
            style = tierStyle,
        )
    }
}

@Composable
private fun MetadataPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ScorePillBadge(
    score: Int,
    style: ScoreTierStyle,
    large: Boolean = false,
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = if (large) 64.dp else 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(style.container)
            .padding(
                horizontal = if (large) 14.dp else 10.dp,
                vertical = if (large) 8.dp else 6.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = score.toString(),
            fontSize = if (large) 20.sp else 16.sp,
            fontWeight = FontWeight.Bold,
            color = style.content,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EmptyScoresCard(
    includeResit: Boolean,
    onSwitchToAll: () -> Unit,
    onRefresh: () -> Unit,
) {
    val palette = LocalScorePalette.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(palette.emptyEmblemBg),
                contentAlignment = Alignment.Center,
            ) {
                EmptyReportIcon(
                    color = MaterialTheme.colorScheme.primary,
                    size = 38.dp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "当前学期暂无成绩",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (includeResit) {
                    "教务系统暂未公布该学期成绩，可切换上方学期或稍后刷新。"
                } else {
                    "当前仅展示正考成绩，可尝试切换为「全部」或选择其他学期。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!includeResit) {
                    Button(onClick = onSwitchToAll) {
                        Text("查看全部成绩")
                    }
                }
                OutlinedButton(onClick = onRefresh) {
                    Text("刷新")
                }
            }
        }
    }
}

@Composable
private fun LoadingStateView(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CircularProgressIndicator(
                strokeWidth = 3.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusMessageView(
    title: String,
    message: String,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    isError: Boolean,
) {
    val palette = LocalScorePalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(
                            if (isError) palette.fail.container else palette.emptyEmblemBg,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyReportIcon(
                        color = if (isError) palette.fail.content else MaterialTheme.colorScheme.primary,
                        size = 32.dp,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onPrimaryAction,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(primaryActionLabel)
                }
            }
        }
    }
}

@Composable
private fun ServiceUnavailableState(onClose: () -> Unit) {
    StatusMessageView(
        title = "成绩服务不可用",
        message = "未检测到教务核心插件（ScoreService），请先在插件市场安装并启用教务插件。",
        primaryActionLabel = "关闭",
        onPrimaryAction = onClose,
        isError = true,
    )
}

@Composable
private fun BottomSheetModal(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalScorePalette.current
    val dismissInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(
                    interactionSource = dismissInteraction,
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = sheetInteraction,
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(palette.sheetHandle),
                    )
                    Spacer(Modifier.height(16.dp))
                    content()
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun TermPickerSheet(
    terms: List<TermItem>,
    selected: TermItem?,
    onDismiss: () -> Unit,
    onSelect: (TermItem) -> Unit,
) {
    val palette = LocalScorePalette.current
    BottomSheetModal(onDismiss = onDismiss) {
        Text(
            text = "选择查询学期",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(
                items = terms,
                key = { index, term -> "${term.getCode()}_$index" },
            ) { _, term ->
                val isSelected = term == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) palette.heroAccentBg else Color.Transparent,
                        )
                        .clickable { onSelect(term) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatTermDisplayName(term),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (term.isCurrent) {
                        Spacer(Modifier.width(8.dp))
                        MetadataPill(
                            text = "当前",
                            containerColor = palette.excellent.container,
                            contentColor = palette.excellent.content,
                        )
                    }
                    if (isSelected) {
                        Spacer(Modifier.width(10.dp))
                        CheckmarkIcon(
                            color = MaterialTheme.colorScheme.primary,
                            size = 18.dp,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = onDismiss,
            modifier = Modifier.align(Alignment.End),
        ) {
            Text("取消")
        }
    }
}

@Composable
private fun ScoreTypePickerSheet(
    includeResit: Boolean,
    onDismiss: () -> Unit,
    onSelect: (Boolean) -> Unit,
) {
    val palette = LocalScorePalette.current
    val options = listOf(
        Triple(false, "正考", "仅查询正常考试课程成绩"),
        Triple(true, "全部", "包含正考与补考等全部成绩记录"),
    )
    BottomSheetModal(onDismiss = onDismiss) {
        Text(
            text = "成绩类型",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, title, desc) ->
                val isSelected = includeResit == value
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) palette.heroAccentBg else palette.chipContainer.copy(alpha = 0.5f),
                        )
                        .clickable { onSelect(value) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (isSelected) {
                        Spacer(Modifier.width(10.dp))
                        CheckmarkIcon(
                            color = MaterialTheme.colorScheme.primary,
                            size = 18.dp,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = onDismiss,
            modifier = Modifier.align(Alignment.End),
        ) {
            Text("取消")
        }
    }
}

@Composable
private fun ScoreDetailSheet(
    entry: ScoreEntry,
    fallbackTermName: String,
    includeResit: Boolean,
    onDismiss: () -> Unit,
) {
    val palette = LocalScorePalette.current
    val tier = classifyScoreTier(entry.score)
    val tierStyle = palette.styleFor(tier)
    val resolvedTerm = entry.termName?.trim().takeUnless { it.isNullOrEmpty() } ?: fallbackTermName

    BottomSheetModal(onDismiss = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            ) {
                Text(
                    text = entryDisplayName(entry),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                MetadataPill(
                    text = "${tier.label} · ${if (entry.score >= 60) "已通过" else "未通过"}",
                    containerColor = tierStyle.container,
                    contentColor = tierStyle.content,
                )
            }
            ScorePillBadge(
                score = entry.score,
                style = tierStyle,
                large = true,
            )
        }

        Spacer(Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.chipContainer.copy(alpha = 0.65f))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DetailAttributeRow(label = "课程学分", value = "${entry.credits} 学分")
            HorizontalDivider(color = palette.subtleDivider)
            DetailAttributeRow(label = "成绩", value = "${entry.score} 分")
            HorizontalDivider(color = palette.subtleDivider)
            DetailAttributeRow(label = "学期", value = resolvedTerm)
            HorizontalDivider(color = palette.subtleDivider)
            DetailAttributeRow(
                label = "成绩类型",
                value = if (includeResit) "全部（含补考）" else "正考",
            )
        }

        Spacer(Modifier.height(18.dp))

        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("关闭")
        }
    }
}

@Composable
private fun DetailAttributeRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.1f),
        )
    }
}

/** 复刻上游 lite_score_ic_expand.xml 的上下双向展开三角图标。 */
@Composable
private fun ExpandChevronIcon(
    color: Color,
    size: Dp,
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val topPath = Path().apply {
            moveTo(w * 0.5f, h * 0.10f)
            lineTo(w * 0.80f, h * 0.40f)
            lineTo(w * 0.20f, h * 0.40f)
            close()
        }
        val bottomPath = Path().apply {
            moveTo(w * 0.20f, h * 0.60f)
            lineTo(w * 0.80f, h * 0.60f)
            lineTo(w * 0.5f, h * 0.90f)
            close()
        }
        drawPath(topPath, color = color)
        drawPath(bottomPath, color = color)
    }
}

@Composable
private fun RefreshIcon(
    color: Color,
    size: Dp,
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = this.size.minDimension * 0.13f
        val inset = strokeWidth * 1.4f
        val arcSize = Size(w - inset * 2, h - inset * 2)
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
        val tipX = w * 0.78f
        val tipY = h * 0.24f
        val arrow = Path().apply {
            moveTo(tipX - w * 0.18f, tipY)
            lineTo(tipX, tipY)
            lineTo(tipX, tipY + h * 0.18f)
        }
        drawPath(
            path = arrow,
            color = color,
            style = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

@Composable
private fun CheckmarkIcon(
    color: Color,
    size: Dp,
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = this.size.minDimension * 0.14f
        val path = Path().apply {
            moveTo(w * 0.18f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.74f)
            lineTo(w * 0.84f, h * 0.28f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

@Composable
private fun EmptyReportIcon(
    color: Color,
    size: Dp,
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.075f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.10f),
            size = Size(w * 0.64f, h * 0.80f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(width = stroke),
        )
        drawLine(
            color = color,
            start = Offset(w * 0.32f, h * 0.34f),
            end = Offset(w * 0.68f, h * 0.34f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.32f, h * 0.52f),
            end = Offset(w * 0.68f, h * 0.52f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.32f, h * 0.70f),
            end = Offset(w * 0.54f, h * 0.70f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
