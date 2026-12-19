package io.github.joyreverie.onebnu.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import io.github.joyreverie.onebnu.core.di.ServiceLocator
import io.github.joyreverie.onebnu.core.store.OfflineCache
import io.github.joyreverie.onebnu.data.model.AcademicCalendar
import io.github.joyreverie.onebnu.data.model.Option
import io.github.joyreverie.onebnu.ui.classroom.ClassroomScreen
import io.github.joyreverie.onebnu.ui.theme.OneBnuTheme
import io.github.joyreverie.onebnu.ui.theme.ProvideScreenInfo
import java.time.LocalDate

/**
 * 开发用：不登录直接打开空闲教室页。启动时把脱敏样例写进本地快照（学期、校区、楼房、
 * 教室课表、本人课表），页面走真实的缓存优先路径，断网也能出结果。
 * 加 `--ez reset true` 清掉上次查看的楼；加 `--ez noSchedule true` 不写本人课表快照。
 * 加 `--es exams cached` 打开「考试加入课程表」并写一份考试快照（今天 10:00 一场），再打开主界面看课表页：
 * 不进考试页也该有这场考试，连不上教务时有一行提示；`--es exams none` 是一份快照都没有的情形。
 */
class ClassroomPreviewActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        applyPreviewLook(intent)
        seed()
        setContent {
            OneBnuTheme {
                ProvideScreenInfo(calculateWindowSizeClass(this)) { PreviewSurface {
                    ClassroomScreen(onBack = { finish() })
                } }
            }
        }
    }

    private fun seed() {
        val cache = ServiceLocator.offlineCache
        val (year, season) = AcademicCalendar.currentTerm(LocalDate.now(), true)
        val xq = if (season == AcademicCalendar.Season.AUTUMN) "0" else "1"
        val termCode = "$year,$xq"
        val termName = if (xq == "0") "$year-${year + 1}学年秋季学期" else "$year-${year + 1}学年春季学期"
        cache.saveOptions(OfflineCache.TERMS, listOf(Option(termCode, termName)))
        val campus = Option("01", "本部")
        cache.saveOptions(OfflineCache.CAMPUSES, listOf(campus))

        val fixture = assets.open("classroom_preview/classroom_list.html").bufferedReader().readText()
        val buildings = listOf(
            Option("B01", "办公楼") to null,
            Option("B02", "电子楼") to fixture.replace("京师大厦", "电子楼"),
            Option("B03", "教四楼") to fixture.replace("京师大厦", "教四楼"),
            Option("B04", "教七楼") to fixture.replace("京师大厦", "教七楼"),
            Option("B05", "京师大厦") to fixture,
        )
        cache.saveOptions(cache.key(OfflineCache.BUILDINGS, campus.code), buildings.map { it.first })
        buildings.forEach { (option, html) ->
            if (html != null) cache.saveText(cache.key(OfflineCache.CLASSROOMS, termCode, campus.code, option.code), html)
        }

        val scheduleKey = cache.key(OfflineCache.SCHEDULE, termCode)
        if (intent.getBooleanExtra("noSchedule", false)) {
            cache.saveText(scheduleKey, "<html><body></body></html>")
        } else {
            cache.saveText(scheduleKey, assets.open("classroom_preview/schedule_list.html").bufferedReader().readText())
        }
        intent.getStringExtra("exams")?.let { mode ->
            ServiceLocator.settings.examsInSchedule = true
            if (mode == "cached") {
                val round = Option("$termCode,1", "${termName}期末考试")
                cache.saveOptions(OfflineCache.EXAM_ROUNDS, listOf(round))
                cache.saveText(
                    cache.key(OfflineCache.EXAMS, round.code),
                    "<table><tr><th>考试轮次名称</th><th>课程</th><th>学分</th><th>类别</th><th>考核方式</th><th>考试时间</th><th>考试地点</th><th>座位号</th></tr>" +
                        "<tr><td>期末考试</td><td>[001]高级算法设计</td><td>3</td><td>专业必修</td><td>考试</td>" +
                        "<td>${LocalDate.now()} 10:00-12:00</td><td>教七楼 201</td><td>17</td></tr></table>",
                )
            }
        }
        if (intent.getBooleanExtra("reset", false)) ServiceLocator.settings.classroomLastBuilding = null
    }
}
