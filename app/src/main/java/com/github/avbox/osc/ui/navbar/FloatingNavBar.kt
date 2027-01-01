package com.github.avbox.osc.ui.navbar

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.github.avbox.osc.ui.theme.LiquidGlassConfig
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.capsule.ContinuousCapsule
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

enum class NavAxis { Horizontal, Vertical }

data class GlassTabItem(
    val iconRes: Int,
    val label: String
)

private val LocalNavTabScale = staticCompositionLocalOf { { 1f } }

private fun Modifier.crossAxisSize(axis: NavAxis, length: Dp): Modifier =
    if (axis == NavAxis.Horizontal) height(length) else width(length)

private fun Modifier.mainAxisLength(axis: NavAxis, length: Dp): Modifier =
    if (axis == NavAxis.Horizontal) width(length) else height(length)

private fun Modifier.mainAxisStretch(axis: NavAxis): Modifier =
    if (axis == NavAxis.Horizontal) fillMaxWidth() else this

private fun Modifier.mainAxisPadding(axis: NavAxis, value: Dp): Modifier =
    if (axis == NavAxis.Horizontal) padding(horizontal = value) else padding(vertical = value)

private fun GraphicsLayerScope.setMainAxisTranslation(axis: NavAxis, value: Float) {
    if (axis == NavAxis.Horizontal) translationX = value else translationY = value
}

@Composable
private fun NavContainer(
    axis: NavAxis,
    modifier: Modifier,
    horizontalContent: @Composable RowScope.() -> Unit,
    verticalContent: @Composable ColumnScope.() -> Unit,
) {
    if (axis == NavAxis.Horizontal) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            content = horizontalContent,
        )
    } else {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            content = verticalContent,
        )
    }
}

/** 竖向（左/右）导航栏宽度：按当前 Dock 字号/粗体实测最长文字宽度自适应，避免文字被裁切，也不牵动顶部/底部栏尺寸。 */
@Composable
internal fun rememberVerticalNavWidth(labels: List<String>): Dp {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val typography = MaterialTheme.typography.labelSmall
    val maxLabelWidth = remember(labels, com.github.avbox.osc.ui.page.DockStyle.size, com.github.avbox.osc.ui.page.DockStyle.bold, density, typography) {
        val style = typography.copy(
            fontSize = com.github.avbox.osc.ui.page.DockStyle.size.sp,
            fontWeight = if (com.github.avbox.osc.ui.page.DockStyle.bold) FontWeight.Bold else FontWeight.Normal,
        )
        labels.maxOfOrNull { label ->
            measurer.measure(text = label, style = style, maxLines = 1, softWrap = false).size.width
        }?.let { with(density) { it.toDp() } } ?: 0.dp
    }
    val base = 64.dp * com.github.avbox.osc.ui.theme.ControlSizeState.scale(2)
    return maxOf(base, maxLabelWidth + 24.dp)
}

