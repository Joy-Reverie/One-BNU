package io.github.joyreverie.onebnu.core.di

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import io.github.joyreverie.onebnu.core.net.CasClient
import io.github.joyreverie.onebnu.core.net.Http
import io.github.joyreverie.onebnu.core.net.NetworkDiagnostics
import io.github.joyreverie.onebnu.core.net.OneVpnSso
import io.github.joyreverie.onebnu.core.net.PanSso
import io.github.joyreverie.onebnu.core.net.SessionAuthenticator
import io.github.joyreverie.onebnu.core.net.PortalSso
import io.github.joyreverie.onebnu.core.net.SsoCoordinator
import io.github.joyreverie.onebnu.core.notify.ClassReminder
import io.github.joyreverie.onebnu.core.store.Agenda
import io.github.joyreverie.onebnu.core.store.AppearanceStore
import io.github.joyreverie.onebnu.core.store.Campus
import io.github.joyreverie.onebnu.core.store.CampusStore
import io.github.joyreverie.onebnu.core.store.CreditCategoryStore
import io.github.joyreverie.onebnu.core.store.DeviceIdentity
import io.github.joyreverie.onebnu.core.store.ExamEventStore
import io.github.joyreverie.onebnu.core.store.PersonalEventStore
import io.github.joyreverie.onebnu.core.store.OfflineCache
import io.github.joyreverie.onebnu.core.store.ScheduleCache
import io.github.joyreverie.onebnu.core.store.SecureStore
import io.github.joyreverie.onebnu.core.store.Settings
import io.github.joyreverie.onebnu.data.remote.ZhuhaiCasClient
import io.github.joyreverie.onebnu.data.remote.ZyfwApi
import io.github.joyreverie.onebnu.data.repo.AcademicRepository
import io.github.joyreverie.onebnu.data.repo.SessionRepository
import io.github.joyreverie.onebnu.widget.TodayWidgetProvider
import io.github.joyreverie.onebnu.widget.WidgetState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private class CampusRuntime(
    val campus: Campus,
    val http: Http,
    val auth: SessionAuthenticator,
    val secure: SecureStore,
    val settings: Settings,
    val api: ZyfwApi,
    val scheduleCache: ScheduleCache,
    val offlineCache: OfflineCache,
    val events: PersonalEventStore,
    val examEvents: ExamEventStore,
    val creditCategories: CreditCategoryStore,
    val diagnostics: NetworkDiagnostics,
) {
    // 2026-2027 校历两校区周次一致；珠海也使用同一份官方周次基准。
    val repo = AcademicRepository(
        api,
        auth,
        secure,
        scheduleCache,
        offlineCache,
        useOfficialCalendar = true,
        campus = campus,
        onExams = examEvents::replace,
    )
    val agenda = Agenda(events, examEvents, settings)
    val session = SessionRepository(api, auth, secure, offlineCache)
}

/** 北京、珠海各自拥有完整运行时，不共享认证会话或业务缓存。 */
object ServiceLocator {
    lateinit var app: Context
        private set
    lateinit var campusStore: CampusStore
        private set

    /** 外观（深浅色 + 色系）是应用级偏好，两校区共用同一份。 */
    lateinit var appearance: AppearanceStore
        private set

    private lateinit var runtimes: Map<Campus, CampusRuntime>
    private lateinit var beijingDevice: DeviceIdentity
    private val _activeCampus = MutableStateFlow(Campus.BEIJING)
    val activeCampusFlow: StateFlow<Campus> = _activeCampus.asStateFlow()
    val activeCampus: Campus get() = _activeCampus.value
    private val current: CampusRuntime get() = runtimes.getValue(activeCampus)

    val http: Http get() = current.http
    val auth: SessionAuthenticator get() = current.auth
    /** 旧调用点兼容别名；新代码按校区使用 [auth]。 */
    val cas: SessionAuthenticator get() = current.auth
    val api: ZyfwApi get() = current.api
    val secure: SecureStore get() = current.secure
    val settings: Settings get() = current.settings
    val repo: AcademicRepository get() = current.repo
    val session: SessionRepository get() = current.session
    val diagnostics: NetworkDiagnostics get() = current.diagnostics
    val scheduleCache: ScheduleCache get() = current.scheduleCache
    val offlineCache: OfflineCache get() = current.offlineCache
    val events: PersonalEventStore get() = current.events
    /** 个人日程 + 考试；要展示或提醒时读它，编辑才用 [events]。 */
    val agenda: Agenda get() = current.agenda
    val creditCategories: CreditCategoryStore get() = current.creditCategories
    val device: DeviceIdentity? get() = currentDevice()

