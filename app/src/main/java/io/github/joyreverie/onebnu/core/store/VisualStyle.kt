package io.github.joyreverie.onebnu.core.store

/**
 * 界面风格：控件与页面用什么「材质」画。与 [ColorTheme]（色系）、[ThemeMode]（深浅色）互相独立，
 * 三者任意组合；桌面小组件跟着一起变。
 */
enum class VisualStyle(val label: String) {
    /** 原有样式：白卡片、细描边、通栏的顶栏与底栏。 */
    CLASSIC("经典"),

    /** 液态玻璃：柔光背景上的半透明卡片，悬浮的玻璃导航栏与按钮会折射底下的内容。 */
    LIQUID_GLASS("液态玻璃"),
}
