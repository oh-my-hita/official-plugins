package com.stupidtree.hita.ui.next.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stupidtree.component.data.DataState
import com.stupidtree.hita.api.ExamService
import com.stupidtree.hita.api.HostUiService
import com.stupidtree.hita.api.ScoreEntry
import com.stupidtree.hita.api.ScoreReport
import com.stupidtree.hita.api.ScoreService
import com.stupidtree.hita.ui.next.design.NextBottomSheetHeader
import com.stupidtree.hita.ui.next.design.NextCard
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextEmptyState
import com.stupidtree.hita.ui.next.design.NextErrorBanner
import com.stupidtree.hita.ui.next.design.NextFilterChipRow
import com.stupidtree.hita.ui.next.design.NextHeroCard
import com.stupidtree.hita.ui.next.design.NextKpiStatTile
import com.stupidtree.hita.ui.next.design.NextLoadingSkeleton
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextScoreTier
import com.stupidtree.hita.ui.next.design.NextSectionHeader
import com.stupidtree.hita.ui.next.design.NextTone
import com.stupidtree.hita.ui.next.design.tabularNums
import com.stupidtree.hitax.data.model.eas.TermItem
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StudyScoresSection(
    scoreService: ScoreService?,
    examService: ExamService?,
    hostUiService: HostUiService?,
    refreshNonce: Int,
    onAuthExpired: (Boolean) -> Unit,
) {
    val spacing = NextDesign.spacing
    val colors = NextDesign.colors

    if (scoreService == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = spacing.pageHorizontal),
        ) {
            NextEmptyState(
                eyebrow = "服务未启用",
                title = "成绩查询服务不可用",
                description = "当前教务核心未注册 ScoreService，请升级或重新启用 eas-core。",
            )
        }
        return
    }

    val upcomingExams = rememberStudyExams(examService, refreshNonce)
    var trendExpanded by remember { mutableStateOf(false) }
    var trendRetry by remember { mutableIntStateOf(0) }
    var localRetryNonce by remember { mutableIntStateOf(0) }
    var selectedTerm by remember { mutableStateOf<TermItem?>(null) }
    var includeResit by remember { mutableStateOf(false) }
    var selectedTier by remember { mutableStateOf<NextScoreTier?>(null) }
    var detailEntry by remember { mutableStateOf<ScoreEntry?>(null) }

    val termsLive = remember(scoreService, refreshNonce, localRetryNonce) { scoreService.terms() }
    val termsState by key(termsLive) { termsLive.observeAsState(initial = null) }

    val terms = remember(termsState) {
        if (termsState?.state == DataState.STATE.SUCCESS) termsState?.data.orEmpty() else emptyList()
    }
    val trendTerms = remember(terms) { recentTrendTerms(terms) }
    val trend = if (trendExpanded && trendTerms.isNotEmpty()) {
        rememberStudyTrend(scoreService, trendTerms, includeResit, refreshNonce, trendRetry, onAuthExpired)
    } else StudyTrendState()
    val activeTerm = remember(terms, selectedTerm) { resolveTargetTerm(terms, selectedTerm) }

    LaunchedEffect(terms) {
        if (terms.isNotEmpty() && selectedTerm == null) {
            selectedTerm = resolveTargetTerm(terms, null)
        }
    }

    val reportLive = remember(scoreService, activeTerm, includeResit, refreshNonce, localRetryNonce) {
        activeTerm?.let { scoreService.report(it, includeResit) }
    }
    val reportState by key(reportLive) {
        reportLive?.observeAsState(initial = null)
            ?: remember { mutableStateOf<DataState<ScoreReport>?>(null) }
    }

    val termsStatus = termsState?.state
    val reportStatus = reportState?.state

    LaunchedEffect(termsStatus, reportStatus) {
        if (termsStatus == DataState.STATE.NOT_LOGGED_IN || reportStatus == DataState.STATE.NOT_LOGGED_IN) {
            onAuthExpired(false)
        } else if (termsStatus == DataState.STATE.TOKEN_INVALID || reportStatus == DataState.STATE.TOKEN_INVALID) {
            onAuthExpired(true)
        }
    }

    val isTermsLoading = termsState == null || termsStatus == DataState.STATE.NOTHING
    val isReportLoading = activeTerm != null && (reportState == null || reportStatus == DataState.STATE.NOTHING)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = spacing.pageHorizontal,
            end = spacing.pageHorizontal,
            top = spacing.dp4,
            bottom = spacing.dockClearance,
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.itemGap),
    ) {
        if (upcomingExams.isNotEmpty()) {
            item(key = "upcoming_exams") { StudyExamCard(upcomingExams) }
        }
        if (terms.isNotEmpty()) {
            item(key = "term_selector") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.dp8)) {
                    NextFilterChipRow(
                        items = terms,
                        isSelected = { it == activeTerm },
                        labelMapper = ::formatTermDisplayName,
                        onSelect = { term ->
                            selectedTerm = term
                            selectedTier = null
                        },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ResitToggleChip(
                                includeResit = includeResit,
                                onToggle = { includeResit = !includeResit },
                            )
                        }
                        Text(
                            text = if (includeResit) "范围：正考 + 补考/重修" else "范围：仅正考",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
                        )
                    }
                }
            }
        }

        if (trendTerms.isNotEmpty()) {
            item(key = "study_trend") {
                StudyTrendCard(trendExpanded, trend, { trendExpanded = !trendExpanded }, { trendRetry++ })
            }
        }
        when {
            isTermsLoading -> {
                item(key = "terms_loading") {
                    NextLoadingSkeleton(showHero = true, cardCount = 3, linesPerCard = 2)
                }
            }

            termsStatus == DataState.STATE.FETCH_FAILED -> {
                item(key = "terms_error") {
                    NextErrorBanner(
                        title = "学期列表拉取失败",
                        message = termsState?.message?.takeIf { it.isNotBlank() }
                            ?: "网络连接异常或教务系统暂不可用，请重试。",
                        onRetry = { localRetryNonce += 1 },
                    )
                }
            }

            activeTerm == null -> {
                item(key = "terms_empty") {
                    NextEmptyState(
                        eyebrow = "暂无学期",
                        title = "未查询到可选学期",
                        description = "教务系统尚未返回当前账号的学期列表，可稍后刷新重试。",
                        actionLabel = "重新加载",
                        onActionClick = { localRetryNonce += 1 },
                    )
                }
            }

            isReportLoading -> {
                item(key = "report_loading") {
                    NextLoadingSkeleton(showHero = true, cardCount = 4, linesPerCard = 2)
                }
            }

            reportStatus == DataState.STATE.FETCH_FAILED -> {
                item(key = "report_error") {
                    NextErrorBanner(
                        title = "成绩单加载失败",
                        message = reportState?.message?.takeIf { it.isNotBlank() }
                            ?: "教务接口返回异常，请检查网络或稍后重试。",
                        onRetry = { localRetryNonce += 1 },
                    )
                }
            }

            else -> {
                val report = reportState?.data
                val summary = computeStudyScoreSummary(report)
                val entries = report?.entries.orEmpty()
                val activeTermName = formatTermDisplayName(activeTerm)

                item(key = "hero_kpi") {
                    ScoreHeroSummaryCard(
                        termName = activeTermName,
                        includeResit = includeResit,
                        summary = summary,
                    )
                }

                if (entries.isEmpty()) {
                    item(key = "scores_empty") {
                        NextEmptyState(
                            eyebrow = activeTermName,
                            title = "该学期暂无已公布成绩",
                            description = if (includeResit) {
                                "教务系统尚未公布本学期成绩，可切换上方其他学期或稍后刷新。"
                            } else {
                                "当前仅展示正考成绩，可尝试开启「含补考」或切换其他学期查看。"
                            },
                            actionLabel = if (!includeResit) "查看含补考成绩" else "刷新成绩",
                            onActionClick = {
                                if (!includeResit) includeResit = true else localRetryNonce += 1
                            },
                            secondaryActionLabel = if (!includeResit) "刷新" else null,
                            onSecondaryActionClick = if (!includeResit) ({ localRetryNonce += 1 }) else null,
                        )
                    }
                } else {
                    item(key = "tier_filter") {
                        val tierOptions: List<NextScoreTier?> = listOf(null) + NextScoreTier.entries
                        NextFilterChipRow(
                            items = tierOptions,
                            isSelected = { it == selectedTier },
                            labelMapper = { tier -> tier?.label ?: "全部成绩" },
                            countMapper = { tier ->
                                val count = if (tier == null) entries.size else (summary.tierCounts[tier] ?: 0)
                                count.toString()
                            },
                            onSelect = { selectedTier = it },
                        )
                    }

                    val filtered = filterScoresByTier(entries, selectedTier)
                    val groups = groupScoresByTier(filtered)

                    if (groups.isEmpty()) {
                        item(key = "tier_empty") {
                            NextEmptyState(
                                title = "当前分档暂无课程",
                                description = "可切换上方分档筛选标签查看全部成绩记录。",
                                actionLabel = "查看全部",
                                onActionClick = { selectedTier = null },
                            )
                        }
                    } else {
                        groups.forEach { group ->
                            item(key = "tier_header_${group.tier.name}") {
                                NextSectionHeader(
                                    title = "${group.tier.label}课程",
                                    countText = "${group.entries.size} 门",
                                    subtitle = tierRangeHint(group.tier),
                                )
                            }
                            item(key = "tier_card_${group.tier.name}") {
                                ScoreTierGroupCard(
                                    group = group,
                                    activeTermName = activeTermName,
                                    onEntryClick = { detailEntry = it },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val currentDetail = detailEntry
    if (currentDetail != null && activeTerm != null) {
        val context = LocalContext.current
        ScoreDetailBottomSheet(
            entry = currentDetail,
            fallbackTermName = formatTermDisplayName(activeTerm),
            includeResit = includeResit,
            hasResourceSearch = hostUiService != null,
            onSearchResource = {
                val query = safeCourseName(currentDetail)
                detailEntry = null
                runCatching { hostUiService?.openCourseResourceSearch(context, query, true) }
            },
            onDismiss = { detailEntry = null },
        )
    }
}

@Composable
private fun ResitToggleChip(
    includeResit: Boolean,
    onToggle: () -> Unit,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val bg = if (includeResit) colors.primaryContainer else colors.surface
    val fg = if (includeResit) colors.onPrimaryContainer else colors.inkSecondary
    val stroke = if (includeResit) colors.primary.copy(alpha = 0.45f) else colors.hairlineBorder

    Surface(
        onClick = onToggle,
        shape = shapes.chip,
        color = bg,
        contentColor = fg,
        border = BorderStroke(1.dp, stroke),
    ) {
        Text(
            text = if (includeResit) "✓ 含补考 / 重修" else "含补考 / 重修",
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (includeResit) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = fg,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ScoreHeroSummaryCard(
    termName: String,
    includeResit: Boolean,
    summary: StudyScoreSummary,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes

    NextHeroCard(
        eyebrow = if (includeResit) "TERM REPORT · 全部成绩" else "TERM REPORT · 正考成绩",
        title = termName,
        subtitle = buildString {
            if (summary.officialRank != "-") {
                append("专业排名 ${summary.officialRank}")
                if (summary.courseCount > 0) append(" · ")
            }
            if (summary.courseCount > 0) {
                append("共 ${summary.courseCount} 门课程")
                if (summary.failedCount > 0) append(" · ${summary.failedCount} 门待重修")
            } else {
                append("等待教务系统发布成绩明细")
            }
        },
        badge = {
            NextPillBadge(
                label = if (summary.isOfficialGpa) "官方 GPA ${summary.displayGpa}" else "参考 GPA ${summary.displayGpa}",
                tone = if (summary.displayGpa == "-") NextTone.NEUTRAL else NextTone.PRIMARY,
                showDot = summary.displayGpa != "-",
            )
        },
        bottomContent = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                NextKpiStatTile(
                    label = if (summary.isOfficialGpa) "学期 GPA" else "估算 GPA",
                    value = summary.displayGpa,
                    unit = if (summary.displayGpa != "-") "/ 4.0" else null,
                    caption = if (summary.officialRank != "-") "排名 ${summary.officialRank}" else "学分加权绩点",
                    tone = NextTone.PRIMARY,
                    modifier = Modifier.weight(1f, fill = true),
                )
                NextKpiStatTile(
                    label = "加权均分",
                    value = summary.weightedAverage,
                    unit = if (summary.weightedAverage != "-") "分" else null,
                    caption = if (summary.totalCredits > 0) "按学分加权" else "算术平均",
                    tone = NextTone.SUCCESS,
                    modifier = Modifier.weight(1f, fill = true),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                NextKpiStatTile(
                    label = "已修学分",
                    value = if (summary.courseCount > 0) summary.totalCredits.toString() else "-",
                    unit = if (summary.courseCount > 0) "学分" else null,
                    caption = if (summary.failedCount > 0) "通过 ${summary.passedCredits} 学分" else "全部计入修读",
                    tone = NextTone.PRIMARY,
                    modifier = Modifier.weight(1f, fill = true),
                )
                NextKpiStatTile(
                    label = "通过门数",
                    value = summary.passSummary,
                    unit = if (summary.courseCount > 0) "门" else null,
                    caption = if (summary.failedCount == 0 && summary.courseCount > 0) "全部通过" else "≥ 60 分为通过",
                    tone = if (summary.failedCount > 0) NextTone.WARNING else NextTone.SUCCESS,
                    modifier = Modifier.weight(1f, fill = true),
                )
            }

            if (summary.courseCount > 0) {
                Spacer(modifier = Modifier.height(spacing.dp4))
                ScoreTierDistributionBar(summary = summary)
            }
        },
    )
}

@Composable
private fun ScoreTierDistributionBar(summary: StudyScoreSummary) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val total = summary.courseCount.coerceAtLeast(1)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(shapes.pill)
                .background(colors.surfaceMuted),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            NextScoreTier.entries.forEach { tier ->
                val count = summary.tierCounts[tier] ?: 0
                if (count > 0) {
                    val weight = count.toFloat() / total.toFloat()
                    Box(
                        modifier = Modifier
                            .weight(weight, fill = true)
                            .height(8.dp)
                            .background(colors.toneFor(tier.tone).accent),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            NextScoreTier.entries.forEach { tier ->
                val count = summary.tierCounts[tier] ?: 0
                val tone = colors.toneFor(tier.tone)
                Text(
                    text = "${tier.label} $count",
                    style = MaterialTheme.typography.labelSmall.tabularNums(),
                    color = if (count > 0) tone.content else colors.inkMuted,
                )
            }
        }
    }
}

@Composable
private fun ScoreTierGroupCard(
    group: ScoreTierGroup,
    activeTermName: String,
    onEntryClick: (ScoreEntry) -> Unit,
) {
    val colors = NextDesign.colors
    NextCard(
        contentPadding = PaddingValues(0.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        group.entries.forEachIndexed { index, entry ->
            ScoreCourseRow(
                entry = entry,
                activeTermName = activeTermName,
                onClick = { onEntryClick(entry) },
            )
            if (index < group.entries.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 1.dp,
                    color = colors.divider,
                )
            }
        }
    }
}

@Composable
private fun ScoreCourseRow(
    entry: ScoreEntry,
    activeTermName: String,
    onClick: () -> Unit,
) {
    val colors = NextDesign.colors
    val shapes = NextDesign.shapes
    val tier = NextScoreTier.fromScore(entry.score)
    val toneColors = colors.toneFor(tier.tone)
    val entryTerm = entry.termName?.trim().orEmpty()
    val showTermChip = entryTerm.isNotEmpty() && entryTerm != activeTermName

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f, fill = true),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = safeCourseName(entry),
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NextPillBadge(
                    label = "${entry.credits} 学分",
                    tone = NextTone.NEUTRAL,
                )
                NextPillBadge(
                    label = tier.label,
                    tone = tier.tone,
                )
                if (showTermChip) {
                    NextPillBadge(
                        label = entryTerm,
                        tone = NextTone.NEUTRAL,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 54.dp)
                .clip(shapes.compactCard)
                .background(toneColors.container)
                .border(1.dp, toneColors.border, shapes.compactCard)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = entry.score.toString(),
                style = NextDesign.typography.metricMedium,
                color = toneColors.content,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScoreDetailBottomSheet(
    entry: ScoreEntry,
    fallbackTermName: String,
    includeResit: Boolean,
    hasResourceSearch: Boolean,
    onSearchResource: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes
    val tier = NextScoreTier.fromScore(entry.score)
    val toneColors = colors.toneFor(tier.tone)
    val gpaPoint = scoreToGpaPoint(entry.score)
    val termText = entry.termName?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackTermName

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        contentColor = colors.inkPrimary,
        shape = shapes.sheetTop,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = spacing.dp24),
            verticalArrangement = Arrangement.spacedBy(spacing.dp16),
        ) {
            NextBottomSheetHeader(
                title = safeCourseName(entry),
                subtitle = "$termText · ${if (includeResit) "含补考/重修" else "正考成绩"}",
                accentColor = toneColors.accent,
                badge = {
                    NextPillBadge(label = tier.label, tone = tier.tone, showDot = true)
                },
                onDismiss = onDismiss,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.dp20),
                horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                NextKpiStatTile(
                    label = "课程成绩",
                    value = entry.score.toString(),
                    unit = "分",
                    tone = tier.tone,
                    modifier = Modifier.weight(1f, fill = true),
                )
                NextKpiStatTile(
                    label = "课程学分",
                    value = entry.credits.toString(),
                    unit = "学分",
                    tone = NextTone.PRIMARY,
                    modifier = Modifier.weight(1f, fill = true),
                )
                NextKpiStatTile(
                    label = "参考绩点",
                    value = String.format(Locale.US, "%.1f", gpaPoint),
                    unit = "/ 4.0",
                    tone = tier.tone,
                    modifier = Modifier.weight(1f, fill = true),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.dp20),
                verticalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                DetailKeyValueRow(label = "所属学期", value = termText)
                DetailKeyValueRow(label = "成绩分档", value = "${tier.label}（${tierRangeHint(tier)}）")
                DetailKeyValueRow(
                    label = "通过状态",
                    value = if (entry.score >= 60) "已通过并计入已修学分" else "未通过，需关注补考或重修安排",
                )
                DetailKeyValueRow(
                    label = "绩点权重",
                    value = String.format(Locale.US, "%.1f 学分绩", gpaPoint * entry.credits.coerceAtLeast(0)),
                )
            }

            if (hasResourceSearch) {
                Box(modifier = Modifier.padding(horizontal = spacing.dp20)) {
                    Button(
                        onClick = onSearchResource,
                        shape = shapes.chip,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("检索该课程资料", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailKeyValueRow(label: String, value: String) {
    val colors = NextDesign.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkMuted,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.tabularNums(),
            color = colors.inkPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

private fun tierRangeHint(tier: NextScoreTier): String = when (tier) {
    NextScoreTier.EXCELLENT -> "90–100 分"
    NextScoreTier.GOOD -> "80–89 分"
    NextScoreTier.PASS -> "60–79 分"
    NextScoreTier.FAIL -> "低于 60 分"
}
