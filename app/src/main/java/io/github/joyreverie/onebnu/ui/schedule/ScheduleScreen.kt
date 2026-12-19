package io.github.joyreverie.onebnu.ui.schedule

import io.github.joyreverie.onebnu.ui.components.BnuBottomSheet
import io.github.joyreverie.onebnu.ui.components.BnuDropdownMenu
import io.github.joyreverie.onebnu.ui.components.RollingNumber
import androidx.compose.material3.LocalTextStyle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import io.github.joyreverie.onebnu.data.repo.ExamSyncState
import io.github.joyreverie.onebnu.ui.components.CacheBanner
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.joyreverie.onebnu.core.di.ServiceLocator
import io.github.joyreverie.onebnu.ui.components.OnResumed
import io.github.joyreverie.onebnu.ui.components.SemesterPicker
import io.github.joyreverie.onebnu.ui.components.SemesterPickerOption
import io.github.joyreverie.onebnu.data.model.ClassSession
import io.github.joyreverie.onebnu.data.model.Course
import io.github.joyreverie.onebnu.data.model.PeriodMapper
import io.github.joyreverie.onebnu.data.model.PersonalEvent
import io.github.joyreverie.onebnu.data.model.Schedule
import io.github.joyreverie.onebnu.data.model.TeacherWeeks
import io.github.joyreverie.onebnu.ui.components.EmptyBox
import io.github.joyreverie.onebnu.ui.components.ErrorBox
import io.github.joyreverie.onebnu.ui.components.InfoRow
import io.github.joyreverie.onebnu.ui.components.LoadingBox
import io.github.joyreverie.onebnu.ui.components.dashedOutline
import io.github.joyreverie.onebnu.ui.event.EventEditorSheet
import io.github.joyreverie.onebnu.ui.theme.LocalDarkTheme
import io.github.joyreverie.onebnu.ui.theme.LocalScreenInfo
import io.github.joyreverie.onebnu.ui.theme.courseAccent
import io.github.joyreverie.onebnu.ui.theme.courseColor
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import io.github.joyreverie.onebnu.ui.glass.BnuScaffold
import io.github.joyreverie.onebnu.ui.glass.LocalChrome
import io.github.joyreverie.onebnu.ui.glass.LocalGlass
import io.github.joyreverie.onebnu.ui.glass.glassRim
import io.github.joyreverie.onebnu.ui.theme.faintSurface
import io.github.joyreverie.onebnu.ui.glass.glassTouch
import io.github.joyreverie.onebnu.ui.glass.rememberWater
import io.github.joyreverie.onebnu.ui.glass.water
import io.github.joyreverie.onebnu.ui.glass.waterTouch
import io.github.joyreverie.onebnu.ui.theme.faintLine

