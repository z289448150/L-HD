package com.github.avbox.osc.web

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import android.view.ViewGroup

/** 当前主题是否为浅色（用于玻璃/卡片底色适配）。 */
@Composable
internal fun webIsLight(): Boolean = MaterialTheme.colorScheme.surface.luminance() > 0.5f

@Composable
internal fun webCardColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (webIsLight()) Color(0xFFFAF8FF) else scheme.surfaceContainerHigh
}

@Composable
internal fun webFieldColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (webIsLight()) Color(0xFFECEEF8) else scheme.surfaceContainerHighest
}

@Composable
internal fun webPageBackground(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (webIsLight()) Color(0xFFEBEDFB) else scheme.background
}

/** 与 LHD 首页顶部栏/底部导航一致的玻璃胶囊材质。 */
@Composable
internal fun Modifier.webGlass(shape: Shape): Modifier {
    val scheme = MaterialTheme.colorScheme
    val light = webIsLight()
    val base = if (light) Color.White.copy(alpha = 0.86f) else scheme.surfaceContainerHigh.copy(alpha = 0.86f)
    val borderColor = if (light) Color.White.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.14f)
    return this
        .shadow(
            elevation = 8.dp,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.10f),
            spotColor = Color.Black.copy(alpha = 0.16f),
        )
        .clip(shape)
        .background(base)
        .border(1.dp, borderColor, shape)
}

/** 站点圆角徽标：双色渐变底 + 首字。 */
@Composable
internal fun WebSiteBadge(
    site: WebSite,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    corner: Dp = 13.dp,
) {
    val colors = webSiteTint(site.tintIndex)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = site.mark,
            color = Color(0xFFF5F1E8),
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp,
            maxLines = 1,
        )
    }
}

/** 玻璃圆形图标按钮（顶部栏 / 沉浸工具条）。 */
@Composable
internal fun WebCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 22.dp,
    glass: Boolean = true,
) {
    val shape = CircleShape
    val tint = MaterialTheme.colorScheme.onSurface
    var m = modifier.size(size)
    if (glass) m = m.webGlass(shape)
    Box(
        modifier = m
            .clip(shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** 透明无涟漪点击（用于遮罩关闭）。 */
@Composable
internal fun Modifier.webPlainClick(onClick: () -> Unit): Modifier =
    clickable(
        interactionSource = rememberNoIndication(),
        indication = null,
        onClick = onClick,
    )

@Composable
private fun rememberNoIndication(): androidx.compose.foundation.interaction.MutableInteractionSource =
    androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

/**
 * 全屏 Dialog（用于站点库 Sheet 与添加/编辑弹窗），
 * 独立窗口保证浮层盖住宿主底部导航，且不依赖宿主 SheetHost。
 */
@Composable
internal fun WebFullscreenDialog(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
        ),
    ) {
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                window.setDimAmount(0f)
                window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
        }
        content()
    }
}

/** HTML5 全屏视频等原生视图的宿主容器。 */
@Composable
internal fun WebNativeViewHost(view: android.view.View, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            android.widget.FrameLayout(ctx).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                addView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            }
        },
        onRelease = { parent ->
            (view.parent as? ViewGroup)?.removeView(view)
            parent.removeAllViews()
        },
    )
}
