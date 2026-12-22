package com.github.avbox.osc.runtime.node

import org.junit.Assert.*
import org.junit.Test

class NodeRecoveryBudgetTest {
    @Test fun repeatedCrashesDoNotRestartForever() {
        val budget = NodeRecoveryBudget()
        assertTrue(budget.tryAcquire(0))
        assertTrue(budget.tryAcquire(100))
        assertTrue(budget.tryAcquire(200))
        assertFalse(budget.tryAcquire(300))
        assertFalse(budget.tryAcquire(59_999))
        assertTrue(budget.tryAcquire(60_000))
        assertFalse(budget.tryAcquire(60_001))
    }

    @Test fun explicitSourceReloadGetsANewBudget() {
        val budget = NodeRecoveryBudget(1)
        assertTrue(budget.tryAcquire(100))
        assertFalse(budget.tryAcquire(101))
        budget.reset()
        assertTrue(budget.tryAcquire(102))
    }
}
