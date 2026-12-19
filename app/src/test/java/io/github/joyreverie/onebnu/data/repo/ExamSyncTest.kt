package io.github.joyreverie.onebnu.data.repo

import io.github.joyreverie.onebnu.data.model.Exam
import io.github.joyreverie.onebnu.data.model.Option
import io.github.joyreverie.onebnu.data.repo.AcademicRepository.Outcome
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamSyncTest {

    private val live = DataFreshness(1L, cached = false)
    private val stale = DataFreshness(1L, cached = true)
    private val two = Outcome.Ok(listOf(Option("2026,0,1", "期末"), Option("2026,0,2", "随堂")), live)
    private val asked = mutableListOf<String>()
    private var clock = 1_000L

    private fun sync(
        rounds: Outcome<List<Option>> = two,
        local: Boolean = false,
        exams: (String) -> Outcome<List<Exam>> = { Outcome.Ok(emptyList(), live) },
    ) = ExamSync({ local }, { rounds }, { asked += it; exams(it) }, { clock })

    @Test
    fun `每一轮都会去问教务`() = runBlocking {
        val s = sync()
        assertTrue(s.run())
        assertEquals(listOf("2026,0,1", "2026,0,2"), asked)
        assertEquals(ExamSyncState(), s.state.value)
    }

    @Test
    fun `连不上时记为失败，并说明手上有没有本地考试`() = runBlocking {
        val withLocal = sync(rounds = Outcome.Ok(two.data, stale), local = true)
        assertFalse(withLocal.run())
        assertEquals(ExamSyncState(failed = true, hasLocal = true), withLocal.state.value)
        assertTrue("轮次都没问到就不再逐轮等超时", asked.isEmpty())

        val nothing = sync(rounds = Outcome.Error("网络异常"))
        assertFalse(nothing.run())
        assertEquals(ExamSyncState(failed = true, hasLocal = false), nothing.state.value)
    }

    @Test
    fun `有一轮没查到也算失败，其余照查`() = runBlocking {
        val s = sync(exams = { if (it.endsWith("1")) Outcome.Error("超时") else Outcome.Ok(emptyList(), live) })
        assertFalse(s.run())
        assertEquals(2, asked.size)
        assertTrue(s.state.value.failed)
    }

    @Test
    fun `教务答了空表、留着旧快照，不算没连上`() = runBlocking {
        assertTrue(sync(exams = { Outcome.Ok(emptyList(), stale.copy(answered = true)) }).run())
        assertTrue(sync(rounds = Outcome.Empty("暂未发布", live)).run())
    }

    @Test
    fun `刚查过不重复，过期、失败或换账号后会再查`() = runBlocking {
        var ok = true
        val s = sync(exams = { if (ok) Outcome.Ok(emptyList(), live) else Outcome.Error("超时") })
        s.run()
        s.run()
        assertEquals(2, asked.size)
        clock += ExamSync.MAX_AGE
        ok = false
        s.run()
        assertEquals(4, asked.size)
        ok = true
        assertTrue(s.run())
        assertFalse("重试成功后提示要消失", s.state.value.failed)
        assertEquals(6, asked.size)
        s.reset()
        s.run()
        assertEquals(8, asked.size)
    }

    @Test
    fun `读本地出错不影响向教务查`() = runBlocking {
        val s = ExamSync({ error("坏快照") }, { two }, { Outcome.Ok(emptyList(), live) }, { clock })
        assertTrue(s.run())
    }
}
