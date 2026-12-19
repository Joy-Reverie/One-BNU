package io.github.joyreverie.onebnu.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.ui.theme.LocalAccents
import io.github.joyreverie.onebnu.ui.theme.LocalDarkTheme
import io.github.joyreverie.onebnu.ui.theme.Shape
import java.time.LocalTime
import java.text.DateFormat
import java.util.Date
import io.github.joyreverie.onebnu.data.repo.DataFreshness
import io.github.joyreverie.onebnu.ui.glass.LocalGlass
import io.github.joyreverie.onebnu.ui.glass.glassRim
import io.github.joyreverie.onebnu.ui.glass.chromePadding

/**
 * 应用统一的卡片：白面 + 极淡描边 + 很轻的投影。
 * 不用 Material 默认的 tonal elevation —— 那会把卡片染成灰蓝色，
 * 多张叠在一起显脏；这里用「描边 + 微阴影」做层次更干净。
 */
@Composable
fun BnuCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(Shape.card),
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit,
) {
    if (LocalGlass.current != null) {
        // 半透明的面不能加投影（影子会从卡片里透出来发灰），层次靠高光边
        Surface(
            modifier = Modifier.glassRim(GLASS_CARD).clip(GlassCardShape).then(modifier),
            color = color,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = GlassCardShape,
        ) { content() }
        return
    }
    Surface(
        modifier = modifier
            .shadowSoft(shape)
            .clip(shape),
        color = color,
        border = androidx.compose.foundation.BorderStroke(1.dp, LocalAccents.current.hairline),
        shape = shape,
    ) { content() }
}

/** 玻璃风格的卡片圆角更大一点，与胶囊按钮、悬浮栏的弧度呼应。 */
val GLASS_CARD = 22.dp
private val GlassCardShape = RoundedCornerShape(GLASS_CARD)

@Composable
fun OfflineBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(10.dp),
        tonalElevation = 3.dp,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.CloudOff, null, Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Text("无网络连接，可能需要联网更新", style = MaterialTheme.typography.labelMedium)
        }
    }
}

/**
 * 页面内容来自本地快照时的一行提示。
 *
 * 与 [OfflineBanner] 同一套样式：教务在蜂窝 / 校外网络下经常连不上，
 * 这时先把缓存显示出来，后台继续尝试；取到新数据这行就自己消失。
 * [refreshing] 为真时换成「正在更新」，让用户知道后台还在试。
 */
@Composable
fun CacheBanner(
    modifier: Modifier = Modifier,
    refreshing: Boolean = false,
    text: String = if (refreshing) "为本地缓存，正在尝试更新…" else "为本地缓存，可能需要校园网更新",
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(10.dp),
        tonalElevation = 3.dp,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (refreshing) {
                CircularProgressIndicator(
                    Modifier.size(13.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Icon(Icons.Outlined.CloudSync, null, Modifier.size(17.dp))
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
fun DataStatusRow(freshness: DataFreshness?, modifier: Modifier = Modifier, onRefresh: (() -> Unit)? = null) {
    if (freshness == null) return
    val time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(freshness.savedAt))
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f), shape = RoundedCornerShape(10.dp)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (freshness.cached) "本地缓存 · $time" else "已同步 · $time", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            if (onRefresh != null) TextButton(onClick = onRefresh) { Text("刷新") }
        }
    }
}

/** 统一的轻投影，暗色下自动减弱（暗背景上强阴影会变成黑块）。 */
@Composable
fun Modifier.shadowSoft(shape: RoundedCornerShape, elevation: Dp = 2.dp): Modifier {
    val dark = LocalDarkTheme.current
    return this.shadow(
            elevation = if (dark) 0.dp else elevation,
            shape = shape,
            ambientColor = Color(0x1A1B3C6E),
            spotColor = Color(0x141B3C6E),
        )
}

/** 虚线描边：画在内容之上、沿着圆角内缩半个线宽。课表里的非本周课、设置里首页预览的空位都用它。 */
fun Modifier.dashedOutline(color: Color, radius: Dp, width: Dp = 1.dp): Modifier = drawWithContent {
    drawContent()
    val w = width.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(w / 2f, w / 2f),
        size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
    )
}

