package io.github.joyreverie.onebnu.ui.exam

import io.github.joyreverie.onebnu.data.repo.DataFreshness
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.joyreverie.onebnu.core.di.ServiceLocator
import io.github.joyreverie.onebnu.data.model.Exam
import io.github.joyreverie.onebnu.data.model.Option
import io.github.joyreverie.onebnu.data.repo.AcademicRepository.Outcome
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import io.github.joyreverie.onebnu.data.model.ExamEvents
import kotlinx.coroutines.launch

data class ExamUiState(
    val freshness: DataFreshness? = null,
    val loading: Boolean = true,
    /** 已经显示出缓存内容，后台还在向教务要新数据。 */
    val refreshing: Boolean = false,
    val error: String? = null,
    val emptyReason: String? = null,
    val rounds: List<Option> = emptyList(),
    val round: Option? = null,
    val exams: List<Exam> = emptyList(),
    /** 已经读到的各轮考试，键是轮次代码；日历把它们合在一起看。 */
    val byRound: Map<String, List<Exam>> = emptyMap(),
    /** 日历正在读其余轮次。 */
    val gathering: Boolean = false,
) {
    /** 各轮合并、去重后按日期分组；日期没定的不在日历里。 */
    val byDate: Map<LocalDate, List<Exam>> by lazy {
        byRound.values.flatten()
            .distinctBy { listOf(it.courseName, it.time, it.location, it.seat) }
            .mapNotNull { e -> ExamEvents.dateOf(e)?.let { it to e } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, list) -> list.sortedBy { ExamEvents.hoursOf(it)?.first } }
            .toSortedMap()
    }

    /** 当前显示的是本地快照（含「查到的就是空」）。 */
    val fromCache: Boolean get() = freshness?.cached == true
}

class ExamViewModel : ViewModel() {

    private val repo = ServiceLocator.repo
    private var backgroundJob: Job? = null

    private val _state = MutableStateFlow(ExamUiState())
    val state: StateFlow<ExamUiState> = _state.asStateFlow()

    init { load() }

    fun load(forceRefresh: Boolean = false) {
        backgroundJob?.cancel()
        _state.value = _state.value.copy(loading = true, refreshing = false, error = null, emptyReason = null)
        viewModelScope.launch {
            var rounds = _state.value.rounds
            if (rounds.isEmpty()) {
                when (val r = repo.examRounds(forceRefresh = forceRefresh)) {
                    is Outcome.Ok -> rounds = r.data
                    is Outcome.Empty -> {
                        _state.value = _state.value.copy(
                            loading = false, emptyReason = r.reason, freshness = r.freshness,
                        )
                        if (r.cached) refreshInBackground()
                        return@launch
                    }
                    is Outcome.Error -> {
                        _state.value = _state.value.copy(loading = false, error = r.message)
                        return@launch
                    }
                }
            }
            val target = _state.value.round ?: rounds.firstOrNull()
            if (target == null) {
                _state.value = _state.value.copy(loading = false, emptyReason = "教务系统暂未发布考试安排")
                return@launch
            }
            fetch(rounds, target, forceRefresh)
            if (_state.value.fromCache) refreshInBackground()
        }
    }

    private var gatherJob: Job? = null

    /** 切到日历时把其余轮次也读进来：有快照用快照，没有的向教务要；读到一轮显示一轮。 */
    fun gatherAll() {
        if (gatherJob?.isActive == true) return
        gatherJob = viewModelScope.launch {
            val rounds = _state.value.rounds.ifEmpty { (repo.examRounds() as? Outcome.Ok)?.data.orEmpty() }
            val missing = rounds.filter { it.code !in _state.value.byRound }
            if (missing.isEmpty()) return@launch
            _state.update { it.copy(gathering = true) }
            missing.forEach { r ->
                when (val e = repo.exams(r.code)) {
                    is Outcome.Ok -> keep(r.code, e.data)
                    is Outcome.Empty -> keep(r.code, emptyList())
                    is Outcome.Error -> Unit
                }
            }
            _state.update { it.copy(gathering = false) }
        }
    }

    private fun keep(round: String, exams: List<Exam>) =
        _state.update { it.copy(byRound = it.byRound + (round to exams)) }

    fun selectRound(r: Option) {
        if (r.code == _state.value.round?.code) return
        backgroundJob?.cancel()
        _state.value = _state.value.copy(loading = true, refreshing = false, round = r, error = null, emptyReason = null)
        viewModelScope.launch {
            fetch(_state.value.rounds, r, forceRefresh = false)
            if (_state.value.fromCache) refreshInBackground()
        }
    }

    /**
     * 缓存已经显示出来之后，在后台再向教务要一次。
     * 成功就换成新数据、缓存提示自动消失；失败保持缓存与提示，不打扰用户。
     */
    private fun refreshInBackground() {
        val round = _state.value.round ?: return
        if (backgroundJob?.isActive == true) return
        _state.value = _state.value.copy(refreshing = true)
        backgroundJob = viewModelScope.launch {
            val rounds = (repo.examRounds(forceRefresh = true) as? Outcome.Ok)?.data
                ?.takeIf { it.isNotEmpty() } ?: _state.value.rounds
            when (val e = repo.exams(round.code, forceRefresh = true)) {
                is Outcome.Ok -> _state.update {
                    it.copy(
                        loading = false, refreshing = false, error = null, emptyReason = null,
                        rounds = rounds, round = round, freshness = e.freshness,
                        exams = e.data.sortedBy { x -> x.date ?: "9999" },
                        byRound = it.byRound + (round.code to e.data),
                    )
                }
                is Outcome.Empty -> _state.update {
                    it.copy(
                        refreshing = false, rounds = rounds, exams = emptyList(),
                        emptyReason = e.reason, freshness = e.freshness,
                        byRound = it.byRound + (round.code to emptyList()),
                    )
                }
                // 后台失败不覆盖已经显示的缓存，只把「正在更新」收起来
                is Outcome.Error -> _state.value = _state.value.copy(refreshing = false)
            }
        }
    }

    private suspend fun fetch(rounds: List<Option>, round: Option, forceRefresh: Boolean) {
        val e = repo.exams(round.code, forceRefresh = forceRefresh)
        _state.update {
            val base = it.copy(
                loading = false, refreshing = false, rounds = rounds, round = round,
                error = null, emptyReason = null, exams = emptyList(), freshness = null,
            )
            when (e) {
                is Outcome.Ok -> base.copy(
                    freshness = e.freshness,
                    exams = e.data.sortedBy { x -> x.date ?: "9999" },
                    byRound = it.byRound + (round.code to e.data),
                )
                is Outcome.Empty -> base.copy(
                    emptyReason = e.reason, freshness = e.freshness,
                    byRound = it.byRound + (round.code to emptyList()),
                )
                is Outcome.Error -> base.copy(error = e.message)
            }
        }
    }
}
