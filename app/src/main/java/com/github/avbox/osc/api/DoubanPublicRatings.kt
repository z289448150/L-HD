package com.github.avbox.osc.api

import com.github.avbox.osc.bean.Movie
import com.github.avbox.osc.util.net.Http
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

internal class DoubanPublicRatings(
    private val request: suspend (String, Map<String, String>) -> String = { url, parameters ->
        Http.once(url) {
            headers("Referer", "https://m.douban.com/")
            headers("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36")
            params(parameters)
        }
    },
) {
    suspend fun lookup(query: DoubanRatingQuery): Double? = verified(query)?.second

    suspend fun subjectId(query: DoubanRatingQuery): String? = verified(query)?.first

    private val lookupLock=kotlinx.coroutines.sync.Mutex()
    private var lastMatch:Pair<DoubanRatingQuery,Pair<String,Double?>>?=null
    private suspend fun verified(query: DoubanRatingQuery): Pair<String, Double?>? = lookupLock.withLock {
        lastMatch?.takeIf { it.first==query }?.second ?: findMatch(query)?.also { lastMatch=query to it }
    }

    private suspend fun findMatch(query: DoubanRatingQuery): Pair<String, Double?>? {
        if (query.title.isBlank()) return null
        return mobileMatch(query) ?: legacyMatch(query)
    }

    private fun com.google.gson.JsonObject.textField(key: String) =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()

    private fun com.google.gson.JsonObject.scoreValue() =
        get("rating")?.takeIf { it.isJsonObject }?.asJsonObject
            ?.textField("value")?.toDoubleOrNull().validRating()

    private suspend fun mobileMatch(query: DoubanRatingQuery): Pair<String, Double?>? = safely {
        val response = request("https://m.douban.com/rexxar/api/v2/search/subjects",
            mapOf("type" to "movie", "q" to query.title))
        val items = JsonParser.parseString(response).asJsonObject
            .getAsJsonObject("subjects")?.getAsJsonArray("items") ?: return@safely null
        val rows = items.mapNotNull { row ->
            val target = row.takeIf { it.isJsonObject }?.asJsonObject?.get("target")
                ?.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val subject = DoubanRatings.parseBinding(target.textField("id")) ?: return@mapNotNull null
            val kind = when (target.textField("uri")) {
                "douban://douban.com/tv/$subject" -> "tv"
                "douban://douban.com/movie/$subject" -> "movie"
                else -> return@mapNotNull null
            }
            Movie.Video().apply {
                id = subject
                type = kind
                name = target.textField("title")
                year = target.textField("year").toIntOrNull() ?: 0
            } to target.scoreValue()
        }
        val hit = DoubanRatingResolver.selectCandidate(query, rows.map { it.first }) ?: return@safely null
        val subject = hit.id ?: return@safely null
        val value = rows.first { it.first === hit }.second
        if (value != null && hit.year > 0) return@safely subject to value
        val detail = JsonParser.parseString(request("https://m.douban.com/rexxar/api/v2/${hit.type}/$subject", emptyMap())).asJsonObject
        if (detail.textField("id") != subject ||
            !DoubanRatingResolver.sameTitle(detail.textField("title"), hit.name) ||
            (query.year > 0 && detail.textField("year").toIntOrNull() != query.year)) return@safely null
        subject to detail.scoreValue()
    }

    private suspend fun legacyMatch(query: DoubanRatingQuery): Pair<String, Double?>? = safely {
        val text = request("https://movie.douban.com/j/subject_suggest", mapOf("q" to query.title))
        val candidates = JsonParser.parseString(text).asJsonArray.mapNotNull { element ->
            val item = element.asJsonObject
            val kind = item.get("type")?.asString
            if (kind !in listOf("movie", "tv")) return@mapNotNull null
            Movie.Video().apply {
                id = DoubanRatings.parseBinding(item.get("id")?.asString.orEmpty())
                name = item.get("title")?.asString
                en = item.get("sub_title")?.asString
                year = item.get("year")?.asString?.toIntOrNull() ?: 0
                type = kind
            }.takeIf { it.id != null }
        }
        val candidate = DoubanRatingResolver.selectCandidate(query, candidates) ?: return@safely null
        val json = JsonParser.parseString(request("https://m.douban.com/rexxar/api/v2/${candidate.type}/${candidate.id}", emptyMap())).asJsonObject
        val verified = Movie.Video().apply {
            id = json.get("id")?.asString
            name = json.get("title")?.asString
            year = json.get("year")?.asString?.toIntOrNull() ?: 0
        }
        if (verified.id != candidate.id || DoubanRatingResolver.selectCandidate(query, listOf(verified)) == null) return@safely null
        candidate.id!! to json.getAsJsonObject("rating")?.get("value")?.takeUnless { it.isJsonNull }?.asDouble.validRating()
    }

    private companion object {
        val suggestions=android.util.LruCache<String,Pair<Long,List<DoubanSuggestion>>>(48)
    }
    suspend fun recommendations(id:String):List<DoubanSuggestion> {
        val cached=suggestions.get(id)
        if(cached!=null && android.os.SystemClock.elapsedRealtime()-cached.first<3600000L) return cached.second
        val rows=safely {
        require(id.matches(Regex("[0-9]+")))
        parseDoubanRecommendations(request("https://m.douban.com/rexxar/api/v2/movie/$id/recommendations",mapOf("count" to "12")),id)
        }.orEmpty()
        if(rows.isNotEmpty()) suggestions.put(id,android.os.SystemClock.elapsedRealtime() to rows)
        return rows.ifEmpty { cached?.second.orEmpty() }
    }

    private val covers = java.util.concurrent.ConcurrentHashMap<DoubanSuggestion,String>()
    private val slots = kotlinx.coroutines.sync.Semaphore(3)

    suspend fun cover(hit: DoubanSuggestion): String? {
        covers[hit]?.let { return it }
        return slots.withPermit {
            covers[hit] ?: safely {
                val raw = request("https://movie.douban.com/j/subject_suggest", mapOf("q" to hit.title))
                selectCover(raw, hit)?.also {
                    if (covers.size >= 80) covers.clear()
                    covers[hit] = it
                }
            }
        }
    }

    suspend fun reviews(id: String, long: Boolean) = safely {
        require(id.matches(Regex("[0-9]+")))
        val path = if (long) "reviews" else "interests"
        val json = request("https://m.douban.com/rexxar/api/v2/movie/$id/$path", mapOf("count" to "10"))
        parseReviews(json, long)
    }

    suspend fun score(id: String): Double? {
        if (DoubanRatings.parseBinding(id) != id) return null
        for (kind in listOf("movie", "tv")) {
            val value = safely {
                val json = JsonParser.parseString(request("https://m.douban.com/rexxar/api/v2/$kind/$id", emptyMap())).asJsonObject
                json.scoreValue().takeIf { json.textField("id") == id }
            }
            if (value != null) return value
        }
        return null
    }

    private suspend fun <T> safely(block: suspend () -> T?): T? = try {
        withTimeoutOrNull(8000) { block() }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        com.github.avbox.osc.util.AppLog.e("DoubanPublicRatings", error)
        null
    }
}