private const val PERIODS = ScheduleLayout.PERIODS
private val DAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(vm: ScheduleViewModel = viewModel()) {
    val s by vm.state.collectAsState()
    OnResumed {
        vm.onResumed()
        vm.syncExams()
    }
    var selected by remember { mutableStateOf<SelectedSlot?>(null) }
    var weekMenu by remember { mutableStateOf(false) }
    // 双指缩放：改的是行高（字号跟一半），松手时记住
    val settings = ServiceLocator.settings
    var zoom by remember { mutableFloatStateOf(ScheduleLayout.clampZoom(settings.scheduleZoom)) }
    // 右上角灰色的「120%」：只在捏合时出现，松手一秒半后淡出，平时不占地方
    var zoomHint by remember { mutableStateOf(false) }
    var zoomTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(zoomTick) {
        if (zoomHint) {
            delay(1500)
            zoomHint = false
        }
    }
    // 日程编辑：adding 为新建，editing 为改已有的
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PersonalEvent?>(null) }

    // 分页状态就是「现在看第几周」：箭头、周次菜单直接驱动它，ViewModel 只跟着它走。
    val pager = rememberPagerState(initialPage = 0) { s.maxWeek.coerceAtLeast(1) }
    val scope = rememberCoroutineScope()
    val setWeek = rememberUpdatedState(vm::setWeek)
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.distinctUntilChanged().collect { setWeek.value(it + 1) }
    }
    // 课表载入或切学期后落到该学期的本周。键里没有 week，翻页不会把自己弹回去。
    LaunchedEffect(s.term?.code, s.currentWeek, s.maxWeek) {
        val target = ((s.currentWeek ?: 1) - 1).coerceIn(0, (s.maxWeek - 1).coerceAtLeast(0))
        if (pager.currentPage != target) pager.scrollToPage(target)
    }
    fun goToWeek(week: Int) {
        val page = (week - 1).coerceIn(0, (s.maxWeek - 1).coerceAtLeast(0))
        scope.launch { pager.animateScrollToPage(page, animationSpec = tween(280)) }
    }
    // 「现在」指针的时钟，每分钟走一格；页面开着跨过零点时顺带让「今天」和「本周」重算
    val clock = rememberMinuteClock()
    LaunchedEffect(clock) {
        snapshotFlow { clock.value }.collect { if (LocalDate.now() != vm.state.value.today) vm.onResumed() }
    }
    val termOptions = remember(s.terms, s.term?.code) {
        s.terms.map { term ->
            SemesterPickerOption(
                key = term.code,
                title = term.name,
                subtitle = if (term.code == s.term?.code) "当前课表" else null,
            )
        }
    }

    BnuScaffold(
        title = {
            SemesterPicker(
                title = "当前学期",
                value = s.term?.name ?: "课表",
                options = termOptions,
                selectedKey = s.term?.code,
                modifier = Modifier.widthIn(max = 260.dp),
                compact = true,
                onSelect = { option ->
                    s.terms.firstOrNull { it.code == option.key }?.let(vm::selectTerm)
                },
            )
        },
        actions = {
            AnimatedVisibility(visible = zoomHint, enter = fadeIn(), exit = fadeOut()) {
                ZoomBadge(zoom)
            }
            IconButton(onClick = { adding = true }) {
                Icon(Icons.Filled.Add, "添加日程")
            }
            // 离开本周时给一个看得见的回程入口，不必再去翻菜单
            AnimatedVisibility(
                visible = s.currentWeek != null && !s.isCurrentWeek,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                TodayWeekButton { s.currentWeek?.let(::goToWeek) }
            }
            IconButton(onClick = { goToWeek(s.week - 1) }, enabled = s.week > 1) {
                Icon(Icons.Filled.ChevronLeft, "上一周")
            }
            Box {
                // 点周次即可挑周；本周单列一项，一步回到当前
                TextButton(
                    onClick = { weekMenu = true },
                    modifier = Modifier.widthIn(min = 72.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) {
                    // 切周时周次数字上下滚动，方向与翻页一致
                    val weight = if (s.isCurrentWeek) FontWeight.Bold else FontWeight.Normal
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("第 ", maxLines = 1, softWrap = false, fontWeight = weight)
                        RollingNumber(s.week, style = LocalTextStyle.current.copy(fontWeight = weight))
                        Text(" 周", maxLines = 1, softWrap = false, fontWeight = weight)
                    }
                }
                WeekMenu(
                    expanded = weekMenu,
                    state = s,
                    onDismiss = { weekMenu = false },
                    onPick = { weekMenu = false; goToWeek(it) },
                )
            }
            IconButton(onClick = { goToWeek(s.week + 1) }, enabled = s.week < s.maxWeek) {
                Icon(Icons.Filled.ChevronRight, "下一周")
            }
        },
        underBottom = true,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.fillMaxSize()) {
                // 课表不显示「为本地缓存」：一个学期里课表基本不变，这行提示天天挂着只是噪音。
                // 成绩和考试安排会随时出新的，那两页才需要。后台刷新照常在跑。
                // 例外是考试加进了课表、却没能从教务查到最新的：不说明的话会让人以为没有考试。
                ExamSyncBanner(s.examSync, vm::syncExams)
                Box(Modifier.weight(1f)) {
                    when {
                        s.loading -> LoadingBox("正在加载课表…")
                        s.error != null -> ErrorBox(s.error!!) { vm.load(forceRefresh = true) }
                        s.emptyReason != null -> EmptyBox(s.emptyReason!!, onRetry = { vm.load(forceRefresh = true) })
                        else -> {
                            val schedule = s.schedule
                            if (schedule == null) {
                                EmptyBox("暂无课表数据", onRetry = { vm.load(forceRefresh = true) })
                            } else {
                                SchedulePager(
                                    schedule = schedule,
                                    state = s,
                                    pager = pager,
                                    zoom = zoom,
                                    onZoom = {
                                        zoom = ScheduleLayout.clampZoom(zoom * it)
                                        zoomHint = true
                                        zoomTick++
                                    },
                                    onZoomEnd = {
                                        settings.scheduleZoom = zoom
                                        zoomTick++
                                    },
                                    onClick = { c, sess -> selected = SelectedSlot(c, sess, s.week) },
                                    onEventClick = { editing = it },
                                    clock = clock,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selected?.let { slot ->
        val sheet = rememberModalBottomSheetState()
        BnuBottomSheet(onDismissRequest = { selected = null }, sheetState = sheet) {
            CourseDetail(slot.course, slot.session, slot.week, s.currentWeek, s.periodTimes)
        }
    }

    if (adding || editing != null) {
        val store = ServiceLocator.events
        val today = LocalDate.now()
        // 新建默认落在所看这一周：本周就是今天，别的周取那周的周一
        val defaultDate = s.weekDates.let { d -> if (d.contains(today) || d.isEmpty()) today else d.first() }
        EventEditorSheet(
            initial = editing,
            defaultDate = defaultDate,
            onDismiss = { adding = false; editing = null },
            onSave = { store.upsert(it); adding = false; editing = null },
            onDelete = { store.delete(it.id); adding = false; editing = null },
        )
    }
}

/** 课表里的考试没能更新时的一行说明，点一下重试；查到了就自己消失。 */
@Composable
internal fun ExamSyncBanner(sync: ExamSyncState?, onRetry: () -> Unit) {
    if (sync?.failed != true) return
    CacheBanner(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = !sync.running, onClickLabel = "重试", onClick = onRetry),
        refreshing = sync.running,
        text = when {
            sync.running -> "正在更新考试信息…"
            sync.hasLocal -> "考试信息为本地缓存，需连接校园网更新"
            else -> "未能获取考试信息，需连接校园网更新"
        },
    )
}

/** 点开的课：连同点它时看的是第几周，详情里据此标出那一周的老师。 */
private data class SelectedSlot(val course: Course, val session: ClassSession, val week: Int)

/** 顶栏的「今」小钮：只在离开本周时出现，点一下回到当前周。 */
@Composable
private fun TodayWeekButton(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.padding(horizontal = 2.dp),
    ) {
        Text(
            "今",
            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun WeekMenu(
    expanded: Boolean,
    state: ScheduleUiState,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    BnuDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        state.currentWeek?.let { cur ->
            DropdownMenuItem(
                text = { Text("回到本周（第 $cur 周）", fontWeight = FontWeight.SemiBold) },
                onClick = { onPick(cur) },
            )
            Divider()
        }
        for (w in 1..state.maxWeek) {
            val range = state.termStart?.plusWeeks((w - 1).toLong())?.let { mon ->
                "${mon.monthValue}/${mon.dayOfMonth} - " +
                    mon.plusDays(6).let { "${it.monthValue}/${it.dayOfMonth}" }
            }
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "第 $w 周",
                            fontWeight = if (w == state.week) FontWeight.Bold else FontWeight.Normal,
                        )
                        if (range != null) {
                            Spacer(Modifier.width(10.dp))
                            Text(
                                range,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                        if (w == state.currentWeek) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "本周",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
                onClick = { onPick(w) },
            )
        }
    }
}

/**
 * 双指缩放手势：只在两根手指同时按下时接管事件并回调缩放比例，单指滑动照常交给分页与纵向滚动。
 * 不用 detectTransformGestures —— 它会把单指拖动也当作平移吃掉，列表就滚不动了。
 *
 * 事件走 [PointerEventPass.Initial]：这个修饰符挂在分页与滚动的外层，只有抢在它们之前
 * 才能在双指时把事件收走，否则捏合会同时被认成翻页。
 */
private fun Modifier.pinchToZoom(onZoom: (Float) -> Unit, onEnd: () -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var zooming = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) {
                    val zoom = event.calculateZoom()
                    if (zoom != 1f) {
                        onZoom(zoom)
                        zooming = true
                    }
                    event.changes.forEach { if (it.pressed) it.consume() }
                }
            } while (event.changes.any { it.pressed })
            if (zooming) onEnd()
        }
    }

/** 网格里的一个格子是课还是日程。 */
private sealed interface GridPayload {
    /** [otherWeek] 为真：这门课这一周不上，只是按「显示非本周课程」洗淡画出来的。 */
    data class CourseSlot(val course: Course, val session: ClassSession, val otherWeek: Boolean = false) : GridPayload
    data class Event(val event: PersonalEvent) : GridPayload
}

/**
 * 课表网格的外框：星期表头 + 左侧刻度 + 纵向滚动，中间的七列由 [days] 提供。
 *
 * 表头、刻度和滚动位置都在分页之外，所以切周时刻度不跟着横移、纵向位置也保持不变。
 */
@Composable
private fun GridFrame(
    state: ScheduleUiState,
    zoom: Float,
    onZoom: (Float) -> Unit,
    onZoomEnd: () -> Unit,
    days: @Composable RowScope.(rowHeight: Dp, titleSize: TextUnit, subSize: TextUnit) -> Unit,
) {
    val screen = LocalScreenInfo.current
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    // 玻璃风格：格子像沉在水里，轻点一下荡开一圈；滚动、翻页和静置时水面是平的，不影响看课
    val water = rememberWater()

    // 随屏幕尺寸调整：大屏放大；横屏宽度富余、高度紧张，行高按一天 12 节尽量落进一屏来算；
    // 再乘上用户双指缩放的倍数
    val baseRowDp = ScheduleLayout.baseRowDp(screen.isShort, screen.isExpanded, screen.isMedium)
    val fontScale = ScheduleLayout.fontScale(zoom)
    // 刻度里的字是 sp，系统字体大小也会放大它：宽度与「显示几行」都得按实际倍数算
    val textScale = fontScale * density.fontScale
    val gutter = ScheduleLayout.gutterDp(screen.isExpanded, screen.isMedium, textScale).dp
    val titleSize = (if (screen.isCompact) 10.sp else 12.sp) * fontScale
    val subSize = (if (screen.isCompact) 9.sp else 11.sp) * fontScale

    BoxWithConstraints(Modifier.fillMaxSize()) {
        var headerPx by remember { mutableIntStateOf(0) }
        val availableDp = with(density) { (constraints.maxHeight - headerPx).toDp().value }
        val rowHeight = ScheduleLayout.rowDp(screen.isLandscape, availableDp, baseRowDp, zoom).dp

        Column(Modifier.fillMaxSize()) {
            // ---- 星期表头：固定不滚动，否则往下翻就不知道是星期几了 ----
            WeekHeader(
                state = state,
                gutter = gutter,
                modifier = Modifier.onSizeChanged { headerPx = it.height },
            )
            Divider(color = MaterialTheme.colorScheme.faintLine(0.4f))

            // ---- 课程网格（仅这部分滚动，表头保持可见）----
            Row(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .then(if (LocalGlass.current != null) Modifier.waterTouch(water, trail = false) else Modifier)
                    .water(water, always = false)
                    .verticalScroll(scroll)
                    .pinchToZoom(onZoom, onZoomEnd)
                    .padding(start = 2.dp, end = 2.dp, bottom = LocalChrome.current.bottom),
            ) {
                PeriodGutter(
                    periodTimes = state.periodTimes,
                    gutter = gutter,
                    rowHeight = rowHeight,
                    fontScale = fontScale,
                    textScale = textScale,
                )
                days(rowHeight, titleSize, subSize)
            }
        }
    }
}

@Composable
private fun WeekHeader(state: ScheduleUiState, gutter: Dp, modifier: Modifier = Modifier) {
    val today = state.today.dayOfWeek.value
    val isCurrentWeek = state.isCurrentWeek
    val dates = state.weekDates
    Row(modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
        Spacer(Modifier.width(gutter))
        DAY_LABELS.forEachIndexed { i, label ->
            val day = i + 1
            val highlight = isCurrentWeek && day == today
            val date = dates.getOrNull(i)
            Column(
                Modifier
                    .weight(1f)
                    .padding(1.5.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (highlight) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface,
                    )
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
                    color = if (highlight) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface,
                )
                if (date != null) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        "${date.monthValue}/${date.dayOfMonth}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (highlight) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * 左侧的节次与上下课时刻。节次号比时刻**小一号**（它只是编号，真正要读的是时间）；
 * 行高不够（横屏压缩、缩到最小、系统字体调大）时按 `gutterDetail` 逐级少显示一行。
 */
@Composable
private fun PeriodGutter(
    periodTimes: List<String>,
    gutter: Dp,
    rowHeight: Dp,
    fontScale: Float,
    textScale: Float,
) {
    val detail = ScheduleLayout.gutterDetail(rowHeight.value, textScale)
    Column(Modifier.width(gutter)) {
        for (period in 1..PERIODS) {
            val spec = periodTimes.getOrNull(period - 1)
            Column(
                Modifier.height(rowHeight).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    "$period",
                    fontSize = 9.sp * fontScale,
                    lineHeight = 11.sp * fontScale,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                )
                if (spec != null && detail != ScheduleLayout.GutterDetail.NUMBER_ONLY) {
                    Text(
                        spec.substringBefore('-'),
                        fontSize = 10.5.sp * fontScale,
                        lineHeight = 12.sp * fontScale,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    if (detail == ScheduleLayout.GutterDetail.START_AND_END) {
                        Text(
                            spec.substringAfter('-'),
                            fontSize = 9.5.sp * fontScale,
                            lineHeight = 11.sp * fontScale,
                            // 下课时刻弱一档，一眼能看出哪个是上课时间；仍保持 5:1 以上对比度
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 某一周的七列。课与日程放进同一列：课程占整节，日程按起止时刻在行内定位；
 * 时间上真正重叠的才归为一簇（再分成互不重叠的几层，一次显示一层），首尾相接的各自显示。
 * 本周的「今天」一列上叠着「现在」指针（[NowIndicator]），[clock] 为 null 时不画。
 */
@Composable
internal fun DayColumns(
    schedule: Schedule,
    state: ScheduleUiState,
    rowHeight: Dp,
    titleSize: TextUnit,
    subSize: TextUnit,
    modifier: Modifier = Modifier,
    onClick: (Course, ClassSession) -> Unit,
    onEventClick: (PersonalEvent) -> Unit = {},
    clock: State<LocalTime>? = null,
) {
    // 重叠格子当前显示第几层，键为「周:星期:起始节:簇」
    val shown = remember { mutableStateMapOf<String, Int>() }
    val s = state
    val today = s.today.dayOfWeek.value
    val isCurrentWeek = s.isCurrentWeek
    val dates = s.weekDates
    // 4% 的今日底色在深色主题下基本看不见，深色下加重一档
    val todayTint = MaterialTheme.colorScheme.primary
        .copy(alpha = if (LocalDarkTheme.current) 0.12f else 0.05f)

    Row(modifier) {
        for (day in 1..7) {
            val date = dates.getOrNull(day - 1)
            val current = schedule.slotsOn(s.week, day).map { (course, sess) ->
                ScheduleLayout.GridItem.periods(
                    sess.startPeriod,
                    sess.endPeriod,
                    GridPayload.CourseSlot(course, sess) as GridPayload,
                )
            } + (if (date != null) s.events.filter { it.occursOn(date) } else emptyList()).map { e ->
                val (top, bottom) = PeriodMapper.span(e.start, e.end, s.periodTimes, ScheduleLayout.MIN_SPAN)
                ScheduleLayout.GridItem(
                    top,
                    bottom,
                    GridPayload.Event(e) as GridPayload,
                    // 午休、晚上开课前这类长空档在网格里没有自己的高度，落在里面的日程
                    // 只是「贴」在下一节上沿，不能因此判成与那节课重叠
                    pinned = PeriodMapper.insideLongBreak(e.start, e.end, s.periodTimes),
                )
            }
            // 「显示非本周课程」：别的周的课只填本周空着的位置，洗淡画出来，从不和本周的格子抢位置
            val others = if (s.showOtherWeeks) {
                ScheduleLayout.unoccupied(
                    schedule.otherWeekSlotsOn(s.week, day).map { (course, sess) ->
                        ScheduleLayout.GridItem.periods(
                            sess.startPeriod,
                            sess.endPeriod,
                            GridPayload.CourseSlot(course, sess, otherWeek = true) as GridPayload,
                        )
                    },
                    current,
                )
            } else {
                emptyList()
            }
            val groups = ScheduleLayout.groupColumn(current + others)
            val isToday = isCurrentWeek && day == today

            Box(Modifier.weight(1f)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .then(if (isToday) Modifier.background(todayTint) else Modifier),
                ) {
                    var period = 1
                    groups.forEach { group ->
                        while (period < group.start) {
                            EmptyCell(rowHeight)
                            period++
                        }
                        val blockHeight = rowHeight * group.span
                        // 贴在行沿上的日程各自占一条细带，正课让出这段高度，两者都看得见
                        val reserved = group.clusters
                            .filter { c -> c.any { it.pinned } }
                            .associate { c -> c.minOf { it.top } to MIN_CELL_HEIGHT }
                        Box(Modifier.height(blockHeight).fillMaxWidth()) {
                            Column { repeat(group.span) { EmptyCell(rowHeight) } }
                            group.clusters.forEachIndexed { clusterIndex, items ->
                                // 时间上重叠的一簇不并排挤成细条：分成互不重叠的几层，一次显示一层，底部的切换条点一下换下一层。
                                // 一条长日程盖住几节互不重叠的课时只有两层：日程一层、那几节课一层。
                                // 有考试的层排最前、默认显示，其次是有本周课的层
                                // 不能 remember：groupColumn 每次重组都造新的格子对象，缓存住的旧层和这一轮的 items
                                // 内容相等却不是同一个对象，下面按对象判「另一节课」时会把自己当成冲突对象。分层本身很便宜
                                val layers = ScheduleLayout.layers(items).sortedByDescending { layer -> layer.maxOf { it.priority() } }
                                val key = "${s.week}:$day:${group.start}:$clusterIndex"
                                val shownIndex = (shown[key] ?: 0).mod(layers.size)
                                val inset = if (layers.size > 1) OVERLAP_STRIP else 0.dp
                                layers[shownIndex].forEach { item ->
                                    // 只有本周真上的课彼此撞在一起才算冲突：和日程重叠不算，非本周的课挤在一格也不算
                                    val conflicting = item.isThisWeekCourse() &&
                                        items.any { it !== item && it.isThisWeekCourse() && it.overlaps(item) }
                                    val shift = if (item.pinned) 0.dp else reserved[item.top] ?: 0.dp
                                    // 按时刻定位、按时长取高；太短的日程保证一个最小高度，能读出标题
                                    val rawHeight = if (item.pinned) {
                                        MIN_CELL_HEIGHT
                                    } else {
                                        maxOf(rowHeight * (item.bottom - item.top) - shift, MIN_CELL_HEIGHT)
                                    }
                                    val cellHeight = minOf(rawHeight, blockHeight)
                                    val cellTop = (rowHeight * (item.top - (group.start - 1)) + shift)
                                        .coerceIn(0.dp, (blockHeight - cellHeight).coerceAtLeast(0.dp))
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(top = cellTop)
                                            .height(cellHeight)
                                            .padding(1.5.dp),
                                    ) {
                                        when (val p = item.payload) {
                                            is GridPayload.CourseSlot -> CourseCell(
                                                course = p.course,
                                                session = p.session,
                                                conflicting = conflicting,
                                                otherWeek = p.otherWeek,
                                                // 多位老师分周上课时只写这一周的那位；非本周的格子不写
                                                teacher = if (p.otherWeek) "" else p.course.teacherLabelOn(p.session, s.week),
                                                titleSize = titleSize,
                                                subSize = subSize,
                                                bottomInset = inset,
                                                modifier = Modifier
                                                    .glassTouch(1.05f, CELL_RADIUS)
                                                    .fillMaxSize()
                                                    .clickable { onClick(p.course, p.session) },
                                            )
                                            is GridPayload.Event -> EventCell(
                                                event = p.event,
                                                titleSize = titleSize,
                                                subSize = subSize,
                                                bottomInset = inset,
                                                modifier = Modifier
                                                    .glassTouch(1.05f, CELL_RADIUS)
                                                    .fillMaxSize()
                                                    .clickable { onEventClick(p.event) },
                                            )
                                        }
                                        if (layers.size > 1) {
                                            // 同一层的每一格都带切换条，点哪一格都是整层一起换
                                            // 非本周的课从不与本周的格子同簇，看当前显示的这个就知道整簇是不是洗淡的
                                            val muted = (item.payload as? GridPayload.CourseSlot)?.otherWeek == true
                                            OverlapSwitch(
                                                index = shownIndex + 1,
                                                total = layers.size,
                                                subSize = subSize,
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .alpha(if (muted) OTHER_WEEK_SWITCH_ALPHA else 1f),
                                            ) { shown[key] = shownIndex + 1 }
                                        }
                                    }
                                }
                            }
                        }
                        period = group.end + 1
                    }
                    while (period <= PERIODS) {
                        EmptyCell(rowHeight)
                        period++
                    }
                }
                // 指针盖在整列之上：先画格子再画它，蒙版才压得住已经上过的课；它不接管触摸，格子照常可点
                if (isToday && clock != null) {
                    NowIndicator(clock, s.periodTimes, rowHeight, Modifier.matchParentSize())
                }
            }
        }
    }
}

/**
 * 带左右翻周的整块网格。周次的唯一真源是 [pager]，界面从 `currentPage` 读回来。
 * [clock] 是「现在」指针的时钟（见 [rememberMinuteClock]），null 时不画指针。
 */
@Composable
internal fun SchedulePager(
    schedule: Schedule,
    state: ScheduleUiState,
    pager: PagerState,
    zoom: Float,
    onZoom: (Float) -> Unit,
    onZoomEnd: () -> Unit,
    onClick: (Course, ClassSession) -> Unit,
    onEventClick: (PersonalEvent) -> Unit = {},
    clock: State<LocalTime>? = null,
) {
    GridFrame(state, zoom, onZoom, onZoomEnd) { rowHeight, titleSize, subSize ->
        ScheduleWeekPager(
            schedule = schedule,
            state = state,
            pager = pager,
            rowHeight = rowHeight,
            titleSize = titleSize,
            subSize = subSize,
            onClick = onClick,
            onEventClick = onEventClick,
            clock = clock,
        )
    }
}

/** 不分页的整块网格；debug 预览用它直接渲染某一周。 */
@Composable
internal fun ScheduleGrid(
    schedule: Schedule,
    state: ScheduleUiState,
    zoom: Float,
    onZoom: (Float) -> Unit,
    onZoomEnd: () -> Unit,
    onClick: (Course, ClassSession) -> Unit,
    onEventClick: (PersonalEvent) -> Unit = {},
    clock: State<LocalTime>? = null,
) {
    GridFrame(state, zoom, onZoom, onZoomEnd) { rowHeight, titleSize, subSize ->
        DayColumns(
            schedule = schedule,
            state = state,
            rowHeight = rowHeight,
            titleSize = titleSize,
            subSize = subSize,
            modifier = Modifier.weight(1f).height(rowHeight * PERIODS),
            onClick = onClick,
            onEventClick = onEventClick,
            clock = clock,
        )
    }
}

/** 顶栏右侧的小灰字缩放比例，如「120%」。 */
@Composable
internal fun ZoomBadge(zoom: Float) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(50),
        modifier = Modifier.padding(end = 4.dp),
    ) {
        Text(
            "${(zoom * 100).roundToInt()}%",
            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmptyCell(rowHeight: Dp) {
    Box(Modifier.height(rowHeight).fillMaxWidth().padding(1.5.dp)) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.faintSurface(0.35f)),
        )
    }
}

/** 本周真上的一节课（不是日程，也不是洗淡显示的非本周课）。 */
private fun ScheduleLayout.GridItem<GridPayload>.isThisWeekCourse(): Boolean =
    (payload as? GridPayload.CourseSlot)?.otherWeek == false

/** 几样东西撞在同一时段时谁先露面：考试 > 本周的课 > 日程与非本周的课。 */
private fun ScheduleLayout.GridItem<GridPayload>.priority(): Int = when {
    (payload as? GridPayload.Event)?.event?.isExam == true -> 2
    isThisWeekCourse() -> 1
    else -> 0
}

/** 重叠格子底部的切换条：写着「第几层 / 共几层」，点它换下一层显示。 */
@Composable
private fun OverlapSwitch(
    index: Int,
    total: Int,
    subSize: TextUnit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(OVERLAP_STRIP)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.88f), shape = RoundedCornerShape(50)) {
            Row(
                Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.SwapVert,
                    "切换重叠的课程或日程",
                    Modifier.size(10.dp),
                    tint = MaterialTheme.colorScheme.inverseOnSurface,
                )
                Spacer(Modifier.width(1.dp))
                Text(
                    "$index/$total",
                    fontSize = subSize,
                    lineHeight = subSize * LINE_SPACING,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

private val OVERLAP_STRIP = 20.dp

/** 日程格子的最小高度：一行标题加内边距。 */
private val MIN_CELL_HEIGHT = 26.dp

/** 个人日程的格子：木铎金底 + 细描边，与课程块一眼区分；显示标题、时间、地点。 */
@Composable
private fun EventCell(
    event: PersonalEvent,
    modifier: Modifier = Modifier,
    titleSize: TextUnit = 10.sp,
    subSize: TextUnit = 9.sp,
    bottomInset: Dp = 0.dp,
) {
    // 考试用警示色，在一片课程里最先看到
    val colors = MaterialTheme.colorScheme
    val accent = if (event.isExam) colors.error else colors.tertiary
    val ink = if (event.isExam) colors.onErrorContainer else colors.onTertiaryContainer
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = when {
            !event.isExam -> colors.tertiaryContainer
            LocalDarkTheme.current -> colors.errorContainer.copy(alpha = 0.62f)
            else -> colors.errorContainer
        },
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
    ) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(accent))
            BoxWithConstraints(
                Modifier.fillMaxSize().padding(start = 5.dp, end = 5.dp, top = 4.dp, bottom = 4.dp + bottomInset),
            ) {
                val density = LocalDensity.current
                val titleLineDp: Dp = with(density) { (titleSize * LINE_SPACING).toDp() }
                val subLineDp: Dp = with(density) { (subSize * LINE_SPACING).toDp() }
                val avail = maxHeight
                // 窄格放不下「08:00–10:00」，只给开始时间
                val timeText = if (maxWidth < 64.dp) event.start.format(PersonalEvent.HM) else event.timeLabel
                // 高度够就放时间，再够就放地点；很短的日程只留标题
                val showTime = avail >= titleLineDp + subLineDp + GAP
                val showLocation = showTime && event.location.isNotBlank() && avail >= titleLineDp + subLineDp * 2 + GAP * 2
                val subLines = if (showLocation) 2 else if (showTime) 1 else 0
                val titleLines = ((avail - subLineDp * subLines - (if (showTime) GAP else 0.dp)) / titleLineDp)
                    .toInt().coerceIn(1, 10)
                Column {
                    Text(
                        event.title,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = titleSize,
                        lineHeight = titleSize * LINE_SPACING,
                        maxLines = titleLines,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold,
                        color = ink,
                    )
                    if (showTime) {
                        Spacer(Modifier.height(GAP))
                        Text(
                            timeText,
                            fontSize = subSize,
                            lineHeight = subSize * LINE_SPACING,
                            maxLines = 1,
                            color = ink.copy(alpha = 0.8f),
                        )
                    }
                    if (showLocation) {
                        Text(
                            event.location,
                            fontSize = subSize,
                            lineHeight = subSize * LINE_SPACING,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = ink.copy(alpha = 0.8f),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 课程格子。[otherWeek] 为真时这门课这一周不上，只是按设置洗淡画出来：底色与强调条压到四成、
 * 字压到六成、四周描一圈虚线，底部横过一条「非本周」标签带 —— 一眼分得出它不是这周的，也不会当成空格。
 */
@Composable
private fun CourseCell(
    course: Course,
    session: ClassSession,
    modifier: Modifier = Modifier,
    conflicting: Boolean = false,
    otherWeek: Boolean = false,
    teacher: String = "",
    titleSize: TextUnit = 10.sp,
    subSize: TextUnit = 9.sp,
    bottomInset: Dp = 0.dp,
) {
    val density = LocalDensity.current
    val accent = courseAccent(course.name)
    val fill = courseColor(course.name)
    val textAlpha = if (otherWeek) OTHER_WEEK_TEXT_ALPHA else 1f
    // 标签带的高度：一行小字加上下各一点余量；本周的课没有这条带
    val tagBand: Dp = if (otherWeek) with(density) { (subSize * LINE_SPACING).toDp() } + TAG_BAND_PADDING * 2 else 0.dp

    Surface(
        modifier = if (otherWeek) {
            modifier.dashedOutline(MaterialTheme.colorScheme.outline.copy(alpha = OTHER_WEEK_OUTLINE_ALPHA), CELL_RADIUS)
        } else {
            modifier.glassRim(CELL_RADIUS, strength = 0.7f)
        },
        shape = RoundedCornerShape(CELL_RADIUS),
        color = when {
            otherWeek -> fill.copy(alpha = OTHER_WEEK_FILL_ALPHA)
            LocalGlass.current != null -> fill.copy(alpha = 0.78f)
            else -> fill
        },
        border = if (conflicting) BorderStroke(1.5.dp, MaterialTheme.colorScheme.error) else null,
    ) {
        Box(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxSize()) {
                // 左侧强调条：同色系但更深，让每块课在浅底上有明确归属
                Box(
                    Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(if (otherWeek) accent.copy(alpha = OTHER_WEEK_FILL_ALPHA) else accent),
                )

                // 行数按实际可用高度算出来。写死 2/3 行的话，跨 4 节的大格子
                // 明明还空着一大片，课名却已经被截成「…」。
                BoxWithConstraints(
                    Modifier
                        .fillMaxSize()
                        .padding(start = 5.dp, end = 5.dp, top = 4.dp, bottom = 4.dp + bottomInset + tagBand),
                ) {
                    val titleLineDp: Dp = with(density) { (titleSize * LINE_SPACING).toDp() }
                    val subLineDp: Dp = with(density) { (subSize * LINE_SPACING).toDp() }
                    val avail = maxHeight

                    // 先给地点留一行，剩下全归课名；空间特别富裕时地点也放开到两行。
                    // 非本周的格子已经让出了标签带，矮到连「一行课名 + 一行地点」都放不下时先丢地点。
                    val hasLocation = session.location.isNotBlank() &&
                        (!otherWeek || avail >= titleLineDp + subLineDp + GAP)
                    // 老师排在地点之后：课名至少还能有两行才写，矮格子宁可不写也不挤课名
                    val hasTeacher = teacher.isNotBlank() && hasLocation &&
                        avail >= titleLineDp * 2 + subLineDp * 2 + GAP * 2
                    val teacherDp = if (hasTeacher) subLineDp + GAP else 0.dp
                    val subLines = when {
                        !hasLocation -> 0
                        avail >= titleLineDp * 4 + subLineDp * 2 + teacherDp -> 2
                        else -> 1
                    }
                    val titleLines = ((avail - subLineDp * subLines - (if (hasLocation) GAP else 0.dp) - teacherDp) / titleLineDp)
                        .toInt().coerceIn(1, 10)

                    Column {
                        Text(
                            course.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = titleSize,
                            lineHeight = titleSize * LINE_SPACING,
                            maxLines = titleLines,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = textAlpha),
                        )
                        if (hasLocation) {
                            Spacer(Modifier.height(GAP))
                            Text(
                                session.location,
                                fontSize = subSize,
                                lineHeight = subSize * LINE_SPACING,
                                maxLines = subLines,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = textAlpha),
                            )
                        }
                        if (hasTeacher) {
                            Spacer(Modifier.height(GAP))
                            Text(
                                teacher,
                                fontSize = subSize,
                                lineHeight = subSize * LINE_SPACING,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = textAlpha),
                            )
                        }
                    }
                }
            }
            if (otherWeek) {
                // 「非本周」标签带：横过整格底部（切换条之上），最窄的一列也放得下这三个字
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = bottomInset)
                        .height(tagBand)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = OTHER_WEEK_BAND_ALPHA)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "非本周",
                        fontSize = subSize,
                        lineHeight = subSize * LINE_SPACING,
                        maxLines = 1,
                        softWrap = false,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private val CELL_RADIUS = 10.dp

/** 非本周课程洗淡到什么程度：底色与强调条、文字、虚线、标签带、⇅ 切换条。 */
private const val OTHER_WEEK_FILL_ALPHA = 0.45f
private const val OTHER_WEEK_TEXT_ALPHA = 0.62f
private const val OTHER_WEEK_OUTLINE_ALPHA = 0.55f
private const val OTHER_WEEK_BAND_ALPHA = 0.06f
private const val OTHER_WEEK_SWITCH_ALPHA = 0.7f
private val TAG_BAND_PADDING = 1.5.dp

private const val LINE_SPACING = 1.22f
private val GAP = 2.dp

/**
 * 课程详情。[week] 是点开它时看的那一周，[currentWeek] 是今天所在的周（不在学期内为 null），
 * 用来在「任课教师」里标出那一周上课的老师。
 */
@Composable
internal fun CourseDetail(
    course: Course,
    session: ClassSession,
    week: Int,
    currentWeek: Int?,
    periodTimes: List<String>,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(courseAccent(course.name)),
            )
            Spacer(Modifier.width(10.dp))
            Text(course.name, style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            course.code,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
        )
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = {}, label = { Text("${course.credits} 学分") })
            course.hours?.let { AssistChip(onClick = {}, label = { Text("$it 学时") }) }
            if (course.studyType.isNotBlank()) {
                AssistChip(onClick = {}, label = { Text(course.studyType) })
            }
        }

        // 网格视图里没出现的老师（只挂名、没排到具体周）也列出来，只是不写周次
        val roster = course.teacherWeeks.let { mapped ->
            mapped + course.teachers.filter { name -> mapped.none { it.name == name } }.map { TeacherWeeks(it, emptySet()) }
        }
        if (roster.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text("任课教师", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(10.dp))
            // 只有按周对得上时才标「本周」；对不上就是一份名单，谁也不标
            val onDuty = if (course.teacherWeeks.isNotEmpty() && session.occursOn(week)) {
                course.teachersOn(session, week).toSet()
            } else {
                emptySet()
            }
            val dutyLabel = if (week == currentWeek) "本周" else "第 $week 周"
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                roster.forEach { t ->
                    TeacherRow(course, t, onDuty = t.name in onDuty, dutyLabel = dutyLabel)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Divider()
        Spacer(Modifier.height(8.dp))

        if (roster.isEmpty()) InfoRow("任课教师", "—")
        InfoRow("上课班号", course.classNo.ifBlank { "—" })
        InfoRow("本次地点", session.location)
        InfoRow("本次周次", "第 ${session.weeksLabel} 周")
        InfoRow(
            "本次节次",
            buildString {
                append(session.periodLabel)
                val a = periodTimes.getOrNull(session.startPeriod - 1)?.substringBefore('-')
                val b = periodTimes.getOrNull(session.endPeriod - 1)?.substringAfter('-')
                if (a != null && b != null) append("  $a-$b")
            },
        )

        if (course.sessions.size > 1) {
            Spacer(Modifier.height(12.dp))
            Text("全部安排", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            course.sessions.forEach { x ->
                Text(
                    "· 第 ${x.weeksLabel} 周  周${DAY_LABELS[x.dayOfWeek - 1]}  ${x.periodLabel}  ${x.location}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
}

/**
 * 「任课教师」里的一行：姓名与负责的周次。那一周上课的老师整行铺上课程色，
 * 右侧挂「本周」/「第 N 周」小标，其余老师留在浅底上。
 */
@Composable
private fun TeacherRow(course: Course, teacher: TeacherWeeks, onDuty: Boolean, dutyLabel: String) {
    val accent = courseAccent(course.name)
    val fill = courseColor(course.name)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (onDuty) fill else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = if (onDuty) BorderStroke(1.dp, accent.copy(alpha = 0.35f)) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    teacher.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (onDuty) FontWeight.SemiBold else FontWeight.Normal,
                )
                if (teacher.weeks.isNotEmpty()) {
                    Text(
                        "第 ${teacher.weeksLabel} 周",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (onDuty) {
                Spacer(Modifier.width(8.dp))
                Surface(color = accent, shape = RoundedCornerShape(50)) {
                    Text(
                        dutyLabel,
                        Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = fill,
                    )
                }
            }
        }
    }
}
