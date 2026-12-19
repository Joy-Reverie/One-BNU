package io.github.joyreverie.onebnu.ui.exam

import androidx.compose.foundation.layout.size
import io.github.joyreverie.onebnu.ui.theme.PANES_MAX_WIDTH
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.joyreverie.onebnu.data.model.Exam
import io.github.joyreverie.onebnu.ui.components.BnuDropdownMenu
import io.github.joyreverie.onebnu.ui.components.CacheBanner
import io.github.joyreverie.onebnu.ui.components.EmptyBox
import io.github.joyreverie.onebnu.ui.components.ErrorBox
import io.github.joyreverie.onebnu.ui.components.LoadingBox
import io.github.joyreverie.onebnu.ui.theme.LocalScreenInfo
import io.github.joyreverie.onebnu.ui.theme.listPadding
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import io.github.joyreverie.onebnu.ui.glass.BnuScaffold
import io.github.joyreverie.onebnu.ui.glass.PinnedHeader
import io.github.joyreverie.onebnu.ui.glass.glassRim
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.CalendarMonth
import io.github.joyreverie.onebnu.core.di.ServiceLocator
import io.github.joyreverie.onebnu.data.model.Option
import io.github.joyreverie.onebnu.ui.components.BnuCard
import io.github.joyreverie.onebnu.ui.components.BnuSwitch
import io.github.joyreverie.onebnu.ui.components.SegmentOption
import io.github.joyreverie.onebnu.ui.components.SegmentedSwitch
import java.time.YearMonth
import io.github.joyreverie.onebnu.ui.glass.glassTouch
import io.github.joyreverie.onebnu.ui.components.BnuRefreshAction

@Composable
fun ExamScreen(onBack: () -> Unit, vm: ExamViewModel = viewModel()) {
    val s by vm.state.collectAsState()
    val inSchedule by ServiceLocator.settings.examsInScheduleFlow.collectAsState()
    ExamContent(
        s = s,
        inSchedule = inSchedule,
        onInSchedule = { ServiceLocator.setExamsInSchedule(it) },
        onBack = onBack,
        onRefresh = { vm.load(forceRefresh = true) },
        onRound = vm::selectRound,
        onCalendar = vm::gatherAll,
    )
}

