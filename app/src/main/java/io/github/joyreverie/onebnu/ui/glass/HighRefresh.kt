package io.github.joyreverie.onebnu.ui.glass

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.view.Display
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat

/**
 * 玻璃风格开着时，向系统申请当前分辨率下的最高刷新率。不少机型默认把没适配过的应用压在 60 Hz，
 * 水珠滑动和玻璃折射在那一档看着发涩。省电模式下不申请；经典风格完全交给系统决定。
 */
@Composable
fun HighRefreshEffect() {
    val wanted = LocalGlass.current != null
    val activity = LocalActivity.current as? ComponentActivity ?: return
    DisposableEffect(activity, wanted) {
        if (!wanted) return@DisposableEffect onDispose {}
        val power = activity.getSystemService(PowerManager::class.java)
        fun apply() = activity.window.preferMode(if (power?.isPowerSaveMode == true) 0 else activity.fastestMode())
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = apply()
        }
        ContextCompat.registerReceiver(
            activity,
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        apply()
        onDispose {
            activity.unregisterReceiver(receiver)
            activity.window.preferMode(0)
        }
    }
}

private fun Window.preferMode(id: Int) {
    if (attributes.preferredDisplayModeId == id) return
    attributes = attributes.apply { preferredDisplayModeId = id }
}

private fun ComponentActivity.fastestMode(): Int {
    @Suppress("DEPRECATION")
    val screen: Display = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay)
        ?: return 0
    val now = screen.mode
    return fastest(
        ModeSpec(now.modeId, now.physicalWidth, now.physicalHeight, now.refreshRate),
        screen.supportedModes.map { ModeSpec(it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate) },
    )
}

internal data class ModeSpec(val id: Int, val width: Int, val height: Int, val hz: Float)

/** 只在分辨率相同的档位里挑最快的；没有更快的就返回 0（不指定），免得把屏幕钉死在某一档。 */
internal fun fastest(now: ModeSpec, all: List<ModeSpec>): Int {
    val same = all.filter { it.width == now.width && it.height == now.height }
    val best = same.maxByOrNull { it.hz } ?: return 0
    val slowest = same.minOf { it.hz }
    return if (best.hz > slowest + 1f) best.id else 0
}
