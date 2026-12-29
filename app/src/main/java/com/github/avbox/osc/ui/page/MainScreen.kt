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
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBarItem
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
import com.github.avbox.osc.ui.currentWindowWidthClass
import com.github.avbox.osc.ui.navbar.FloatingNavBar
import com.github.avbox.osc.ui.navbar.GlassTabItem
import com.github.avbox.osc.ui.navbar.NavAxis
import com.github.avbox.osc.ui.navbar.NavMetrics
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
    val pagerState = rememberPagerState(pageCount = { AppTab.entries.size })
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
    val navAnimationEnabled = !navConfig.navAnimationDisabled
    val navLiveHidden = navConfig.navLiveHidden
    val navBrandsHidden = navConfig.navBrandsHidden
    val navSearchStandalone = navConfig.navSearchStandalone
    val webImmersive = remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(pagerState.currentPage) {
        if (AppTab.entries.getOrNull(pagerState.currentPage) != AppTab.WEB) webImmersive.value = false
    }
    val selectTab: (Int) -> Unit = remember(scope, pagerState) {
        { index ->
            scope.launch {
                if (!UiSettingsState.config.navAnimationDisabled) {
                    pagerState.animateScrollToPage(index)
                } else {
                    pagerState.scrollToPage(index)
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
    val liquidGlassEnabled = liquidGlassConfig.navbarEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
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
    val currentTab = AppTab.entries.getOrNull(pagerState.currentPage)
    val homeActive = currentTab == AppTab.HOME
    val homeHidden = remember(homeActive, density, tablet) { androidx.compose.runtime.mutableStateOf(false) }
    val brandActive = currentTab == AppTab.BRANDS
    val navHidden = remember(brandActive, density, tablet) { androidx.compose.runtime.mutableStateOf(false) }
    val slide = androidx.compose.animation.core.animateFloatAsState(
        if ((brandActive && navHidden.value) || (homeActive && homeHidden.value)) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(190), label = "brandNavigation")
    val navMotion = Modifier.graphicsLayer { translationY = size.height * slide.value }
    val navAxis = NavAxis.Horizontal
    val floating = liquidGlassEnabled || tablet
    val railMode = navAxis == NavAxis.Vertical
    val surfaceNavVisible = !floating
    val navBarsPadding = WindowInsets.navigationBars.asPaddingValues()
    val navBandExtent = NavMetrics.BAND_EXTENT_DP.dp
    val liquidBackdropBounds: (Size) -> Rect? = remember(density, navBandExtent, navAxis) {
        { size ->
            val extentPx = with(density) { navBandExtent.toPx() }
            if (navAxis == NavAxis.Horizontal) {
                Rect(0f, size.height - extentPx, size.width, size.height)
            } else {
                Rect(0f, 0f, extentPx, size.height)
            }
        }
    }
    val navReserve = NavMetrics.reserveDp(floating, navAxis).dp
    val pageContentPadding: PaddingValues = when {
        railMode -> PaddingValues(
            start = navReserve + navBarsPadding.calculateStartPadding(layoutDirection),
            bottom = navBarsPadding.calculateBottomPadding(),
        )

        floating -> PaddingValues(
            bottom = navBarsPadding.calculateBottomPadding() + navReserve,
        )

        else -> PaddingValues(0.dp)
    }
    val tabLabels = AppTab.entries.map { stringResource(it.labelRes) }
    val pages = remember(DockStyle.order, navBrandsHidden) {
        DockStyle.order.filter { it != DOCK_LIVE_SLOT && !(navBrandsHidden && it == AppTab.BRANDS.ordinal) }
    }
    val liveActionSlot = remember(DockStyle.order, navBrandsHidden) {
        val livePosition = DockStyle.order.indexOf(DOCK_LIVE_SLOT)
        if (livePosition < 0) null else DockStyle.order.take(livePosition).count {
            it != DOCK_LIVE_SLOT && !(navBrandsHidden && it == AppTab.BRANDS.ordinal)
        }
    }
    val glassTabs = remember(tabLabels, pages) {
        pages.map { index -> GlassTabItem(AppTab.entries[index].icon, tabLabels[index]) }
    }
    val liveActionLabel = stringResource(R.string.common_live)
    val liveActionItem = remember(liveActionLabel) { GlassTabItem(R.drawable.ic_dock_live, liveActionLabel) }
    val searchLabel = stringResource(R.string.common_search)
    val searchActionItem = remember(searchLabel) { GlassTabItem(R.drawable.ic_home_search, searchLabel) }
    val openLive: () -> Unit = remember(context) {
        { context.startActivity(Intent(context, LivePlayActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)) }
    }
    val openSearch: () -> Unit = {
        if (pagerState.currentPage == AppTab.BRANDS.ordinal) brandSearch.value = true
        else context.jumpToSearch("")
    }
    CompositionLocalProvider(
        LocalSheetHost provides sheetHost,
        LocalTopBarGlassPauseRecording provides pauseTopBarRecording,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (surfaceNavVisible && !railMode && !webImmersive.value) {
                        HomeSurfaceNavigationBar(
                            modifier = navMotion,
                            selectedPage = pagerState.targetPage,
                            navLiveHidden = navLiveHidden,
                            navBrandsHidden = navBrandsHidden,
                            navSearchStandalone = navSearchStandalone,
                            selectTab = selectTab,
                            openLive = openLive,
                            openSearch = openSearch,
                        )
                    }
                },
            ) { innerPadding ->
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
                        userScrollEnabled = navAnimationEnabled && pagerState.settledPage != AppTab.BRANDS.ordinal && pagerState.settledPage != AppTab.WEB.ordinal,
                        beyondViewportPageCount = 3,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (floating || brandActive) Modifier else Modifier.padding(innerPadding)),
                    ) { page ->
                        val pageLifecycleOwner = rememberLifecycleOwner(
                            maxLifecycle = if (page == pagerState.targetPage) {
                                Lifecycle.State.RESUMED
                            } else {
                                Lifecycle.State.STARTED
                            }
                        )
                        CompositionLocalProvider(LocalLifecycleOwner provides pageLifecycleOwner) {
                            when (AppTab.entries[page]) {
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
                                        if (floating) pageContentPadding else innerPadding,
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
                                )
                            }
                        }
                    }
                }
            }
            if (floating && !webImmersive.value) {
                val homeHorizontal = HomeSettings.layoutFlow.collectAsStateWithLifecycle().value ==
                    HomeSettings.HomeLayout.Horizontal
                if (navAxis == NavAxis.Horizontal && !homeHorizontal) {
                    val scrimColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(navBandExtent)
                            .then(navMotion)
                            .align(Alignment.BottomCenter)
                            .background(Brush.verticalGradient(0f to Color.Transparent, 1f to scrimColor)),
                    )
                }
                Box(
                    modifier = if (navAxis == NavAxis.Horizontal) {
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .then(navMotion)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                            .padding(horizontal = 16.dp)
                            .padding(bottom = NavMetrics.MARGIN_DP.dp)
                    } else {
                        Modifier
                            .align(Alignment.CenterStart)
                            .windowInsetsPadding(WindowInsets.systemBars)
                            .padding(vertical = 16.dp)
                            .padding(start = NavMetrics.MARGIN_DP.dp)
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
                    if (navSearchStandalone) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                        ) {
                            FloatingNavBar(
                                modifier = if (navAxis == NavAxis.Horizontal) Modifier.widthIn(max = standaloneBarMax).fillMaxWidth() else Modifier,
                                backdrop = liquidBackdrop,
                                axis = navAxis,
                                selectedTabIndex = { pages.indexOf(pagerState.targetPage).coerceAtLeast(0) },
                                onTabSelected = { pages.getOrNull(it)?.let { slot -> selectTab(slot) } },
                                tabs = glassTabs,
                                config = liquidGlassConfig.copy(navbarEnabled = liquidGlassEnabled),
                                interactive = { true },
                                actionItem = if (navLiveHidden) null else liveActionItem,
                                onActionClick = openLive,
                                actionSlot = liveActionSlot,
                            )
                            if (navAxis == NavAxis.Horizontal) androidx.compose.runtime.CompositionLocalProvider(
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
                    } else {
                        FloatingNavBar(
                            modifier = if (navAxis == NavAxis.Horizontal) {
                                if (centered) Modifier.widthIn(max = standaloneBarMax).fillMaxWidth()
                                else Modifier.fillMaxWidth()
                            } else Modifier,
                            backdrop = liquidBackdrop,
                            axis = navAxis,
                            selectedTabIndex = { pages.indexOf(pagerState.targetPage).coerceAtLeast(0) },
                            onTabSelected = { pages.getOrNull(it)?.let { slot -> selectTab(slot) } },
                            tabs = glassTabs,
                            config = liquidGlassConfig.copy(navbarEnabled = liquidGlassEnabled),
                            interactive = { true },
                            actionItem = if (navLiveHidden) null else liveActionItem,
                            onActionClick = openLive,
                            searchItem = searchActionItem,
                            onSearchClick = openSearch,
                            actionSlot = liveActionSlot,
                        )
                    }
                }
            }
            if (surfaceNavVisible && railMode && !webImmersive.value) {
                NavigationRail(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.systemBars),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    val activeTab = AppTab.entries.getOrNull(pagerState.currentPage)
                    DockStyle.order.forEach { index ->
                        if (index == DOCK_LIVE_SLOT) {
                            if (navLiveHidden) return@forEach
                            NavigationRailItem(
                                selected = false,
                                onClick = openLive,
                                icon = {
                                    Icon(
                                        painterResource(liveActionItem.iconRes),
                                        contentDescription = null,
                                    )
                                },
                                label = { Text(liveActionItem.label) },
                            )
                            return@forEach
                        }
                        if (navBrandsHidden && index == AppTab.BRANDS.ordinal) return@forEach
                        val tab = AppTab.entries[index]
                        NavigationRailItem(
                            selected = activeTab == tab,
                            onClick = { selectTab(tab.ordinal) },
                            icon = {
                                Icon(
                                    painterResource(tab.icon),
                                    contentDescription = stringResource(tab.labelRes),
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                        )
                    }
                    NavigationRailItem(
                        selected = false,
                        onClick = openSearch,
                        icon = {
                            Icon(
                                painterResource(searchActionItem.iconRes),
                                contentDescription = stringResource(R.string.common_search),
                            )
                        },
                        label = { Text(searchActionItem.label) },
                    )
                }
            }
            SheetHost(sheetHost)
        }
    }
}

