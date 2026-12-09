package com.stupidtree.hita.ui.next.study

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stupidtree.component.data.DataState
import com.stupidtree.hita.api.TrainingPlanService
import com.stupidtree.hita.ui.next.design.NextCard
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextEmptyState
import com.stupidtree.hita.ui.next.design.NextErrorBanner
import com.stupidtree.hita.ui.next.design.NextFilterChipRow
import com.stupidtree.hita.ui.next.design.NextHeroCard
import com.stupidtree.hita.ui.next.design.NextKpiStatTile
import com.stupidtree.hita.ui.next.design.NextLoadingSkeleton
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextSectionHeader
import com.stupidtree.hita.ui.next.design.NextTone
import com.stupidtree.hita.ui.next.design.tabularNums
import com.stupidtree.hitax.data.model.eas.ShenzhenTrainingPlan
import com.stupidtree.hitax.data.model.eas.ShenzhenTrainingPlanCourse
import com.stupidtree.hitax.data.model.eas.ShenzhenTrainingPlanDetail

@Composable
internal fun StudyTrainingPlanSection(
    trainingService: TrainingPlanService?,
    refreshNonce: Int,
    onAuthExpired: (Boolean) -> Unit,
) {
    val spacing = NextDesign.spacing

    if (trainingService == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = spacing.pageHorizontal),
        ) {
            NextEmptyState(
                eyebrow = "服务未启用",
                title = "培养方案服务不可用",
                description = "当前教务核心未注册 TrainingPlanService，请升级或重新启用 eas-core。",
            )
        }
        return
    }

    var localRetryNonce by remember { mutableIntStateOf(0) }
    var selectedPlan by remember { mutableStateOf<ShenzhenTrainingPlan?>(null) }
    var selectedKind by remember { mutableStateOf(TrainingCategoryKind.ALL) }
    var expandedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val plansLive = remember(trainingService, refreshNonce, localRetryNonce) { trainingService.plans() }
    val plansState by key(plansLive) { plansLive.observeAsState(initial = null) }

    val plans = remember(plansState) {
        if (plansState?.state == DataState.STATE.SUCCESS) plansState?.data.orEmpty() else emptyList()
    }
    val activePlan = remember(plans, selectedPlan) {
        if (plans.isEmpty()) null else plans.firstOrNull { it.id == selectedPlan?.id } ?: plans.first()
    }

    LaunchedEffect(plans) {
        if (plans.isNotEmpty() && selectedPlan == null) {
            selectedPlan = plans.first()
        }
    }

    val detailLive = remember(trainingService, activePlan, refreshNonce, localRetryNonce) {
        activePlan?.let { trainingService.detail(it) }
    }
    val detailState by key(detailLive) {
        detailLive?.observeAsState(initial = null)
            ?: remember { mutableStateOf<DataState<ShenzhenTrainingPlanDetail>?>(null) }
    }

    val plansStatus = plansState?.state
    val detailStatus = detailState?.state

    LaunchedEffect(plansStatus, detailStatus) {
        if (plansStatus == DataState.STATE.NOT_LOGGED_IN || detailStatus == DataState.STATE.NOT_LOGGED_IN) {
            onAuthExpired(false)
        } else if (plansStatus == DataState.STATE.TOKEN_INVALID || detailStatus == DataState.STATE.TOKEN_INVALID) {
            onAuthExpired(true)
        }
    }

    val isPlansLoading = plansState == null || plansStatus == DataState.STATE.NOTHING
    val isDetailLoading = activePlan != null && (detailState == null || detailStatus == DataState.STATE.NOTHING)
    val detailData = detailState?.data
    val trainingSummary = remember(detailData) { detailData?.let(::aggregateTrainingPlan) }
    val filteredCategories = remember(trainingSummary, selectedKind) {
        trainingSummary?.let { filterTrainingCategories(it.categories, selectedKind) }.orEmpty()
    }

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
        if (plans.size > 1) {
            item(key = "plan_selector") {
                NextFilterChipRow(
                    items = plans,
                    isSelected = { it.id == activePlan?.id },
                    labelMapper = { plan ->
                        plan.name.trim().ifEmpty { plan.majorName.trim().ifEmpty { "培养方案" } }
                    },
                    onSelect = { plan ->
                        selectedPlan = plan
                        selectedKind = TrainingCategoryKind.ALL
                        expandedIds = emptySet()
                    },
                )
            }
        }

        when {
            isPlansLoading -> {
                item(key = "plans_loading") {
                    NextLoadingSkeleton(showHero = true, cardCount = 3, linesPerCard = 2)
                }
            }

            plansStatus == DataState.STATE.FETCH_FAILED -> {
                item(key = "plans_error") {
                    NextErrorBanner(
                        title = "培养方案列表加载失败",
                        message = plansState?.message?.takeIf { it.isNotBlank() }
                            ?: "教务接口返回异常，请检查网络或确认已完成 Web 教务认证。",
                        onRetry = { localRetryNonce += 1 },
                    )
                }
            }

            activePlan == null -> {
                item(key = "plans_empty") {
                    NextEmptyState(
                        eyebrow = "暂无培养方案",
                        title = "未查询到关联培养方案",
                        description = "教务系统未返回当前账号的培养方案，若刚切换账号可尝试刷新。",
                        actionLabel = "重新加载",
                        onActionClick = { localRetryNonce += 1 },
                    )
                }
            }

            isDetailLoading -> {
                item(key = "detail_loading") {
                    NextLoadingSkeleton(showHero = true, cardCount = 4, linesPerCard = 2)
                }
            }

            detailStatus == DataState.STATE.FETCH_FAILED -> {
                item(key = "detail_error") {
                    NextErrorBanner(
                        title = "方案详情拉取失败",
                        message = detailState?.message?.takeIf { it.isNotBlank() }
                            ?: "无法获取培养方案课程与学分结构，请稍后重试。",
                        onRetry = { localRetryNonce += 1 },
                    )
                }
            }

            else -> {
                val summary = trainingSummary
                if (summary == null) {
                    item(key = "detail_null") {
                        NextEmptyState(
                            title = "培养方案详情为空",
                            description = "教务系统未返回详细学分明细，可稍后刷新重试。",
                            actionLabel = "刷新",
                            onActionClick = { localRetryNonce += 1 },
                        )
                    }
                } else {
                    item(key = "training_hero") {
                        TrainingPlanHeroCard(summary = summary)
                    }

                    if (summary.categories.isNotEmpty()) {
                        item(key = "category_filter") {
                            NextFilterChipRow(
                                items = TrainingCategoryKind.entries,
                                selectedItem = selectedKind,
                                labelMapper = { it.label },
                                countMapper = { kind ->
                                    val count = filterTrainingCategories(summary.categories, kind).size
                                    count.toString()
                                },
                                onSelect = { selectedKind = it },
                            )
                        }

                        item(key = "category_section_header") {
                            NextSectionHeader(
                                title = "课程模块与学分",
                                countText = "${filteredCategories.size} 组",
                                subtitle = "点击卡片展开课程修读清单",
                            )
                        }

                        if (filteredCategories.isEmpty()) {
                            item(key = "filtered_empty") {
                                NextEmptyState(
                                    title = "该分类下暂无课程模块",
                                    description = "可切换至「全部」浏览完整培养方案学分要求。",
                                    actionLabel = "查看全部模块",
                                    onActionClick = { selectedKind = TrainingCategoryKind.ALL },
                                )
                            }
                        } else {
                            items(
                                items = filteredCategories,
                                key = { it.id },
                            ) { category ->
                                val isExpanded = category.id in expandedIds
                                TrainingCategoryCard(
                                    category = category,
                                    expanded = isExpanded,
                                    onToggleExpand = {
                                        expandedIds = if (isExpanded) {
                                            expandedIds - category.id
                                        } else {
                                            expandedIds + category.id
                                        }
                                    },
                                )
                            }
                        }
                    } else {
                        item(key = "no_categories") {
                            NextEmptyState(
                                title = "暂无课程模块明细",
                                description = "当前培养方案未包含可展开的分类课程列表。",
                                actionLabel = "刷新",
                                onActionClick = { localRetryNonce += 1 },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainingPlanHeroCard(summary: TrainingPlanSummary) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes
    val doneTone = if (summary.completionPercent >= 100) NextTone.SUCCESS else NextTone.PRIMARY

    NextHeroCard(
        eyebrow = "CURRICULUM PROGRESS · 培养方案",
        title = summary.planName,
        subtitle = summary.subtitle.ifBlank { "总学分修读进度追踪" },
        badge = {
            NextPillBadge(
                label = "${summary.completionPercent}% 已完成",
                tone = doneTone,
                showDot = true,
            )
        },
        bottomContent = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(shapes.pill)
                        .background(colors.surfaceMuted),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(summary.completionRatio.coerceIn(0.02f, 1f))
                            .fillMaxHeight()
                            .clip(shapes.pill)
                            .background(colors.toneFor(doneTone).accent),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "已获 ${formatCredits(summary.earnedCredits)} 学分",
                        style = MaterialTheme.typography.labelMedium.tabularNums(),
                        color = colors.inkPrimary,
                    )
                    Text(
                        text = "计划总计 ${formatCredits(summary.requiredCredits)} 学分",
                        style = MaterialTheme.typography.labelMedium.tabularNums(),
                        color = colors.inkMuted,
                    )
                }
            }

            Spacer(modifier = Modifier.height(spacing.dp4))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.dp8),
            ) {
                NextKpiStatTile(
                    label = "已修学分",
                    value = formatCredits(summary.earnedCredits),
                    unit = "分",
                    tone = NextTone.SUCCESS,
                    modifier = Modifier.weight(1f, fill = true),
                )
                NextKpiStatTile(
                    label = "计划学分",
                    value = formatCredits(summary.requiredCredits),
                    unit = "分",
                    tone = NextTone.PRIMARY,
                    modifier = Modifier.weight(1f, fill = true),
                )
                NextKpiStatTile(
                    label = "已修课程",
                    value = "${summary.completedCourseCount}/${summary.totalCourseCount}",
                    unit = "门",
                    tone = NextTone.NEUTRAL,
                    modifier = Modifier.weight(1f, fill = true),
                )
            }
        },
    )
}

