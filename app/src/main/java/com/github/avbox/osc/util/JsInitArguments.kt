package com.github.avbox.osc.util

import com.whl.quickjs.wrapper.QuickJSContext
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.TimeUnit

internal object JsInitArguments {
    fun parse(executor: ExecutorService, context: QuickJSContext, extend: String?, timeoutMs: Long): Any? =
        executor.submit(Callable { context.parse(extend) }).get(timeoutMs, TimeUnit.MILLISECONDS)
}
