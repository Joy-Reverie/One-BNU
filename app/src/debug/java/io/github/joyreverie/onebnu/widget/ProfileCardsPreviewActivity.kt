package io.github.joyreverie.onebnu.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.ui.profile.AvatarCropDialog
import io.github.joyreverie.onebnu.ui.profile.ReminderCard
import io.github.joyreverie.onebnu.core.notify.AlarmService
import io.github.joyreverie.onebnu.ui.profile.WidgetPinCard
import io.github.joyreverie.onebnu.ui.theme.OneBnuTheme
import io.github.joyreverie.onebnu.ui.theme.ProvideScreenInfo
import kotlin.math.sin

/** 开发用：不登录直接看「我的」页的上课提醒卡与小组件卡。 */
class ProfileCardsPreviewActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        applyPreviewLook(intent)
        // --ez miui true：模拟「小米且未授权桌面快捷方式」，看小组件卡上的授权提示
        if (intent.getBooleanExtra("miui", false)) MiuiShortcutPermission.previewOverride = true
        // --ez autostart true：模拟「小米且自启动关着」，看提醒卡上的「自启动未开启」一行
        if (intent.getBooleanExtra("autostart", false)) MiuiAutoStart.previewOverride = true
        // --ez alarm true [--ei delay 秒]：延迟起铃，便于先锁屏 / 灭屏再看闹钟的全屏页
        if (intent.getBooleanExtra("alarm", false)) {
            val delay = intent.getIntExtra("delay", 5).coerceIn(0, 120) * 1000L
            Handler(Looper.getMainLooper()).postDelayed(
                { AlarmService.start(this, "高等数学（一）", "10 分钟后开始 · 教七楼 201") },
                delay,
            )
        }
        // --ez crop true [--ez portrait true]：直接打开头像裁剪弹窗，用一张画出来的示例图
        val photo = if (intent.getBooleanExtra("crop", false)) samplePhoto(intent.getBooleanExtra("portrait", false)) else null
        setContent {
            OneBnuTheme {
                ProvideScreenInfo(calculateWindowSizeClass(this)) {
                    var cropping by remember { mutableStateOf(photo) }
                    cropping?.let { AvatarCropDialog(it, onDismiss = { cropping = null }, onConfirm = { cropping = it }) }
                    PreviewSurface {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 48.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item { ReminderCard() }
                            item { WidgetPinCard() }
                        }
                    }
                }
            }
        }
    }

    /** 远山和太阳，细节够多，看得出圈外的磨砂和边缘是否接得上。 */
    private fun samplePhoto(portrait: Boolean): Bitmap {
        val w = if (portrait) 900 else 1600
        val h = if (portrait) 1600 else 1000
        val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), 0xFF5B8DEF.toInt(), 0xFFFFD3A5.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null
        paint.color = 0xFFFFF3D6.toInt()
        canvas.drawCircle(w * 0.56f, h * 0.40f, w * 0.09f, paint)
        listOf(0xFF6C7FB5.toInt() to 0.58f, 0xFF47598C.toInt() to 0.70f, 0xFF2B3A63.toInt() to 0.82f).forEachIndexed { i, (color, base) ->
            paint.color = color
            val ridge = Path().apply {
                moveTo(0f, h.toFloat())
                for (x in 0..w step 20) lineTo(x.toFloat(), h * base + sin(x / (90f + i * 37f) + i) * h * 0.05f)
                lineTo(w.toFloat(), h.toFloat())
                close()
            }
            canvas.drawPath(ridge, paint)
        }
        return image
    }
}
