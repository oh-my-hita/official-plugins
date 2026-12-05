package com.stupidtree.hita.ui.next.life

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stupidtree.hita.ui.next.design.NextCard
import com.stupidtree.hita.ui.next.design.NextDesign
import com.stupidtree.hita.ui.next.design.NextEmptyState
import com.stupidtree.hita.ui.next.design.NextFilterChipRow
import com.stupidtree.hita.ui.next.design.NextHeroCard
import com.stupidtree.hita.ui.next.design.NextKpiStatTile
import com.stupidtree.hita.ui.next.design.NextPillBadge
import com.stupidtree.hita.ui.next.design.NextSectionHeader
import com.stupidtree.hita.ui.next.design.NextTone

@Composable
internal fun CampusCardSection(
    modifier: Modifier = Modifier,
    isDemoMode: Boolean,
    cardSummary: CampusCardSummary?,
    turnovers: List<TurnoverRecord>,
    stats: TurnoverStatsSummary?,
    onConnectSession: () -> Unit,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val typo = NextDesign.typography

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        if (cardSummary == null) {
            NextEmptyState(
                eyebrow = "校园卡",
                title = if (isDemoMode) "暂无校园卡演示数据" else "尚未拉取到校园卡信息",
                description = "连接 HITSZ CAS 会话后可实时查看校园卡余额、过渡余额、本月消费统计与账单流水（不包含付款码）。",
                actionLabel = "连接会话",
                onActionClick = onConnectSession,
            )
            return
        }

        val statusTone = when {
            cardSummary.lostFlag || cardSummary.freezeFlag -> NextTone.DANGER
            else -> NextTone.SUCCESS
        }
        val statusLabel = when {
            cardSummary.lostFlag -> "已挂失"
            cardSummary.freezeFlag -> "已冻结"
            else -> "状态正常"
        }

        NextHeroCard(
            eyebrow = "UTSZ CAMPUS CARD · ${cardSummary.cardName}",
            title = NextLifeFormatter.formatCentsToYuan(cardSummary.dbBalanceCents),
            subtitle = "过渡余额 ${NextLifeFormatter.formatCentsToYuan(cardSummary.unsettleAmountCents)} · 电子账户 ${NextLifeFormatter.formatCentsToYuan(cardSummary.elecAccAmtCents)} · 有效期至 ${cardSummary.expDate}",
            badge = {
                NextPillBadge(
                    label = statusLabel,
                    tone = statusTone,
                    showDot = true,
                )
            },
            bottomContent = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "可用总额 ${NextLifeFormatter.formatCentsToYuan(cardSummary.totalAvailableCents)}",
                        style = typo.metricMedium,
                        color = colors.inkPrimary,
                    )
                    NextPillBadge(
                        label = "仅只读查账 · 无付款码",
                        tone = NextTone.NEUTRAL,
                    )
                }
            },
        )

        if (stats != null) {
            NextSectionHeader(
                title = "本月收支概览",
                subtitle = "按月统计单位：元",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.dp12),
            ) {
                NextKpiStatTile(
                    label = "本月支出",
                    value = NextLifeFormatter.formatYuanAmount(stats.expensesYuan),
                    caption = "累计消费",
                    tone = NextTone.PRIMARY,
                    modifier = Modifier.weight(1f),
                )
                NextKpiStatTile(
                    label = "本月收入",
                    value = NextLifeFormatter.formatYuanAmount(stats.incomeYuan),
                    caption = "充值与补助",
                    tone = NextTone.SUCCESS,
                    modifier = Modifier.weight(1f),
                )
            }

            if (stats.categories.isNotEmpty()) {
                NextCard {
                    Text(
                        text = "分类支出构成",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                    )
                    val totalCat = stats.categories.sumOf { it.amountYuan }.coerceAtLeast(0.01)
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.dp8)) {
                        stats.categories.forEach { cat ->
                            val ratio = (cat.amountYuan / totalCat).toFloat().coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = cat.turnoverType,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.inkPrimary,
                                    )
                                    Text(
                                        text = NextLifeFormatter.formatYuanAmount(cat.amountYuan),
                                        style = typo.timeCode,
                                        color = colors.inkSecondary,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(NextDesign.shapes.pill)
                                        .background(colors.surfaceSubtle),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction = ratio.coerceAtLeast(0.06f))
                                            .height(6.dp)
                                            .clip(NextDesign.shapes.pill)
                                            .background(colors.primary),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        NextSectionHeader(
            title = "近期账单流水",
            countText = "${turnovers.size} 笔",
            subtitle = "单笔金额已从分换算为元",
        )

        if (turnovers.isEmpty()) {
            NextEmptyState(
                title = "近期暂无流水记录",
                description = "当前查询区间未返回消费或充值记录，可点击右上角「刷新」重新拉取。",
            )
        } else {
            NextCard(
                contentPadding = PaddingValues(horizontal = spacing.cardPadding, vertical = spacing.dp12),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                turnovers.forEachIndexed { index, record ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = spacing.dp8),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.dp12),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = record.resume,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${record.turnoverType} · ${record.timeText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            val isIncome = record.tranAmtCents > 0L
                            Text(
                                text = NextLifeFormatter.formatCentsToYuan(record.tranAmtCents, showPlusSign = true),
                                style = typo.metricMedium,
                                color = if (isIncome) colors.successTone.content else colors.inkPrimary,
                            )
                            Text(
                                text = "余额 ${NextLifeFormatter.formatCentsToYuan(record.cardBalanceCents)}",
                                style = typo.timeCode,
                                color = colors.inkMuted,
                            )
                        }
                    }
                    if (index < turnovers.lastIndex) {
                        HorizontalDivider(color = colors.divider)
                    }
                }
            }
        }
    }
}

