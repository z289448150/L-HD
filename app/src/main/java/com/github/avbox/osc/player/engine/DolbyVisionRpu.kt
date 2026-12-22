package com.github.avbox.osc.player.engine

import com.github.avbox.osc.util.AppLog

internal object DolbyVisionRpu {
    val available: Boolean by lazy {
        try {
            System.loadLibrary("cattv_dovi")
            true
        } catch (error: LinkageError) {
            AppLog.e("echo-dovi-native-unavailable", error)
            false
        }
    }

    @JvmStatic
    external fun convertProfile7(source: ByteArray, offset: Int, length: Int): ByteArray?
}
