package io.github.joyreverie.onebnu.ui.exam

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.joyreverie.onebnu.data.model.Exam
import io.github.joyreverie.onebnu.data.model.ExamEvents
import io.github.joyreverie.onebnu.data.model.PersonalEvent
import io.github.joyreverie.onebnu.ui.components.BnuCard
import io.github.joyreverie.onebnu.ui.glass.LocalGlass
import io.github.joyreverie.onebnu.ui.glass.glassTank
import io.github.joyreverie.onebnu.ui.glass.glassTouch
import io.github.joyreverie.onebnu.ui.glass.liquidGlass
import io.github.joyreverie.onebnu.ui.glass.rememberWater
import io.github.joyreverie.onebnu.ui.glass.water
import io.github.joyreverie.onebnu.ui.glass.waterTouch
import io.github.joyreverie.onebnu.ui.theme.faintLine
import io.github.joyreverie.onebnu.ui.theme.faintSurface
import java.time.LocalDate
import java.time.YearMonth

private val PANEL_RADIUS = 30.dp
private val CELL_GAP = 2.5.dp

/**
 * 考试月历。玻璃风格下整块面板是一缸水：日期沉在水底随波轻晃，点到哪儿涟漪就从哪儿荡开，
 * 选中的那天是浮在上面的一块玻璃。左右滑动或点箭头翻月。
 */
@Composable
internal fun ExamMonth(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    exams: Map<LocalDate, List<Exam>>,
    onMonth: (YearMonth) -> Unit,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.fillMaxWidth()) {
        // 垫在最底下的月份大字，淡到只剩轮廓感
        Text(
            "${month.monthValue}",
            Modifier.align(Alignment.TopEnd).offset(x = (-4).dp, y = (-34).dp),
            fontSize = 150.sp,
            lineHeight = 150.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground.copy(alpha = 0.05f),
        )
        Column {
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${month.year}年${month.monthValue}月",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                )
                if (month != YearMonth.from(today)) {
                    Box(
                        Modifier
                            .glassTouch(1.12f)
                            .height(40.dp)
                            .liquidGlass(null)
                            .clip(CircleShape)
                            .clickable { onSelect(today) }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("今天", style = MaterialTheme.typography.labelLarge, color = colors.primary) }
                    Spacer(Modifier.width(8.dp))
                }
                MonthArrow(Icons.Filled.ChevronLeft, "上个月") { onMonth(month.minusMonths(1)) }
                Spacer(Modifier.width(8.dp))
                MonthArrow(Icons.Filled.ChevronRight, "下个月") { onMonth(month.plusMonths(1)) }
            }
            Tank {
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    PersonalEvent.DAY_NAMES.forEachIndexed { i, d ->
                        Text(
                            d,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            color = if (i >= 5) colors.outline else colors.onSurfaceVariant,
                        )
                    }
                }
                val turn by rememberUpdatedState(onMonth)
                val shown by rememberUpdatedState(month)
                AnimatedContent(
                    month,
                    Modifier.pointerInput(Unit) {
                        var sum = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { sum = 0f },
                            onDragEnd = {
                                if (sum > 56.dp.toPx()) turn(shown.minusMonths(1))
                                if (sum < -56.dp.toPx()) turn(shown.plusMonths(1))
                            },
                        ) { change, dx ->
                            sum += dx
                            change.consume()
                        }
                    },
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(tween(320)) { it / 3 * dir } + fadeIn(tween(260))) togetherWith
                            (slideOutHorizontally(tween(280)) { -it / 3 * dir } + fadeOut(tween(160))) using SizeTransform(clip = false)
                    },
                    label = "month",
                ) { MonthGrid(it, selected, today, exams, onSelect) }
            }
        }
    }
}

@Composable
private fun MonthArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.glassTouch(1.18f).size(40.dp).liquidGlass(null).clip(CircleShape), contentAlignment = Alignment.Center) {
        IconButton(onClick) { Icon(icon, label) }
    }
}

