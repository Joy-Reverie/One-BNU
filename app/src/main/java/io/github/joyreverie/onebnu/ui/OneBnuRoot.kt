package io.github.joyreverie.onebnu.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import io.github.joyreverie.onebnu.ui.components.CircleTabButton
import io.github.joyreverie.onebnu.ui.theme.LocalAccents
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.joyreverie.onebnu.core.di.ServiceLocator
import io.github.joyreverie.onebnu.core.net.MailSso
import io.github.joyreverie.onebnu.core.net.PanSso
import io.github.joyreverie.onebnu.core.net.SsoWarmup
import io.github.joyreverie.onebnu.core.store.Campus
import io.github.joyreverie.onebnu.ui.campus.CalendarScreen
import io.github.joyreverie.onebnu.ui.diagnostics.DiagnosticsScreen
import io.github.joyreverie.onebnu.ui.campus.CampusMapScreen
import io.github.joyreverie.onebnu.ui.campus.ContactsScreen
import io.github.joyreverie.onebnu.ui.classroom.ClassroomScreen
import io.github.joyreverie.onebnu.ui.exam.ExamScreen
import io.github.joyreverie.onebnu.ui.grade.GradeScreen
import io.github.joyreverie.onebnu.ui.home.HomeScreen
import io.github.joyreverie.onebnu.ui.info.InfoScreen
import io.github.joyreverie.onebnu.ui.login.LoginScreen
import io.github.joyreverie.onebnu.ui.profile.CreditsScreen
import io.github.joyreverie.onebnu.ui.profile.CultivationPlanScreen
import io.github.joyreverie.onebnu.ui.profile.ProfileScreen
import io.github.joyreverie.onebnu.ui.profile.StudentInfoScreen
import io.github.joyreverie.onebnu.ui.schedule.ScheduleScreen
import io.github.joyreverie.onebnu.ui.settings.ServiceEntriesScreen
import io.github.joyreverie.onebnu.ui.settings.SettingsScreen
import io.github.joyreverie.onebnu.ui.theme.LocalScreenInfo
import io.github.joyreverie.onebnu.ui.theme.OneBnuTheme
import io.github.joyreverie.onebnu.ui.theme.ProvideScreenInfo
import io.github.joyreverie.onebnu.ui.update.AutoUpdatePrompt
import io.github.joyreverie.onebnu.ui.update.WhatsNewPrompt
import io.github.joyreverie.onebnu.ui.announcement.AnnouncementPrompt
import io.github.joyreverie.onebnu.ui.announcement.AnnouncementHistoryScreen
import io.github.joyreverie.onebnu.ui.web.WebScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import io.github.joyreverie.onebnu.ui.components.OfflineBanner
import io.github.joyreverie.onebnu.ui.glass.ChromeInsets
import io.github.joyreverie.onebnu.ui.glass.EdgeFade
import io.github.joyreverie.onebnu.ui.glass.HighRefreshEffect
import io.github.joyreverie.onebnu.ui.glass.GLASS_TAB_BAR_SPACE
import io.github.joyreverie.onebnu.ui.glass.GLASS_TAB_RAIL_SPACE
import io.github.joyreverie.onebnu.ui.glass.GlassTab
import io.github.joyreverie.onebnu.ui.glass.GlassTabBar
import io.github.joyreverie.onebnu.ui.glass.LocalChrome
import io.github.joyreverie.onebnu.ui.glass.LocalGlass
import io.github.joyreverie.onebnu.ui.glass.LocalSystemBarsHandled
import io.github.joyreverie.onebnu.ui.glass.appBackground
import io.github.joyreverie.onebnu.ui.glass.backdropSource
import io.github.joyreverie.onebnu.ui.glass.rememberBackdrop
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.LocalContentColor

object Routes {
    const val LOGIN = "login"
    const val HOME = "home"
    const val SCHEDULE = "schedule"
    const val GRADE = "grade"
    const val PROFILE = "profile"

    const val EXAM = "exam"
    const val CLASSROOM = "classroom"
    const val CALENDAR = "calendar"
    const val PHONE = "phone"
    const val MAP = "map"
    const val SETTINGS = "settings"
    const val STUDENT_INFO = "student_info"
    const val CULTIVATION_PLAN = "cultivation_plan"
    const val CREDITS = "credits"
    const val DIAGNOSTICS = "diagnostics"
    const val INFO = "info"
    const val ANNOUNCEMENT_HISTORY = "announcement_history"
    const val WEB = "web"
    const val PORTAL_WEB = "portal_web"
    const val ONEVPN_WEB = "onevpn_web"