@Composable
internal fun UtilitySection(
    modifier: Modifier = Modifier,
    isDemoMode: Boolean,
    selectedFeeItem: UtilityFeeItem,
    savedRoom: SavedUtilityRoom?,
    report: UtilityBalanceReport?,
    level0Options: List<UtilitySelectOption>,
    level1Options: List<UtilitySelectOption>,
    level2Options: List<UtilitySelectOption>,
    pickedBuilding: UtilitySelectOption?,
    pickedFloor: UtilitySelectOption?,
    pickedRoom: UtilitySelectOption?,
    isCascadeLoading: Boolean,
    onSelectFeeItem: (UtilityFeeItem) -> Unit,
    onLoadCascadeLevel0: () -> Unit,
    onPickBuilding: (UtilitySelectOption) -> Unit,
    onPickFloor: (UtilitySelectOption) -> Unit,
    onPickRoom: (UtilitySelectOption) -> Unit,
    onQuerySelectedRoom: () -> Unit,
    onConnectSession: () -> Unit,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val typo = NextDesign.typography
    var showRoomPicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        NextSectionHeader(
            title = "缴费片区（5 套协议）",
            subtitle = "默认荔园 6–10 栋（feeitemid=205）",
        )

        NextFilterChipRow(
            items = UtilityFeeItem.entries,
            selectedItem = selectedFeeItem,
            labelMapper = { it.title },
            countMapper = { it.meterCategory },
            onSelect = onSelectFeeItem,
        )

        if (report != null) {
            NextHeroCard(
                eyebrow = "${report.feeItem.title} · ${report.feeItem.meterCategory}",
                title = NextLifeFormatter.formatYuanAmount(report.surplusYuan),
                subtitle = buildString {
                    append(report.roomDisplayName)
                    if (!report.updateDateTime.isNullOrBlank()) {
                        append(" · 更新于 ${report.updateDateTime}")
                    }
                },
                badge = {
                    if (report.isLowBalance) {
                        NextPillBadge(
                            label = "余额低于 ¥20.00 · 请及时充值",
                            tone = NextTone.DANGER,
                            showDot = true,
                        )
                    } else {
                        NextPillBadge(
                            label = "余额充足",
                            tone = NextTone.SUCCESS,
                            showDot = true,
                        )
                    }
                },
                bottomContent = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isDemoMode) {
                                "演示宿舍数据（连接 CAS 后可绑定个人房间）"
                            } else {
                                "已记住常用宿舍，下次打开自动刷新"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(spacing.dp8))
                        OutlinedButton(
                            onClick = {
                                if (isDemoMode) {
                                    onConnectSession()
                                } else {
                                    showRoomPicker = !showRoomPicker
                                    if (showRoomPicker && level0Options.isEmpty()) {
                                        onLoadCascadeLevel0()
                                    }
                                }
                            },
                            shape = NextDesign.shapes.chip,
                            border = BorderStroke(1.dp, colors.outlineStrong),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = if (isDemoMode) "CAS 绑定真实房间" else if (showRoomPicker) "收起选房" else "切换房间",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.inkPrimary,
                            )
                        }
                    }
                },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.dp12),
            ) {
                NextKpiStatTile(
                    label = "预付费余额",
                    value = report.prepaidYuan?.let { NextLifeFormatter.formatYuanAmount(it) } ?: "—",
                    caption = "yffye",
                    tone = NextTone.PRIMARY,
                    modifier = Modifier.weight(1f),
                )
                NextKpiStatTile(
                    label = "补助余额",
                    value = report.subsidyTotalYuan?.let { NextLifeFormatter.formatYuanAmount(it) } ?: "—",
                    caption = buildString {
                        val parts = listOfNotNull(
                            report.subsidyElecYuan?.let { "电 ${NextLifeFormatter.formatYuanAmount(it)}" },
                            report.subsidyWaterYuan?.let { "水 ${NextLifeFormatter.formatYuanAmount(it)}" },
                        )
                        append(if (parts.isEmpty()) "电/水补助" else parts.joinToString(" · "))
                    },
                    tone = NextTone.SUCCESS,
                    modifier = Modifier.weight(1f),
                )
            }

            if (!report.totalElecUsage.isNullOrBlank() ||
                !report.totalWaterUsage.isNullOrBlank() ||
                !report.allocationSummary.isNullOrBlank() ||
                report.showDataRows.isNotEmpty()
            ) {
                NextCard {
                    Text(
                        text = "用量与抄表明细",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                    )
                    if (!report.totalElecUsage.isNullOrBlank() || !report.totalWaterUsage.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.dp12),
                        ) {
                            if (!report.totalElecUsage.isNullOrBlank()) {
                                NextPillBadge(
                                    label = "总用电 ${report.totalElecUsage}",
                                    tone = NextTone.PRIMARY,
                                )
                            }
                            if (!report.totalWaterUsage.isNullOrBlank()) {
                                NextPillBadge(
                                    label = "总用水 ${report.totalWaterUsage}",
                                    tone = NextTone.NEUTRAL,
                                )
                            }
                        }
                    }
                    if (!report.allocationSummary.isNullOrBlank()) {
                        Text(
                            text = report.allocationSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                        )
                    }
                    if (report.showDataRows.isNotEmpty()) {
                        HorizontalDivider(color = colors.divider)
                        report.showDataRows.forEach { (label, value) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted,
                                )
                                Text(
                                    text = value,
                                    style = typo.timeCode,
                                    color = colors.inkPrimary,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            NextEmptyState(
                eyebrow = selectedFeeItem.title,
                title = if (savedRoom == null) "尚未选择宿舍房间" else "待查询 ${savedRoom.displayName}",
                description = if (isDemoMode) {
                    "当前为演示模式，连接 HITSZ CAS 后可按楼栋 / 楼层 / 房间级联绑定并持久化您的真实宿舍。"
                } else {
                    "请先通过下方级联选房选择楼栋、楼层与房间号，后续打开「生活」将自动刷新余额。"
                },
                actionLabel = if (isDemoMode) "连接 CAS 会话" else "开始级联选房",
                onActionClick = {
                    if (isDemoMode) {
                        onConnectSession()
                    } else {
                        showRoomPicker = true
                        onLoadCascadeLevel0()
                    }
                },
            )
        }

        if (!isDemoMode && (showRoomPicker || savedRoom == null)) {
            NextCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "级联选房 · ${selectedFeeItem.title}",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                    )
                    if (isCascadeLoading) {
                        NextPillBadge(label = "加载选项…", tone = NextTone.PRIMARY)
                    } else if (level0Options.isEmpty()) {
                        OutlinedButton(
                            onClick = onLoadCascadeLevel0,
                            shape = NextDesign.shapes.chip,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text("拉取楼栋")
                        }
                    }
                }

                if (level0Options.isNotEmpty()) {
                    Text("1. 选择楼栋 / 片区", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
                    NextFilterChipRow(
                        items = level0Options,
                        isSelected = { it.value == pickedBuilding?.value },
                        labelMapper = { it.name },
                        onSelect = onPickBuilding,
                    )
                }
                if (level1Options.isNotEmpty()) {
                    Text("2. 选择楼层", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
                    NextFilterChipRow(
                        items = level1Options,
                        isSelected = { it.value == pickedFloor?.value },
                        labelMapper = { it.name },
                        onSelect = onPickFloor,
                    )
                }
                if (level2Options.isNotEmpty()) {
                    Text("3. 选择房间", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
                    NextFilterChipRow(
                        items = level2Options,
                        isSelected = { it.value == pickedRoom?.value },
                        labelMapper = { it.name },
                        onSelect = onPickRoom,
                    )
                }

                if (pickedRoom != null) {
                    Button(
                        onClick = {
                            showRoomPicker = false
                            onQuerySelectedRoom()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = NextDesign.shapes.chip,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                    ) {
                        Text("保存并查询 ${pickedRoom.name}")
                    }
                }
            }
        }
    }
}

