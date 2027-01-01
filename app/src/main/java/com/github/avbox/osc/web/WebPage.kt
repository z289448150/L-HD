package com.github.avbox.osc.web

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.github.avbox.osc.R
import kotlinx.coroutines.delay

/**
 * 网页模块对宿主的唯一入口。
 *
 * 宿主只需在页面中调用 [Content]，并在 [onImmersiveChange] 为 true 时隐藏底部导航；
 * 模块内部所有状态、存储、WebView 会话均自包含，不依赖宿主业务实现。
 */
object WebModule {
    @Composable
    fun Content(
        modifier: Modifier = Modifier,
        hideStatusBar: Boolean = false,
        onImmersiveChange: (Boolean) -> Unit = {},
        topInset: Dp = 0.dp,
        contentPadding: PaddingValues = PaddingValues(0.dp),
        onPageBaseColorChange: (Int?) -> Unit = {},
    ) {
        WebModuleContent(
            modifier = modifier,
            hideStatusBar = hideStatusBar,
            onImmersiveChange = onImmersiveChange,
            topInset = topInset,
            contentPadding = contentPadding,
            onPageBaseColorChange = onPageBaseColorChange,
        )
    }
}

@Composable
private fun WebModuleContent(
    modifier: Modifier = Modifier,
    hideStatusBar: Boolean = false,
    onImmersiveChange: (Boolean) -> Unit = {},
    topInset: Dp = 0.dp,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onPageBaseColorChange: (Int?) -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember { WebSiteStore(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    // ---------- 状态 ----------
    var session by remember { mutableStateOf<WebSession?>(null) }
    var loading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var errorUrl by remember { mutableStateOf<String?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var immersive by remember { mutableStateOf(false) }
    var floatBarOpen by remember { mutableStateOf(false) }
    var immTipVisible by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var sheetOpen by remember { mutableStateOf(false) }
    var dialogOpen by remember { mutableStateOf(false) }
    var editingSiteId by remember { mutableStateOf<String?>(null) }
    var desktopMode by remember { mutableStateOf(false) }
    var toastText by remember { mutableStateOf<String?>(null) }
    var toastSeq by remember { mutableIntStateOf(0) }
    var pageThemeColor by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(pageThemeColor) { onPageBaseColorChange(pageThemeColor) }

    fun showToast(text: String) {
        toastText = text
        toastSeq++
    }

    /** 已记住/访问的 URL 是否其实是另一个站点的地址（防止站点间串页污染）。 */
    fun urlConflictsWithOtherSite(url: String?, site: WebSite): Boolean {
        if (url.isNullOrBlank()) return false
        return store.sites.any { it.id != site.id && isWebUrlForSite(url, it) }
    }

    /** 进入站点时的起始地址：上次地址若属于别的站点则回退到站点自身 URL。 */
    fun startUrlFor(site: WebSite): String {
        val remembered = store.lastUrlFor(site.id)
        return if (!remembered.isNullOrBlank() && !urlConflictsWithOtherSite(remembered, site)) remembered else site.url
    }

    LaunchedEffect(toastSeq) {
        if (toastSeq == 0) return@LaunchedEffect
        delay(1900)
        toastText = null
    }

    // ---------- 页面是否真正可见（只有切到「网页」Tab 才创建 WebView） ----------
    var resumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumed = true
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // ---------- 创建 / 切换站点 ----------
    val selectedSite = store.selected
    LaunchedEffect(resumed, selectedSite?.id) {
        if (!resumed) return@LaunchedEffect
        val site = selectedSite ?: return@LaunchedEffect
        var s = session
        if (s == null) {
            s = WebSession(
                context = context,
                onProgress = { progress = it },
                onPageStarted = {
                    loading = true
                    errorUrl = null
                },
                onLoadingChanged = { isLoading ->
                    loading = isLoading
                    if (!isLoading) progress = 100
                },
                onUrlVisited = { url ->
                    val loadedId = session?.loadedSiteId ?: store.selectedId
                    val site = loadedId?.let { id -> store.sites.firstOrNull { it.id == id } }
                    if (loadedId != null && site != null && !urlConflictsWithOtherSite(url, site)) {
                        store.rememberUrl(loadedId, url)
                    }
                },
                onMainFrameError = { url, _ ->
                    loading = false
                    errorUrl = url.ifBlank { store.selected?.url.orEmpty() }
                },
                onCanGoBack = { canGoBack = it },
                onPageBackgroundColor = { pageThemeColor = it },
            )
            if (desktopMode) s.setDesktopMode(true, reload = false)
            session = s
        }
        if (s.loadedSiteId != site.id) {
            errorUrl = null
            progress = 0
            loading = true
            s.loadSite(site.id, startUrlFor(site))
        }
    }

    // 页面不可见时暂停 timers；重新可见时恢复
    DisposableEffect(lifecycleOwner, session) {
        val s = session ?: return@DisposableEffect onDispose { }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> s.onResume()
                Lifecycle.Event.ON_PAUSE -> s.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) s.onResume() else s.onPause()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val currentSession by rememberUpdatedState(session)
    DisposableEffect(Unit) {
        onDispose {
            currentSession?.destroy()
        }
    }

    // ---------- 沉浸模式 / 全屏视频 ----------
    val fullscreenView = session?.customView
    val systemImmersive = immersive || fullscreenView != null
    val latestOnImmersive by rememberUpdatedState(onImmersiveChange)

    LaunchedEffect(systemImmersive) {
        latestOnImmersive(systemImmersive)
    }
    DisposableEffect(Unit) {
        onDispose { latestOnImmersive(false) }
    }

    LaunchedEffect(immersive) {
        if (immersive) {
            floatBarOpen = true
            immTipVisible = true
            delay(3600)
            immTipVisible = false
        } else {
            floatBarOpen = false
            immTipVisible = false
        }
    }

    val view = LocalView.current
    val latestHideStatusBar by rememberUpdatedState(hideStatusBar)
    DisposableEffect(systemImmersive) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        // 退出沉浸/全屏时恢复系统栏，但状态栏显隐必须遵循宿主统一设置（隐藏状态栏开启时不能把状态栏重新显示出来）
        fun restoreSystemBars() {
            controller?.show(WindowInsetsCompat.Type.navigationBars())
            if (latestHideStatusBar) {
                controller?.hide(WindowInsetsCompat.Type.statusBars())
            } else {
                controller?.show(WindowInsetsCompat.Type.statusBars())
            }
        }
        if (systemImmersive) {
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            restoreSystemBars()
        }
        onDispose {
            if (systemImmersive) restoreSystemBars()
        }
    }

    // ---------- 动作 ----------
    fun currentUrl(): String =
        session?.webView?.url?.takeIf { it.startsWith("http") } ?: selectedSite?.url.orEmpty()

    fun setImmersive(value: Boolean) {
        menuOpen = false
        if (value && store.sites.isEmpty()) return
        immersive = value
    }

    fun destroySession() {
        session?.let { s ->
            if (s.customView != null) s.exitCustomView()
            s.destroy()
        }
        session = null
        loading = false
        progress = 0
        errorUrl = null
        canGoBack = false
    }

    fun goBackOrToast() {
        val fullscreen = session?.customView
        when {
            fullscreen != null -> session?.exitCustomView()
            immersive -> setImmersive(false)
            session?.goBack() == true -> Unit
            else -> showToast(context.getString(R.string.web_no_back))
        }
    }

    fun retryLoad() {
        val target = errorUrl?.takeIf { it.startsWith("http") } ?: selectedSite?.url
        errorUrl = null
        progress = 0
        loading = true
        if (target != null) session?.loadUrl(target) else session?.reload()
    }

    fun refresh() {
        if (errorUrl != null || session == null) {
            retryLoad()
        } else {
            session?.reload()
        }
    }

    fun openSite(site: WebSite) {
        menuOpen = false
        sheetOpen = false
        errorUrl = null
        if (store.selectedId == site.id) {
            // 再次选择当前站点：显式重新加载其上次地址，避免页面停留在别的站点
            session?.let { s ->
                progress = 0
                loading = true
                s.loadSite(site.id, startUrlFor(site))
            }
        } else {
            store.select(site.id)
        }
        showToast(context.getString(R.string.web_switched, site.displayTitle))
    }

    fun deleteSite(site: WebSite) {
        store.remove(site.id)
        showToast(context.getString(R.string.web_deleted))
        if (store.sites.isEmpty()) {
            sheetOpen = false
            destroySession()
            setImmersive(false)
        }
    }

    fun copyLink() {
        val url = currentUrl()
        if (url.isBlank()) return
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("url", url))
            showToast(context.getString(R.string.web_copied))
        } catch (_: Exception) {
        }
    }

    fun openExternalBrowser() {
        val url = currentUrl()
        if (url.isBlank()) return
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            showToast(context.getString(R.string.web_opened_external))
        } catch (_: Exception) {
            showToast(context.getString(R.string.web_external_failed))
        }
    }

    fun toggleDesktop() {
        desktopMode = !desktopMode
        session?.setDesktopMode(desktopMode)
        showToast(context.getString(if (desktopMode) R.string.web_desktop_on else R.string.web_desktop_off))
    }

    // ---------- 返回键 ----------
    BackHandler(enabled = systemImmersive || menuOpen || canGoBack) {
        when {
            fullscreenView != null -> session?.exitCustomView()
            immersive -> setImmersive(false)
            menuOpen -> menuOpen = false
            else -> goBackOrToast()
        }
    }

    val isEmpty = store.sites.isEmpty()
    // 宿主顶部导航占用空间：为整页（含状态栏高度）预留，且内部不再重复叠加状态栏 inset，避免页面顶部露出背景色条
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val reservedTop = if (topInset > 0.dp && !systemImmersive) topInset + statusTop else 0.dp

    // 已加载网页时周围留白取网页实际渲染的主题背景色（body/html/主元素），与网页主体连成一片；空态/错误态沿用模块背景色
    val showLoadedPage = session != null && !isEmpty && errorUrl == null
    val webBaseBackground = if (showLoadedPage) {
        pageThemeColor?.let { Color(it) } ?: webPageBackground()
    } else {
        webPageBackground()
    }
    Box(modifier = modifier.fillMaxSize().background(webBaseBackground)) {
        // 页面内容区：与其它页面一致，状态栏显示时空出状态栏高度（开启「隐藏状态栏」或沉浸/全屏时状态栏隐藏，inset 归零，自动铺满）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .then(if (topInset > 0.dp && reservedTop > 0.dp) Modifier.padding(top = reservedTop) else Modifier)
                .then(
                    if (systemImmersive || (topInset > 0.dp && reservedTop > 0.dp)) Modifier
                    else Modifier.windowInsetsPadding(WindowInsets.statusBars)
                ),
        ) {
            // WebView 内容
            val s = session
            if (s != null && !isEmpty) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            addView(
                                s.webView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                ),
                            )
                        }
                    },
                    onRelease = { parent ->
                        (s.webView.parent as? ViewGroup)?.removeView(s.webView)
                        parent.removeAllViews()
                    },
                )
            }

            // 空态
            if (isEmpty) {
                WebEmptyState(onAdd = {
                    editingSiteId = null
                    dialogOpen = true
                })
            }

            // 错误态
            val failed = errorUrl
            if (!isEmpty && failed != null) {
                WebErrorState(url = failed, onRetry = { retryLoad() })
            }

            // 顶部玻璃栏
            if (!isEmpty && !systemImmersive) {
                WebTopChrome(
                    site = selectedSite,
                    loading = loading && failed == null,
                    progress = progress,
                    onBack = { goBackOrToast() },
                    onSiteClick = {
                        menuOpen = false
                        sheetOpen = true
                    },
                    onRefresh = { refresh() },
                    onMoreClick = { menuOpen = !menuOpen },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }

        // 更多菜单
        if (menuOpen && !systemImmersive && !isEmpty) {
            WebMenu(
                desktop = desktopMode,
                onDismiss = { menuOpen = false },
                onCopyLink = {
                    menuOpen = false
                    copyLink()
                },
                onExternal = {
                    menuOpen = false
                    openExternalBrowser()
                },
                onToggleDesktop = {
                    menuOpen = false
                    toggleDesktop()
                },
                onImmersive = {
                    menuOpen = false
                    setImmersive(true)
                },
                onClearData = {
                    menuOpen = false
                    session?.clearSiteData()
                    showToast(context.getString(R.string.web_clear_done))
                },
                onManageSites = {
                    menuOpen = false
                    sheetOpen = true
                },
            )
        }

        // 沉浸控件
        if (immersive && fullscreenView == null && !isEmpty) {
            WebImmersiveControls(
                barOpen = floatBarOpen,
                tipVisible = immTipVisible,
                onToggleBar = { floatBarOpen = !floatBarOpen },
                onBack = { goBackOrToast() },
                onRefresh = { refresh() },
                onSwitchSite = {
                    setImmersive(false)
                    sheetOpen = true
                },
                onExit = { setImmersive(false) },
            )
        }

        // HTML5 全屏视频等原生自定义视图
        if (fullscreenView != null) {
            WebNativeViewHost(view = fullscreenView, modifier = Modifier.fillMaxSize())
        }

        // Toast
        WebToast(
            text = toastText,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (systemImmersive) 96.dp else 108.dp),
        )

        // 站点切换面板：锚定在左上角站点胶囊下方展开
        if (sheetOpen && !systemImmersive && !isEmpty) {
            WebSiteSheet(
                sites = store.sites,
                selectedId = store.selectedId,
                onDismiss = { sheetOpen = false },
                onSelect = { openSite(it) },
                onEdit = { site ->
                    sheetOpen = false
                    editingSiteId = site.id
                    dialogOpen = true
                },
                onDelete = { deleteSite(it) },
                onAdd = {
                    sheetOpen = false
                    editingSiteId = null
                    dialogOpen = true
                },
            )
        }

        // 添加 / 编辑站点弹窗
        if (dialogOpen) {
            val editingSite = editingSiteId?.let { id -> store.sites.firstOrNull { it.id == id } }
            WebFullscreenDialog(onDismissRequest = {
                dialogOpen = false
                editingSiteId = null
            }) {
                WebSiteEditDialog(
                    initial = editingSite,
                    onDismiss = {
                        dialogOpen = false
                        editingSiteId = null
                    },
                    onSave = { title, url, makeDefault ->
                        val wasEmpty = store.sites.isEmpty()
                        val editedId = editingSite?.id
                        try {
                            if (editedId != null) {
                                val oldUrl = store.sites.firstOrNull { it.id == editedId }?.url
                                if (oldUrl != null && oldUrl != url) store.forgetUrl(editedId)
                                store.update(editedId, title, url)
                                if (makeDefault) store.setDefault(editedId)
                                dialogOpen = false
                                editingSiteId = null
                                sheetOpen = true
                                showToast(context.getString(R.string.web_saved))
                                if (store.selectedId == editedId) {
                                    errorUrl = null
                                    progress = 0
                                    loading = true
                                    session?.loadSite(editedId, url)
                                }
                            } else {
                                val added = store.add(title, url)
                                store.select(added.id)
                                dialogOpen = false
                                editingSiteId = null
                                if (wasEmpty) {
                                    showToast(context.getString(R.string.web_added))
                                } else {
                                    sheetOpen = true
                                    showToast(context.getString(R.string.web_added))
                                }
                            }
                        } catch (_: IllegalArgumentException) {
                        }
                    },
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
