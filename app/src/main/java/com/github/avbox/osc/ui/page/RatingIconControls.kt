package com.github.avbox.osc.ui.page

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.github.avbox.osc.ui.RatingSymbol
import com.github.avbox.osc.util.RatingDisplaySettings
import kotlin.math.roundToInt

internal fun ratingDropSlot(origin: Int, columns: Int, last: Int, dx: Float, dy: Float): Int {
    val col = (origin % columns + dx.roundToInt()).coerceIn(0, columns - 1)
    val row = (origin / columns + dy.roundToInt()).coerceIn(0, last / columns)
    return (row * columns + col).coerceAtMost(last)
}

@Composable
internal fun RatingIconControls() {
    val prefs = RatingDisplaySettings
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("图标大小", Modifier.weight(1f))
            Text("${prefs.percent}%", color = colors.primary)
        }
        Slider(prefs.percent.toFloat(), { prefs.setSize(it.roundToInt()) }, valueRange = 80f..140f, steps = 11)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val order = prefs.order
            val density = LocalDensity.current
            val cols = (maxWidth.value / (74 * density.fontScale.coerceAtLeast(1f))).toInt().coerceIn(2, 7)
            val cell = maxWidth / cols
            val height = 52.dp
            val w = with(density) { cell.toPx() }
            val h = with(density) { height.toPx() }
            var active by remember(w) { mutableStateOf<String?>(null) }
            var shift by remember { mutableStateOf(Offset.Zero) }
            val start = order.indexOf(active)
            fun target(origin: Int) = ratingDropSlot(origin, cols, order.lastIndex, shift.x / w, shift.y / h)
            val preview = order.toMutableList()
            if (start >= 0) preview.add(target(start), preview.removeAt(start))
            Box(Modifier.fillMaxWidth().height(height * (1 + order.lastIndex / cols))) {
                order.forEachIndexed { index, id -> key(id) {
                    val dragging = active == id
                    val slot = if (dragging) index else preview.indexOf(id)
                    val enabled = prefs.visible(id)
                    Box(Modifier.offset(cell * (slot % cols), height * (slot / cols))
                        .size(cell, height).zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            translationX = if (dragging) shift.x else 0f
                            translationY = if (dragging) shift.y else 0f
                        }.padding(3.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(when { dragging -> colors.primaryContainer
                            enabled -> colors.surfaceContainerHigh
                            else -> colors.surfaceContainerLow })
                        .pointerInput(id, w, h, cols, order) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { shift = Offset.Zero; active = id },
                                onDragCancel = { active = null },
                                onDragEnd = { if (active == id) prefs.move(id, target(index)); active = null },
                                onDrag = { change, delta -> change.consume(); shift += delta }
                            )
                        }
                        .semantics {
                            contentDescription = id
                            customActions = listOfNotNull(
                                if (index > 0) CustomAccessibilityAction("前移") { prefs.move(id, index - 1); true } else null,
                                if (index < order.lastIndex) CustomAccessibilityAction("后移") { prefs.move(id, index + 1); true } else null
                            )
                        }
                        .toggleable(enabled) { prefs.setVisible(id, it) }
                        .alpha(if (enabled || dragging) 1f else .32f), contentAlignment = Alignment.Center) {
                        RatingSymbol(id)
                    }
                } }
            }
        }
        Text("点按显示或隐藏，长按拖动排序", Modifier.padding(top = 8.dp),
            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