/** 考试页的纯展示部分，debug 包可以不登录直接预览。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExamContent(
    s: ExamUiState,
    inSchedule: Boolean,
    onInSchedule: (Boolean) -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRound: (Option) -> Unit,
    onCalendar: () -> Unit,
    startInCalendar: Boolean = true,
    today: LocalDate = LocalDate.now(),
) {
    var calendar by rememberSaveable { mutableStateOf(startInCalendar) }
    // 用户还没点过日期时为 null：先停在最近一场考试那天，数据晚到也能跟过去
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var browsing by rememberSaveable { mutableStateOf<String?>(null) }
    val screen = LocalScreenInfo.current
    val twoPane = screen.twoPane
    LaunchedEffect(calendar, s.rounds) { if (calendar) onCalendar() }

    BnuScaffold(
        title = { Text("考试安排") },
        onBack = onBack,
        actions = {
            BnuRefreshAction("刷新", onClick = onRefresh)
        },
        underTop = true,
    ) { padding ->
        val side = if (twoPane) {
            screen.listPadding(maxWidth = PANES_MAX_WIDTH).calculateLeftPadding(LayoutDirection.Ltr)
        } else {
            16.dp
        }
        Box(Modifier.fillMaxSize().padding(padding)) {
            PinnedHeader(
                visible = true,
                header = {
                    if (twoPane) {
                        // 横屏高度金贵，切换条和轮次并成一行，两端与下面的内容对齐
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = side, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SegmentedSwitch(
                                options = VIEWS,
                                selectedIndex = if (calendar) 0 else 1,
                                onSelect = { calendar = it == 0 },
                                modifier = Modifier.width(320.dp),
                            )
                            Spacer(Modifier.width(16.dp))
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                                if (!calendar && s.rounds.isNotEmpty()) RoundPicker(s, onRound)
                            }
                        }
                    } else {
                        SegmentedSwitch(
                            options = VIEWS,
                            selectedIndex = if (calendar) 0 else 1,
                            onSelect = { calendar = it == 0 },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                        // 轮次名称很长（「2025-2026学年春季学期随堂考试」），放在标题栏里会把「考试安排」挤成竖排，单独占一行
                        if (!calendar && s.rounds.isNotEmpty()) {
                            Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { RoundPicker(s, onRound) }
                        }
                    }
                    // 缓存优先渲染时给一行说明；后台取到新数据这行自己消失
                    // 日历合着看各轮：当前这轮没查到、只剩别的轮次的快照时，同样要说明
                    if (s.fromCache || (calendar && s.error != null && s.byDate.isNotEmpty())) {
                        CacheBanner(
                            Modifier.fillMaxWidth().padding(horizontal = side, vertical = 6.dp),
                            refreshing = s.refreshing,
                        )
                    }
                },
            ) {
                val list = if (twoPane) screen.listPadding(maxWidth = PANES_MAX_WIDTH) else screen.listPadding()
                // 日历是默认视图：还什么都没有时，该转圈转圈、该报错报错，不能拿一张空月历充数
                if (calendar && (s.byDate.isNotEmpty() || (!s.loading && s.error == null))) {
                    val exams = s.byDate
                    val selected = picked?.let(LocalDate::parse)
                        ?: exams.keys.firstOrNull { !it.isBefore(today) } ?: today
                    val month = browsing?.let(YearMonth::parse) ?: YearMonth.from(selected)
                    fun pick(date: LocalDate) {
                        picked = date.toString()
                        browsing = YearMonth.from(date).toString()
                    }
                    val monthly = exams.filterKeys { YearMonth.from(it) == month }
                        .flatMap { (d, es) -> es.map { d to it } }
                    val monthView: @Composable () -> Unit = {
                        ExamMonth(
                            month, selected, today, exams,
                            onMonth = { browsing = it.toString() },
                            onSelect = ::pick,
                        )
                    }
                    val details: LazyListScope.() -> Unit = {
                        item("day") { DayHeading(selected, today) }
                        val todays = exams[selected].orEmpty()
                        if (todays.isEmpty()) {
                            item("none") { NoExamCard("这天没有考试") }
                        } else {
                            itemsIndexed(todays, key = { i, _ -> "d$selected#$i" }) { _, e -> ExamCard(e) }
                        }
                        item("monthly") {
                            Row(Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${month.monthValue}月考试", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (s.gathering) "正在读取其他轮次…" else "${monthly.size} 场",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                        item("list") {
                            if (monthly.isEmpty()) {
                                NoExamCard("${month.monthValue}月没有考试")
                            } else {
                                BnuCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(vertical = 4.dp)) {
                                        monthly.forEach { (d, e) -> MonthExamRow(e, d, d.isBefore(today)) { pick(d) } }
                                    }
                                }
                            }
                        }
                        item("option") { InScheduleCard(inSchedule, onInSchedule) }
                    }
                    if (twoPane) {
                        CalendarPanes(list, monthView, details)
                    } else {
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            contentPadding = list,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            item("month") { monthView() }
                            details()
                        }
                    }
                    return@PinnedHeader
                }
                when {
                    s.loading -> LoadingBox("正在查询考试安排…")
                    s.error != null -> ErrorBox(s.error) { onRefresh() }
                    s.emptyReason != null -> EmptyBox(
                        s.emptyReason,
                        hint = "考试安排由教务在考试周前统一发布",
                        onRetry = onRefresh,
                    )
                    else -> LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = list,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item("option") { InScheduleCard(inSchedule, onInSchedule) }
                        // 同一门课同一时段可能有两条（分教室 / 分座位），键带下标避免重复键崩溃
                        if (twoPane) {
                            // 一行两张、同行等高；最后落单的一张只占左半边
                            itemsIndexed(s.exams.chunked(2), key = { row, _ -> "row$row" }) { _, pair ->
                                Row(
                                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    pair.forEach { ExamCard(it, Modifier.weight(1f).fillMaxHeight()) }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            itemsIndexed(s.exams, key = { index, e -> "${e.courseName}|${e.time}#$index" }) { _, e -> ExamCard(e) }
                        }
                    }
                }
            }
        }
    }
}

private val VIEWS = listOf(
    SegmentOption("日历", Icons.Outlined.CalendarMonth),
    SegmentOption("列表", Icons.AutoMirrored.Outlined.ViewList),
)

/** 选考试轮次的小胶囊，点开是下拉菜单。 */
@Composable
private fun RoundPicker(s: ExamUiState, onRound: (Option) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { menu = true },
            modifier = Modifier.glassTouch(1.05f),
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Row(
                Modifier.padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    s.round?.name ?: "选择轮次",
                    Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    Icons.Filled.ExpandMore,
                    null,
                    Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        BnuDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            s.rounds.forEach { r ->
                DropdownMenuItem(
                    text = { Text(r.name) },
                    onClick = { menu = false; onRound(r) },
                )
            }
        }
    }
}

