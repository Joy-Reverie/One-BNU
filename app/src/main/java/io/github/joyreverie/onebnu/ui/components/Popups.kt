package io.github.joyreverie.onebnu.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.joyreverie.onebnu.ui.glass.LocalGlass
import io.github.joyreverie.onebnu.ui.glass.glassPanel

/*
 * 各种浮层的统一入口：经典风格原样用 Material 的，玻璃风格把底板换成 [glassPanel]。
 * 新加弹窗、菜单、底部弹层时用这里的，不要直接用 Material 的，否则玻璃风格下会是一块实色板。
 */

private val DIALOG_RADIUS = 28.dp
private val MENU_RADIUS = 18.dp

@Composable
fun BnuAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
) {
    if (LocalGlass.current == null) {
        AlertDialog(onDismissRequest, confirmButton, modifier, dismissButton, icon, title, text)
        return
    }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier.glassPanel(DIALOG_RADIUS),
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = RoundedCornerShape(DIALOG_RADIUS),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
    )
}

/** 内容自己排版的弹窗（例如图片裁剪），底板与 [BnuAlertDialog] 一致。 */
@Composable
fun BnuPanelDialog(onDismissRequest: () -> Unit, maxWidth: Dp = 400.dp, content: @Composable () -> Unit) {
    Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false)) {
        val frame = Modifier.padding(horizontal = 24.dp, vertical = 16.dp).widthIn(max = maxWidth).fillMaxWidth()
        if (LocalGlass.current == null) {
            Surface(
                frame,
                shape = AlertDialogDefaults.shape,
                color = AlertDialogDefaults.containerColor,
                tonalElevation = AlertDialogDefaults.TonalElevation,
                content = content,
            )
        } else {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                Box(frame.glassPanel(DIALOG_RADIUS)) { content() }
            }
        }
    }
}

/** 外观参数只在经典风格下用，默认与 Material 的一致。 */
@Composable
fun BnuDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = MenuDefaults.shape,
    containerColor: Color = MenuDefaults.containerColor,
    tonalElevation: Dp = MenuDefaults.TonalElevation,
    shadowElevation: Dp = MenuDefaults.ShadowElevation,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalGlass.current == null) {
        DropdownMenu(
            expanded,
            onDismissRequest,
            modifier,
            shape = shape,
            containerColor = containerColor,
            tonalElevation = tonalElevation,
            shadowElevation = shadowElevation,
            border = border,
            content = content,
        )
        return
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        // 没展开时不取页面画面
        modifier = if (expanded) modifier.glassPanel(MENU_RADIUS) else modifier,
        shape = RoundedCornerShape(MENU_RADIUS),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BnuDatePickerDialog(
    state: DatePickerState,
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
) {
    if (LocalGlass.current == null) {
        DatePickerDialog(onDismissRequest, confirmButton, dismissButton = dismissButton) { DatePicker(state = state) }
        return
    }
    val colors = DatePickerDefaults.colors(containerColor = Color.Transparent)
    DatePickerDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = Modifier.glassPanel(DIALOG_RADIUS),
        dismissButton = dismissButton,
        shape = RoundedCornerShape(DIALOG_RADIUS),
        tonalElevation = 0.dp,
        colors = colors,
    ) { DatePicker(state = state, colors = colors) }
}

/** [containerColor] 只在经典风格下用；玻璃风格的底色由面板自己定。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BnuBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(),
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalGlass.current == null) {
        ModalBottomSheet(onDismissRequest, sheetState = sheetState, containerColor = containerColor, content = content)
        return
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = DIALOG_RADIUS, topEnd = DIALOG_RADIUS),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        // 弹层自己的底板不跟着手指走，玻璃要画在内容这一层上，把手也一起挪进来
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .glassPanel(DIALOG_RADIUS, sheet = true)
                .windowInsetsPadding(BottomSheetDefaults.windowInsets),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally)) { BottomSheetDefaults.DragHandle() }
            content()
        }
    }
}
