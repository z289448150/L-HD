package com.github.avbox.osc.player.effect

import android.view.Display.HdrCapabilities
import androidx.media3.common.C

internal object HdrOutput {
    fun requestSdr(transfer: Int?, types: IntArray?, mode: Int): Boolean {
        if (types == null || mode !in setOf(0, 2)) return false
        val native = when (transfer) {
            C.COLOR_TRANSFER_ST2084 -> HdrCapabilities.HDR_TYPE_HDR10 in types ||
                HdrCapabilities.HDR_TYPE_HDR10_PLUS in types
            C.COLOR_TRANSFER_HLG -> HdrCapabilities.HDR_TYPE_HLG in types
            else -> return false
        }
        return mode == 2 || !native
    }
}
