package com.github.avbox.osc.util

object JsBridgeArguments {
    fun adapt(args: Array<out Any?>, types: Array<Class<*>>): Array<Any?> =
        Array(args.size) { index ->
            val value = args[index]
            val target = types.getOrNull(index)
            if (target == Int::class.java || target == Int::class.javaObjectType) {
                when (value) {
                    is String -> value.toIntOrNull() ?: value
                    is Number -> {
                        val number = value.toDouble()
                        if (number.isFinite() && number >= Int.MIN_VALUE && number <= Int.MAX_VALUE && number == number.toInt().toDouble()) number.toInt() else value
                    }
                    else -> value
                }
            } else value
        }
}
