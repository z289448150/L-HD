package com.github.avbox.osc.web

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.avbox.osc.R

// ---------------------------------------------------------------------------
// 顶部玻璃栏 + 加载进度
// ---------------------------------------------------------------------------

@Composable
internal fun WebTopChrome(
    site: WebSite?,
    loading: Boolean,
    progress: Int,
    onBack: () -> Unit,
    onSiteClick: () -> Unit,
    onRefresh: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WebCircleButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.web_back),
                onClick = onBack,
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (site != null) {
                    val twoLines = site.host.isNotBlank() &&
                        !site.host.equals(site.displayTitle, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .widthIn(max = 300.dp)
                            .height(48.dp)
                            .webGlass(RoundedCornerShape(50))
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onSiteClick)
                            .padding(start = 10.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WebSiteBadge(site, size = 30.dp, corner = 10.dp)
                        Spacer(Modifier.width(8.dp))
                        Column(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = site.displayTitle,
                                fontSize = 14.5.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (twoLines) {
                                Text(
                                    text = site.host,
                                    fontSize = 10.5.sp,
                                    lineHeight = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
            WebCircleButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.web_refresh),
                onClick = onRefresh,
            )
            Spacer(Modifier.width(8.dp))
            WebCircleButton(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = stringResource(R.string.web_more),
                onClick = onMoreClick,
            )
        }
        if (loading) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .align(Alignment.CenterHorizontally)
                    .width(420.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0, 100) / 100f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 更多菜单
// ---------------------------------------------------------------------------

@Composable
internal fun WebMenu(
    desktop: Boolean,
    onDismiss: () -> Unit,
    onCopyLink: () -> Unit,
    onExternal: () -> Unit,
    onToggleDesktop: () -> Unit,
    onImmersive: () -> Unit,
    onClearData: () -> Unit,
    onManageSites: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val surface = webCardColor()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 72.dp, end = 20.dp)
                .width(254.dp)
                .shadow(20.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = .16f), spotColor = Color.Black.copy(alpha = .2f))
                .clip(shape)
                .background(surface)
                .border(1.dp, Color.White.copy(alpha = if (webIsLight()) .85f else .08f), shape)
                .padding(7.dp),
        ) {
            WebMenuItem(Icons.Rounded.Link, stringResource(R.string.web_menu_copy), onCopyLink)
            WebMenuItem(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(R.string.web_menu_external), onExternal)
            WebMenuItem(
                icon = Icons.Rounded.DesktopWindows,
                label = stringResource(R.string.web_menu_desktop),
                onClick = onToggleDesktop,
                trailing = { WebMiniSwitch(desktop) },
            )
            Box(
                Modifier
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(scheme.onSurface.copy(alpha = 0.08f)),
            )
            WebMenuItem(Icons.Rounded.Fullscreen, stringResource(R.string.web_menu_immersive), onImmersive)
            WebMenuItem(Icons.Rounded.CleaningServices, stringResource(R.string.web_menu_clear), onClearData)
            WebMenuItem(Icons.Rounded.Tune, stringResource(R.string.web_menu_manage), onManageSites)
        }
    }
}

@Composable
private fun WebMenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(11.dp))
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
        )
        trailing?.invoke()
    }
}

