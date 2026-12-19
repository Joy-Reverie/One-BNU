package io.github.joyreverie.onebnu.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.joyreverie.onebnu.data.model.Exam
import io.github.joyreverie.onebnu.data.model.Option
import io.github.joyreverie.onebnu.ui.exam.ExamContent
import io.github.joyreverie.onebnu.ui.exam.ExamUiState
import io.github.joyreverie.onebnu.ui.theme.OneBnuTheme
import io.github.joyreverie.onebnu.ui.theme.ProvideScreenInfo
import java.time.LocalDate

/**
 * 开发用：不登录直接看考试安排的列表与日历。考试日期跟着今天走。
 * 启动：adb shell am start -n io.github.joyreverie.onebnu/.widget.ExamPreviewActivity [--ez list true]
 * 外观参数见 [applyPreviewLook]。只在 debug 包里。
 */
class ExamPreviewActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        applyPreviewLook(intent)
        val today = LocalDate.now()
        fun exam(days: Long, hours: String, name: String, where: String, seat: String) =
            Exam("期末考试", name, "3", "专业必修", "笔试", "${today.plusDays(days)} $hours", where, seat)
        val exams = listOf(
            exam(0, "14:00-16:00", "高级算法设计", "教七楼 201", "17"),
            exam(4, "08:00-10:00", "计算机视觉", "教八楼 406", "32"),
            exam(4, "14:00-16:00", "自然语言处理", "教二楼 111", "8"),
            exam(9, "10:30-12:30", "马克思主义与社会科学方法论", "教四楼 107", "45"),
            exam(-6, "19:00-21:00", "研究生英语", "教二楼 305", "21"),
        )
        val round = Option("2026,0,1", "2026-2027学年秋季学期期末考试")
        val state = ExamUiState(loading = false, rounds = listOf(round), round = round, exams = exams, byRound = mapOf(round.code to exams))
        setContent {
            OneBnuTheme {
                ProvideScreenInfo(calculateWindowSizeClass(this)) {
                    PreviewSurface {
                        var on by remember { mutableStateOf(false) }
                        ExamContent(
                            s = state, inSchedule = on, onInSchedule = { on = it }, onBack = {}, onRefresh = {}, onRound = {}, onCalendar = {},
                            startInCalendar = !intent.getBooleanExtra("list", false),
                        )
                    }
                }
            }
        }
    }
}
