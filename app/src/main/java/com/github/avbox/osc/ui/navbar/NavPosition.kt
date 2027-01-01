package com.github.avbox.osc.ui.navbar

/** 导航栏位置；仅平板模式生效。 */
enum class NavPosition(val key: String) {
    BOTTOM("bottom"),
    TOP("top"),
    START("start"),
    END("end");

    val axis: NavAxis
        get() = if (this == BOTTOM || this == TOP) NavAxis.Horizontal else NavAxis.Vertical

    companion object {
        fun fromKey(key: String?): NavPosition = entries.firstOrNull { it.key == key } ?: BOTTOM
    }
}
