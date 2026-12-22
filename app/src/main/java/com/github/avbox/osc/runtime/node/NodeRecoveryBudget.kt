package com.github.avbox.osc.runtime.node

internal class NodeRecoveryBudget(private val limit: Int = 3, private val windowMs: Long = 60_000) {
    private val attempts = ArrayDeque<Long>()

    fun tryAcquire(nowMs: Long): Boolean {
        while (attempts.isNotEmpty() && nowMs - attempts.first() >= windowMs) attempts.removeFirst()
        if (attempts.size >= limit) return false
        attempts.addLast(nowMs)
        return true
    }

    fun reset() { attempts.clear() }
}
