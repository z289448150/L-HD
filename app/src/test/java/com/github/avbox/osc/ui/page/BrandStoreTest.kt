package com.github.avbox.osc.ui.page
import com.github.avbox.osc.bean.Movie
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, manifest = Config.NONE, sdk = [35])
class BrandStoreTest {
    private val raw=File("src/main/assets/brands.json").readText()
    @Test fun offlineCatalog() {
        val data=BrandStore.parse(raw)
        assertEquals(82,data.items.size)
        assertEquals(270,data.items.sumOf{it.works.size})
        assertTrue(data.cats.all{cat->data.items.any{cat in it.cats}})
        assertTrue(data.items.first().matches("mcu"))
        assertTrue(data.items.first().matches("marvel studios"))
        assertTrue(data.items.any{it.matches("奈飞")})
    }
    @Test fun rejectMalformedFeed() {
        assertTrue(runCatching{BrandStore.parse(raw.replaceFirst("/","file:///"))}.isFailure)
        assertTrue(runCatching{BrandStore.parse("{}")}.isFailure)
    }
    @Test fun matchedSiteResultsOnly(){
        val f=Film(1,"电影","Movie",2020,"movie","")
        fun hit(n:String,y:Int)=Movie.Video().apply{id=n;name="电影";year=y}
        val a=hit("a",2020)
        assertSame(a,BrandStore.match(f,listOf(a,hit("b",2019))))
        assertNull(BrandStore.match(f,listOf(a,hit("b",2020))))
        assertNull(BrandStore.match(f,listOf(a.apply{type="电视剧"})))
        assertNull(BrandStore.match(f,emptyList()))
    }
}