/**
 * 平板横屏的日历：左栏月历，右栏当天与本月的考试，各滚各的。
 * 月历的格子是方的，宽度按可用高度收着，六行的月份也尽量整张露出来；实在放不下时左栏自己能滚。
 */
@Composable
private fun CalendarPanes(padding: PaddingValues, month: @Composable () -> Unit, details: LazyListScope.() -> Unit) {
    val start = padding.calculateLeftPadding(LayoutDirection.Ltr)
    val top = padding.calculateTopPadding()
    val bottom = padding.calculateBottomPadding()
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = start)) {
        val half = (maxWidth - PANE_GAP) / 2
        val fit = (maxHeight - top - bottom - MONTH_CHROME) / 6 * 7 + MONTH_SIDES
        val left = fit.coerceIn(minOf(PANE_MIN, half), half)
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.width(left).fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = top, bottom = bottom),
            ) { month() }
            Spacer(Modifier.width(PANE_GAP))
            LazyColumn(
                Modifier.weight(1f).fillMaxHeight(),
                contentPadding = PaddingValues(top = top, bottom = bottom),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = details,
            )
        }
    }
}

private val PANE_GAP = 24.dp

/** 左栏再矮也不窄于它，否则日期点不准。 */
private val PANE_MIN = 380.dp

/** 月历里日期格以外的高度（年月一行、星期一行、面板上下留白）与左右留白。 */
private val MONTH_CHROME = 108.dp
private val MONTH_SIDES = 24.dp

/** 考试页上的「自动加入课程表」，与设置里的是同一个开关。 */
@Composable
private fun InScheduleCard(checked: Boolean, onChange: (Boolean) -> Unit) {
    BnuCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onChange(!checked) }
                .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("自动加入课程表", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            BnuSwitch(checked = checked, onCheckedChange = onChange)
        }
    }
}

@Composable
private fun ExamCard(e: Exam, modifier: Modifier = Modifier) {
    val days = e.date?.let {
        runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(it)) }.getOrNull()
    }

    Card(
        modifier.fillMaxWidth().glassRim(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Text(
                    e.courseName,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                if (days != null) {
                    Spacer(Modifier.width(12.dp))
                    CountdownChip(days)
                }
            }
            Spacer(Modifier.height(10.dp))
            ExamLine("时间", e.time.ifBlank { "待定" })
            ExamLine("地点", e.location.ifBlank { "待定" })
            if (e.seat.isNotBlank()) ExamLine("座位号", e.seat)
            if (e.examType.isNotBlank() || e.category.isNotBlank()) {
                ExamLine(
                    "类别",
                    listOf(e.category, e.examType).filter { it.isNotBlank() }.joinToString(" · "),
                )
            }
        }
    }
}

@Composable
private fun CountdownChip(days: Long) {
    val (text, color) = when {
        days < 0 -> "已结束" to MaterialTheme.colorScheme.outline
        days == 0L -> "今天" to MaterialTheme.colorScheme.error
        days <= 3 -> "$days 天后" to MaterialTheme.colorScheme.error
        days <= 7 -> "$days 天后" to MaterialTheme.colorScheme.tertiary
        else -> "$days 天后" to MaterialTheme.colorScheme.primary
    }
    Surface(color = color.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
        Text(
            text,
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

@Composable
private fun ExamLine(label: String, value: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text(
            label,
            Modifier.width(56.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
