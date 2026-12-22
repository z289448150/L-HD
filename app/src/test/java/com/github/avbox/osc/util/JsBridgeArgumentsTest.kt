package com.github.avbox.osc.util

import org.junit.Assert.*
import org.junit.Test

class JsBridgeArgumentsTest {
    @Test fun catSourceStringSiteTypeBecomesInteger() {
        val args = JsBridgeArguments.adapt(arrayOf<Any?>(true, "3", "site"), arrayOf(Boolean::class.javaObjectType, Int::class.javaObjectType, String::class.java))
        assertEquals(3, args[1])
        assertEquals(true, args[0])
        assertEquals("site", args[2])
    }
    @Test fun integerNumbersAreAcceptedWithoutTruncation() {
        val type = arrayOf<Class<*>>(Int::class.javaObjectType)
        assertEquals(3, JsBridgeArguments.adapt(arrayOf(3.0), type)[0])
        for (value in listOf(3.5, Double.NaN, Double.POSITIVE_INFINITY, 2147483648.0)) {
            assertEquals(value, JsBridgeArguments.adapt(arrayOf(value), type)[0])
        }
    }
    @Test fun unrelatedValuesAndInvalidStringsArePreserved() {
        assertEquals("3", JsBridgeArguments.adapt(arrayOf("3"), arrayOf(String::class.java))[0])
        assertEquals("abc", JsBridgeArguments.adapt(arrayOf("abc"), arrayOf(Int::class.javaObjectType))[0])
        assertNull(JsBridgeArguments.adapt(arrayOf(null), arrayOf(Int::class.javaObjectType))[0])
    }
}