@Composable
internal fun SportsSection(
    modifier: Modifier = Modifier,
    isDemoMode: Boolean,
    hasSportsCookie: Boolean,
    selectedType: SportsProjectType,
    projects: List<SportsProject>,
    selectedProjectId: String?,
    calendarDays: List<SportsCalendarDay>,
    selectedDate: String?,
    slices: List<SportsSlice>,
    tickets: List<SportsAdmissionTicket>,
    onSelectType: (SportsProjectType) -> Unit,
    onSelectProject: (SportsProject) -> Unit,
    onSelectDate: (SportsCalendarDay) -> Unit,
    onConnectSession: () -> Unit,
) {
    val colors = NextDesign.colors
    val spacing = NextDesign.spacing
    val typo = NextDesign.typography
    var onlyAvailable by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        if (!isDemoMode && !hasSportsCookie) {
            NextEmptyState(
                eyebrow = "大学城体育中心",
                title = "尚未获取到体育中心 Cookie 会话",
                description = "可点击重新通过 HITSZ CAS 联动换取 yktwtt.utsz.edu.cn Cookie，或在会话设置中手动粘贴。",
                actionLabel = "连接 / 换取体育会话",
                onActionClick = onConnectSession,
            )
            return
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NextFilterChipRow(
                modifier = Modifier.weight(1f),
                items = SportsProjectType.entries,
                selectedItem = selectedType,
                labelMapper = { it.label },
                onSelect = onSelectType,
            )
            Spacer(modifier = Modifier.width(spacing.dp8))
            NextPillBadge(
                label = "只读空场速览",
                tone = NextTone.NEUTRAL,
            )
        }

        val filteredProjects = projects.filter { it.projectType == selectedType.code }
        val activeProjects = if (filteredProjects.isNotEmpty()) filteredProjects else projects

        if (activeProjects.isEmpty()) {
            NextEmptyState(
                title = "暂无开放体育项目",
                description = "当前体育中心未返回该分类下的可用项目，请稍后刷新重试。",
            )
            return
        }

        NextFilterChipRow(
            items = activeProjects,
            isSelected = { it.projectId == selectedProjectId },
            labelMapper = { it.name },
            countMapper = { p -> p.salePrice.takeIf { it.isNotBlank() }?.let { "¥$it" } },
            onSelect = onSelectProject,
        )

        if (selectedType == SportsProjectType.COURT) {
            if (calendarDays.isNotEmpty()) {
                NextSectionHeader(
                    title = "开放日历",
                    subtitle = "点击日期查看各片区时段空场状态",
                )
                NextFilterChipRow(
                    items = calendarDays,
                    isSelected = { it.sliceDate == selectedDate },
                    labelMapper = { it.sliceDate.takeLast(5) },
                    countMapper = { day ->
                        if (day.isBookableDay) "${day.openNum}空" else "未开放"
                    },
                    onSelect = onSelectDate,
                )
            }

            val availableCount = slices.count { it.isAvailable }
            val visibleSlices = if (onlyAvailable) slices.filter { it.isAvailable } else slices

            NextSectionHeader(
                title = "场地时段矩阵",
                countText = "可约 $availableCount / ${slices.size}",
                actionLabel = if (onlyAvailable) "显示全部" else "仅看可约",
                onActionClick = { onlyAvailable = !onlyAvailable },
            )

            if (visibleSlices.isEmpty()) {
                NextEmptyState(
                    title = if (onlyAvailable) "所选日期暂无可约空场" else "暂无场次数据",
                    description = "可切换其他开放日期或取消「仅看可约」筛选查看全部时段占用情况。",
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.dp8)) {
                    visibleSlices.forEach { slice ->
                        val tone = if (slice.isAvailable) NextTone.SUCCESS else NextTone.NEUTRAL
                        NextCard(
                            shape = NextDesign.shapes.compactCard,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "${slice.placeName} · ${slice.startTime}–${slice.endTime}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val priceLabel = if (slice.freeType != 0 || slice.priceCents == 0L) {
                                        "免费时段"
                                    } else {
                                        NextLifeFormatter.formatCentsToYuan(slice.priceCents)
                                    }
                                    val memoSuffix = slice.closeMemo.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                                    Text(
                                        text = "$priceLabel · 余量 ${slice.stockNum}$memoSuffix",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.width(spacing.dp8))
                                NextPillBadge(
                                    label = slice.slotStatus.label,
                                    tone = tone,
                                    showDot = true,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            NextSectionHeader(
                title = "散客门票余量",
                countText = "${tickets.size} 项",
                subtitle = "只读展示游泳 / 健身等门票参考价与余票",
            )
            if (tickets.isEmpty()) {
                NextEmptyState(
                    title = "当前项目暂无在售门票",
                    description = "体育中心当前未开售或该时段暂无散客门票库存。",
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.dp8)) {
                    tickets.forEach { ticket ->
                        NextCard(shape = NextDesign.shapes.compactCard) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = ticket.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.inkPrimary,
                                    )
                                    Text(
                                        text = buildString {
                                            append(NextLifeFormatter.formatCentsToYuan(ticket.priceCents))
                                            append(" · 剩余 ${ticket.stockNum}")
                                            if (ticket.memo.isNotBlank()) {
                                                append(" · ${ticket.memo}")
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary,
                                    )
                                }
                                NextPillBadge(
                                    label = if (ticket.isAvailable) "可入场" else "售罄/停售",
                                    tone = if (ticket.isAvailable) NextTone.SUCCESS else NextTone.NEUTRAL,
                                    showDot = true,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
