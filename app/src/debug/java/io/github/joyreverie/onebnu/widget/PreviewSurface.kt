package io.github.joyreverie.onebnu.widget

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import io.github.joyreverie.onebnu.core.di.ServiceLocator
import io.github.joyreverie.onebnu.core.store.ColorTheme
import io.github.joyreverie.onebnu.core.store.ThemeMode
import io.github.joyreverie.onebnu.core.store.VisualStyle
import io.github.joyreverie.onebnu.ui.glass.GlassTier
import io.github.joyreverie.onebnu.ui.glass.appBackground

/** 预览页的底：和正式页面一样跟着界面风格走，玻璃风格下是柔光。 */
@Composable
internal fun PreviewSurface(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(Modifier.fillMaxSize().appBackground()) { content() }
    }
}

/**
 * 各预览页通用的外观参数，写进应用的外观设置，正式页面也会跟着变：
 * --es style glass|classic  界面风格；
 * --es theme system|light|dark  深浅色；
 * --es color TEAL           色系（[ColorTheme] 的名字）；
 * --es tier refract|blur|plain  在新系统上看旧系统的玻璃降级效果，只在这次进程里有效。
 */
internal fun applyPreviewLook(intent: Intent) {
    val appearance = ServiceLocator.appearance
    when (intent.getStringExtra("style")) {
        "glass" -> appearance.setVisualStyle(VisualStyle.LIQUID_GLASS)
        "classic" -> appearance.setVisualStyle(VisualStyle.CLASSIC)
    }
    intent.getStringExtra("theme")?.let { v ->
        ThemeMode.entries.firstOrNull { it.name.equals(v, ignoreCase = true) }?.let(appearance::setThemeMode)
    }
    intent.getStringExtra("color")?.let { v ->
        ColorTheme.entries.firstOrNull { it.name.equals(v, ignoreCase = true) }?.let(appearance::setColorTheme)
    }
    intent.getStringExtra("tier")?.let { v ->
        GlassTier.previewOverride = GlassTier.entries.firstOrNull { it.name.equals(v, ignoreCase = true) }
    }
}
