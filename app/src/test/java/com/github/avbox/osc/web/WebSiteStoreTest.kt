package com.github.avbox.osc.web

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.avbox.osc.testing.TestApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = TestApplication::class)
class WebSiteStoreTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before fun clearPrefs() {
        context.getSharedPreferences(WebSiteStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun startsEmptyAndPersistsSitesAcrossInstances() {
        val store = WebSiteStore(context)
        assertTrue(store.sites.isEmpty())
        assertNull(store.selected)

        val first = store.add("海岸线", "coastline.example")
        val second = store.add("", "https://read.example")
        assertEquals(2, store.sites.size)
        assertEquals("海岸线", first.title)
        assertTrue(first.isDefault)
        assertEquals("read.example", second.title)
        assertEquals(first.id, store.selectedId)

        val reloaded = WebSiteStore(context)
        assertEquals(2, reloaded.sites.size)
        assertEquals("海岸线", reloaded.selected?.title)
        assertTrue(reloaded.sites.first { it.id == first.id }.isDefault)
    }

    @Test fun selectUpdateDefaultAndDelete() {
        val store = WebSiteStore(context)
        val a = store.add("A", "https://a.example")
        val b = store.add("B", "https://b.example")

        store.select(b.id)
        assertEquals(b.id, store.selectedId)
        assertEquals(b.id, WebSiteStore(context).selectedId)

        store.update(b.id, "新标题", "https://b2.example/path")
        assertEquals("新标题", store.selected?.title)
        assertEquals("https://b2.example/path", store.selected?.url)

        store.setDefault(b.id)
        assertTrue(store.sites.first { it.id == b.id }.isDefault)
        assertTrue(store.sites.none { it.id == a.id && it.isDefault })

        store.remove(b.id)
        assertEquals(listOf(a.id), store.sites.map { it.id })
        assertTrue(store.sites.first().isDefault)
        assertEquals(a.id, store.selectedId)
        assertNull(store.lastUrlFor(b.id))
    }

    @Test fun remembersPerSiteLastUrlAndDropsItOnDelete() {
        val store = WebSiteStore(context)
        val a = store.add("A", "https://a.example")
        store.rememberUrl(a.id, "https://a.example/page/2")
        assertEquals("https://a.example/page/2", WebSiteStore(context).lastUrlFor(a.id))
        // 非 http(s) 地址不记录
        store.rememberUrl(a.id, "about:blank")
        assertEquals("https://a.example/page/2", store.lastUrlFor(a.id))

        store.remove(a.id)
        assertNull(store.lastUrlFor(a.id))
    }

    @Test fun deletingSelectedSiteFallsBackToDefaultOrFirst() {
        val store = WebSiteStore(context)
        val a = store.add("A", "https://a.example")
        val b = store.add("B", "https://b.example")
        val c = store.add("C", "https://c.example")
        store.select(c.id)
        store.setDefault(b.id)
        store.remove(c.id)
        assertEquals(b.id, store.selectedId)
        assertNotEquals(a.id, store.selectedId)
    }

    @Test fun invalidSavedJsonFallsBackToEmpty() {
        context.getSharedPreferences(WebSiteStore.PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("sites", "{not-json").commit()
        assertTrue(WebSiteStore(context).sites.isEmpty())
    }
}
