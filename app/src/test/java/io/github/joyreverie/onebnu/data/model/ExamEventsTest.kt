package io.github.joyreverie.onebnu.data.model

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamEventsTest {

    private fun exam(time: String, name: String = "高等数学", where: String = "教七 201", seat: String = "12") =
        Exam("期末", name, "4", "必修", "笔试", time, where, seat)

    @Test
    fun parsesTheAcademicSystemFormat() {
        val e = ExamEvents.toEvent(exam("2026-06-18 08:00-10:00"))!!
        assertEquals(LocalDate.of(2026, 6, 18), e.date)
        assertEquals(LocalTime.of(8, 0), e.start)
        assertEquals(LocalTime.of(10, 0), e.end)
        assertEquals("高等数学 考试", e.title)
        assertEquals("座位 12", e.note)
        assertTrue(e.isExam)
    }

    @Test
    fun parsesCommonVariants() {
        listOf("2026-06-18(周四) 8:00~10:00", "2026年6月18日 08：00 - 10：00", "2026/6/18 第1场 08:00至10:00").forEach {
            val e = ExamEvents.toEvent(exam(it))
            assertEquals(it, LocalDate.of(2026, 6, 18), e?.date)
            assertEquals(it, LocalTime.of(8, 0), e?.start)
            assertEquals(it, LocalTime.of(10, 0), e?.end)
        }
    }

    @Test
    fun onlyStartTimeGetsDefaultLength() {
        assertEquals(LocalTime.of(16, 0), ExamEvents.toEvent(exam("2026-06-18 14:00"))!!.end)
        assertEquals(LocalTime.of(23, 59), ExamEvents.toEvent(exam("2026-06-18 22:30"))!!.end)
    }

    @Test
    fun undecidedExamsAreSkipped() {
        listOf("", "待定", "2026-06-18", "2026-06-18 待定", "2026-13-40 08:00-10:00", "08:00-10:00").forEach {
            assertNull(it, ExamEvents.toEvent(exam(it)))
        }
    }

    @Test
    fun splitRowsOfOneExamBecomeOneEvent() {
        val events = ExamEvents.toEvents(
            listOf(
                exam("2026-06-18 08:00-10:00", where = "教七 201", seat = "12"),
                exam("2026-06-18 08:00-10:00", where = "教七 202", seat = ""),
                exam("2026-06-17 08:00-10:00", name = "大学物理"),
            ),
        )
        assertEquals(listOf("大学物理 考试", "高等数学 考试"), events.map { it.title })
        assertEquals("教七 201、教七 202", events[1].location)
        assertEquals("座位 12", events[1].note)
    }

    @Test
    fun jsonRoundTripKeepsRoundsApart() {
        val rounds = mapOf(
            "2025,1,2" to ExamEvents.toEvents(listOf(exam("2026-06-18 08:00-10:00"))),
            "2025,0,1" to ExamEvents.toEvents(listOf(exam("2026-01-08 14:00-16:00", name = "大学物理"))),
        )
        assertEquals(rounds, ExamEventsJson.decode(ExamEventsJson.encode(rounds)))
        assertTrue(ExamEventsJson.decode("坏数据").isEmpty())
    }

    @Test
    fun ownEventsAreNotExams() {
        assertFalse(PersonalEvent(PersonalEvent.newId(), "体检", LocalDate.now(), LocalTime.of(8, 0), LocalTime.of(9, 0)).isExam)
    }
}