internal fun parseReviews(json: String, long: Boolean): List<com.github.avbox.osc.bean.DoubanReview> {
    val key = if (long) "reviews" else "interests"
    val data = JsonParser.parseString(json).asJsonObject.get(key)?.takeIf { it.isJsonArray } ?: return emptyList()
    fun com.google.gson.JsonObject.field(name: String) = get(name)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
    return data.asJsonArray.take(10).mapNotNull { node ->
        if (!node.isJsonObject) return@mapNotNull null
        val item = node.asJsonObject
        val content = item.field(if (long) "abstract" else "comment").trim()
        if (content.isBlank()) return@mapNotNull null
        val rating = item.get("rating")?.takeIf { it.isJsonObject }?.asJsonObject
        val author = item.get("user")?.takeIf { it.isJsonObject }?.asJsonObject
        val id = item.field("id").takeIf { it.matches(Regex("[0-9]+")) }
        com.github.avbox.osc.bean.DoubanReview(
            author?.field("name").orEmpty(), item.field("create_time").take(10),
            item.field(if (long) "useful_count" else "vote_count"),
            rating?.field("value")?.toDoubleOrNull()?.toInt()?.takeIf { it in 1..5 && rating.field("max") == "5" },
            item.field("title"), content, if (long && id != null) "https://movie.douban.com/review/$id/" else null
        )
    }
}

