package io.github.joyreverie.onebnu.core.store

import android.content.Context
import io.github.joyreverie.onebnu.data.model.PeriodMapper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

/**
 * 应用设置。用普通 SharedPreferences 即可 —— 这里不存任何凭据。
 */
class Settings(
    context: Context,
    campus: Campus = Campus.BEIJING,
) {

    private val prefs = context.getSharedPreferences(prefsName(campus), Context.MODE_PRIVATE)

    init {
        migrateReminderSwitches()
    }

    /** 学期第一周的周一。课表算「第几周」全靠它，默认值需要用户按校历确认。 */
    var termStart: LocalDate
        get() = prefs.getString(KEY_TERM_START, null)?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        } ?: DEFAULT_TERM_START
        set(value) { prefs.edit().putString(KEY_TERM_START, value.toString()).apply() }

    val termStartConfigured: Boolean
        get() = prefs.contains(KEY_TERM_START)

    /**
     * 「成绩 → 计算范围」里用户主动排除的课程键。键是哈希值，且设置按校区隔离；
     * 新出现的课程默认纳入，避免成绩更新后要逐门重新勾选。
     */
    var gpaExcludedCourseKeys: Set<String>
        get() = prefs.getStringSet(KEY_GPA_EXCLUDED_COURSES, emptySet()).orEmpty().toSet()
        set(value) { prefs.edit().putStringSet(KEY_GPA_EXCLUDED_COURSES, value.toSet()).apply() }

    /**
     * 成绩页看的是「总览」表格还是「明细」卡片。默认总览 —— 一屏能扫完一整个学期，
     * 要看成绩构成再切到明细。跨启动记住用户上次选的那个。
     */
    var gradeOverviewMode: Boolean
        get() = prefs.getBoolean(KEY_GRADE_OVERVIEW, true)
        set(value) { prefs.edit().putBoolean(KEY_GRADE_OVERVIEW, value).apply() }

    private val _periodTimes = MutableStateFlow(storedPeriodTimes())

    /**
     * 节次作息时间，"HH:mm-HH:mm" 共 12 节。默认是学校统一作息，可在设置里逐节改
     * （校区、院系、实验课的作息并不总是一致）。课表刻度、日程定位、提醒、小组件都按这份算。
     */
    val periodTimes: List<String> get() = _periodTimes.value

    /** 以流的形式暴露：设置里改完，课表与首页立即跟着变，不必重新加载课表。 */
    val periodTimesFlow: StateFlow<List<String>> get() = _periodTimes

    val periodTimesCustomized: Boolean get() = _periodTimes.value != PERIOD_TIMES

    /** 存一份新的作息。不合法（节数不对、格式错、顺序颠倒）就原样不动并返回 false。 */
    fun setPeriodTimes(value: List<String>): Boolean {
        if (value.size != PERIOD_TIMES.size || PeriodMapper.validate(value) != null) return false
        prefs.edit().putString(KEY_PERIODS, value.joinToString(PERIOD_SEP)).apply()
        _periodTimes.value = value
        return true
    }

    fun resetPeriodTimes() {
        prefs.edit().remove(KEY_PERIODS).apply()
        _periodTimes.value = PERIOD_TIMES
    }

    /** 存过的自定义作息；键不存在或存的内容不合法（换过默认作息、被改坏）都退回默认。 */
    private fun storedPeriodTimes(): List<String> =
        prefs.getString(KEY_PERIODS, null)
            ?.split(PERIOD_SEP)
            ?.takeIf { it.size == PERIOD_TIMES.size && PeriodMapper.validate(it) == null }
            ?: PERIOD_TIMES

    /** 联网启动时自动检查更新。 */
    var autoCheckUpdates: Boolean
        get() = prefs.getBoolean(KEY_AUTO_UPDATE, true)
        set(value) { prefs.edit().putBoolean(KEY_AUTO_UPDATE, value).apply() }

    /** 是否在进入应用时要求生物识别 / 设备锁验证。 */
    var requireUnlock: Boolean
        get() = prefs.getBoolean(KEY_LOCK, false)
        set(value) { prefs.edit().putBoolean(KEY_LOCK, value).apply() }

    /** 课表网格的双指缩放倍数，跨启动记住。 */
    var scheduleZoom: Float
        get() = prefs.getFloat(KEY_SCHEDULE_ZOOM, 1f)
        set(value) { prefs.edit().putFloat(KEY_SCHEDULE_ZOOM, value).apply() }

    /** 教室页上次查看的教学楼名；课表猜不中楼时的默认落点。 */
    var classroomLastBuilding: String?
        get() = prefs.getString(KEY_CLASSROOM_LAST_BUILDING, null)
        set(value) { prefs.edit().putString(KEY_CLASSROOM_LAST_BUILDING, value).apply() }

    private val _showOtherWeeks = MutableStateFlow(prefs.getBoolean(KEY_SHOW_OTHER_WEEKS, false))

    /**
     * 课表网格是否把这一周不上、排在别的周的课也画出来。画出来的洗淡、描虚线并标「非本周」，
     * 只填本周真正空着的位置。默认关：老用户看到的网格保持原样。
     */
    var showOtherWeeks: Boolean
        get() = _showOtherWeeks.value
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_OTHER_WEEKS, value).apply()
            _showOtherWeeks.value = value
        }

    /** 以流的形式暴露：设置里一切换，课表页立即跟着变。 */
    val showOtherWeeksFlow: StateFlow<Boolean> get() = _showOtherWeeks

    private val _examsInSchedule = MutableStateFlow(prefs.getBoolean(KEY_EXAMS_IN_SCHEDULE, false))

    /** 考试自动加入课程表：课表、首页、小组件与日程提醒都会带上考试。默认关。 */
    var examsInSchedule: Boolean
        get() = _examsInSchedule.value
        set(value) {
            prefs.edit().putBoolean(KEY_EXAMS_IN_SCHEDULE, value).apply()
            _examsInSchedule.value = value
        }

    val examsInScheduleFlow: StateFlow<Boolean> get() = _examsInSchedule

    private val _pinnedServiceEntries =
        MutableStateFlow(prefs.getStringSet(KEY_PINNED_SERVICE_ENTRIES, null)?.toSet())

    /**
     * 首页「校园服务」默认展示的入口（入口的稳定键），其余的折叠在宫格下方的箭头后面。
     * null 表示用户没改过：按首页顺序排满收起时的那几行（手机竖屏三行、平板和横屏两行），见 `effectivePinned`。
     * 以流的形式暴露：设置里一勾选，首页立即跟着变。
     */
    val pinnedServiceEntriesFlow: StateFlow<Set<String>?> get() = _pinnedServiceEntries

    fun setPinnedServiceEntries(keys: Set<String>) {
        prefs.edit().putStringSet(KEY_PINNED_SERVICE_ENTRIES, keys).apply()
        _pinnedServiceEntries.value = keys
    }

    fun resetServiceEntries() {
        prefs.edit().remove(KEY_PINNED_SERVICE_ENTRIES).apply()
        _pinnedServiceEntries.value = null
    }

    /** 上课提醒开关。与「日程提醒」平级，各自独立。 */
    var remindClasses: Boolean
        get() = prefs.getBoolean(KEY_REMIND_CLASSES, false)
        set(value) { prefs.edit().putBoolean(KEY_REMIND_CLASSES, value).apply() }

    /** 日程提醒开关。 */
    var remindEvents: Boolean
        get() = prefs.getBoolean(KEY_REMIND_EVENTS, false)
        set(value) { prefs.edit().putBoolean(KEY_REMIND_EVENTS, value).apply() }

    /** 有一类要提醒就得登记闹钟；两类都关掉才是彻底关闭。 */
    val remindersEnabled: Boolean get() = remindClasses || remindEvents

    /**
     * 1.9.3 之前「上课提醒」是总开关、「日程也提醒」挂在它下面；现在两者平级。
     * 迁移一次：课程 = 原总开关，日程 = 原总开关且原子开关 —— 用户此前实际收到哪几类提醒，迁移后就是哪几类。
     */
    private fun migrateReminderSwitches() {
        if (prefs.contains(KEY_REMIND_CLASSES)) return
        val master = prefs.getBoolean(KEY_LEGACY_REMIND, false)
        val events = prefs.getBoolean(KEY_LEGACY_REMIND_EVENTS, true)
        prefs.edit()
            .putBoolean(KEY_REMIND_CLASSES, master)
            .putBoolean(KEY_REMIND_EVENTS, master && events)
            .apply()
    }

    /**
     * 已经提醒过、但还没开始的事项开始时刻（epoch 毫秒）。
     *
     * 只用来防止「提醒时刻已过、立刻提醒」的事项在每次重排时被反复提醒，所以记的是**集合**
     * 而不是一条高水位线：高水位会把水位线之前新加的日程永久挡掉（提前 60 分钟时，
     * 10:00 的课提醒过以后，新加的 09:45 日程就再也提醒不了），系统时间回拨时更是全军覆没。
     * 读的时候顺手丢掉已经过去的时刻，集合不会无限增长。
     */
    fun remindedStarts(now: Long = System.currentTimeMillis()): Set<Long> =
        storedRemindedStarts().filter { it > now }.toSet()

    /**
     * 记下这一刻已经送达；这一刻之前已经记过就返回 false。
     * 返回值同时用作幂等守卫：系统偶尔会把同一条广播送两次，不能让它响两遍。
     */
    fun markReminded(startMillis: Long, now: Long = System.currentTimeMillis()): Boolean {
        val stored = storedRemindedStarts()
        if (startMillis in stored) return false
        val kept = stored.filter { it > now - REMIND_RETAIN_MILLIS } + startMillis
        prefs.edit().putStringSet(KEY_REMIND_DONE_SET, kept.map(Long::toString).toSet()).apply()
        return true
    }

    private fun storedRemindedStarts(): Set<Long> =
        prefs.getStringSet(KEY_REMIND_DONE_SET, emptySet()).orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()

    /** 提醒的送达方式：通知或闹钟。 */
    var reminderStyle: ReminderStyle
        get() = runCatching { ReminderStyle.valueOf(prefs.getString(KEY_REMIND_STYLE, null) ?: "") }
            .getOrDefault(ReminderStyle.NOTIFICATION)
        set(value) { prefs.edit().putString(KEY_REMIND_STYLE, value.name).apply() }

    /** 上课前提前多少分钟提醒，1～120。 */
    var reminderLeadMinutes: Int
        get() = prefs.getInt(KEY_REMIND_LEAD, 10).coerceIn(1, 120)
        set(value) { prefs.edit().putInt(KEY_REMIND_LEAD, value.coerceIn(1, 120)).apply() }

    companion object {
        /** 设置按校区分文件保存；外观例外，见 [AppearanceStore]。 */
        fun prefsName(campus: Campus): String =
            if (campus == Campus.BEIJING) "onebnu_settings" else "onebnu_settings_${campus.storageKey}"

        private const val KEY_TERM_START = "term_start"
        private const val KEY_GPA_EXCLUDED_COURSES = "gpa_excluded_course_keys"
        private const val KEY_GRADE_OVERVIEW = "grade_overview_mode"
        private const val KEY_LOCK = "require_unlock"
        private const val KEY_SCHEDULE_ZOOM = "schedule_zoom"
        private const val KEY_CLASSROOM_LAST_BUILDING = "classroom_last_building"
        private const val KEY_EXAMS_IN_SCHEDULE = "schedule_include_exams"
        private const val KEY_SHOW_OTHER_WEEKS = "schedule_show_other_weeks"
        private const val KEY_PINNED_SERVICE_ENTRIES = "home_pinned_service_entries"
        private const val KEY_REMIND_CLASSES = "remind_classes"
        private const val KEY_REMIND_EVENTS = "remind_events"
        private const val KEY_REMIND_LEAD = "reminder_lead_minutes"
        private const val KEY_REMIND_STYLE = "reminder_style"
        private const val KEY_REMIND_DONE_SET = "reminder_delivered_starts"

        /** 已送达记录保留多久：够挡住重复广播即可，不必留着过期的时刻。 */
        private const val REMIND_RETAIN_MILLIS = 6 * 60 * 60 * 1000L
        private const val KEY_AUTO_UPDATE = "auto_check_updates"
        private const val KEY_PERIODS = "period_times"
        private const val PERIOD_SEP = "|"

        /** 1.9.3 及更早的两个提醒键，只在迁移时读一次。 */
        private const val KEY_LEGACY_REMIND = "reminders_enabled"
        private const val KEY_LEGACY_REMIND_EVENTS = "reminder_events"

        /**
         * 2026-2027 学年秋季学期第一周周一，取自学校校历。
         */
        val DEFAULT_TERM_START: LocalDate = LocalDate.of(2026, 9, 7)

        /**
         * 学校统一作息，每节 45 分钟，也是自定义作息的出发点：
         * 上午 8:00 起，2-3 节之间 20 分钟大课间，其余 10 分钟；
         * 下午 13:30 起，同样的间隔安排；晚上 18:00 起，间隔一律 10 分钟。
         */
        val PERIOD_TIMES: List<String> = buildPeriods()

        private fun buildPeriods(): List<String> {
            // 每段的起始时刻，以及该段内「上一节结束到下一节开始」的间隔
            val blocks = listOf(
                Triple(8 * 60, 4, listOf(10, 20, 10)),        // 上午 1-4 节
                Triple(13 * 60 + 30, 4, listOf(10, 20, 10)),  // 下午 5-8 节
                Triple(18 * 60, 4, listOf(10, 10, 10)),       // 晚上 9-12 节
            )
            val out = mutableListOf<String>()
            for ((start, count, gaps) in blocks) {
                var t = start
                repeat(count) { i ->
                    out += "${hhmm(t)}-${hhmm(t + LESSON_MINUTES)}"
                    t += LESSON_MINUTES + gaps.getOrElse(i) { 0 }
                }
            }
            return out
        }

        private const val LESSON_MINUTES = 45

        private fun hhmm(m: Int) = "%02d:%02d".format(m / 60, m % 60)
    }
}