@Composable
fun FloatingNavBar(
    modifier: Modifier = Modifier,
    backdrop: Backdrop,
    axis: NavAxis,
    selectedTabIndex: () -> Int,
    onTabSelected: (Int) -> Unit,
    onReselected: (Int) -> Unit = {},
    tabs: List<GlassTabItem>,
    config: LiquidGlassConfig,
    /** 是否启用液态玻璃模糊效果（Android 12 及以上）；关闭时渲染为不透明胶囊 */
    glassEnabled: Boolean = true,
    interactive: () -> Boolean = { true },
    actionItem: GlassTabItem? = null,
    onActionClick: () -> Unit = {},
    searchItem: GlassTabItem? = null,
    onSearchClick: () -> Unit = {},
    actionSlot: Int? = null,
    /** 极简风格：只隐藏每一项的图标，其余（选中块滑动、拖拽、切页动画）全部沿用原导航栏 */
    textOnly: Boolean = false,
    /** 当前页面提供的基底背景色（如网页主题色）；为空时沿用主题 surfaceContainer */
    barBaseColor: Color? = null,
) {
    val tabsCount = tabs.size
    val liveSlot = actionItem?.let {
        actionSlot ?: if (tabsCount == 4) com.github.avbox.osc.ui.page.DockStyle.order.indexOf(com.github.avbox.osc.ui.page.DOCK_LIVE_SLOT)
        else NavMetrics.actionSlotFor(tabsCount)
    }
    val searchSlot = searchItem?.let { tabsCount + if (liveSlot != null) 1 else 0 }
    val slotCount = tabsCount + (if (liveSlot != null) 1 else 0) + (if (searchSlot != null) 1 else 0)
    fun slotOfTab(tab: Int): Int = if (liveSlot != null && tab >= liveSlot) tab + 1 else tab
    fun tabIndexOfSlot(slot: Int): Int? {
        if (slot == liveSlot || slot == searchSlot) return null
        val shifted = if (liveSlot != null && slot > liveSlot) slot - 1 else slot
        return shifted.takeIf { it in 0 until tabsCount }
    }
    val isLightTheme = !isSystemInDarkTheme()
    val isBlurEnabled = glassEnabled
    val isHorizontal = axis == NavAxis.Horizontal
    val crossDp = if (isHorizontal) {
        64.dp * com.github.avbox.osc.ui.theme.ControlSizeState.scale(2)
    } else {
        rememberVerticalNavWidth(buildList {
            addAll(tabs.map { it.label })
            actionItem?.let { add(it.label) }
            searchItem?.let { add(it.label) }
        })
    }
    // 竖向排列时按屏高限制每项高度，避免矮屏（手机横屏）溢出
    val verticalSlotDp = if (isHorizontal) {
        NavMetrics.SLOT_MAIN_DP.dp
    } else {
        val maxBar = (LocalConfiguration.current.screenHeightDp.dp - 72.dp).coerceAtLeast(160.dp)
        ((maxBar - 8.dp) / slotCount).coerceIn(36.dp, NavMetrics.SLOT_MAIN_DP.dp)
    }

    val accentColor = MaterialTheme.colorScheme.primary
    val darkBase = barBaseColor != null && barBaseColor.luminance() < 0.45f
    val containerColor = (barBaseColor ?: MaterialTheme.colorScheme.surfaceContainer).copy(
        alpha = if (isBlurEnabled) 0.4f * config.containerAlphaScale else 1f
    )

    val tabsBackdrop = rememberLayerBackdrop()
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = if (isHorizontal) Alignment.CenterStart else Alignment.TopCenter
    ) {
        val totalStridePx = if (isHorizontal) {
            if (constraints.maxWidth == Constraints.Infinity) 0f else constraints.maxWidth.toFloat()
        } else {
            with(density) { (verticalSlotDp * slotCount + 8.dp).toPx() }
        }
        val slotStridePx =
            if (totalStridePx > 0f) (totalStridePx - with(density) { 8f.dp.toPx() }) / slotCount else 0f
        val maxSlotPosition = (slotCount - 1).toFloat()

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density, totalStridePx) {
            derivedStateOf {
                if (totalStridePx == 0f) {
                    0f
                } else {
                    val fraction = (offsetAnimation.value / totalStridePx).fastCoerceIn(-1f, 1f)
                    with(density) {
                        4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                    }
                }
            }
        }

        var currentIndex by remember(selectedTabIndex) { mutableIntStateOf(selectedTabIndex()) }

        val currentOnTabSelected by rememberUpdatedState(onTabSelected)
        val currentOnReselected by rememberUpdatedState(onReselected)
        val currentInteractive by rememberUpdatedState(interactive)

        class DampedDragAnimationHolder {
            var instance: DampedDragAnimation? = null
        }
        val dampedDragAnimationHolder = remember { DampedDragAnimationHolder() }

        val dampedDragAnimation = remember(
            animationScope, tabsCount, slotCount, liveSlot, searchSlot, density, slotStridePx, isHorizontal, isLtr
        ) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = slotOfTab(selectedTabIndex()).toFloat(),
                valueRange = 0f..maxOf(slotCount - 1, 0).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                canDrag = { layerOffset ->
                    val animation = dampedDragAnimationHolder.instance
                        ?: return@DampedDragAnimation true
                    if (slotStridePx <= 0f) return@DampedDragAnimation false
                    val posInLayer = if (isHorizontal) layerOffset.x else layerOffset.y
                    val contentExtent = slotStridePx * slotCount
                    val rtl = isHorizontal && !isLtr
                    val base = if (rtl) contentExtent - slotStridePx else 0f
                    val translation =
                        animation.value.coerceIn(0f, maxSlotPosition) * slotStridePx *
                            (if (rtl) -1f else 1f)
                    base + translation + posInLayer in 0f..contentExtent
                },
                onDragStarted = {},
                onDragStopped = {
                    val slot = targetValue.fastRoundToInt().fastCoerceIn(0, slotCount - 1)
                    val page = tabIndexOfSlot(slot)
                    if (page != null) {
                        currentIndex = page
                        animateToValue(slotOfTab(page).toFloat())
                        if (page != selectedTabIndex()) {
                            currentOnTabSelected(page)
                        } else {
                            currentOnReselected(page)
                        }
                    } else {
                        animateToValue(slotOfTab(selectedTabIndex()).toFloat())
                    }
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onDrag = { _, dragAmount ->
                    if (slotStridePx > 0f && tabsCount > 1) {
                        val dragAlongAxis = if (isHorizontal) dragAmount.x else dragAmount.y
                        val direction = if (isHorizontal && !isLtr) -1f else 1f
                        updateValue(
                            (targetValue + dragAlongAxis / slotStridePx * direction)
                                .fastCoerceIn(0f, (slotCount - 1).toFloat())
                        )
                        animationScope.launch {
                            offsetAnimation.snapTo(offsetAnimation.value + dragAlongAxis)
                        }
                    }
                },
                enabled = { currentInteractive() }
            ).also { dampedDragAnimationHolder.instance = it }
        }

        LaunchedEffect(selectedTabIndex, dampedDragAnimation) {
            snapshotFlow { selectedTabIndex() }.collectLatest { index ->
                currentIndex = index
                dampedDragAnimation.animateToValue(slotOfTab(index).toFloat())
            }
        }

        val interactiveHighlight =
            if (isBlurEnabled &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                slotStridePx > 0f
            ) {
                remember(animationScope, slotStridePx) {
                    InteractiveHighlight(
                        animationScope = animationScope,
                        enabled = { currentInteractive() },
                        position = { size, _ ->
                            val stride =
                                (dampedDragAnimation.value.coerceIn(0f, maxSlotPosition) + 0.5f) *
                                    slotStridePx + panelOffset
                            if (isHorizontal) {
                                Offset(
                                    if (isLtr) stride else size.width - stride,
                                    size.height / 2f
                                )
                            } else {
                                Offset(size.width / 2f, stride)
                            }
                        }
                    )
                }
            } else {
                null
            }

        NavContainer(
            axis = axis,
            modifier = Modifier
                .graphicsLayer { setMainAxisTranslation(axis, panelOffset) }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { ContinuousCapsule },
                    effects = {
                        if (isBlurEnabled) {
                            colorControls(
                                brightness = config.contentBrightness,
                                contrast = config.contentContrast,
                                saturation = config.contentSaturation,
                            )
                            blur(config.blurDp.dp.toPx())
                            lens(
                                config.distortionDp.dp.toPx(),
                                config.distortionDp.dp.toPx(),
                                chromaticAberration = config.dispersion,
                            )
                        }
                    },
                    highlight = {
                        Highlight.Default.copy(alpha = if (isBlurEnabled) 1f else 0f)
                    },
                    shadow = {
                        Shadow.Default.copy(
                            color = Color.Black.copy(if (isLightTheme) 0.1f else 0.2f)
                        )
                    },
                    layerBlock = {
                        if (isBlurEnabled) {
                            val progress = dampedDragAnimation.pressProgress
                            val mainAxisExtent = if (isHorizontal) size.width else size.height
                            val scale = lerp(1f, 1f + 16f.dp.toPx() / mainAxisExtent, progress)
                            scaleX = scale
                            scaleY = scale
                        }
                    },
                    onDrawSurface = { drawRect(containerColor) }
                )
                .then(interactiveHighlight?.modifier ?: Modifier)
                .crossAxisSize(axis, crossDp)
                .mainAxisStretch(axis)
                .padding(4.dp),
            horizontalContent = {
                NavSlotsRow(
                    tabs = tabs,
                    actionItem = actionItem,
                    liveSlot = liveSlot,
                    searchItem = searchItem,
                    searchSlot = searchSlot,
                    slotCount = slotCount,
                    selectedTabIndex = selectedTabIndex,
                    onTabSelected = onTabSelected,
                    onActionClick = onActionClick,
                    onSearchClick = onSearchClick,
                    interactive = interactive,
                    textOnly = textOnly,
                    darkBase = darkBase,
                )
            },
            verticalContent = {
                NavSlotsColumn(
                    tabs = tabs,
                    actionItem = actionItem,
                    liveSlot = liveSlot,
                    searchItem = searchItem,
                    searchSlot = searchSlot,
                    slotCount = slotCount,
                    slotHeight = verticalSlotDp,
                    selectedTabIndex = selectedTabIndex,
                    onTabSelected = onTabSelected,
                    onActionClick = onActionClick,
                    onSearchClick = onSearchClick,
                    interactive = interactive,
                    textOnly = textOnly,
                    darkBase = darkBase,
                )
            },
        )

        CompositionLocalProvider(
            LocalNavTabScale provides {
                if (isBlurEnabled) {
                    lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
                } else {
                    1f
                }
            }
        ) {
            NavContainer(
                axis = axis,
                modifier = Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer { setMainAxisTranslation(axis, panelOffset) }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { ContinuousCapsule },
                        effects = {
                            if (isBlurEnabled) {
                                val progress = dampedDragAnimation.pressProgress
                                colorControls(
                                    brightness = config.contentBrightness,
                                    contrast = config.contentContrast,
                                    saturation = config.contentSaturation,
                                )
                                blur(config.blurDp.dp.toPx())
                                lens(
                                    config.distortionDp.dp.toPx() * progress,
                                    config.distortionDp.dp.toPx() * progress
                                )
                            }
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Default.copy(alpha = if (isBlurEnabled) progress else 0f)
                        },
                        onDrawSurface = { drawRect(containerColor) }
                    )
                    .then(interactiveHighlight?.modifier ?: Modifier)
                    .crossAxisSize(axis, crossDp - 8.dp)
                    .mainAxisStretch(axis)
                    .mainAxisPadding(axis, 4.dp)
                    .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                horizontalContent = {
                    NavSlotsRow(
                        tabs = tabs,
                        actionItem = actionItem,
                        liveSlot = liveSlot,
                        searchItem = searchItem,
                        searchSlot = searchSlot,
                        slotCount = slotCount,
                        selectedTabIndex = selectedTabIndex,
                        onTabSelected = onTabSelected,
                        onActionClick = onActionClick,
                        onSearchClick = onSearchClick,
                        interactive = interactive,
                        textOnly = textOnly,
                        darkBase = darkBase,
                    )
                },
                verticalContent = {
                    NavSlotsColumn(
                        tabs = tabs,
                        actionItem = actionItem,
                        liveSlot = liveSlot,
                        searchItem = searchItem,
                        searchSlot = searchSlot,
                        slotCount = slotCount,
                        slotHeight = verticalSlotDp,
                        selectedTabIndex = selectedTabIndex,
                        onTabSelected = onTabSelected,
                        onActionClick = onActionClick,
                        onSearchClick = onSearchClick,
                        interactive = interactive,
                        textOnly = textOnly,
                        darkBase = darkBase,
                    )
                },
            )
        }

        if (slotStridePx > 0f) {
        Box(
            Modifier
                .mainAxisPadding(axis, 4.dp)
                .graphicsLayer {
                    val contentStride = totalStridePx - with(density) { 8f.dp.toPx() }
                    val singleTabStride = contentStride / slotCount
                    val progressOffset =
                        dampedDragAnimation.value.coerceIn(0f, maxSlotPosition) * singleTabStride
                    val rtlFlipped = isHorizontal && !isLtr
                    setMainAxisTranslation(
                        axis,
                        if (rtlFlipped) -progressOffset + panelOffset else progressOffset + panelOffset
                    )
                }
                .then(interactiveHighlight?.gestureModifier ?: Modifier)
                .then(dampedDragAnimation.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                    shape = { ContinuousCapsule },
                    effects = {
                        if (isBlurEnabled) {
                            val progress = dampedDragAnimation.pressProgress
                            lens(10f.dp.toPx() * progress, 14f.dp.toPx() * progress, true)
                        }
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Default.copy(alpha = if (isBlurEnabled) progress else 0f)
                    },
                    shadow = {
                        val progress = dampedDragAnimation.pressProgress
                        Shadow(alpha = if (isBlurEnabled) progress else 0f)
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(
                            radius = 8f.dp * progress,
                            alpha = if (isBlurEnabled) progress else 0f
                        )
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        val stretch = 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        val squash = 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        if (isHorizontal) {
                            scaleX /= stretch
                            scaleY *= squash
                        } else {
                            scaleY /= stretch
                            scaleX *= squash
                        }
                    },
                    onDrawSurface = {
                        val progress = if (isBlurEnabled) dampedDragAnimation.pressProgress else 0f
                        drawRect(
                            if (isLightTheme) Color.Black.copy(0.1f)
                            else Color.White.copy(0.1f),
                            alpha = 1f - progress
                        )
                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                    }
                )
                .crossAxisSize(axis, crossDp - 8.dp)
                .mainAxisLength(
                    axis,
                    with(density) { ((totalStridePx - 8f.dp.toPx()) / slotCount).toDp() }
                )
        )
        }
    }
}

