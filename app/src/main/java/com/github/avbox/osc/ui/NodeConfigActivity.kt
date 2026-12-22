package com.github.avbox.osc.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.lifecycleScope
import com.github.avbox.osc.R
import com.github.avbox.osc.runtime.node.NodeSourceRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NodeConfigActivity : ComponentActivity() {
    private var browser: WebView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val back = Button(this).apply { setText(R.string.common_back); setOnClickListener { finish() } }
        val status = TextView(this).apply { setText(R.string.node_config_connecting); setPadding(24, 24, 24, 24) }
        val web = WebView(this)
        browser = web
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
        }
        web.webViewClient = object : WebViewClient() {
            private var failed = false
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url
                return if (url.host == "127.0.0.1" && url.scheme == "http") false else {
                    if (url.scheme in listOf("https", "http")) {
                        try { startActivity(Intent(Intent.ACTION_VIEW, url)) }
                        catch (error: android.content.ActivityNotFoundException) {
                            status.setText(R.string.node_config_failed)
                            status.visibility = View.VISIBLE
                        }
                    }
                    true
                }
            }
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) { failed = false }
            override fun onPageFinished(view: WebView?, url: String?) { if (!failed) status.visibility = View.GONE }
            override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, response: WebResourceResponse?) {
                if (request?.isForMainFrame == true) { failed = true; status.setText(R.string.node_config_failed); status.visibility = View.VISIBLE }
            }
            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
                if (request?.isForMainFrame == true) { failed = true; status.setText(R.string.node_config_failed); status.visibility = View.VISIBLE }
            }
        }
        val controls = LinearLayout(this)
        controls.addView(back)
        val recover = Button(this).apply {
            text = "重新加载猫源接口"
            visibility = View.GONE
            setOnClickListener {
                com.github.avbox.osc.api.AppBootstrap.onApiUrlChanged()
                finish()
            }
        }
        column.addView(recover)
        controls.addView(Button(this).apply {
            text = "重新加载"
            setOnClickListener { recreate() }
        })
        controls.addView(Button(this).apply {
            text = "浏览器打开"
            setOnClickListener {
                val target = web.url?.let { android.net.Uri.parse(it) }
                if (target?.host == "127.0.0.1" && target.scheme == "http") {
                    try { startActivity(Intent(Intent.ACTION_VIEW, target)) }
                    catch (_: android.content.ActivityNotFoundException) { status.visibility = View.VISIBLE; status.text = "未找到浏览器" }
                }
            }
        })
        column.addView(controls)
        column.addView(status)
        column.addView(web, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(column) { view, insets ->
            val bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(column)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (web.canGoBack()) web.goBack() else finish() }
        })
        lifecycleScope.launch {
            try {
                val url = withContext(Dispatchers.IO) { NodeSourceRuntime.configurationUrl() }
                web.loadUrl(url)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                com.github.avbox.osc.util.AppLog.e("echo-node-config-open", error)
                web.visibility = View.GONE
                recover.visibility = View.VISIBLE
                status.text = if (error is java.io.IOException) error.message else getString(R.string.node_config_failed)
            }
        }
    }

    override fun onDestroy() {
        browser?.apply { stopLoading(); destroy() }
        browser = null
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) { context.startActivity(Intent(context, NodeConfigActivity::class.java)) }
    }
}
