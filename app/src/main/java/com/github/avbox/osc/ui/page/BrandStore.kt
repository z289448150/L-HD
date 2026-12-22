package com.github.avbox.osc.ui.page

import android.content.Context
import com.github.avbox.osc.util.*
import com.github.avbox.osc.api.TmdbApi
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.*
import java.io.File
import java.net.URL

internal data class Film(val id:Int,val title:String,val original:String,val year:Int,val type:String,val poster:String,val score:Double=0.0,val popularity:Double=0.0,val date:String="",val subject:String="")
internal data class Brand(val id:String,val name:String,val en:String,val aliases:List<String>,val cats:List<String>,
    val logo:String,val bg:String,val desc:String,val color:Long,val companies:List<Int>,val networks:List<Int>,val works:List<Film>) {
    fun matches(q:String)=(aliases+name+en).any { it.replace(" ","").contains(q.trim().replace(" ",""),true) }
}
internal data class Catalog(val version:Int,val cats:List<String>,val items:List<Brand>)
internal object BrandStore {
    private val lock=Mutex()
    private var current:Catalog?=null
    private var pages:File?=null
    private val image=Regex("/[a-zA-Z0-9_-]{5,90}\\.(jpg|png|webp)")
    private fun JSONObject.strings(k:String)=optJSONArray(k)?.let { a -> List(a.length()){a.getString(it)} }.orEmpty()
    private fun JSONObject.ids(k:String)=optJSONArray(k)?.let { a -> List(a.length()){a.getInt(it).also { n->require(n>0) }} }.orEmpty().distinct()
    private fun JSONObject.path(k:String)=getString(k).also { require(it.isEmpty() || image.matches(it)) }
    fun match(f:Film, hits:List<com.github.avbox.osc.bean.Movie.Video>):com.github.avbox.osc.bean.Movie.Video? {
        val matches=hits.filter { v ->
            !v.id.isNullOrBlank() && v.tag!="folder" && v.hasOpenableDetailId() &&
                (f.subject.isBlank() || v.doubanId.isNullOrBlank() || v.doubanId==f.subject) &&
                (if(f.type=="movie") listOf("剧集","电视剧","综艺","连续剧").none{v.type.orEmpty().contains(it)}
                 else !v.type.orEmpty().contains("电影"))
        }.distinctBy{it.id}
        if(f.subject.isNotBlank()) matches.firstOrNull{it.doubanId==f.subject}?.let{return it}
        return matches.singleOrNull { v ->
            v.year==f.year && listOf(f.title,f.original).any { title ->
                title.isNotBlank() && com.github.avbox.osc.api.DoubanRatingResolver.sameTitle(v.name,title)
            }
        }
    }
    fun parse(raw:String):Catalog {
        val root=JSONObject(raw)
        val cats=root.strings("categories").distinct().filter { it.isNotBlank() && it!="全部" }
        val entries=root.getJSONArray("brands")
        require(entries.length() in 1..500 && cats.isNotEmpty())
        val sorted=List(entries.length()){ entries.getJSONObject(it) }.filter{it.optBoolean("enabled",true)}.sortedBy{it.optInt("sortOrder")}
        val list=sorted.map { b ->
            val data=b.getJSONArray("works")
            val works=List(data.length()){ data.getJSONObject(it) }.map { w ->
                Film(w.getInt("tmdbId"),w.getString("title"),w.optString("originalTitle"),w.getInt("year"),w.getString("mediaType"),w.path("posterPath"),subject=w.optString("doubanId").takeIf{it.matches(Regex("[0-9]{4,12}"))}.orEmpty())
            }.distinctBy{it.type to it.id}
            require(works.isNotEmpty() && works.all { it.id>0 && it.year in 1880..2100 && it.type in listOf("movie","tv") && it.title.isNotBlank() })
            val color=b.getString("themeColor")
            require(color.matches(Regex("#[0-9A-Fa-f]{6}")))
            Brand(b.getString("id"),b.getString("name"),b.getString("originalName"),b.strings("aliases"),
                b.strings("categories").filter{it in cats},b.path("logoPath"),b.path("backdropPath"),b.getString("description"),
                0xff000000L+color.drop(1).toLong(16),b.ids("companyIds"),b.ids("networkIds"),works)
        }.distinctBy{it.id}
        require(list.isNotEmpty() && list.all{it.name.isNotBlank() && it.id.matches(Regex("[A-Za-z0-9_-]{1,48}")) && it.cats.isNotEmpty()})
        return Catalog(root.getInt("version").also{require(it>0)},cats,list)
    }
    suspend fun load(ctx:Context,url:String="")=withContext(Dispatchers.IO) {
        lock.withLock {
            pages=File(ctx.cacheDir,"brand-pages").apply{mkdirs()}
            val disk=File(ctx.filesDir,"brands.json")
            val base=current ?: run {
                val bundled=parse(ctx.assets.open("brands.json").bufferedReader().use{it.readText()})
                runCatching{parse(disk.readText())}.getOrNull()?.takeIf{it.version>=bundled.version} ?: bundled
            }
            current=base
            if(url.isBlank()) return@withLock base
            val address=URL(url)
            require(address.protocol=="https" && address.userInfo==null)
            val conn=address.openConnection() as java.net.HttpURLConnection
            val raw=try {
                conn.connectTimeout=5000
                conn.readTimeout=6000
                conn.instanceFollowRedirects=false
                require(conn.responseCode==200)
                conn.inputStream.bufferedReader().use { reader ->
                    val buf=CharArray(8192)
                    buildString { while(true){val n=reader.read(buf);if(n<0)break;append(buf,0,n);require(length<=2000000)} }
                }
            } finally {conn.disconnect()}
            val updated=parse(raw)
            require(updated.version>=base.version)
            val tmp=File(ctx.filesDir,"brands.tmp")
            tmp.writeText(raw)
            check(tmp.renameTo(disk))
            current=updated
            updated
        }
    }
    private val cache=android.util.LruCache<String,Pair<Long,List<Film>>>(60)
    private val limit=kotlinx.coroutines.sync.Semaphore(2)
    suspend fun discover(b:Brand,type:String,page:Int,order:String,year:Int,refresh:Boolean):List<Film> = withContext(Dispatchers.IO){
        val key=com.github.avbox.osc.util.TmdbImages.apiKey().trim()
        val ids=if(type=="tv" && b.networks.isNotEmpty()) b.networks else b.companies
        if(ids.isEmpty())return@withContext emptyList()
        val field=if(type=="tv" && b.networks.isNotEmpty()) "with_networks" else "with_companies"
        val tag="$field/$ids/$type/$page/$order/$year"
        val file=pages?.let{File(it,java.util.UUID.nameUUIDFromBytes(tag.toByteArray()).toString())}
        val old=cache.get(tag) ?: file?.takeIf{it.isFile}?.let{saved ->
            runCatching{saved.lastModified() to decode(saved.readText(),type)}.getOrNull()
        }
        if(old!=null && (!refresh && System.currentTimeMillis()-old.first<3600000 || key.isBlank()))return@withContext old.second
        if(key.isBlank())return@withContext emptyList()
        limit.acquire()
        try {
            val raw=TmdbApi.brandPage(key,KV.get(KVKeys.TMDB_API_BASE,""),type,field,ids,page,order,year)
            val movies=decode(raw,type)
            if(file!=null && raw.length<500000)runCatching{
                file.writeText(raw)
                file.parentFile?.listFiles()?.sortedByDescending{it.lastModified()}?.drop(80)?.forEach{it.delete()}
            }
            cache.put(tag,System.currentTimeMillis() to movies)
            movies
        } catch(e:CancellationException){throw e}
        catch(e:Exception){old?.second ?: throw e} finally {limit.release()}
    }
    private fun decode(raw:String,type:String):List<Film>{
            val rows=JSONObject(raw).getJSONArray("results")
            return List(rows.length()){rows.getJSONObject(it)}.mapNotNull { o ->
                val y=o.optString(if(type=="movie")"release_date" else "first_air_date").take(4).toIntOrNull() ?: return@mapNotNull null
                Film(o.getInt("id"),o.optString(if(type=="movie")"title" else "name"),o.optString(if(type=="movie")"original_title" else "original_name"),y,type,o.optString("poster_path"),o.optDouble("vote_average",0.0),o.optDouble("popularity",0.0),o.optString(if(type=="movie")"release_date" else "first_air_date"))
            }
    }
}
