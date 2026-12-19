package io.github.joyreverie.onebnu.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

/**
 * 考试 → 日程。「考试自动加入课程表」打开后，考试以只读日程的样子出现在课表、首页、小组件和提醒里。
 *
 * 教务的考试时间是一段文字（"2026-06-18 08:00-10:00"），日期或时刻没定下来的（「待定」）放不进网格，直接跳过。
 */
object ExamEvents {

    private val DATE = Regex("""(\d{4})\s*[-/.年]\s*(\d{1,2})\s*[-/.月]\s*(\d{1,2})""")
    private val CLOCK = Regex("""(?<!\d)([01]?\d|2[0-3])\s*[:：]\s*([0-5]\d)""")

    /** 只写了开始时刻时，按这么长显示。 */
    const val DEFAULT_HOURS = 2L

    fun dateOf(e: Exam): LocalDate? = DATE.find(e.time)?.let { m ->
        val (y, mo, d) = m.destructured
        runCatching { LocalDate.of(y.toInt(), mo.toInt(), d.toInt()) }.getOrNull()
    }

    /** 起止时刻；只写了开始的 [DEFAULT_HOURS] 小时后结束，一个时刻都没有的为 null。 */
    fun hoursOf(e: Exam): Pair<LocalTime, LocalTime>? {
        val rest = DATE.replace(e.time, " ")
        val clocks = CLOCK.findAll(rest).map { m -> LocalTime.of(m.groupValues[1].toInt(), m.groupValues[2].toInt()) }.toList()
        val start = clocks.firstOrNull() ?: return null
        val end = clocks.getOrNull(1)?.takeIf { it.isAfter(start) }
            ?: start.plusHours(DEFAULT_HOURS).takeIf { it.isAfter(start) }
            ?: LocalTime.of(23, 59)
        return start to end
    }

    fun toEvent(e: Exam): PersonalEvent? {
        val date = dateOf(e) ?: return null
        val (start, end) = hoursOf(e) ?: return null
        return PersonalEvent(
            id = "${PersonalEvent.EXAM_PREFIX}${e.courseName}|$date|$start",
            title = "${e.courseName} 考试",
            date = date,
            start = start,
            end = end,
            location = e.location,
            note = if (e.seat.isNotBlank()) "座位 ${e.seat}" else "",
        )
    }

    /** 同一场考试可能分成几行（分教室、分座位），也可能在两个轮次里各出现一次：合成一条，地点与座位并列。 */
    fun toEvents(exams: List<Exam>): List<PersonalEvent> = merge(exams.mapNotNull(::toEvent))

    fun merge(events: List<PersonalEvent>): List<PersonalEvent> = events.groupBy { it.id }.values.map { same ->
        same.first().copy(
            location = same.map { it.location }.filter { it.isNotBlank() }.distinct().joinToString("、"),
            note = same.map { it.note }.filter { it.isNotBlank() }.distinct().joinToString("、"),
        )
    }.sortedWith(compareBy({ it.date }, { it.start }))
}

/** 按轮次存的考试日程；解不开就当没有，下次查询会重新写。 */
object ExamEventsJson {

    fun encode(rounds: Map<String, List<PersonalEvent>>): String = JSONObject().also { o ->
        rounds.forEach { (round, events) -> o.put(round, JSONArray(PersonalEventJson.encode(events))) }
    }.toString()

    fun decode(text: String): Map<String, List<PersonalEvent>> {
        val o = runCatching { JSONObject(text) }.getOrNull() ?: return emptyMap()
        return o.keys().asSequence().associateWith { PersonalEventJson.decode(o.optJSONArray(it)?.toString().orEmpty()) }
    }
}
