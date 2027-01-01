@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.github.avbox.osc.ui.page

import androidx.compose.ui.draw.clip

import com.github.avbox.osc.api.AppBootstrap
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.github.avbox.osc.R
import com.github.avbox.osc.server.ControlManager
import com.github.avbox.osc.ui.LivePlayActivity
import com.github.avbox.osc.ui.components.AVBoxAlertDialog
import com.github.avbox.osc.ui.components.LocalTopBarGlassPauseRecording
import com.github.avbox.osc.ui.components.LocalSheetDismissThen
import com.github.avbox.osc.ui.components.LocalSheetHost
import com.github.avbox.osc.ui.components.SheetHost
import com.github.avbox.osc.ui.components.SheetHostState
import com.github.avbox.osc.ui.LayoutPreference
import com.github.avbox.osc.ui.currentWindowWidthClass
import com.github.avbox.osc.ui.navbar.FloatingNavBar
import com.github.avbox.osc.ui.navbar.GlassTabItem
import com.github.avbox.osc.ui.navbar.NavAxis
import com.github.avbox.osc.ui.navbar.NavCollapsedCapsule
import com.github.avbox.osc.ui.navbar.NavMetrics
import com.github.avbox.osc.ui.navbar.NavPosition
import com.github.avbox.osc.ui.navbar.rememberVerticalNavWidth
import com.github.avbox.osc.ui.settings.UiSettingsState
import com.github.avbox.osc.ui.theme.LiquidGlassState
import com.github.avbox.osc.util.ActivityStack
import com.github.avbox.osc.boot.BootGuard
import com.github.avbox.osc.util.HomeSettings
import com.github.avbox.osc.web.WebModule
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch

internal enum class AppTab(@StringRes val labelRes: Int, @DrawableRes val icon: Int) {
    HOME(R.string.tab_home, R.drawable.ic_dock_home),
    BRANDS(R.string.tab_brands, R.drawable.ic_dock_brands),
    RECORDS(R.string.tab_records, R.drawable.ic_dock_records),
    SETTINGS(R.string.tab_mine, R.drawable.ic_dock_mine),
    WEB(R.string.tab_web, R.drawable.ic_dock_web),
}

@Composable
fun MainScreen() {
    LaunchedEffect(Unit) { AppBootstrap.start() }
    val boot by AppBootstrap.state.collectAsState()
    Box(modifier = Modifier.fillMaxSize()) {
        MainContent()
        if (boot is AppBootstrap.Boot.Error) {
            BootErrorDialog((boot as AppBootstrap.Boot.Error).msg)
        }
    }
}

