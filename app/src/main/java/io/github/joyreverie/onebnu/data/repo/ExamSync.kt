package io.github.joyreverie.onebnu.data.repo

import io.github.joyreverie.onebnu.data.model.Exam
import io.github.joyreverie.onebnu.data.model.Option
import io.github.joyreverie.onebnu.data.repo.AcademicRepository.Outcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** [failed] 在重试期间保持不变，提示不会闪；[hasLocal]：本地有以前查到的考试可显示。 */
data class ExamSyncState(val running: Boolean = false, val failed: Boolean = false, val hasLocal: Boolean = false)

/**
 * 把各轮考试都查一遍，课表里的考试据此更新。
 *
 * 先把本地快照交出去，课表立刻有内容；再**真的向教务要一次**轮次和每一轮的安排 ——
 * 只读快照的话，上次还是空的那一轮、新发布的轮次都进不了课表，得去考试页点一次才行。
 *
 * 三个请求由仓库提供，单独成类是为了能脱离 Android 跑单测。
 */
internal class ExamSync(
    /** 把本地已有的各轮考试交给课表；一轮都没有时返回 false。 */
    private val local: suspend () -> Boolean,
    private val rounds: suspend () -> Outcome<List<Option>>,
    private val exams: suspend (round: String) -> Outcome<List<Exam>>,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()
    private val _state = MutableStateFlow(ExamSyncState())
    val state: StateFlow<ExamSyncState> = _state.asStateFlow()

    private var doneAt: Long? = null

    /** 上次成功还不到 [maxAge] 毫秒就不再查。返回手上的考试是不是最新的。 */
    suspend fun run(maxAge: Long = MAX_AGE): Boolean = mutex.withLock {
        doneAt?.let { if (now() - it in 0 until maxAge) return@withLock true }
        _state.update { it.copy(running = true) }
        try {
            val hasLocal = attempt { local() } ?: false
            _state.update { it.copy(hasLocal = hasLocal) }
            val all = attempt { rounds() }
            var ok = all.answered()
            // 连轮次都没问到就不必逐轮再等一次超时了
            if (ok) (all as? Outcome.Ok)?.data.orEmpty().forEach { r -> ok = attempt { exams(r.code) }.answered() && ok }
            if (ok) doneAt = now()
            _state.update { it.copy(failed = !ok) }
            ok
        } finally {
            _state.update { it.copy(running = false) }
        }
    }

    /** 换账号或退出登录：上一个账号的结果不算数。调用方先取消正在跑的同步。 */
    fun reset() {
        doneAt = null
        _state.value = ExamSyncState()
    }

    private fun Outcome<*>?.answered(): Boolean = when (this) {
        is Outcome.Ok -> freshness?.answered != false
        is Outcome.Empty -> freshness?.answered != false
        is Outcome.Error, null -> false
    }

    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    companion object {
        /** 课表页反复进出时不必每次都查。 */
        const val MAX_AGE = 30 * 60 * 1000L
    }
}
