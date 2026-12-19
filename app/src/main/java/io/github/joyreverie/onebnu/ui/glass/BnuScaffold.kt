package io.github.joyreverie.onebnu.ui.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 悬浮栏占掉的上下空间。玻璃风格里内容从栏底下穿过，不能再靠外层内边距让位，
 * 改由滚动内容自己把它加进 contentPadding（`listPadding()` 已经带上了）。经典风格下恒为零。
 */
@Immutable
data class ChromeInsets(val top: Dp = 0.dp, val bottom: Dp = 0.dp)

val LocalChrome = compositionLocalOf { ChromeInsets() }

/**
 * 页面四周的系统栏是否已经由外层让过。侧边导航的布局会先整体避开状态栏与手势区，
 * 里面的页面再按系统值算一遍就会多空出一截。
 */
val LocalSystemBarsHandled = compositionLocalOf { false }

/** 玻璃顶栏里控件的高度，也是圆形返回键的直径。 */
internal val BAR_ITEM = 44.dp
private val BAR_HEIGHT = 56.dp

/**
 * 带顶栏的页面骨架。经典风格就是 Material 的 Scaffold + TopAppBar，与原来一致；
 * 玻璃风格换成悬浮的圆形返回键和一枚装操作按钮的胶囊，正文可以从它们底下滚过去。
 *
 * [underTop] / [underBottom]：正文是不是自己处理上 / 下的避让（滚动列表用 `listPadding()` 或
 * [LocalChrome]）。为 false 时照旧通过 [content] 的内边距让位，适合网页、地图这类不滚动的内容。
 * [barColor] 只给经典风格的顶栏换底色。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BnuScaffold(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    floatingActionButton: (@Composable () -> Unit)? = null,
    snackbarHost: @Composable () -> Unit = {},
    barColor: Color? = null,
    underTop: Boolean = false,
    underBottom: Boolean = underTop,
    content: @Composable (PaddingValues) -> Unit,
) {
    if (LocalGlass.current == null) {
        Scaffold(
            modifier = modifier,
            topBar = {
                TopAppBar(
                    title = title,
                    navigationIcon = { if (onBack != null) BackButton(onBack) },
                    actions = { actions?.invoke(this) },
                    colors = if (barColor != null) TopAppBarDefaults.topAppBarColors(containerColor = barColor)
                    else TopAppBarDefaults.topAppBarColors(),
                )
            },
            floatingActionButton = { floatingActionButton?.invoke() },
            snackbarHost = snackbarHost,
            content = content,
        )
        return
    }

    val handled = LocalSystemBarsHandled.current
    val outer = LocalChrome.current
    val statusBar = if (handled) 0.dp else WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBar = if (handled) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val top = statusBar + BAR_HEIGHT
    // 页签页由外层告知底部导航占了多少，详情页只需避开手势区
    val bottom = if (outer.bottom > 0.dp) outer.bottom else navBar
    // 没有东西会从栏底下经过时不录画面，省掉整页的二次绘制
    val backdrop = if (underTop || floatingActionButton != null) rememberBackdrop() else null

    Box(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        Box(Modifier.fillMaxSize().backdropSource(backdrop)) {
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onBackground,
                LocalChrome provides ChromeInsets(
                    top = if (underTop) top else 0.dp,
                    bottom = if (underBottom) bottom else 0.dp,
                ),
            ) {
                content(
                    PaddingValues(
                        top = if (underTop) 0.dp else top,
                        bottom = if (underBottom) 0.dp else bottom,
                    ),
                )
            }
        }
        if (underTop) EdgeFade(top + 18.dp, top = true)
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
            LocalBackdrop provides backdrop,
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = statusBar)
                    .height(BAR_HEIGHT)
                    .padding(start = if (onBack != null) 14.dp else 20.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 玻璃控件 44dp 见方，本身就够手指点，不再按 48dp 向外撑开
                CompositionLocalProvider(
                    LocalMinimumInteractiveComponentSize provides BAR_ITEM,
                    // 按下的反馈由玻璃自己给（鼓起、亮光、拉伸），不再叠一层水墨扩散
                    LocalRippleConfiguration provides null,
                ) {
                    if (onBack != null) {
                        Box(Modifier.glassTouch(1.16f).size(BAR_ITEM).liquidGlass(backdrop).clip(Capsule), contentAlignment = Alignment.Center) {
                            BackButton(onBack)
                        }
                        Spacer(Modifier.width(12.dp))
                    }
                    Box(Modifier.weight(1f)) {
                        ProvideTextStyle(MaterialTheme.typography.titleLarge) { title() }
                    }
                    if (actions != null) {
                        Spacer(Modifier.width(8.dp))
                        Row(
                            Modifier.glassTouch(1.07f).height(BAR_ITEM).liquidGlass(backdrop),
                            verticalAlignment = Alignment.CenterVertically,
                            content = actions,
                        )
                    }
                }
            }
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = bottom),
                horizontalAlignment = Alignment.End,
            ) {
                if (floatingActionButton != null) {
                    Box(Modifier.padding(end = 18.dp, bottom = 18.dp)) { floatingActionButton() }
                }
                snackbarHost()
            }
        }
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
}

/**
 * 列表上方有一段固定内容（搜索框、缓存提示、学期切换）时用它：[visible] 时固定内容避开悬浮栏，
 * 下面的列表不必再让一次；没有固定内容时列表直接从栏底下滚过去。
 * 两种情况下节点结构相同，提示条出现或消失都不会丢掉列表的滚动位置。
 */
@Composable
fun PinnedHeader(visible: Boolean, header: @Composable () -> Unit, content: @Composable () -> Unit) {
    val chrome = LocalChrome.current
    Column(Modifier.fillMaxSize().padding(top = if (visible) chrome.top else 0.dp)) {
        if (visible) header()
        CompositionLocalProvider(LocalChrome provides if (visible) chrome.copy(top = 0.dp) else chrome) {
            Box(Modifier.weight(1f)) { content() }
        }
    }
}

/** 骨架屏这类不滚动、也不走 `listPadding()` 的占位内容，用它让开悬浮栏；经典风格下没有效果。 */
@Composable
fun Modifier.chromePadding(): Modifier {
    val chrome = LocalChrome.current
    return padding(top = chrome.top, bottom = chrome.bottom)
}