    /** 师大邮箱：不是普通网页地址，页内先向门户要一条一次性免密链接。 */
    const val MAIL = "mail"

    /** 师大云盘：页内先用已保存的账号替网盘登录，再打开网盘手机版。 */
    const val PAN = "pan"

    /** 设置 → 校园服务：勾选首页显示哪些入口。 */
    const val SERVICE_ENTRIES = "service_entries"

    fun web(title: String, url: String, sso: Boolean): String {
        val t = android.net.Uri.encode(title)
        val u = android.net.Uri.encode(url)
        return "$WEB/$t/$u/$sso"
    }

    /** 数字京师专用电脑端入口；只影响校园服务里的北京门户按钮。 */
    fun portalWeb(title: String, url: String, sso: Boolean): String {
        val t = android.net.Uri.encode(title)
        val u = android.net.Uri.encode(url)
        return "$PORTAL_WEB/$t/$u/$sso"
    }

    /** 课程中心专用：OneVPN 的可信 CAS 中转使用当前北京 CAS 会话，不向网页传递密码。 */
    fun oneVpnWeb(title: String, url: String): String {
        val t = android.net.Uri.encode(title)
        val u = android.net.Uri.encode(url)
        return "$ONEVPN_WEB/$t/$u"
    }
}

/** [icon] 是未选中时的线框图标，[selectedIcon] 是选中时放在实心圆里的实心图标。 */
internal data class Tab(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

/** NavigationRail 的标准宽度，用于把可用宽度从屏宽里扣掉；玻璃侧栏用 [GLASS_TAB_RAIL_SPACE]。 */
private const val RAIL_WIDTH = 80

/**
 * 手机底部导航栏的高度（不含系统手势区），页签在这段里上下居中；提醒浮层需要停在它上方。
 * 小米等隐藏手势条的全面屏几乎不给底部 inset，所以这段本身要留足上下空白，页签才不会贴着屏幕下沿。
 */
private val BOTTOM_NAV_HEIGHT = 84.dp

private val TABS = listOf(
    Tab(Routes.HOME, "首页", Icons.Outlined.Home, Icons.Filled.Home),
    Tab(Routes.SCHEDULE, "课表", Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    Tab(Routes.GRADE, "成绩", Icons.Outlined.School, Icons.Filled.School),
    Tab(Routes.PROFILE, "我的", Icons.Outlined.Person, Icons.Filled.Person),
)

private val GLASS_TABS = TABS.map { GlassTab(it.label, it.icon, it.selectedIcon) }

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun OneBnuRoot(windowSizeClass: WindowSizeClass) {
    OneBnuTheme {
        HighRefreshEffect()
        ProvideScreenInfo(windowSizeClass) {
            val activeCampus by ServiceLocator.activeCampusFlow.collectAsState()
            val screen = LocalScreenInfo.current
            val context = LocalContext.current
            val nav = rememberNavController()
            // rememberSaveable：旋转导致 Activity 重建时不要退回登录页
            var loggedIn by rememberSaveable {
                mutableStateOf(ServiceLocator.auth.hasSession() || ServiceLocator.hasOfflineData())
            }
            var networkAvailable by remember { mutableStateOf(hasInternet(context)) }

            LaunchedEffect(Unit) {
                while (isActive) {
                    networkAvailable = hasInternet(context)
                    delay(2_000)
                }
            }

            // 冷启动时如果只剩离线快照（CASTGC 随进程消失了），先用已保存的凭据静默重登，
            // 否则网页入口一点就回到统一认证登录页。重登失败也不拦人：离线内容照常可看。
            LaunchedEffect(loggedIn, activeCampus) {
                if (loggedIn) {
                    withContext(Dispatchers.IO) {
                        if (ServiceLocator.ensureSession()) {
                            SsoWarmup.warm(ServiceLocator.http, ServiceLocator.auth, activeCampus)
                            ServiceLocator.repo.prefetchBasicDataInBackground()
                        }
                    }
                }
            }

            // rememberSaveable 可能恢复上次的「登录页」状态；已有离线快照时，
            // 启动后重新判定一次，确保断网仍能进入基本功能。
            LaunchedEffect(activeCampus) {
                if (ServiceLocator.auth.hasSession() || ServiceLocator.hasOfflineData()) {
                    loggedIn = true
                    if (nav.currentBackStackEntry?.destination?.route == Routes.LOGIN) {
                        nav.navigate(Routes.HOME) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    }
                }
            }

            val backStack by nav.currentBackStackEntryAsState()
            val current = backStack?.destination?.route
            val showNav = current in TABS.map { it.route }

            val onTab: (Tab) -> Unit = { tab ->
                if (current != tab.route) {
                    nav.navigate(tab.route) {
                        popUpTo(Routes.HOME) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }

            // 四个页签自己给底栏留位置，不再由外层按「底栏在不在」动态加内边距：
            // 否则从首页打开网页等详情页时底栏一消失，正在淡出的首页瞬间变高、滚动位置被夹回去，看着像先跳一下再开页面。
            val glass = LocalGlass.current != null
            // 玻璃侧栏与底栏一样浮在页面上，由页签自己让出左边
            val glassRail = glass && screen.useNavRail
            val navHeight = if (glass) GLASS_TAB_BAR_SPACE else BOTTOM_NAV_HEIGHT
            val tabBarSpace = if (screen.useNavRail) {
                // 玻璃风格没有实色底，内容停在手势条上方会被切出一道硬边，让它滚到屏幕底
                if (glass) WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding() else 0.dp
            } else navHeight + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            // 玻璃底栏要折射从它底下滚过的页面；经典风格与老系统下为 null，页面照常直接画
            val backdrop = rememberBackdrop()

            val graph: @Composable (Modifier) -> Unit = { mod ->
                NavHost(
                    navController = nav,
                    startDestination = if (loggedIn) Routes.HOME else Routes.LOGIN,
                    modifier = mod,
                    // 玻璃风格的页面本身是透明的，共用底下的柔光；默认 0.7 秒的交叉淡化会让两页文字叠在一起，
                    // 改成旧页先快速退场、新页再接上。经典风格保持默认
                    enterTransition = { if (glass) fadeIn(tween(240, delayMillis = 70)) else fadeIn(tween(700)) },
                    exitTransition = { if (glass) fadeOut(tween(110)) else fadeOut(tween(700)) },
                ) {
                    composable(Routes.LOGIN) {
                        LoginScreen(
                            onDiagnostics = { nav.navigate(Routes.DIAGNOSTICS) },
                        onLoggedIn = {
                            loggedIn = true
                            nav.navigate(Routes.HOME) {
                                popUpTo(Routes.LOGIN) { inclusive = true }
                                }
                            },
                        )
                    }
                    composable(Routes.HOME) { TabPage(tabBarSpace, glassRail) { HomeScreen(nav) } }
                    composable(Routes.SCHEDULE) { TabPage(tabBarSpace, glassRail) { ScheduleScreen() } }
                    composable(Routes.GRADE) { TabPage(tabBarSpace, glassRail) { GradeScreen() } }
                    composable(Routes.PROFILE) {
                        TabPage(tabBarSpace, glassRail) {
                            ProfileScreen(
                                nav = nav,
                                onSignedOut = {
                                    loggedIn = false
                                    nav.navigate(Routes.LOGIN) { popUpTo(0) }
                                },
                            )
                        }
                    }
                    detailRoutes(nav, activeCampus)
                }
            }

            Box(Modifier.fillMaxSize()) {
                // 宽屏 / 横屏用侧边导航：横屏时底部栏会吃掉本就紧张的高度。
                // 这条分支没有 Scaffold，背景要自己铺，否则会透出系统窗口底色（深色模式下就是一片白）。
                // 玻璃风格不走这里：侧栏浮在同一棵树上，进出详情页时页面不重建、侧栏滑出滑回，和竖屏一致。
                if (showNav && screen.useNavRail && !glass) {
                    Row(Modifier.fillMaxSize().appBackground()) {
                        NavigationRail(
                            modifier = Modifier.windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Start + WindowInsetsSides.Vertical,
                                ),
                            ),
                        ) {
                            Spacer(Modifier.weight(1f))
                            TABS.forEach { tab ->
                                CircleTabButton(
                                    tab.icon,
                                    tab.selectedIcon,
                                    tab.label,
                                    selected = current == tab.route,
                                    onClick = { onTab(tab) },
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                        }
                        // 侧栏分支没有 Scaffold，必须自己做状态栏 / 手势区避让；
                        // 同时把可用宽度告诉下游，限宽居中才不会被侧栏顶偏。
                        CompositionLocalProvider(
                            LocalScreenInfo provides screen.shrunkBy(RAIL_WIDTH),
                            LocalSystemBarsHandled provides true,
                        ) {
                            graph(
                                Modifier
                                    .weight(1f)
                                    .windowInsetsPadding(
                                        WindowInsets.safeDrawing.only(
                                            WindowInsetsSides.End + WindowInsetsSides.Vertical,
                                        ),
                                    ),
                            )
                        }
                    }
                } else {
                    Box(Modifier.fillMaxSize().appBackground()) {
                        // 详情页没有底栏，不录画面；网页也就不会被画进玻璃里
                        // 侧栏底下没有内容经过，也不用录
                        graph(Modifier.fillMaxSize().backdropSource(backdrop.takeIf { showNav && !glassRail }))
                        if (glass && showNav && !glassRail) {
                            EdgeFade(tabBarSpace + 14.dp, top = false, Modifier.align(Alignment.BottomCenter))
                        }
                        if (glassRail) {
                            AnimatedVisibility(
                                visible = showNav,
                                modifier = Modifier.align(Alignment.CenterStart),
                                enter = slideInHorizontally(tween(260)) { -it } + fadeIn(tween(260)),
                                exit = slideOutHorizontally(tween(220)) { -it } + fadeOut(tween(220)),
                            ) {
                                GlassTabBar(
                                    tabs = GLASS_TABS,
                                    selectedIndex = TABS.indexOfFirst { it.route == current },
                                    onSelect = { onTab(TABS[it]) },
                                    backdrop = null,
                                    modifier = Modifier.windowInsetsPadding(
                                        WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical),
                                    ),
                                    vertical = true,
                                )
                            }
                        } else {
                            // 底栏浮在页面之上；进出详情页时滑出 / 滑回，不改变下面页面的尺寸
                            AnimatedVisibility(
                                visible = showNav,
                                modifier = Modifier.align(Alignment.BottomCenter),
                                enter = slideInVertically(tween(260)) { it } + fadeIn(tween(260)),
                                exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(220)),
                            ) {
                                if (glass) {
                                    GlassTabBar(
                                        tabs = GLASS_TABS,
                                        selectedIndex = TABS.indexOfFirst { it.route == current },
                                        onSelect = { onTab(TABS[it]) },
                                        backdrop = backdrop.takeIf { showNav },
                                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                                    )
                                } else {
                                    CircleTabBar(current, onTab)
                                }
                            }
                        }
                    }
                }

                if (loggedIn && !networkAvailable) {
                    OfflineBanner(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                            // 底部导航栏属于同一个根 Box，额外留出它的高度，
                            // 这样提醒会落在导航栏上方的空白处；导航栏模式切到侧栏时不需要这段偏移。
                            .padding(
                                bottom = if (showNav && !screen.useNavRail) navHeight else 0.dp,
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            // 启动时联网自动检查更新（设置里可关）；对话框浮在任何页面之上
            AutoUpdatePrompt()
            AnnouncementPrompt()
            // 更新后推荐一次新功能；登录页和详情页上不打扰
            if (loggedIn && showNav) WhatsNewPrompt()
        }
    }
}

/**
 * 手机底部导航：四枚只有图标的圆形页签均匀排开、上下居中，白底、顶上一道细线和内容分开。
 * 系统手势区的高度另算、垫在下面，页签始终在手势条上方那一段里居中。
 */
@Composable
private fun CircleTabBar(current: String?, onTab: (Tab) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        val hairline = LocalAccents.current.hairline
        Row(
            Modifier
                .fillMaxWidth()
                .drawBehind { drawRect(hairline, size = Size(size.width, 1.dp.toPx())) }
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(BOTTOM_NAV_HEIGHT),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TABS.forEach { tab ->
                CircleTabButton(
                    tab.icon,
                    tab.selectedIcon,
                    tab.label,
                    selected = current == tab.route,
                    onClick = { onTab(tab) },
                )
            }
        }
    }
}

/**
 * 页签页面：底部留出底栏的高度，内容不被浮在上面的底栏挡住。
 * 玻璃风格里内容要从底栏底下滚过去，高度改经 [LocalChrome] 交给页面自己加进滚动区的内边距。
 * [rail]：左侧浮着玻璃侧栏，让出它的宽度，并把剩下的可用宽度告诉下游，限宽居中才不会被顶偏。
 */
@Composable
private fun TabPage(bottom: Dp, rail: Boolean, content: @Composable () -> Unit) {
    if (LocalGlass.current == null) {
        Box(Modifier.fillMaxSize().padding(bottom = bottom)) { content() }
        return
    }
    val statusBar = if (LocalSystemBarsHandled.current) 0.dp
    else WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val screen = LocalScreenInfo.current
    CompositionLocalProvider(
        LocalChrome provides ChromeInsets(top = statusBar, bottom = bottom),
        LocalContentColor provides MaterialTheme.colorScheme.onBackground,
        LocalScreenInfo provides if (rail) screen.shrunkBy(GLASS_TAB_RAIL_SPACE.value.toInt()) else screen,
    ) {
        Box(
            if (rail) {
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .padding(start = GLASS_TAB_RAIL_SPACE)
            } else {
                Modifier.fillMaxSize()
            },
        ) {
            content()
            // 没有顶栏的页面（首页、我的）滚到状态栏底下时渐隐，不和时间、电量叠在一起
            if (statusBar > 0.dp) EdgeFade(statusBar + 10.dp, top = true)
        }
    }
}

private fun hasInternet(context: android.content.Context): Boolean {
    val connectivity = context.getSystemService(android.net.ConnectivityManager::class.java) ?: return false
    val network = connectivity.activeNetwork ?: return false
    return connectivity.getNetworkCapabilities(network)
        ?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}

private fun NavGraphBuilder.detailRoutes(nav: NavHostController, campus: Campus) {
    composable(Routes.EXAM) { ExamScreen(onBack = { nav.popBackStack() }) }
    composable(Routes.CLASSROOM) { ClassroomScreen(onBack = { nav.popBackStack() }) }
    composable(Routes.CALENDAR) { CalendarScreen(onBack = { nav.popBackStack() }) }
    if (campus == Campus.BEIJING) {
        composable(Routes.PHONE) { ContactsScreen(onBack = { nav.popBackStack() }) }
        composable(Routes.MAP) { CampusMapScreen(onBack = { nav.popBackStack() }) }
    }
    composable(Routes.SETTINGS) {
        SettingsScreen(
            onBack = { nav.popBackStack() },
            onDiagnostics = { nav.navigate(Routes.DIAGNOSTICS) },
            onServiceEntries = { nav.navigate(Routes.SERVICE_ENTRIES) },
        )
    }
    composable(Routes.SERVICE_ENTRIES) { ServiceEntriesScreen(onBack = { nav.popBackStack() }) }
    composable(Routes.INFO) { InfoScreen(onBack = { nav.popBackStack() }) }
    composable(Routes.ANNOUNCEMENT_HISTORY) { AnnouncementHistoryScreen(onBack = { nav.popBackStack() }) }
    composable(Routes.STUDENT_INFO) { StudentInfoScreen(onBack = { nav.popBackStack() }) }
    composable(Routes.CULTIVATION_PLAN) {
        CultivationPlanScreen(
            onBack = { nav.popBackStack() },
            onOpenOfficialPage = { title, url -> nav.navigate(Routes.oneVpnWeb(title, url)) },
        )
    }
    composable(Routes.CREDITS) { CreditsScreen(onBack = { nav.popBackStack() }) }
    composable(Routes.DIAGNOSTICS) { DiagnosticsScreen(onBack = { nav.popBackStack() }) }
    composable("${Routes.WEB}/{title}/{url}/{sso}") { entry ->
        WebScreen(
            title = android.net.Uri.decode(entry.arguments?.getString("title").orEmpty()),
            url = android.net.Uri.decode(entry.arguments?.getString("url").orEmpty()),
            useSso = entry.arguments?.getString("sso") == "true",
            onBack = { nav.popBackStack() },
        )
    }
    composable("${Routes.PORTAL_WEB}/{title}/{url}/{sso}") { entry ->
        WebScreen(
            title = android.net.Uri.decode(entry.arguments?.getString("title").orEmpty()),
            url = android.net.Uri.decode(entry.arguments?.getString("url").orEmpty()),
            useSso = entry.arguments?.getString("sso") == "true",
            desktopMode = true,
            onBack = { nav.popBackStack() },
        )
    }
    composable(Routes.MAIL) {
        WebScreen(
            title = "师大邮箱",
            url = MailSso.FALLBACK,
            useSso = false,
            mailMode = true,
            onBack = { nav.popBackStack() },
        )
    }
    composable(Routes.PAN) {
        WebScreen(
            title = "师大云盘",
            url = PanSso.H5,
            useSso = false,
            panMode = true,
            onBack = { nav.popBackStack() },
        )
    }
    composable("${Routes.ONEVPN_WEB}/{title}/{url}") { entry ->
        WebScreen(
            title = android.net.Uri.decode(entry.arguments?.getString("title").orEmpty()),
            url = android.net.Uri.decode(entry.arguments?.getString("url").orEmpty()),
            useSso = false,
            useOneVpnSso = true,
            onBack = { nav.popBackStack() },
        )
    }
}
