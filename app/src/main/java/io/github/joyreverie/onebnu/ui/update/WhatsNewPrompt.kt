package io.github.joyreverie.onebnu.ui.update

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.core.di.ServiceLocator
import io.github.joyreverie.onebnu.core.store.AnnouncementStore
import io.github.joyreverie.onebnu.core.store.VisualStyle
import io.github.joyreverie.onebnu.ui.components.BnuAlertDialog
import io.github.joyreverie.onebnu.ui.components.BnuSwitch
import kotlinx.coroutines.delay

/** 已读标记的 id，与公告记在一起；下次再有要推荐的新功能时换一个。 */
private const val WHATS_NEW_ID = "feature-liquid-glass-exams"

/**
 * 更新后第一次打开时推荐新功能：液态玻璃风格、考试加入课程表，各带一个开关，默认选上，点「确定」才生效。
 * 只弹一次，怎么关掉都算看过。放在根层，登录后才挂上。
 *
 * 从没有这两项的版本（2627s1.30 及以前）升上来一定会弹，中间跳过几个版本都一样：看的是「覆盖安装过、还没看过」，
 * 不是版本号。全新安装的不弹，并当场记为看过，否则它下一次更新时会被当成老用户。
 */
@Composable
fun WhatsNewPrompt() {
    val context = LocalContext.current
    var visible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (visible || !AnnouncementStore.shouldShow(context, WHATS_NEW_ID)) return@LaunchedEffect
        val allOn = ServiceLocator.appearance.visualStyle.value == VisualStyle.LIQUID_GLASS && ServiceLocator.settings.examsInSchedule
        when (whatsNewAction(updatedInPlace(context), allOn)) {
            WhatsNewAction.SHOW -> {
                // 等首页先画出来，弹窗的玻璃才有东西可透
                delay(700)
                visible = true
            }
            WhatsNewAction.MARK_READ -> AnnouncementStore.markRead(context, WHATS_NEW_ID)
            WhatsNewAction.SKIP -> Unit
        }
    }
    if (!visible) return

    WhatsNewDialog(
        onDone = { glass, exams ->
            AnnouncementStore.markRead(context, WHATS_NEW_ID)
            visible = false
            val appearance = ServiceLocator.appearance
            val style = if (glass) VisualStyle.LIQUID_GLASS else VisualStyle.CLASSIC
            if (appearance.visualStyle.value != style) appearance.setVisualStyle(style)
            if (ServiceLocator.settings.examsInSchedule != exams) ServiceLocator.setExamsInSchedule(exams)
        },
        onDismiss = {
            AnnouncementStore.markRead(context, WHATS_NEW_ID)
            visible = false
        },
    )
}

@Composable
private fun WhatsNewDialog(onDone: (glass: Boolean, exams: Boolean) -> Unit, onDismiss: () -> Unit) {
    var glass by rememberSaveable { mutableStateOf(true) }
    var exams by rememberSaveable { mutableStateOf(true) }
    BnuAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新功能推荐") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OptionRow(Icons.Outlined.WaterDrop, "液态玻璃界面", glass) { glass = it }
                OptionRow(Icons.AutoMirrored.Outlined.EventNote, "考试自动加入课程表", exams) { exams = it }
                Text(
                    "之后可随时在「设置」里更改",
                    Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onDone(glass, exams) }) { Text("确定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("暂不开启") } },
    )
}

@Composable
private fun OptionRow(icon: ImageVector, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onChange(!checked) }
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            Modifier.size(38.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(21.dp)) }
        }
        Text(
            label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        BnuSwitch(checked = checked, onCheckedChange = onChange)
    }
}

internal enum class WhatsNewAction { SHOW, MARK_READ, SKIP }

/** 还没看过时该怎么办。[updated] 为 null 表示查不到安装时间，这次先不动，也不记已读。[allOn]：两项都已经开着。 */
internal fun whatsNewAction(updated: Boolean?, allOn: Boolean): WhatsNewAction = when {
    updated == null -> WhatsNewAction.SKIP
    !updated || allOn -> WhatsNewAction.MARK_READ
    else -> WhatsNewAction.SHOW
}

/** 是覆盖安装上来的，而不是刚装的；查不到时为 null。 */
private fun updatedInPlace(context: Context): Boolean? = runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    info.lastUpdateTime > info.firstInstallTime
}.getOrNull()