/** 盛着日历的玻璃缸：外圈是厚玻璃的双层边，里面的内容整体过一遍水面效果。经典风格是普通卡片。 */
@Composable
private fun Tank(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val glass = LocalGlass.current
    if (glass == null) {
        BnuCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), content = content) }
        return
    }
    val water = rememberWater()
    val top = glass.glow.copy(alpha = if (glass.dark) 0.20f else 0.30f)
    val bottom = glass.glow.copy(alpha = if (glass.dark) 0.09f else 0.14f)
    Box(Modifier.fillMaxWidth().glassTank(PANEL_RADIUS).waterTouch(water, trail = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PANEL_RADIUS))
                .water(water, always = true)
                .background(MaterialTheme.colorScheme.surface)
                .background(Brush.verticalGradient(listOf(top, bottom)))
                .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 14.dp),
            content = content,
        )
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    exams: Map<LocalDate, List<Exam>>,
    onSelect: (LocalDate) -> Unit,
) {
    val lead = month.atDay(1).dayOfWeek.value - 1
    val days = month.lengthOfMonth()
    val rows = (lead + days + 6) / 7
    val inMonth = YearMonth.from(selected) == month
    val slot = lead + selected.dayOfMonth - 1
    val goal = Offset((slot % 7).toFloat(), (slot / 7).toFloat())
    val at = remember { Animatable(goal, Offset.VectorConverter) }
    LaunchedEffect(goal) { at.animateTo(goal, spring(dampingRatio = 0.68f, stiffness = 320f)) }

    val colors = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val faint = colors.faintSurface(0.5f)
    val bead = when {
        glass == null -> listOf(colors.primaryContainer, colors.primaryContainer)
        glass.dark -> listOf(Color.White.copy(alpha = 0.30f), glass.glow.copy(alpha = 0.22f))
        else -> listOf(Color.White.copy(alpha = 0.98f), Color.White.copy(alpha = 0.72f))
    }
    val rim = if (glass == null) colors.primary.copy(alpha = 0.5f) else Color.White.copy(alpha = if (glass.dark) 0.55f else 1f)
    val shade = glass?.shadow ?: Color.Transparent
    Column(
        Modifier.fillMaxWidth().drawBehind {
            if (!inMonth) return@drawBehind
            // 选中的那块玻璃：比格子略大，跟着选择滑过去
            val cell = size.width / 7
            val grow = 1.5.dp.toPx()
            val box = Size(cell - grow * 2 + 3.dp.toPx(), cell - grow * 2 + 3.dp.toPx())
            val o = Offset(at.value.x * cell + (cell - box.width) / 2, at.value.y * cell + (cell - box.height) / 2)
            val r = CornerRadius(15.dp.toPx())
            for (i in 3 downTo 1) {
                val d = i * 2.dp.toPx()
                drawRoundRect(shade.copy(alpha = shade.alpha * 0.16f), o + Offset(-d / 2, d * 0.7f), Size(box.width + d, box.height + d * 0.6f), r)
            }
            drawRoundRect(Brush.verticalGradient(bead, startY = o.y, endY = o.y + box.height), o, box, r)
            drawRoundRect(
                Brush.linearGradient(listOf(rim, rim.copy(alpha = rim.alpha * 0.25f), rim.copy(alpha = rim.alpha * 0.7f)), o, o + Offset(box.width, box.height)),
                o, box, r, style = Stroke(1.2.dp.toPx()),
            )
        },
    ) {
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { col ->
                    val day = row * 7 + col - lead + 1
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(CELL_GAP)) {
                        if (day in 1..days) {
                            val date = month.atDay(day)
                            DayCell(date, date == selected, date == today, exams[date].orEmpty(), faint) { onSelect(date) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, isSelected: Boolean, isToday: Boolean, exams: List<Exam>, faint: Color, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val busy = exams.isNotEmpty()
    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    isSelected -> Color.Transparent
                    busy -> LocalGlass.current?.glow?.copy(alpha = 0.42f) ?: colors.primary.copy(alpha = 0.16f)
                    else -> faint
                },
            )
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .semantics(mergeDescendants = true) {
                selected = isSelected
                contentDescription = "${date.monthValue}月${date.dayOfMonth}日" +
                    (if (isToday) "，今天" else "") + (if (busy) "，${exams.size} 场考试" else "")
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "${date.dayOfMonth}",
            fontSize = if (isSelected) 18.sp else 16.sp,
            fontWeight = if (isToday || isSelected || busy) FontWeight.Bold else FontWeight.Medium,
            color = when {
                isToday -> colors.error
                busy || isSelected -> colors.primary
                else -> colors.onSurface
            },
        )
        if (busy) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                repeat(exams.size.coerceAtMost(3)) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(if (isToday) colors.error else colors.primary))
                }
            }
        }
    }
}

/** 「12月24日 周四」，右侧是距今多少天。 */
@Composable
internal fun DayHeading(date: LocalDate, today: LocalDate) {
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, date)
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${date.monthValue}月${date.dayOfMonth}日 周${PersonalEvent.DAY_NAMES[date.dayOfWeek.value - 1]}",
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            when {
                days == 0L -> "今天"
                days > 0 -> "$days 天后"
                else -> "${-days} 天前"
            },
            style = MaterialTheme.typography.labelMedium,
            color = if (days == 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
internal fun NoExamCard(text: String) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.faintLine(0.9f)),
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 「12月考试」列表的一行，点一下跳到那一天。 */
@Composable
internal fun MonthExamRow(e: Exam, date: LocalDate, past: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val hours = remember(e) { ExamEvents.hoursOf(e)?.let { (a, b) -> "${a.format(PersonalEvent.HM)}–${b.format(PersonalEvent.HM)}" } }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.widthIn(min = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${date.dayOfMonth}", style = MaterialTheme.typography.titleLarge, color = if (past) colors.outline else colors.primary)
            Text("周${PersonalEvent.DAY_NAMES[date.dayOfWeek.value - 1]}", style = MaterialTheme.typography.labelSmall, color = colors.outline)
        }
        Spacer(Modifier.width(14.dp))
        Box(Modifier.width(3.dp).height(34.dp).clip(CircleShape).background(if (past) colors.outlineVariant else colors.primary))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                e.courseName,
                style = MaterialTheme.typography.titleSmall,
                color = if (past) colors.onSurfaceVariant else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(hours ?: "时间待定", e.location.takeIf { it.isNotBlank() }, e.seat.takeIf { it.isNotBlank() }?.let { "座位 $it" })
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