@Composable
private fun BootErrorDialog(msg: String) {
    AVBoxAlertDialog(
        onDismissRequest = {},
        dismissible = false,
        title = { Text(stringResource(R.string.config_load_failed)) },
        text = { Text(msg) },
        confirmButton = {
            val dismissThen = LocalSheetDismissThen.current
            TextButton(onClick = { dismissThen { AppBootstrap.retry() } }) {
                Text(stringResource(R.string.common_retry))
            }
        },
        dismissButton = {
            val dismissThen = LocalSheetDismissThen.current
            TextButton(onClick = { dismissThen { AppBootstrap.continueOffline() } }) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun MainContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 页面物理顺序跟随底部导航显示顺序（DockStyle.order 去掉直播槽），
    // 切页动画方向才会和导航栏顺序一致（此前按 AppTab 索引排，网页/我的 方向相反）
    val tabOrder = remember(DockStyle.order) { DockStyle.order.filter { it != DOCK_LIVE_SLOT } }
    val pagerState = rememberPagerState(pageCount = { tabOrder.size })
    val selectedOrdinal = remember { androidx.compose.runtime.mutableIntStateOf(AppTab.HOME.ordinal) }
    // Dock 顺序变化时保持当前板块不变
    LaunchedEffect(tabOrder) {
        val page = tabOrder.indexOf(selectedOrdinal.intValue)
        if (page >= 0 && page != pagerState.currentPage) pagerState.scrollToPage(page)
    }
    LaunchedEffect(pagerState.settledPage) {
        tabOrder.getOrNull(pagerState.settledPage)?.let { selectedOrdinal.intValue = it }
    }
    val brandId = androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    val brandSearch = remember { androidx.compose.runtime.mutableStateOf(false) }
    val homeViewModel: HomeViewModel = viewModel()
    val homeBackground = remember { androidx.compose.runtime.mutableStateOf<HomeBackground?>(null) }

    LaunchedEffect(Unit) {
        if (homeViewModel.defaultLiveLaunched) return@LaunchedEffect
        AppBootstrap.state.collect { boot ->
            if (boot is AppBootstrap.Boot.Ready && !homeViewModel.defaultLiveLaunched) {
                homeViewModel.markDefaultLiveLaunched()
                val disabled = BootGuard.takeSafeDisabledNotice()
                if (disabled.isNotEmpty()) {
                    Toast.makeText(context, context.getString(R.string.toast_source_auto_disabled), Toast.LENGTH_LONG).show()
                }
                if (UiSettingsState.config.defaultLoadLive) {
                    context.startActivity(Intent(context, LivePlayActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION))
                }
            }
        }
    }

    LaunchedEffect(pagerState) {
        withFrameNanos { }
        withFrameNanos { }
        pagerState.scrollBy(1f)
        pagerState.scrollBy(-1f)
    }

    BackHandler {
        if (homeViewModel.onBackPressedOnce()) {
            ActivityStack.getInstance().finishAllActivity()
            ControlManager.get().stopServer()
            (context as? Activity)?.finishAffinity()
        } else {
            Toast.makeText(context, context.getString(R.string.toast_press_again_to_exit), Toast.LENGTH_SHORT).show()
        }
    }

    val sheetHost = remember { SheetHostState() }
    val navConfig = UiSettingsState.config
    val navLiveHidden = navConfig.navLiveHidden
    val navBrandsHidden = navConfig.navBrandsHidden
    val navSearchStandalone = navConfig.navSearchStandalone
    val navMinimal = navConfig.navMinimal
    val webImmersive = remember { androidx.compose.runtime.mutableStateOf(false) }
    val webPageColor = remember { androidx.compose.runtime.mutableStateOf<Int?>(null) }
    LaunchedEffect(pagerState.currentPage) {
        if (AppTab.entries.getOrNull(tabOrder.getOrElse(pagerState.currentPage) { -1 }) != AppTab.WEB) webImmersive.value = false
    }
    // 参数为 AppTab.ordinal，按底部导航显示顺序映射到 pager 页索引后再滚动
    val selectTab: (Int) -> Unit = remember(scope, pagerState, tabOrder) {
        { ordinal ->
            val page = tabOrder.indexOf(ordinal)
            if (page >= 0) {
                selectedOrdinal.intValue = ordinal
                scope.launch {
                    if (!UiSettingsState.config.navAnimationDisabled) {
                        pagerState.animateScrollToPage(page)
                    } else {
                        pagerState.scrollToPage(page)
                    }
                }
            }
        }
    }
    val openBrand: (String) -> Unit = remember(selectTab, brandSearch, brandId) {
        { id ->
            if (!UiSettingsState.config.navBrandsHidden) {
                brandSearch.value = false
                brandId.value = id
                selectTab(AppTab.BRANDS.ordinal)
            }
        }
    }
    val liquidGlassConfig = LiquidGlassState.config
    val liquidGlassEnabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val liquidBackdropBgColor = MaterialTheme.colorScheme.surfaceContainer
    val liquidBackdropOnDraw: ContentDrawScope.() -> Unit =
        remember(liquidBackdropBgColor) {
            { drawRect(liquidBackdropBgColor); drawContent() }
        }
    val liquidBackdrop = rememberLayerBackdrop(onDraw = liquidBackdropOnDraw)
    val pauseGlassRecording: () -> Boolean = remember(pagerState, sheetHost) {
        { pagerState.isScrollInProgress || sheetHost.request != null }
    }
    val pauseTopBarRecording: () -> Boolean = remember(pagerState) {
        { pagerState.isScrollInProgress }
    }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    val tablet = com.github.avbox.osc.ui.adaptive().tablet
    val currentTab = AppTab.entries.getOrNull(tabOrder.getOrElse(pagerState.currentPage) { -1 })
    val homeActive = currentTab == AppTab.HOME
    val homeHidden = remember(homeActive, density, tablet) { androidx.compose.runtime.mutableStateOf(false) }
    val brandActive = currentTab == AppTab.BRANDS
    val navHidden = remember(brandActive, density, tablet) { androidx.compose.runtime.mutableStateOf(false) }
    // 极简风格导航只在横屏生效；竖屏（尤其小屏手机）完全沿用原有导航逻辑
    val landscape = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
    val minimalNavActive = navMinimal && landscape
    // 导航栏位置仅在“界面布局模式 = 平板模式”生效，其他模式回退底部
    val navPosition = if (LayoutPreference.mode == "tablet") navConfig.navPosition else NavPosition.BOTTOM
    val navAxis = navPosition.axis
    // 暂时移除“下滑收起为小胶囊”：导航栏在上/下/左/右所有位置都常驻显示
    val navCollapsed = false
    val homeCollapse = androidx.compose.animation.core.animateFloatAsState(
        if (navCollapsed) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(
            340,
            easing = androidx.compose.animation.core.FastOutSlowInEasing,
        ), label = "homeNavCollapse")
    val railMode = navAxis == NavAxis.Vertical
    val navBarsPadding = WindowInsets.navigationBars.asPaddingValues()
    val navBandExtent = NavMetrics.BAND_EXTENT_DP.dp
    val liquidBackdropBounds: (Size) -> Rect? = remember(density, navBandExtent, navPosition) {
        { size ->
            val extentPx = with(density) { navBandExtent.toPx() }
            when (navPosition) {
                NavPosition.BOTTOM -> Rect(0f, size.height - extentPx, size.width, size.height)
                NavPosition.TOP -> Rect(0f, 0f, size.width, extentPx)
                NavPosition.START -> Rect(0f, 0f, extentPx, size.height)
                NavPosition.END -> Rect(size.width - extentPx, 0f, size.width, size.height)
            }
        }
    }
    val navReserve = NavMetrics.FLOATING_OVERLAY_DP.dp
    val navBarCross = 64.dp * com.github.avbox.osc.ui.theme.ControlSizeState.scale(2)
    // 顶部导航占位：与顶部栏垂直居中，底部留一个 MARGIN；供设置标题/厂牌/网页等避让
    val topNavInset = ((64.dp - navBarCross) / 2).coerceAtLeast(0.dp) + navBarCross + NavMetrics.MARGIN_DP.dp
    val tabLabels = AppTab.entries.map { stringResource(it.labelRes) }
    val navWebHidden = navConfig.navWebHidden
    val pages = remember(DockStyle.order, navBrandsHidden, navWebHidden) {
        DockStyle.order.filter {
            it != DOCK_LIVE_SLOT &&
                !(navBrandsHidden && it == AppTab.BRANDS.ordinal) &&
                !(navWebHidden && it == AppTab.WEB.ordinal)
        }
    }
    val liveActionSlot = remember(DockStyle.order, navBrandsHidden, navWebHidden) {
        val livePosition = DockStyle.order.indexOf(DOCK_LIVE_SLOT)
        if (livePosition < 0) null else DockStyle.order.take(livePosition).count {
            it != DOCK_LIVE_SLOT &&
                !(navBrandsHidden && it == AppTab.BRANDS.ordinal) &&
                !(navWebHidden && it == AppTab.WEB.ordinal)
        }
    }
    val glassTabs = remember(tabLabels, pages) {
        pages.map { index -> GlassTabItem(AppTab.entries[index].icon, tabLabels[index]) }
    }
    val homeTabItem = remember(tabLabels) { GlassTabItem(AppTab.HOME.icon, tabLabels[AppTab.HOME.ordinal]) }
    val brandTabItem = remember(tabLabels) { GlassTabItem(AppTab.BRANDS.icon, tabLabels[AppTab.BRANDS.ordinal]) }
    val liveActionLabel = stringResource(R.string.common_live)
    val liveActionItem = remember(liveActionLabel) { GlassTabItem(R.drawable.ic_dock_live, liveActionLabel) }
    val searchLabel = stringResource(R.string.common_search)
    val searchActionItem = remember(searchLabel) { GlassTabItem(R.drawable.ic_home_search, searchLabel) }
    // 竖向导航宽度随 Dock 字号自适应；内容按实际宽度 + 边距预留，必要时自动扩大
    val navBaseColor = if (currentTab == AppTab.WEB) webPageColor.value?.let { Color(it) } else null
    val verticalNavWidth = rememberVerticalNavWidth(buildList {
        addAll(glassTabs.map { it.label })
        if (!navLiveHidden) add(liveActionLabel)
        if (!navSearchStandalone) add(searchLabel)
    })
    val sideReserve = maxOf(navReserve, verticalNavWidth + NavMetrics.MARGIN_DP.dp + 16.dp)
    val pageContentPadding: PaddingValues = when (navPosition) {
        NavPosition.BOTTOM -> PaddingValues(
            bottom = navBarsPadding.calculateBottomPadding() + navReserve,
        )
        NavPosition.TOP -> PaddingValues(
            top = topNavInset,
            bottom = navBarsPadding.calculateBottomPadding(),
        )
        NavPosition.START -> PaddingValues(
            start = sideReserve + navBarsPadding.calculateStartPadding(layoutDirection),
            end = navBarsPadding.calculateEndPadding(layoutDirection),
            bottom = navBarsPadding.calculateBottomPadding(),
        )
        NavPosition.END -> PaddingValues(
            start = navBarsPadding.calculateStartPadding(layoutDirection),
            end = sideReserve + navBarsPadding.calculateEndPadding(layoutDirection),
            bottom = navBarsPadding.calculateBottomPadding(),
        )
    }
    val openLive: () -> Unit = remember(context) {
        { context.startActivity(Intent(context, LivePlayActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)) }
    }
    val openSearch: () -> Unit = {
        if (AppTab.entries.getOrNull(tabOrder.getOrElse(pagerState.currentPage) { -1 }) == AppTab.BRANDS) brandSearch.value = true
        else context.jumpToSearch("")
    }
    CompositionLocalProvider(
        LocalSheetHost provides sheetHost,
        LocalTopBarGlassPauseRecording provides pauseTopBarRecording,
    ) {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (liquidGlassEnabled) {
                            Modifier.layerBackdrop(liquidBackdrop, liquidBackdropBounds, pauseGlassRecording)
                        } else {
                            Modifier
                        }
                    ),
            ) {
                HorizontalPager(
                    state = pagerState,
                    // 禁用主界面左右滑动切换板块；点击导航仍走 animateScrollToPage，导航动画与底栏拖动不受影响
                    userScrollEnabled = false,
                    beyondViewportPageCount = 3,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                        val pageLifecycleOwner = rememberLifecycleOwner(
                            maxLifecycle = if (page == pagerState.targetPage) {
                                Lifecycle.State.RESUMED
                            } else {
                                Lifecycle.State.STARTED
                            }
                        )
                        CompositionLocalProvider(LocalLifecycleOwner provides pageLifecycleOwner) {
                            when (AppTab.entries[tabOrder.getOrElse(page) { AppTab.HOME.ordinal }]) {
                                AppTab.HOME -> HomePage(
                                    homeViewModel,
                                    pageContentPadding,
                                    homeHidden,
                                    onBackground = { homeBackground.value = it },
                                    openBrand = openBrand,
                                )
                                AppTab.RECORDS -> RecordsPage(contentPadding = pageContentPadding)
                                AppTab.BRANDS -> Box(
                                    Modifier.fillMaxSize().graphicsLayer {
                                        alpha = if (UiSettingsState.config.navBrandsHidden) 0f else 1f
                                    }
                                ) {
                                    BrandPage(
                                        homeViewModel,
                                        pageContentPadding,
                                        brandSearch,
                                        brandActive,
                                        navHidden,
                                        brandId,
                                        homeBackground,
                                    )
                                }
                                AppTab.SETTINGS -> SettingsPage(contentPadding = pageContentPadding)
                                AppTab.WEB -> WebModule.Content(
                                    modifier = Modifier.fillMaxSize(),
                                    hideStatusBar = UiSettingsState.config.hideStatusBar,
                                    onImmersiveChange = { webImmersive.value = it },
                                    topInset = if (navPosition == NavPosition.TOP) topNavInset else 0.dp,
                                    contentPadding = if (navAxis == NavAxis.Vertical) pageContentPadding else PaddingValues(0.dp),
                                    onPageBaseColorChange = { webPageColor.value = it },
                                )
                            }
                        }
                    }
                }
            if (!webImmersive.value) {
                val homeHorizontal = HomeSettings.layoutFlow.collectAsStateWithLifecycle().value ==
                    HomeSettings.HomeLayout.Horizontal
                if ((navPosition == NavPosition.BOTTOM || navPosition == NavPosition.TOP) && !homeHorizontal) {
                    val scrimColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f)
                    val scrimAtTop = navPosition == NavPosition.TOP
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(navBandExtent)
                            .graphicsLayer { alpha = 1f - homeCollapse.value }
                            .align(if (scrimAtTop) Alignment.TopCenter else Alignment.BottomCenter)
                            .background(
                                if (scrimAtTop) {
                                    Brush.verticalGradient(0f to scrimColor, 1f to Color.Transparent)
                                } else {
                                    Brush.verticalGradient(0f to Color.Transparent, 1f to scrimColor)
                                }
                            ),
                    )
                }
                Box(
                    modifier = when (navPosition) {
                        NavPosition.BOTTOM -> Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                            .padding(horizontal = 16.dp)
                            .padding(bottom = NavMetrics.MARGIN_DP.dp)
                        NavPosition.TOP -> {
                            // 与顶部栏（64dp 高）垂直居中对齐
                            val topGap = ((64.dp - navBarCross) / 2).coerceAtLeast(0.dp)
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                                .padding(horizontal = 16.dp)
                                .padding(top = topGap)
                        }
                        NavPosition.START -> Modifier
                            .align(Alignment.CenterStart)
                            .windowInsetsPadding(WindowInsets.systemBars)
                            .padding(vertical = 16.dp)
                            .padding(start = NavMetrics.MARGIN_DP.dp)
                        NavPosition.END -> Modifier
                            .align(Alignment.CenterEnd)
                            .windowInsetsPadding(WindowInsets.systemBars)
                            .padding(vertical = 16.dp)
                            .padding(end = NavMetrics.MARGIN_DP.dp)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    val screenWidth = com.github.avbox.osc.ui.adaptive().width
                    val centered = tablet && screenWidth >= 600
                    val searchSize = (NavMetrics.BAR_CROSS_DP * com.github.avbox.osc.ui.theme.ControlSizeState.scale(2) * com.github.avbox.osc.ui.theme.ControlSizeState.scale(4)).dp.coerceAtLeast(48.dp)
                    val standaloneBarMax = if (centered) {
                        (screenWidth * .40f).coerceIn(360f, 560f).dp
                    } else {
                        (screenWidth - 32f - 12f - searchSize.value).coerceAtLeast(240f).dp
                    }
                    AnimatedContent(
                        targetState = navCollapsed,
                        transitionSpec = {
                            val collapseEase = androidx.compose.animation.core.FastOutSlowInEasing
                            (fadeIn(androidx.compose.animation.core.tween(360, easing = collapseEase)) +
                                scaleIn(androidx.compose.animation.core.tween(360, easing = collapseEase), initialScale = 0.7f)) togetherWith
                                (fadeOut(androidx.compose.animation.core.tween(260, easing = collapseEase)) +
                                    scaleOut(androidx.compose.animation.core.tween(260, easing = collapseEase), targetScale = 0.7f))
                        },
                        contentAlignment = Alignment.Center,
                        label = "homeNavCollapse",
                    ) { collapsed ->
                        if (collapsed) {
                            NavCollapsedCapsule(
                                tab = if (brandActive) brandTabItem else homeTabItem,
                                backdrop = liquidBackdrop,
                                config = liquidGlassConfig,
                                glassEnabled = liquidGlassEnabled,
                                onClick = {
                                    if (brandActive) navHidden.value = false else homeHidden.value = false
                                },
                            )
                        } else if (navSearchStandalone) {
                        val navBarContent: @Composable () -> Unit = {
                            FloatingNavBar(
                                modifier = if (navAxis == NavAxis.Horizontal) Modifier.widthIn(max = standaloneBarMax).fillMaxWidth() else Modifier,
                                backdrop = liquidBackdrop,
                                axis = navAxis,
                                selectedTabIndex = { pages.indexOf(tabOrder.getOrElse(pagerState.targetPage) { -1 }).coerceAtLeast(0) },
                                onTabSelected = { pages.getOrNull(it)?.let { slot -> selectTab(slot) } },
                                tabs = glassTabs,
                                config = liquidGlassConfig,
                                glassEnabled = liquidGlassEnabled,
                                interactive = { true },
                                actionItem = if (navLiveHidden) null else liveActionItem,
                                onActionClick = openLive,
                                actionSlot = liveActionSlot,
                                textOnly = minimalNavActive,
                                barBaseColor = navBaseColor,
                            )
                        }
                        val searchButtonContent: @Composable () -> Unit = {
                            androidx.compose.runtime.CompositionLocalProvider(
                                com.github.avbox.osc.ui.components.LocalTopBarGlassBackdrop provides
                                    (if (liquidGlassEnabled) liquidBackdrop else null)
                            ) {
                                HomeSearchButton(
                                    diameter = searchSize,
                                    iconScale = com.github.avbox.osc.ui.theme.ControlSizeState.scale(3) * com.github.avbox.osc.ui.theme.ControlSizeState.scale(5),
                                    onClick = openSearch,
                                )
                            }
                        }
                        // 独立搜索按钮始终紧跟导航栏，作为一组一起居中（横排跟随右侧，竖排跟随下方）
                        if (navAxis == NavAxis.Horizontal) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                            ) {
                                navBarContent()
                                searchButtonContent()
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                            ) {
                                navBarContent()
                                searchButtonContent()
                            }
                        }
                    } else {
                        FloatingNavBar(
                            modifier = if (navAxis == NavAxis.Horizontal) {
                                if (centered) Modifier.widthIn(max = standaloneBarMax).fillMaxWidth()
                                else Modifier.fillMaxWidth()
                            } else Modifier,
                            backdrop = liquidBackdrop,
                            axis = navAxis,
                            selectedTabIndex = { pages.indexOf(tabOrder.getOrElse(pagerState.targetPage) { -1 }).coerceAtLeast(0) },
                            onTabSelected = { pages.getOrNull(it)?.let { slot -> selectTab(slot) } },
                            tabs = glassTabs,
                            config = liquidGlassConfig,
                            glassEnabled = liquidGlassEnabled,
                            interactive = { true },
                            actionItem = if (navLiveHidden) null else liveActionItem,
                            onActionClick = openLive,
                            searchItem = searchActionItem,
                            onSearchClick = openSearch,
                            actionSlot = liveActionSlot,
                            textOnly = minimalNavActive,
                            barBaseColor = navBaseColor,
                        )
                    }
                    }
                }
            }
            SheetHost(sheetHost)
        }
    }
}
