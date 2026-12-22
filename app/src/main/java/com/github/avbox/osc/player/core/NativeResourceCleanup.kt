package com.github.avbox.osc.player.core

internal object NativeResourceCleanup {
    fun run(vararg steps: () -> Unit): List<Throwable> = buildList {
        for (step in steps) {
            try { step() }
            catch (error: RuntimeException) { add(error) }
            catch (error: LinkageError) { add(error) }
        }
    }
}