internal data class DoubanSuggestion(val id:String,val title:String,val posterPath:String,val backup:String?=null,val year:Int=0)

internal fun parseDoubanRecommendations(raw:String,current:String):List<DoubanSuggestion> {
    val root=JsonParser.parseString(raw)
    val items=if(root.isJsonArray) root.asJsonArray else root.asJsonObject.getAsJsonArray("items") ?: return emptyList()
    return items.mapNotNull { item ->
        if(!item.isJsonObject) return@mapNotNull null
        val obj=item.asJsonObject
        fun field(key:String)=obj.get(key)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
        val id=DoubanRatings.parseBinding(field("id")) ?: return@mapNotNull null
        val title=field("title").trim()
        val pic=obj.get("pic")?.takeIf { it.isJsonObject }?.asJsonObject
        val images=listOfNotNull(pic?.get("normal"),pic?.get("large"),obj.get("cover_url"))
            .filter { it.isJsonPrimitive && it.asString.startsWith("https://") }.map { it.asString }.distinct()
        val image=images.firstOrNull()
        if(id==current || title.isBlank() || image==null) null else DoubanSuggestion(id,title,image,images.getOrNull(1))
    }.distinctBy { it.id }.take(12)
}

internal fun selectCover(raw: String, hit: DoubanSuggestion): String? {
    val match = JsonParser.parseString(raw).asJsonArray.filter { it.isJsonObject }.map { it.asJsonObject }
        .singleOrNull { item ->
            fun value(key: String) = item[key]?.takeIf { it.isJsonPrimitive }?.asString
            if (hit.id.startsWith("tmdb-") || hit.id.startsWith("hero-")) {
                value("type") in listOf("movie", "tv") && value("title")?.trim() == hit.title.trim() &&
                    (hit.year <= 0 || value("year")?.toIntOrNull() == hit.year)
            } else value("id") == hit.id
        } ?: return null
    val url = match["img"]?.takeIf { it.isJsonPrimitive }?.asString ?: return null
    if (!url.startsWith("https://") || java.net.URI(url).host?.endsWith(".doubanio.com") != true) return null
    return listOf(url, url.replace("/s_ratio_poster/", "/m_ratio_poster/"),
        url.replace("/s_ratio_poster/", "/l_ratio_poster/")).firstOrNull {
        it != hit.posterPath && it != hit.backup
    }
}

internal fun stationPoster(hit: DoubanSuggestion, rows: List<Movie.Video>): String? {
    val id = hit.id.takeIf { it.all(Char::isDigit) }
    val matching = rows.filter { row ->
        if (id != null && !row.doubanId.isNullOrBlank() && row.doubanId != "0") row.doubanId == id
        else row.name?.trim() == hit.title.trim() && (hit.year <= 0 || row.year <= 0 || hit.year == row.year)
    }
    val exact = matching.filter { (id != null && it.doubanId == id) || (hit.year > 0 && it.year == hit.year) }
    return exact.ifEmpty { matching }.mapNotNull { it.pic?.trim() }
        .filter { (it.startsWith("https://") || it.startsWith("http://")) && it != hit.posterPath && it != hit.backup }
        .distinct().singleOrNull()
}