@Composable
internal fun HomeSurfaceNavigationBar(
    selectedPage: Int,
    navLiveHidden: Boolean,
    selectTab: (Int) -> Unit,
    openLive: () -> Unit,
    openSearch: () -> Unit,
    modifier: Modifier = Modifier,
    navBrandsHidden: Boolean = false,
    navSearchStandalone: Boolean = false,
) {
    val container = MaterialTheme.colorScheme.surfaceContainerHigh
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp).background(container)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(end = if (navSearchStandalone) 8.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f).heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockStyle.order.forEach { index ->
                if (index == DOCK_LIVE_SLOT) {
                    if (navLiveHidden) return@forEach
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        ShortNavigationBarItem(
                            selected = false,
                            onClick = openLive,
                            icon = {
                                Icon(
                                    painterResource(R.drawable.ic_dock_live),
                                    tint = DockStyle.tint.takeUnless { it == androidx.compose.ui.graphics.Color.Unspecified } ?: androidx.compose.material3.LocalContentColor.current,
                                    modifier = Modifier.size(24.dp * com.github.avbox.osc.ui.theme.ControlSizeState.scale(3)),
                                    contentDescription = stringResource(R.string.common_live),
                                )
                            },
                            label = { DockText(stringResource(R.string.common_live)) },
                        )
                    }
                    return@forEach
                }
                if (navBrandsHidden && index == AppTab.BRANDS.ordinal) return@forEach
                val tab = AppTab.entries[index]
                val selected = selectedPage == tab.ordinal
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    ShortNavigationBarItem(
                        selected = selected,
                        onClick = { selectTab(tab.ordinal) },
                        icon = {
                            Icon(
                                painterResource(tab.icon),
                                tint = DockStyle.tint.takeUnless { it == androidx.compose.ui.graphics.Color.Unspecified } ?: androidx.compose.material3.LocalContentColor.current,
                                modifier = Modifier.size(24.dp * com.github.avbox.osc.ui.theme.ControlSizeState.scale(3)),
                                contentDescription = stringResource(tab.labelRes),
                            )
                        },
                        label = { DockText(stringResource(tab.labelRes)) },
                    )
                }
            }
            if (!navSearchStandalone) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    ShortNavigationBarItem(
                        selected = false,
                        onClick = openSearch,
                        icon = {
                            Icon(
                                painterResource(R.drawable.ic_home_search),
                                tint = DockStyle.tint.takeUnless { it == androidx.compose.ui.graphics.Color.Unspecified } ?: androidx.compose.material3.LocalContentColor.current,
                                modifier = Modifier.size(24.dp * com.github.avbox.osc.ui.theme.ControlSizeState.scale(3)),
                                contentDescription = stringResource(R.string.common_search),
                            )
                        },
                        label = { DockText(stringResource(R.string.common_search)) },
                    )
                }
            }
        }
        if (navSearchStandalone) {
            HomeSearchButton(
                diameter = (NavMetrics.BAR_CROSS_DP * com.github.avbox.osc.ui.theme.ControlSizeState.scale(2) * com.github.avbox.osc.ui.theme.ControlSizeState.scale(4)).dp.coerceAtLeast(48.dp),
                iconScale = com.github.avbox.osc.ui.theme.ControlSizeState.scale(3) * com.github.avbox.osc.ui.theme.ControlSizeState.scale(5),
                onClick = openSearch,
            )
        }
    }
}