@Composable
private fun RowScope.NavSlotsRow(
    tabs: List<GlassTabItem>,
    actionItem: GlassTabItem?,
    liveSlot: Int?,
    searchItem: GlassTabItem?,
    searchSlot: Int?,
    slotCount: Int,
    selectedTabIndex: () -> Int,
    onTabSelected: (Int) -> Unit,
    onActionClick: () -> Unit,
    onSearchClick: () -> Unit,
    interactive: () -> Boolean,
    textOnly: Boolean = false,
    darkBase: Boolean = false,
) {
    val currentIndex = selectedTabIndex()
    val enabled = interactive()
    repeat(slotCount) { slot ->
        when {
            actionItem != null && slot == liveSlot -> NavTabItem(
                tab = actionItem,
                selected = false,
                enabled = enabled,
                onClick = onActionClick,
                role = Role.Button,
                modifier = Modifier.fillMaxHeight().weight(1f),
                textOnly = textOnly,
                darkBase = darkBase,
            )

            searchItem != null && slot == searchSlot -> NavTabItem(
                tab = searchItem,
                selected = false,
                enabled = enabled,
                onClick = onSearchClick,
                role = Role.Button,
                modifier = Modifier.fillMaxHeight().weight(1f),
                textOnly = textOnly,
                darkBase = darkBase,
            )

            else -> {
                val index = if (actionItem != null && liveSlot != null && slot > liveSlot) slot - 1 else slot
                if (index in tabs.indices) NavTabItem(
                    tab = tabs[index],
                    selected = index == currentIndex,
                    enabled = enabled,
                    onClick = { onTabSelected(index) },
                    modifier = Modifier.fillMaxHeight().weight(1f),
                    textOnly = textOnly,
                    darkBase = darkBase,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.NavSlotsColumn(
    tabs: List<GlassTabItem>,
    actionItem: GlassTabItem?,
    liveSlot: Int?,
    searchItem: GlassTabItem?,
    searchSlot: Int?,
    slotCount: Int,
    slotHeight: Dp,
    selectedTabIndex: () -> Int,
    onTabSelected: (Int) -> Unit,
    onActionClick: () -> Unit,
    onSearchClick: () -> Unit,
    interactive: () -> Boolean,
    textOnly: Boolean = false,
    darkBase: Boolean = false,
) {
    val currentIndex = selectedTabIndex()
    val enabled = interactive()
    repeat(slotCount) { slot ->
        when {
            actionItem != null && slot == liveSlot -> NavTabItem(
                tab = actionItem,
                selected = false,
                enabled = enabled,
                onClick = onActionClick,
                role = Role.Button,
                modifier = Modifier.fillMaxWidth().height(slotHeight),
                textOnly = textOnly,
                darkBase = darkBase,
            )

            searchItem != null && slot == searchSlot -> NavTabItem(
                tab = searchItem,
                selected = false,
                enabled = enabled,
                onClick = onSearchClick,
                role = Role.Button,
                modifier = Modifier.fillMaxWidth().height(slotHeight),
                textOnly = textOnly,
                darkBase = darkBase,
            )

            else -> {
                val index = if (actionItem != null && liveSlot != null && slot > liveSlot) slot - 1 else slot
                if (index in tabs.indices) NavTabItem(
                    tab = tabs[index],
                    selected = index == currentIndex,
                    enabled = enabled,
                    onClick = { onTabSelected(index) },
                    modifier = Modifier.fillMaxWidth().height(slotHeight),
                    textOnly = textOnly,
                    darkBase = darkBase,
                )
            }
        }
    }
}

@Composable
private fun NavTabItem(
    tab: GlassTabItem,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    role: Role = Role.Tab,
    textOnly: Boolean = false,
    darkBase: Boolean = false,
) {
    val scale = LocalNavTabScale.current
    val scheme = MaterialTheme.colorScheme
    val iconColor = when {
        darkBase && selected -> Color.White
        darkBase -> Color.White.copy(alpha = 0.74f)
        selected -> scheme.onSecondaryContainer
        else -> scheme.onSurfaceVariant
    }
    val textColor = when {
        darkBase && selected -> Color.White
        darkBase -> Color.White.copy(alpha = 0.74f)
        selected -> scheme.onSecondaryContainer
        else -> scheme.onSurfaceVariant
    }
    Column(
        modifier = modifier
            .clip(ContinuousCapsule)
            .clickable(
                enabled = enabled,
                interactionSource = null,
                indication = null,
                role = role,
                onClick = onClick
            )
            .graphicsLayer {
                val currentScale = scale()
                scaleX = currentScale
                scaleY = currentScale
            },
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!textOnly) {
            Icon(
                painter = painterResource(tab.iconRes),
                contentDescription = null,
                tint = com.github.avbox.osc.ui.page.DockStyle.tint.takeUnless { it == androidx.compose.ui.graphics.Color.Unspecified } ?: iconColor,
                modifier = Modifier.size(minOf(24.dp * com.github.avbox.osc.ui.theme.ControlSizeState.scale(3), (64.dp * com.github.avbox.osc.ui.theme.ControlSizeState.scale(2) - 26.dp).coerceAtLeast(12.dp)))
            )
        }
        com.github.avbox.osc.ui.page.DockText(tab.label, textColor)
    }
}

/** 首页下滑时导航栏收起成的小胶囊，沿用底栏玻璃渲染；点击可展开回完整导航栏。 */
@Composable
fun NavCollapsedCapsule(
    tab: GlassTabItem,
    backdrop: Backdrop,
    config: LiquidGlassConfig,
    glassEnabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLightTheme = !isSystemInDarkTheme()
    val isBlurEnabled = glassEnabled
    val containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(
        alpha = if (isBlurEnabled) 0.4f * config.containerAlphaScale else 1f
    )
    val capsuleHeight = 44.dp * com.github.avbox.osc.ui.theme.ControlSizeState.scale(2)
    Box(
        modifier = modifier
            .width(capsuleHeight * 1.65f)
            .height(capsuleHeight)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { ContinuousCapsule },
                effects = {
                    if (isBlurEnabled) {
                        colorControls(
                            brightness = config.contentBrightness,
                            contrast = config.contentContrast,
                            saturation = config.contentSaturation,
                        )
                        blur(config.blurDp.dp.toPx())
                        lens(
                            config.distortionDp.dp.toPx(),
                            config.distortionDp.dp.toPx(),
                            chromaticAberration = config.dispersion,
                        )
                    }
                },
                highlight = { Highlight.Default.copy(alpha = if (isBlurEnabled) 1f else 0f) },
                shadow = {
                    Shadow.Default.copy(
                        color = Color.Black.copy(if (isLightTheme) 0.1f else 0.2f)
                    )
                },
                onDrawSurface = { drawRect(containerColor) }
            )
            .clip(ContinuousCapsule)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(tab.iconRes),
            contentDescription = tab.label,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp * com.github.avbox.osc.ui.theme.ControlSizeState.scale(3))
        )
    }
}
