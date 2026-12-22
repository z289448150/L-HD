package com.github.avbox.osc.api

import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import org.json.JSONArray

internal object VarietyDanmu {
    private val date=Regex("""(?<!\d)(20\d\d)[年./-]?(1[012]|0?[1-9])[月./-]?(0?[1-9]|[12]\d|3[01])日?(?!\d)""")
    private val issue=Regex("""(?:第)?([0-9一二三四五六七八九十百两]+)期""")
    private fun normalized(text:String)=text.replace(" ","").replace("（","(").replace("）",")")
    private fun identity(text:String):String? {
        val t=normalized(text)
        val d=date.find(t)?.groupValues
        val number=issue.find(t)?.groupValues?.get(1)?.let {
            com.github.avbox.osc.bean.DanmuEpisodeNumber.parse("第"+it+"期")
        }
        val key=if(d!=null) d.drop(1).joinToString("-"){it.toInt().toString()}
            else if(number!=null && number>0) "issue$number" else return null
        val kind=listOf("超前加更","加更","特辑","番外","先导","纯享","花絮","预告","会员版").firstOrNull(t::contains).orEmpty()
        val part=Regex("""(?:期|日|\d|加更|正片)[(·-]*([上中下])(?=[)场半段]|$|加更|正片)""").find(t)?.groupValues?.get(1).orEmpty()
        return "$key:$kind:$part"
    }
    fun matches(episode:String,label:String):Boolean {
        val target=identity(episode) ?: return false
        return target==identity(label)
    }
    private fun JSONArray?.objects()=(0 until (this?.length() ?: 0)).mapNotNull { this?.optJSONObject(it) }
    private fun JSONObject.text(key:String)=optString(key,"").trim()
    suspend fun lookup(title:String,episode:String,fetch:suspend (Request)->String):PlatformPage? {
        if(identity(episode)==null || title.length !in 1..80 || title.contains("://")) return null
        val key=com.github.avbox.osc.util.MediaRefKey.read().ifEmpty { return null }
        suspend fun rpc(method:String,data:JSONObject):JSONObject {
            val request=Request.Builder().url("https://api.mediaref.org/mediaref.v1.$method")
                .header("Authorization","Bearer $key").header("Connect-Protocol-Version","1")
                .post(data.toString().toRequestBody("application/json".toMediaType())).build()
            return JSONObject(fetch(request))
        }
        val rows=rpc("BrowseService/Search",JSONObject().put("query",title).put("limit",10)).optJSONArray("items").objects()
        val id=rows.filter { it.text("type")=="MEDIA_TYPE_TV" && listOf(it.text("title"),it.text("originalTitle")).contains(title) }
            .map { it.text("mediaId") }.filter(String::isNotEmpty).distinct().singleOrNull() ?: return null
        val doc=rpc("MediaService/GetMedia",JSONObject().put("ref",JSONObject().put("mediaId",id))).optJSONObject("document") ?: return null
        val choices=doc.optJSONArray("associations").objects().filter {
            it.text("status")=="ASSOCIATION_STATUS_CONFIRMED" && !it.optBoolean("needsReview")
        }
        for(a in choices.take(8)) {
            val cid=a.text("nativeId")
            if(!cid.matches(Regex("[A-Za-z0-9]{1,48}"))) continue
            suspend fun get(url:String)=fetch(Request.Builder().url(url).build())
            when(a.text("namespace")) {
                "mgtv" -> if(cid.all(Char::isDigit)) {
                    for(page in 1..4) {
                        val list=JSONObject(get("https://pcweb.api.mgtv.com/episode/list?collection_id=$cid&page=$page&size=25"))
                            .optJSONObject("data")?.optJSONArray("list").objects()
                        val row=list.singleOrNull { matches(episode,it.text("title")+it.text("t1")+it.text("t2")) }
                        val vid=row?.text("video_id")?.ifEmpty { row.text("id") }
                        if(vid!=null && vid.matches(Regex("[0-9]+"))) return PlatformPage.parse("https://www.mgtv.com/b/$cid/$vid.html")
                        if(list.size<25) break
                    }
                }
                "tencent","qq" -> {
                    val raw=get("https://node.video.qq.com/x/api/float_vinfo2?cid=$cid")
                    val root=JSONObject(raw.substringAfter("QZOutputJson=").trim().trimEnd(';'))
                    val rowsById=linkedMapOf<String,String>()
                    fun scan(v:Any?,level:Int) {
                        if(level>10) return
                        if(v is JSONArray) for(i in 0 until v.length()) scan(v.opt(i),level+1)
                        if(v is JSONObject) {
                            val fields=v.optJSONObject("fields") ?: v
                            val label=fields.text("c_title_output").ifEmpty { fields.text("title") }
                            val vid=fields.text("vid").ifEmpty { v.text("id") }
                            if(vid.matches(Regex("[A-Za-z0-9]{11}")) && matches(episode,label)) rowsById[vid]=label
                            v.keys().forEach { scan(v.opt(it),level+1) }
                        }
                    }
                    scan(root,0)
                    rowsById.keys.singleOrNull()?.let { return PlatformPage.parse("https://v.qq.com/x/cover/$cid/$it.html") }
                }
            }
        }
        return null
    }
}
