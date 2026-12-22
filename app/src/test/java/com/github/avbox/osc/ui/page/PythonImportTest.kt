package com.github.avbox.osc.ui.page

import com.github.avbox.osc.io.isPythonDocument
import org.junit.Assert.*
import org.junit.Test

class PythonImportTest {
    @Test fun mixedSelection() {
        assertEquals(listOf("a.py", "b.PY"), listOf("a.py","a.js","b.PY","c.py.txt",".py").filter(::isPythonDocument))
    }

    @Test fun duplicateUrisKeepOriginalNames() {
        val existing = listOf("自定义名" + SUBSCRIBE_SPLIT + "clan://localhost/a.json")
        val merged = mergePythonSources(existing, listOf("A" to "clan://localhost/a.json",
            "B" to "clan://localhost/b.json", "B" to "clan://localhost/b.json"))
        assertEquals(listOf("自定义名","B"), merged.map { parseSubscribe(it).name })
    }
}
