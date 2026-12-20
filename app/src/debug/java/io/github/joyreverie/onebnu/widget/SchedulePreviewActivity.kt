package io.github.joyreverie.onebnu.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import java.time.LocalTime
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.core.di.ServiceLocator
import io.github.joyreverie.onebnu.data.model.ClassSession
import io.github.joyreverie.onebnu.data.model.Course
import io.github.joyreverie.onebnu.data.model.PersonalEvent
import io.github.joyreverie.onebnu.data.model.Schedule
import io.github.joyreverie.onebnu.data.model.TeacherWeeks
import io.github.joyreverie.onebnu.data.model.Term
import io.github.joyreverie.onebnu.ui.components.BnuBottomSheet
import io.github.joyreverie.onebnu.ui.event.EventEditorSheet
import io.github.joyreverie.onebnu.ui.schedule.CourseDetail
import io.github.joyreverie.onebnu.ui.schedule.SchedulePager
import io.github.joyreverie.onebnu.ui.schedule.ScheduleLayout
import io.github.joyreverie.onebnu.ui.schedule.ScheduleUiState
import io.github.joyreverie.onebnu.ui.schedule.ZoomHint
import io.github.joyreverie.onebnu.ui.schedule.rememberMinuteClock
import io.github.joyreverie.onebnu.ui.theme.OneBnuTheme
import io.github.joyreverie.onebnu.ui.theme.ProvideScreenInfo
import java.time.LocalDate
import kotlinx.coroutines.launch
import io.github.joyreverie.onebnu.ui.glass.BnuScaffold

/**
 * 开发用：不登录直接看课表网格在当前屏幕（含横屏）下的行高与缩放效果。
 * 启动：adb shell am start -n io.github.joyreverie.onebnu/.widget.SchedulePreviewActivity [--ef zoom 1.3] [--es now 09:00]
 * --es now 把「现在」指针钉在指定时刻（示例课表的本周就是真实的这一周，指针落在今天那一列）；
 * --ez plain true 隐藏顶栏的调试按钮，用来截 README 里的图；
 * --ez others true 打开「显示非本周课程」：示例里周一 5-6 / 9-10、周三 3-4 单双周、周四 1-2、周六 1-2 两门都排在别的周。
 * --ei week 9 打开时停在第 9 周；--ez detail true 顺手点开「机器学习」的详情（王明 1-8 周、李华 9-16 周）。
 * --ez hint true 让缩放提示一直显示。
 * 只在 debug 包里。
 */
class SchedulePreviewActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        applyPreviewLook(intent)
        val initialZoom = intent.getFloatExtra("zoom", 1f)
        val fixedNow = intent.getStringExtra("now")?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
        val plain = intent.getBooleanExtra("plain", false)
        val others = intent.getBooleanExtra("others", false)
        val startWeek = intent.getIntExtra("week", 2).coerceIn(1, 20)
        val hint = intent.getBooleanExtra("hint", false)
        val openDetail = intent.getBooleanExtra("detail", false)
        val state = ScheduleUiState(
            loading = false,
            term = Term("2026", "0", "2026-2027学年秋季学期"),
            schedule = sample(),
            week = startWeek,
            currentWeek = 2,
            maxWeek = 20,
            periodTimes = ServiceLocator.settings.periodTimes,
            termStart = LocalDate.of(2026, 9, 7),
            showOtherWeeks = others,
            events = listOf(
                PersonalEvent("${PersonalEvent.EXAM_PREFIX}x", "科技论文写作 考试", LocalDate.of(2026, 9, 17), LocalTime.of(8, 0), LocalTime.of(10, 0), "教七 201", "座位 17"),
                // 与周五 3-4 节的课撞在一起：考试默认露面，点切换条才看到那节课
                PersonalEvent("${PersonalEvent.EXAM_PREFIX}y", "计算机视觉 考试", LocalDate.of(2026, 9, 18), LocalTime.of(10, 0), LocalTime.of(11, 40), "教八 406", "座位 32"),
                PersonalEvent("e1", "体检", LocalDate.of(2026, 9, 18), LocalTime.of(8, 0), LocalTime.of(10, 0), "校医院", "带学生卡"),
                // 一条长日程盖住周四 5-6、7-8、9-10 三节互不重叠的课：只分「日程」与「三节课」两层，点一次就切换
                PersonalEvent("e2", "导师组会", LocalDate.of(2026, 9, 17), LocalTime.of(14, 0), LocalTime.of(19, 0), "生地楼 306"),
                PersonalEvent("e3", "讲座：人工智能前沿", LocalDate.of(2026, 9, 14), LocalTime.of(19, 0), LocalTime.of(20, 30), "京师学堂"),
                // 首尾相接的两条日程：不算重叠，按时间比例上下排开
                PersonalEvent("e5", "吃饭", LocalDate.of(2026, 9, 16), LocalTime.of(8, 0), LocalTime.of(9, 0), "学五食堂"),
                PersonalEvent("e6", "自习", LocalDate.of(2026, 9, 16), LocalTime.of(9, 0), LocalTime.of(10, 0), "图书馆"),
                // 落在午休里的短日程：网格里没有对应高度，贴在第 5 节上沿并保证最小高度
                PersonalEvent("e7", "取快递", LocalDate.of(2026, 9, 14), LocalTime.of(12, 0), LocalTime.of(12, 15), "菜鸟驿站"),
                // 同样落在午休，但那天下午第一节有课：两者在真实时间上不重叠，
                // 必须各自显示（日程占顶部细带、课让出这段高度），不能并成 ⇅ 切换格
                PersonalEvent("e8", "午饭", LocalDate.of(2026, 9, 18), LocalTime.of(12, 0), LocalTime.of(12, 40), "学五食堂"),
                // 重复日程：从 9/7 起每周二、周六 07:00 晨跑
                PersonalEvent(
                    "e4", "晨跑", LocalDate.of(2026, 9, 7), LocalTime.of(7, 0), LocalTime.of(7, 45), "操场",
                    repeatDays = setOf(2, 6),
                ),
            ),
        )
        setContent {
            OneBnuTheme {
                ProvideScreenInfo(calculateWindowSizeClass(this)) { PreviewSurface {
                    var zoom by remember { mutableFloatStateOf(ScheduleLayout.clampZoom(initialZoom)) }
                    var editing by remember { mutableStateOf<PersonalEvent?>(null) }
                    var selected by remember {
                        mutableStateOf(
                            if (openDetail) state.schedule!!.courses.first { it.name == "机器学习" }.let { it to it.sessions.first() } else null,
                        )
                    }
                    // 分页是「现在看第几周」的唯一真源，和正式页面一样；
                    // 「跳 15 周」用来复现 1.9.26 的回归：跨多周选择曾会停在半页
                    val pager = rememberPagerState(initialPage = state.week - 1) { state.maxWeek }
                    val scope = rememberCoroutineScope()
                    val week = pager.currentPage + 1
                    val clock = rememberMinuteClock(fixedNow)
                    BnuScaffold(
                        title = { Text("秋季学期 · 第 $week 周") },
                        actions = if (plain) null else {
                            {
                                TextButton(onClick = {
                                    scope.launch { pager.animateScrollToPage(14, animationSpec = tween(280)) }
                                }) { Text("跳 15 周") }
                                TextButton(onClick = {
                                    scope.launch { pager.animateScrollToPage(1, animationSpec = tween(280)) }
                                }) { Text("回本周") }
                            }
                        },
                    ) { padding ->
                        Column(Modifier.fillMaxSize().padding(padding)) {
                            Box(Modifier.weight(1f)) {
                            SchedulePager(
                                schedule = state.schedule!!,
                                state = state.copy(week = week),
                                pager = pager,
                                zoom = zoom,
                                onZoom = { zoom = ScheduleLayout.clampZoom(zoom * it) },
                                onZoomEnd = {},
                                onClick = { c, sess -> selected = c to sess },
                                onEventClick = { editing = it },
                                clock = clock,
                            )
                            ZoomHint(hint, zoom, Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp))
                            }
                        }
                    }
                    selected?.let { (course, session) ->
                        BnuBottomSheet(onDismissRequest = { selected = null }, sheetState = rememberModalBottomSheetState()) {
                            CourseDetail(course, session, week, state.currentWeek, state.periodTimes)
                        }
                    }
                    editing?.let { e ->
                        EventEditorSheet(initial = e, defaultDate = e.date, onDismiss = { editing = null }, onSave = { editing = null }, onDelete = { editing = null })
                    }
                } }
            }
        }
    }

    /** 照着真实课表的样子造的一周示例，外加几门排在别的周的课（「显示非本周课程」用）。 */
    private fun sample(): Schedule {
        val weeks = (1..16).toSet()
        fun s(dow: Int, a: Int, b: Int, where: String) = ClassSession(weeks, "1-16", dow, a, b, where)
        fun w(weeks: Iterable<Int>, label: String, dow: Int, a: Int, b: Int, where: String) =
            ClassSession(weeks.toSet(), label, dow, a, b, where)
        fun c(name: String, teacher: String, vararg sess: ClassSession) =
            Course(name, name, 2.0, 32, "01", listOf(teacher), sess.toList())
        // 多位老师分周上的课：每次安排挂上「谁上哪几周」，和从「按课表方式显示」解析出来的一样
        fun t(name: String, weeks: IntRange) = TeacherWeeks(name, weeks.toSet())
        return Schedule(
            Term("2026", "0", "2026-2027学年秋季学期"), "1", "示例", "示例班",
            listOf(
                Course(
                    "高级算法设计", "高级算法设计", 3.0, 48, "01", listOf("张伟", "刘洋", "陈静"),
                    listOf(
                        s(5, 1, 2, "四117").copy(teachers = listOf(t("张伟", 1..4), t("刘洋", 5..12), t("陈静", 13..16))),
                        s(5, 3, 4, "在线教学").copy(teachers = listOf(t("张伟", 1..4), t("刘洋", 5..12), t("陈静", 13..16))),
                    ),
                ),
                c("计算机视觉", "李老师", s(2, 3, 4, "八406")),
                c("马克思主义与社会科学方法论", "张老师", s(4, 5, 6, "四107")),
                c("科技论文阅读与写作", "赵老师", s(5, 5, 6, "二112")),
                Course(
                    "机器学习", "机器学习", 2.0, 32, "01", listOf("王明", "李华"),
                    listOf(s(2, 7, 8, "四117").copy(teachers = listOf(t("王明", 1..8), t("李华", 9..16)))),
                ),
                c("人工智能前沿讲座", "刘老师", s(3, 7, 8, "九204")),
                c("理论与实践课", "周老师", s(4, 7, 8, "七103")),
                c("自然语言处理", "郑老师", s(4, 9, 10, "二111")),
                c("研究生英语", "Sarah", s(1, 9, 10, "教二 305")),
                // 以下都不在第 2 周上，只有打开「显示非本周课程」才洗淡出现：
                // 周一 5-6 与贴在第 5 节上沿的「取快递」同一行沿 —— 要让出细带；周一 9-10 与「讲座」重叠 —— 第 2 周不画
                c("数据挖掘", "吴老师", w(9..16, "9-16", 1, 5, 6, "教八 210"), w(9..16, "9-16", 1, 9, 10, "教二 301")),
                // 周三 3-4 单双周交替：本周上的一门正常显示，另一门与它重叠 —— 不画
                c("深度学习", "孙老师", w(2..16 step 2, "2-16(双)", 3, 3, 4, "教四 201")),
                c("统计学习", "何老师", w(1..15 step 2, "1-15(单)", 3, 3, 4, "教四 201")),
                // 周四 1-2 从第 3 周开始：第 2 周洗淡，第 3 周起正常
                c("人工智能前沿研讨", "高老师", w(3..10, "3-10", 4, 1, 2, "教七 305")),
                // 周六 1-2 两门都排在别的周：彼此重叠，洗淡并带 ⇅ 切换条
                c("科研伦理", "冯老师", w(9..12, "9-12", 6, 1, 2, "教九 101")),
                c("学术英语", "Emma", w(13..16, "13-16", 6, 1, 2, "教九 101")),
            ),
        )
    }
}
