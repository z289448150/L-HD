package com.github.avbox.osc.player

import com.github.avbox.osc.util.net.Http
import com.github.avbox.osc.util.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject

internal object SkipSegmentService {
    private val endpoint = "https://api.theintrodb.org/v4/media".toHttpUrl()

    suspend fun load(tmdbId: Int, movie: Boolean, season: Int?, episode: Int?, durationMs: Long): List<SkipSegment> {
        if (tmdbId <= 0 || durationMs <= 0) return emptyList()
        if (!movie && (season == null || episode == null || season <= 0 || episode <= 0)) return emptyList()
        val url = endpoint.newBuilder().addQueryParameter("tmdb_id", tmdbId.toString())
            .addQueryParameter("duration_ms", durationMs.toString())
        if (!movie) url.addQueryParameter("season", season.toString()).addQueryParameter("episode", episode.toString())
        return withTimeoutOrNull(8000) {
            try {
                val body = Http.getLimitedUtf8(url.build().toString(), 256 * 1024L)
                withContext(Dispatchers.Default) { decode(body, durationMs) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: java.io.IOException) {
                AppLog.e("Skip segment request failed: " + error.message)
                emptyList()
            } catch (error: org.json.JSONException) {
                AppLog.e("Skip segment response invalid: " + error.message)
                emptyList()
            }
        } ?: emptyList()
    }

    internal fun decode(body: String, durationMs: Long): List<SkipSegment> {
        val root = JSONObject(body)
        val segments = buildList {
            for ((field, kind) in listOf("intro" to SkipSegmentKind.INTRO, "outro" to SkipSegmentKind.OUTRO)) {
                val rows = root.optJSONArray(field) ?: continue
                for (index in 0 until rows.length()) {
                    val row = rows.optJSONObject(index) ?: continue
                    if (row.isNull("end_ms")) continue
                    val start = if (row.isNull("start_ms") && kind == SkipSegmentKind.INTRO) 0L else row.optLong("start_ms", -1)
                    add(SkipSegment(kind, start, row.optLong("end_ms", -1)))
                }
            }
        }
        return SkipSegmentPolicy.validated(segments, durationMs)
    }
}