@Composable
private fun TrainingCategoryCard(
    category: TrainingCategorySummary,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val shapes = NextDesign.shapes
    val tone = when {
        category.completionPercent >= 100 -> NextTone.SUCCESS
        category.earnedCredits > 0.0 -> NextTone.PRIMARY
        else -> NextTone.NEUTRAL
    }

    NextCard(
        onClick = onToggleExpand,
        verticalArrangement = Arrangement.spacedBy(spacing.dp8),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = true),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    NextPillBadge(
                        label = category.kind.label,
                        tone = if (category.kind == TrainingCategoryKind.REQUIRED) NextTone.PRIMARY else NextTone.NEUTRAL,
                    )
                }
                Text(
                    text = "已修 ${formatCredits(category.earnedCredits)} / ${formatCredits(category.requiredCredits)} 学分 · ${category.completedCourseCount}/${category.totalCourseCount} 门",
                    style = MaterialTheme.typography.bodySmall.tabularNums(),
                    color = colors.inkSecondary,
                )
            }

            Spacer(modifier = Modifier.size(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NextPillBadge(
                    label = "${category.completionPercent}%",
                    tone = tone,
                )
                Text(
                    text = if (expanded) "▴" else "▾",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.inkMuted,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(shapes.pill)
                .background(colors.surfaceMuted),
        ) {
            if (category.completionRatio > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(category.completionRatio.coerceIn(0.03f, 1f))
                        .fillMaxHeight()
                        .clip(shapes.pill)
                        .background(colors.toneFor(tone).accent),
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.dp4),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                HorizontalDivider(thickness = 1.dp, color = colors.divider)
                if (category.courses.isEmpty()) {
                    Text(
                        text = "该模块暂无课程条目",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                        modifier = Modifier.padding(top = spacing.dp8),
                    )
                } else {
                    category.courses.forEachIndexed { idx, course ->
                        TrainingCourseRow(course = course)
                        if (idx < category.courses.lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = colors.divider)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainingCourseRow(course: ShenzhenTrainingPlanCourse) {
    val colors = NextDesign.colors
    val completed = course.completed == true
    val badgeTone = if (completed) colors.successTone else colors.neutralTone

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(badgeTone.container)
                .border(1.dp, badgeTone.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (completed) "✓" else "·",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = badgeTone.content,
            )
        }

        Column(
            modifier = Modifier.weight(1f, fill = true),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = course.courseName.trim().ifEmpty { "未命名课程" },
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (completed) FontWeight.Medium else FontWeight.Normal,
                ),
                color = if (completed) colors.inkPrimary else colors.inkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOfNotNull(
                course.courseCode.trim().takeIf { it.isNotEmpty() },
                course.recommendedTerm?.trim()?.takeIf { it.isNotEmpty() },
                when (course.required) {
                    true -> "必修"
                    false -> "选修"
                    null -> course.courseNature?.trim()?.takeIf { it.isNotEmpty() }
                },
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.tabularNums(),
                    color = colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val creditText = course.credits?.let { "${formatCredits(it)} 分" } ?: "-"
        NextPillBadge(
            label = creditText,
            tone = if (completed) NextTone.SUCCESS else NextTone.NEUTRAL,
        )
    }
}