    fun init(context: Context) {
        app = context.applicationContext
        campusStore = CampusStore(app)
        beijingDevice = DeviceIdentity(app)
        appearance = AppearanceStore(app) { TodayWidgetProvider.updateAll(app) }

        fun createRuntime(campus: Campus): CampusRuntime {
            val isBeijing = campus == Campus.BEIJING
            val device = if (isBeijing) beijingDevice else null
            val http = Http.create(device, if (isBeijing) "cas.bnu.edu.cn" else "cas.bnuzh.edu.cn")
            val auth: SessionAuthenticator = if (isBeijing) CasClient(http, beijingDevice) else ZhuhaiCasClient(http)
            val secure = SecureStore.create(app, campus)
            val changed = {
                TodayWidgetProvider.updateAll(app)
                ClassReminder.reschedule(app)
            }
            val settings = Settings(app, campus)
            return CampusRuntime(
                campus = campus,
                http = http,
                auth = auth,
                secure = secure,
                settings = settings,
                api = if (isBeijing) {
                    ZyfwApi(
                        http = http,
                        auth = auth,
                        base = ZyfwApi.BASE,
                        proxyBase = OneVpnSso.proxyBase("http", "zyfw.bnu.edu.cn"),
                        preferProxy = { isCellularNetwork(app) },
                    )
                } else {
                    ZyfwApi(http, auth, ZhuhaiCasClient.JWXT_BASE)
                },
                scheduleCache = ScheduleCache(app, campus, changed),
                offlineCache = OfflineCache(app, campus),
                events = PersonalEventStore(app, campus, changed),
                // 没打开「考试加入课程表」时，考试变了也不影响小组件和提醒
                examEvents = ExamEventStore(app, campus) { if (settings.examsInSchedule) changed() },
                creditCategories = CreditCategoryStore(app, campus),
                diagnostics = NetworkDiagnostics(http, campus),
            )
        }

        runtimes = Campus.values().associateWith(::createRuntime)
        _activeCampus.value = campusStore.selected
        ClassReminder.ensureChannel(app)
        if (settings.remindersEnabled) ClassReminder.reschedule(app)
    }

    fun selectCampus(campus: Campus) {
        if (!runtimes.containsKey(campus)) return
        // 两个校区进的是同一个云盘，内嵌页的 Cookie 又是共用的：不作废的话，
        // 切过去以后接着用的是另一个校区那个账号的会话，看到的也是那个账号的文件
        if (campus != activeCampus) expirePanSession()
        _activeCampus.value = campus
        campusStore.selected = campus
        TodayWidgetProvider.updateAll(app)
        ClassReminder.reschedule(app)
    }

    /**
     * 打开或关闭「考试加入课程表」。打开时顺便把各轮考试都查一遍（先用缓存，再向教务要新的），
     * 不必先去考试页逐轮点开；小组件与提醒立即跟着变。之后每次进课表页也会查，见 ScheduleViewModel。
     */
    fun setExamsInSchedule(on: Boolean) {
        current.settings.examsInSchedule = on
        TodayWidgetProvider.updateAll(app)
        ClassReminder.reschedule(app)
        if (on) current.repo.syncExamsInBackground()
    }

    fun signOut(forgetCredentials: Boolean) {
        PortalSso.clear(activeCampus)
        OneVpnSso.reset()
        PanSso.reset()
        // 内嵌页里的会话（门户、教务、OneVPN、师大云盘，以及师大邮箱在网易那边的登录态）一并清掉：
        // 退出登录后不该有任何一处还登着；下次打开网页入口时会从 OkHttp 重新同步
        runCatching { android.webkit.CookieManager.getInstance().removeAllCookies(null) }
        current.auth.logout()
        current.api.invalidate()
        current.repo.resetPrefetch()
        current.session.clear()
        if (forgetCredentials) current.secure.clear()
        WidgetState(app, activeCampus).clear()
        current.scheduleCache.clear()
        current.offlineCache.clear()
        current.examEvents.clear()
        ClassReminder.reschedule(app)
    }

    /** 登录另一个账号前清理上一账号的教务快照与组件数据。 */
    fun clearAcademicData() {
        current.repo.resetPrefetch()
        current.offlineCache.clear()
        current.examEvents.clear()
        current.scheduleCache.clear()
        current.session.clear()
        current.api.invalidate()
        PortalSso.clear(activeCampus)
        // 云盘的会话在内嵌页里一直有效：换了账号还接着用，新账号就会看到上一个账号的文件
        PanSso.reset()
        expirePanSession()
        WidgetState(app, activeCampus).clear()
    }

    /** 让内嵌页里的云盘会话立即失效，其他站点的登录态不动。 */
    private fun expirePanSession() {
        runCatching {
            val cookies = android.webkit.CookieManager.getInstance()
            PanSso.expiredCookies().forEach { cookies.setCookie(PanSso.COOKIE_URL, it) }
            cookies.flush()
        }
    }

    /** 允许已有本地快照在没有 CAS Cookie 时进入主界面。 */
    fun hasOfflineData(): Boolean = current.offlineCache.hasData() || current.scheduleCache.load() != null

    /**
     * 确保当前校区手上有一份可用的 CAS 会话，没有就用已保存的凭据静默重登一次。
     *
     * 首次登录一定会写下离线快照，于是第二次冷启动时「有快照 → 直接进主界面」，
     * 但 CASTGC 早就随进程消失了。不在这里补一次登录的话，教务、数字京师、课程中心
     * 这些网页入口一点就回到统一认证登录页 —— 免登录对回访用户等于失效。
     *
     * 会发网络请求，**只能在 IO 线程调用**。串到 [SsoCoordinator] 的锁上，
     * 避免与正在进行的 SSO 跳转互相覆盖票据。
     */
    fun ensureSession(): Boolean {
        val runtime = current
        if (runtime.auth.hasSession()) return true
        if (!runtime.secure.hasCredentials) return false
        return synchronized(SsoCoordinator.lock) {
            if (runtime.auth.hasSession()) return@synchronized true
            runCatching { runtime.auth.relogin(runtime.secure.username, runtime.secure.password) }
                .getOrDefault(false)
        }
    }

    fun currentDevice(): DeviceIdentity? = if (activeCampus == Campus.BEIJING) beijingDevice else null

    private fun isCellularNetwork(context: Context): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = connectivity.activeNetwork ?: return false
        return connectivity.getNetworkCapabilities(network)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
    }

    /** 当前网络是否为蜂窝数据，供需要把 HTTP 教务页面切到 OneVPN 的 WebView 使用。 */
    fun isCellularNetwork(): Boolean = isCellularNetwork(app)
}
