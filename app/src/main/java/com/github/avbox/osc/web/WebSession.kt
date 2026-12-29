package com.github.avbox.osc.web

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 单个 WebView 会话（全模块唯一实例，懒创建、可复用）。
 * 只依赖 Android WebView 原生 API，不依赖宿主业务代码。
 */
internal class WebSession(
    private val context: Context,
    private val onProgress: (Int) -> Unit,
    private val onPageStarted: (String) -> Unit,
    private val onLoadingChanged: (Boolean) -> Unit,
    private val onUrlVisited: (String) -> Unit,
    private val onMainFrameError: (url: String, message: String) -> Unit,
    private val onCanGoBack: (Boolean) -> Unit,
) {
    val webView: WebView = WebView(context)

    var loadedSiteId: String? = null
    var desktopMode: Boolean = false
        private set

    /** HTML5 全屏视频等由 WebView 提供的自定义视图，非空时铺满屏幕。 */
    var customView by mutableStateOf<View?>(null)
        private set

    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var defaultUa: String = ""
    private var destroyed = false
    private var clearHistoryOnPageFinished = false

    init {
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = false
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.javaScriptCanOpenWindowsAutomatically = true
        settings.setSupportMultipleWindows(false)
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.mediaPlaybackRequiresUserGesture = true
        @Suppress("DEPRECATION")
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        // 试验：底栏玻璃背板会采样 WebView 的 RenderNode，开启这两项以避免采到空/白帧
        settings.offscreenPreRaster = true
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        defaultUa = settings.userAgentString ?: ""
        webView.setBackgroundColor(android.graphics.Color.WHITE)
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme?.lowercase()
                if (scheme == "http" || scheme == "https") return false
                openExternal(uri)
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (url.isNullOrBlank()) return
                onLoadingChanged(true)
                onPageStarted(url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (clearHistoryOnPageFinished) {
                    clearHistoryOnPageFinished = false
                    view?.clearHistory()
                }
                onLoadingChanged(false)
                if (!url.isNullOrBlank() && url.startsWith("http")) onUrlVisited(url)
                onCanGoBack(view?.canGoBack() == true)
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                onCanGoBack(view?.canGoBack() == true)
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame != true) return
                if (clearHistoryOnPageFinished) {
                    clearHistoryOnPageFinished = false
                    view?.clearHistory()
                }
                onLoadingChanged(false)
                onMainFrameError(request.url?.toString().orEmpty(), error?.description?.toString().orEmpty())
            }

            override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                handler?.cancel()
                onLoadingChanged(false)
                onMainFrameError(error?.url.orEmpty(), "SSL")
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onProgress(newProgress.coerceIn(0, 100))
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view == null) return
                if (customView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customView = view
                customViewCallback = callback
            }

            override fun onHideCustomView() {
                customView = null
                customViewCallback = null
            }
        }
        webView.setDownloadListener { url, _, _, _, _ ->
            if (url.isNullOrBlank()) return@setDownloadListener
            openExternal(Uri.parse(url))
        }
    }

    fun loadUrl(url: String) {
        if (destroyed) return
        webView.loadUrl(url)
    }

    /**
     * 切换到指定站点：清空 WebView 历史后再加载，避免返回键跳回上一个站点，
     * 也避免旧站点页面被记成新站点的「上次地址」。
     */
    fun loadSite(siteId: String, url: String) {
        if (destroyed) return
        loadedSiteId = siteId
        clearHistoryOnPageFinished = true
        webView.clearHistory()
        webView.loadUrl(url)
    }

    fun reload() {
        if (destroyed) return
        webView.reload()
    }

    fun goBack(): Boolean {
        if (destroyed || !webView.canGoBack()) return false
        webView.goBack()
        return true
    }

    fun canGoBack(): Boolean = !destroyed && webView.canGoBack()

    fun setDesktopMode(enabled: Boolean, reload: Boolean = true) {
        desktopMode = enabled
        webView.settings.userAgentString = if (enabled) DESKTOP_UA else defaultUa
        if (reload) reload()
    }

    /** 退出 HTML5 全屏（例如按返回键时）。 */
    fun exitCustomView() {
        if (customView == null) return
        val callback = customViewCallback
        customView = null
        customViewCallback = null
        try {
            callback?.onCustomViewHidden()
        } catch (_: Exception) {
        }
    }

    fun clearSiteData() {
        if (destroyed) return
        try {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
            webView.clearCache(true)
            webView.clearHistory()
            webView.clearFormData()
        } catch (_: Exception) {
        }
        reload()
    }

    fun onPause() {
        if (destroyed) return
        webView.onPause()
        webView.pauseTimers()
    }

    fun onResume() {
        if (destroyed) return
        webView.resumeTimers()
        webView.onResume()
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        try {
            customViewCallback?.onCustomViewHidden()
        } catch (_: Exception) {
        }
        customView = null
        customViewCallback = null
        try {
            webView.stopLoading()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.removeAllViews()
            webView.webChromeClient = null
            webView.destroy()
        } catch (_: Exception) {
        }
    }

    @SuppressLint("QueryPermissionsNeeded")
    private fun openExternal(uri: Uri) {
        try {
            val intent = if (uri.scheme.equals("intent", ignoreCase = true)) {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            } else {
                Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val DESKTOP_UA =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    }
}
