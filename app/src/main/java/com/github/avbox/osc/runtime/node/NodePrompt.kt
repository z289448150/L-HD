package com.github.avbox.osc.runtime.node

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

internal object NodeTasks {
    private val worker = Executors.newSingleThreadExecutor()
    private val state = MutableStateFlow<Pair<Int?, String>>(null to "")
    val status = state.asStateFlow()
    private val main = Handler(Looper.getMainLooper())

    @Synchronized
    fun run(context: Context, uri: Uri? = null, action: String = "下载", done: (Boolean) -> Unit = {}) {
        if (state.value.first != null) {
            main.post { done(false) }
            return
        }
        val c = context.applicationContext
        state.value = 0 to action
        worker.execute {
            val progress: (Int) -> Unit = { state.value = it to if (it == 100) "正在校验" else action }
            val result = runCatching {
                when {
                    action == "卸载" -> NodePackage.remove(c)
                    action == "检测" -> NodePackage.checked(c)
                    uri != null -> checkNotNull(c.contentResolver.openInputStream(uri)).buffered().use {
                        NodePackage.install(c, it, null, progress)
                    }
                    else -> NodePackage.download(c, action == "更新", progress)
                }
                if (action != "卸载" && action != "检测") NodePackage.checked(c)
            }
            state.value = null to (result.exceptionOrNull()?.let { "操作失败：${it.message ?: it.javaClass.simpleName}" }
                ?: when (action) { "更新" -> "已经是最新版本"; "卸载" -> "已卸载"; "检测" -> "兼容性及完整性检测通过"; else -> "安装完成" })
            main.post { done(result.isSuccess) }
        }
    }
}

internal object NodePrompt : Application.ActivityLifecycleCallbacks {
    private val main = Handler(Looper.getMainLooper())
    private var host: Activity? = null
    private var dialog: AlertDialog? = null
    private val waiting = mutableListOf<(Boolean) -> Unit>()
    private var downloading = false
    private var failure = ""

    fun request(callback: (Boolean) -> Unit) {
        main.post {
            waiting.add(callback)
            show()
        }
    }

    private fun finish(ok: Boolean) {
        dialog?.dismiss()
        dialog = null
        failure = ""
        val callbacks = waiting.toList()
        waiting.clear()
        callbacks.forEach { it(ok) }
    }

    private fun show() {
        val a = host ?: return
        if (a.isFinishing || a.isDestroyed || dialog != null || waiting.isEmpty()) return
        if (downloading) {
            val progress = AlertDialog.Builder(a)
                .setTitle("安装 Node.js")
                .setMessage("正在连接…")
                .setNegativeButton("后台下载", null)
                .show()
            dialog = progress
            fun refresh() {
                if (dialog !== progress || !progress.isShowing || !downloading) return
                val status = NodeTasks.status.value
                progress.setMessage(status.second + (status.first?.let { " $it%" } ?: ""))
                main.postDelayed({ refresh() }, 350)
            }
            refresh()
            return
        }
        dialog = AlertDialog.Builder(a)
            .setMessage("当前影视源需要 Node.js 运行组件，安装后即可正常使用。" + failure)
            .setNegativeButton("取消") { _, _ -> finish(false) }
            .setOnCancelListener { finish(false) }
            .setPositiveButton(if (failure.isEmpty()) "立即下载" else "重试") { _, _ ->
                dialog = null
                downloading = true
                NodeTasks.run(a) { ok ->
                    dialog?.dismiss()
                    dialog = null
                    downloading = false
                    if (ok) finish(true) else {
                        failure = "\n" + NodeTasks.status.value.second
                        show()
                    }
                }
                show()
            }.show()
    }

    override fun onActivityResumed(a: Activity) { host = a; show() }
    override fun onActivityPaused(a: Activity) {
        if (host === a) {
            dialog?.dismiss()
            dialog = null
            host = null
        }
    }
    override fun onActivityCreated(a: Activity, b: Bundle?) = Unit
    override fun onActivityStarted(a: Activity) = Unit
    override fun onActivityStopped(a: Activity) = Unit
    override fun onActivitySaveInstanceState(a: Activity, b: Bundle) = Unit
    override fun onActivityDestroyed(a: Activity) = Unit
}