/** 骨架屏方块：比转圈更能表达「内容马上就来」，也不会让页面高度跳动。 */
@Composable
fun Shimmer(modifier: Modifier = Modifier, shape: RoundedCornerShape = RoundedCornerShape(10.dp)) {
    val t = rememberInfiniteTransition(label = "shimmer")
    val a by t.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "alpha",
    )
    Box(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = a)),
    )
}

/** 列表骨架，给成绩 / 考试等卡片列表用。 */
@Composable
fun ListSkeleton(rows: Int = 4, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(rows) {
            BnuCard {
                Column(Modifier.padding(16.dp)) {
                    Shimmer(Modifier.fillMaxWidth(0.55f).height(16.dp))
                    Spacer(Modifier.height(10.dp))
                    Shimmer(Modifier.fillMaxWidth(0.8f).height(12.dp))
                }
            }
        }
    }
}

@Composable
fun LoadingBox(text: String = "加载中…", modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().chromePadding().padding(16.dp), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxWidth()) {
            ListSkeleton(rows = 4)
            Spacer(Modifier.height(16.dp))
            Text(
                text,
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * 「查得到但没有数据」的状态 —— 与错误明确区分：
 * 新生没成绩、学期没发布考试都属正常，用中性的圆形插画而不是报错样式。
 */
@Composable
fun EmptyBox(text: String, hint: String? = null, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    StateBox(
        modifier = modifier,
        icon = { size ->
            Icon(
                Icons.Outlined.Inbox, null,
                Modifier.size(size),
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        tint = MaterialTheme.colorScheme.primaryContainer,
        title = text,
        hint = hint,
        action = onRetry?.let { { BnuOutlinedButton(onClick = it) { Text("重新查询") } } },
    )
}

@Composable
fun ErrorBox(message: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    StateBox(
        modifier = modifier,
        icon = { size ->
            Icon(
                Icons.Outlined.CloudOff, null,
                Modifier.size(size),
                tint = MaterialTheme.colorScheme.error,
            )
        },
        tint = MaterialTheme.colorScheme.errorContainer,
        title = message,
        hint = null,
        action = onRetry?.let { { BnuButton(onClick = it) { Text("重试") } } },
    )
}

@Composable
private fun StateBox(
    modifier: Modifier,
    icon: @Composable (Dp) -> Unit,
    tint: Color,
    title: String,
    hint: String?,
    action: (@Composable () -> Unit)?,
) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(listOf(tint, tint.copy(alpha = 0.35f))),
                    ),
                contentAlignment = Alignment.Center,
            ) { icon(34.dp) }
            Spacer(Modifier.height(20.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (hint != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    hint,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            if (action != null) {
                Spacer(Modifier.height(22.dp))
                action()
            }
        }
    }
}

@Composable
fun SectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    BnuCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            if (title != null) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    trailing?.invoke()
                }
                Spacer(Modifier.height(12.dp))
            }
            content()
        }
    }
}

/** 章节小标题，带一道短强调线，比裸文字有层次。 */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 2.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 3.dp, height = 15.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** 键值对一行，用于学籍信息、课程详情等。 */
@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Text(
            label,
            Modifier.width(84.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.outline,
        )
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * 选一个时刻（24 小时制）。日程的起止时间与作息时间都用它，样式一致。
 * 时、分各一只惯性滚轮，中间一条高亮带标出选中的那一行。
 */
@Composable
fun TimePickerDialog(
    title: String,
    initial: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    var hour by remember { mutableIntStateOf(initial.hour) }
    var minute by remember { mutableIntStateOf(initial.minute) }
    BnuAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(WHEEL_ITEM)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WheelPicker(24, initial.hour, { hour = it }, Modifier.width(76.dp))
                    Text(
                        ":",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    WheelPicker(60, initial.minute, { minute = it }, Modifier.width(76.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(hour, minute)) }) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
