package io.github.joyreverie.onebnu.core.store

import android.content.Context
import io.github.joyreverie.onebnu.data.model.Exam
import io.github.joyreverie.onebnu.data.model.ExamEvents
import io.github.joyreverie.onebnu.data.model.ExamEventsJson
import io.github.joyreverie.onebnu.data.model.PersonalEvent
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

/**
 * 由教务考试安排生成的日程，按轮次各存一份：某一轮重新查到就整轮替换，改期、取消都会跟着变。
 * 与用户自己加的日程分开放 —— 考试随时可以重新生成，用户的日程不能被它覆盖；换账号时也只清这一份。
 */
class ExamEventStore(context: Context, campus: Campus, private val onChanged: () -> Unit) {

    private val file = File(
        context.filesDir,
        if (campus == Campus.BEIJING) "exam_events.json" else "exam_events_${campus.storageKey}.json",
    )

    private var rounds: Map<String, List<PersonalEvent>> =
        if (file.exists()) runCatching { ExamEventsJson.decode(file.readText()) }.getOrDefault(emptyMap()) else emptyMap()

    internal val events = MutableStateFlow(flat())

    /** 一轮考试查到了新结果（[exams] 为空表示这一轮确实没有考试）。 */
    @Synchronized
    fun replace(round: String, exams: List<Exam>) {
        val fresh = ExamEvents.toEvents(exams)
        if (rounds[round].orEmpty() == fresh) return
        save(if (fresh.isEmpty()) rounds - round else rounds + (round to fresh))
    }

    @Synchronized
    fun clear() {
        if (rounds.isNotEmpty()) save(emptyMap())
    }

    private fun flat() = ExamEvents.merge(rounds.values.flatten())

    private fun save(next: Map<String, List<PersonalEvent>>) {
        rounds = next
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(ExamEventsJson.encode(next))
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
        events.value = flat()
        onChanged()
    }
}

/**
 * 课表、首页、小组件与提醒共用的日程来源：用户自己的日程，加上（打开「考试加入课程表」时）考试。
 * 编辑、删除仍直接找 [PersonalEventStore]，考试是只读的。
 */
class Agenda(
    private val own: PersonalEventStore,
    private val exams: ExamEventStore,
    private val settings: Settings,
) {
    val events: Flow<List<PersonalEvent>> =
        combine(own.events, exams.events, settings.examsInScheduleFlow) { a, b, on -> join(a, b, on) }

    fun all(): List<PersonalEvent> = join(own.all(), exams.events.value, settings.examsInSchedule)

    fun on(date: LocalDate): List<PersonalEvent> = all().filter { it.occursOn(date) }.sortedBy { it.start }

    private fun join(a: List<PersonalEvent>, b: List<PersonalEvent>, on: Boolean): List<PersonalEvent> =
        if (on && b.isNotEmpty()) (a + b).sortedWith(compareBy({ it.date }, { it.start })) else a
}
