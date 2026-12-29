package com.github.avbox.osc.ui.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.avbox.osc.R
import com.github.avbox.osc.util.KV
import kotlin.math.roundToInt

/** 旧版顺序（[0,1,4,2,3] 中 4 为直播槽位）。 */
private val legacyDockOrder = listOf(0, 1, 4, 2, 3)

/** 当前顺序：AppTab 索引 0..4（网页为 4），直播动作槽为 [DOCK_LIVE_SLOT]。 */
private val defaultDockOrder = listOf(0, 1, DOCK_LIVE_SLOT, 2, AppTab.WEB.ordinal, AppTab.SETTINGS.ordinal)

internal const val DOCK_LIVE_SLOT = 5

/**
 * 把持久化的 dock.order 迁移到当前格式：
 * - 旧 5 项顺序（含 4=直播）-> 把直播映射为 5，并把网页(4)插到「我的」之前；
 * - 新 6 项顺序原样保留；
 * - 其他异常值回退默认顺序。
 */
internal fun migrateDockOrder(saved: List<Int>): List<Int> {
    return when {
        saved.sorted() == defaultDockOrder.sorted() -> saved
        saved.sorted() == legacyDockOrder.sorted() -> {
            val mapped = saved.map { if (it == 4) DOCK_LIVE_SLOT else it }.toMutableList()
            val mineIndex = mapped.indexOf(AppTab.SETTINGS.ordinal)
            if (mineIndex >= 0) mapped.add(mineIndex, AppTab.WEB.ordinal) else mapped.add(AppTab.WEB.ordinal)
            mapped
        }
        else -> defaultDockOrder
    }
}

internal fun encodeDockOrder(order: List<Int>): Int = ("9" + order.joinToString("")).toInt()

internal object DockStyle {
    private val defaults = defaultDockOrder
    private fun read(key: String, fallback: Int) = if (KV.initialized) KV.get("dock.$key", fallback) else fallback
    var order by mutableStateOf(
        migrateDockOrder(
            read("order", 9015243).toString().removePrefix("9").mapNotNull { it.digitToIntOrNull() }
        )
    )
        private set
    val colors = listOf(Color.Unspecified, Color.White, Color.Black, Color(0xff408aff), Color(0xff00af89), Color(0xffe46588), Color(0xffea9523))
    var color by mutableStateOf(read("color", 0).coerceIn(colors.indices))
    val tint get() = colors[color]
    var size by mutableStateOf(read("font", 11).coerceIn(9,15))
    var bold by mutableStateOf(read("bold", 0) == 1)
    fun move(i: Int, j: Int) {
        if (i !in order.indices || j !in order.indices || i == j) return
        order = order.toMutableList().apply { add(j, removeAt(i)) }
        KV.put("dock.order", encodeDockOrder(order))
    }
    fun reset() {
        order = defaults
        color = 0
        size = 11
        bold = false
        listOf("order","color","font","bold").forEach { KV.delete("dock.$it") }
    }
}

@Composable internal fun DockText(label: String, fallback: Color = Color.Unspecified) {
    Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall, fontSize = DockStyle.size.sp,
        fontWeight = if (DockStyle.bold) FontWeight.Bold else FontWeight.Normal,
        color = DockStyle.tint.takeUnless { it == Color.Unspecified } ?: fallback)
}

@Composable internal fun DockEditor() {
    val dock = DockStyle
    val glass = com.github.avbox.osc.ui.theme.LiquidGlassState.config
    val sizes = com.github.avbox.osc.ui.theme.ControlSizeState
    var chosen by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.dock_drag_title), Modifier.weight(1f))
            TextButton(onClick = { dock.reset() }) { Text(stringResource(R.string.theme_reset)) }
        }
        DragSortRow(
            items = dock.order,
            modifier = Modifier.fillMaxWidth().height(68.dp * sizes.scale(2)).background(
                MaterialTheme.colorScheme.primaryContainer.copy(
                    alpha = if (glass.navbarEnabled) (1f - glass.translucency).coerceIn(.2f, 1f) else 1f
                ), RoundedCornerShape(30.dp)
            ),
            onMove = dock::move,
            onPick = { chosen = it },
        ) { id ->
            val tab = AppTab.entries.getOrNull(id)
            val highlight = if (id == chosen) MaterialTheme.colorScheme.primary.copy(alpha = .2f) else Color.Transparent
            Column(Modifier.fillMaxWidth().background(highlight, RoundedCornerShape(24.dp))
                .clickable { chosen = id }.padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(painterResource(tab?.icon ?: R.drawable.ic_dock_live), null, Modifier.size(22.dp * sizes.scale(3)),
                    tint = dock.tint.takeUnless { it == Color.Unspecified } ?: LocalContentColor.current)
                DockText(stringResource(tab?.labelRes ?: R.string.common_live))
            }
        }
        val index = dock.order.indexOf(chosen)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(enabled = index > 0, onClick = { dock.move(index,index-1) }) { Text("← 左移") }
            TextButton(enabled = index in 0 until dock.order.lastIndex, onClick = { dock.move(index,index+1) }) { Text("右移 →") }
            Spacer(Modifier.weight(1f))
            Text("粗体")
            Switch(dock.bold, { dock.bold = it; KV.put("dock.bold", if (it) 1 else 0) })
        }
        Text("字号 · ${dock.size} sp")
        Slider(dock.size.toFloat(), { dock.size = it.roundToInt() }, valueRange = 9f..15f, steps = 5,
            onValueChangeFinished = { KV.put("dock.font", dock.size) })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            dock.colors.forEachIndexed { i, color ->
                Box(Modifier.size(34.dp).background(if (i == 0) MaterialTheme.colorScheme.surfaceVariant else color,
                    RoundedCornerShape(17.dp)).clickable { dock.color = i; KV.put("dock.color", i) }, contentAlignment = Alignment.Center) {
                    if (i == 0) Text("A") else if (dock.color == i) Text("✓", color = if (i == 1) Color.Black else Color.White)
                }
            }
        }
    }
}