@Composable
private fun WebMiniSwitch(checked: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .width(36.dp)
            .height(21.dp)
            .clip(RoundedCornerShape(50))
            .background(if (checked) scheme.primary else scheme.outline.copy(alpha = 0.55f)),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(horizontal = 2.5.dp)
                .size(16.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

// ---------------------------------------------------------------------------
// 空态 / 错误态
// ---------------------------------------------------------------------------

@Composable
internal fun WebEmptyState(onAdd: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val light = webIsLight()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(webPageBackground())
            .navigationBarsPadding()
            .padding(bottom = 64.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 32.dp)) {
            Box(
                modifier = Modifier
                    .size(118.dp)
                    .shadow(18.dp, RoundedCornerShape(38.dp), clip = false, ambientColor = Color.Black.copy(alpha = .12f), spotColor = Color.Black.copy(alpha = .14f))
                    .clip(RoundedCornerShape(38.dp))
                    .background(
                        Brush.linearGradient(
                            if (light) listOf(Color.White, Color(0xFFE3E7FB))
                            else listOf(scheme.surfaceContainerHigh, scheme.surfaceContainerHighest)
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = if (light) Color(0xFF3C5AC6) else scheme.primary,
                    modifier = Modifier.size(52.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.web_empty_title),
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(9.dp))
            Text(
                text = stringResource(R.string.web_empty_desc),
                fontSize = 13.5.sp,
                lineHeight = 23.sp,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            WebPrimaryButton(
                icon = Icons.Rounded.Add,
                label = stringResource(R.string.web_add_site),
                onClick = onAdd,
            )
        }
    }
}

@Composable
internal fun WebErrorState(url: String, onRetry: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(webPageBackground())
            .navigationBarsPadding()
            .padding(top = 96.dp, bottom = 80.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(max = 460.dp).padding(horizontal = 28.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .shadow(16.dp, RoundedCornerShape(30.dp), clip = false, ambientColor = Color.Black.copy(alpha = .10f), spotColor = Color.Black.copy(alpha = .12f))
                    .clip(RoundedCornerShape(30.dp))
                    .background(webCardColor()),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.web_error_title), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.web_error_desc),
                fontSize = 13.sp,
                lineHeight = 22.sp,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (url.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(scheme.onSurface.copy(alpha = 0.05f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = url,
                        fontSize = 11.5.sp,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            WebPrimaryButton(
                icon = Icons.Rounded.Refresh,
                label = stringResource(R.string.web_reload),
                onClick = onRetry,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 沉浸模式：悬浮球 + 工具条 + 提示
// ---------------------------------------------------------------------------

@Composable
internal fun WebImmersiveControls(
    barOpen: Boolean,
    tipVisible: Boolean,
    onToggleBar: () -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSwitchSite: () -> Unit,
    onExit: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = tipVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 38.dp),
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC101624))
                    .padding(horizontal = 15.dp, vertical = 7.dp),
            ) {
                Text(
                    text = stringResource(R.string.web_immersive_tip),
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                )
            }
        }

        AnimatedVisibility(
            visible = barOpen,
            enter = fadeIn() + scaleIn(initialScale = 0.92f, transformOrigin = TransformOrigin(1f, 0.5f)),
            exit = fadeOut() + scaleOut(targetScale = 0.92f, transformOrigin = TransformOrigin(1f, 0.5f)),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 86.dp, bottom = 30.dp),
        ) {
            Row(
                modifier = Modifier
                    .webGlass(RoundedCornerShape(50))
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                WebCircleButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.web_back),
                    onClick = onBack,
                    size = 42.dp,
                    iconSize = 19.dp,
                    glass = false,
                )
                WebCircleButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.web_refresh),
                    onClick = onRefresh,
                    size = 42.dp,
                    iconSize = 19.dp,
                    glass = false,
                )
                WebCircleButton(
                    icon = Icons.Rounded.SwapHoriz,
                    contentDescription = stringResource(R.string.web_switch_site),
                    onClick = onSwitchSite,
                    size = 42.dp,
                    iconSize = 19.dp,
                    glass = false,
                )
                WebCircleButton(
                    icon = Icons.Rounded.FullscreenExit,
                    contentDescription = stringResource(R.string.web_exit_immersive),
                    onClick = onExit,
                    size = 42.dp,
                    iconSize = 19.dp,
                    glass = false,
                )
            }
        }

        WebCircleButton(
            icon = Icons.Rounded.Public,
            contentDescription = stringResource(R.string.web_immersive),
            onClick = onToggleBar,
            size = 54.dp,
            iconSize = 24.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 26.dp, bottom = 30.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// 通用小组件
// ---------------------------------------------------------------------------

@Composable
internal fun WebPrimaryButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(scheme.primary)
            .clickable(onClick = onClick)
            .padding(horizontal = 26.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(7.dp))
        Text(label, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = scheme.onPrimary)
    }
}

@Composable
internal fun WebToast(text: String?, modifier: Modifier = Modifier) {
    if (text == null) return
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xE6181D2A))
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text(text, fontSize = 13.sp, color = Color.White, maxLines = 2, textAlign = TextAlign.Center)
    }
}
