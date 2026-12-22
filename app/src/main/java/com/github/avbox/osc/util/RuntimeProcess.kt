package com.github.avbox.osc.util

import android.app.Application
import android.os.Build
import java.io.File

object RuntimeProcess {
    fun isNode(): Boolean {
        val name = if (Build.VERSION.SDK_INT >= 28) Application.getProcessName() else
            runCatching { File("/proc/self/cmdline").readText().substringBefore('\u0000') }.getOrDefault("")
        return name.endsWith(":catnode") || name.endsWith(":logvar")
    }
}
