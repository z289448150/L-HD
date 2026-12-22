package com.github.avbox.osc.data

import org.json.JSONObject
import org.json.JSONArray
import java.io.*
import java.security.MessageDigest
import java.util.zip.*

/** No database, player or network access. All entries are verified before returning. */
internal object PortableBackup {
    private const val LIMIT = 16*1024*1024
    val fields = mapOf(
        "subscriptions" to listOf("kind","url"),
        "favorites" to listOf("url","site","vodId","name","pic"),
        "history" to listOf("url","site","vodId","name","pic","flag","index","reverse","episode"),
        "progress" to listOf("url","site","vodId","flag","index","reverse","episode","positionMs","durationMs"),
        "follows" to listOf("url","site","vodId","name","pic","days","hour")
    )
    private val token = Regex("[A-Za-z0-9_.:-]{1,128}")
    private fun hash(data:ByteArray) = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
    private fun safeUrl(s:String):Boolean {
        if(!s.matches(Regex("https://[A-Za-z0-9.-]+(:[0-9]{1,5})?(/[A-Za-z0-9._~-]*)*"))) return false
        val uri=java.net.URI(s)
        return uri.host!=null && uri.normalize()==uri && !Regex("(?i)token|password|secret|api[_-]?key|auth|[a-z0-9_-]{32,}").containsMatchIn(uri.path)
    }
    private fun checkPayload(type:String,p:JSONObject) {
        val keys=fields.getValue(type)
        require(p.keys().asSequence().toSet()==keys.toSet())
        for(k in keys) {
            val v=p.get(k)
            when(k) {
                "index","positionMs","durationMs","hour" -> {
                    require(v is Int || v is Long)
                    require(p.getLong(k) in 0L..when(k){"hour"->23L;"index"->100000L;else->31536000000L})
                }
                "reverse" -> require(v is Boolean)
                else -> {
                    require(v is String && v.length<=1024 && v.none { it.code<32 })
                    when(k) {
                        "kind" -> require(v in listOf("vod","live"))
                        "url" -> require(safeUrl(v))
                        "pic" -> require(v.isEmpty() || safeUrl(v))
                        else -> {
                            require(!Regex("(?i)://|[/\\\\|]|authorization|cookie|token=|password=|api[_-]?key=").containsMatchIn(v))
                            if(k in listOf("site","vodId","name")) require(v.isNotBlank())
                        }
                    }
                }
            }
        }
    }
    fun id(type:String,p:JSONObject):String {
        checkPayload(type,p)
        val keys=when(type){
            "subscriptions"->listOf("kind","url")
            "progress"->fields.getValue(type).take(7)
            else->listOf("url","site","vodId")
        }
        return hash((listOf(type)+keys.map { p.get(it).toString() }).joinToString("\u0000").encodeToByteArray())
    }
    fun row(type:String,p:JSONObject,at:Long,device:String):JSONObject {
        require(at>=0 && token.matches(device))
        return JSONObject().put("recordType",type).put("recordId",id(type,p)).put("deviceId",device)
            .put("revision",1).put("deleted",false).put("createdAt",at).put("updatedAt",at).put("payload",p)
    }
    fun write(rows:List<JSONObject>,device:String,version:String,platform:String="android"):ByteArray {
        val groups=rows.groupBy { it.getString("recordType") }
        require(rows.isNotEmpty() && rows.size<=30000)
        val manifest=JSONObject().put("schemaVersion",1).put("backupVersion",1).put("platform",platform)
            .put("appVersion",version).put("deviceId",device).put("createdAt",System.currentTimeMillis())
            .put("encrypted",false).put("backupType","manual").put("recordCount",rows.size)
            .put("categories",JSONArray(groups.keys.toList()))
        val out=ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            val sums=JSONObject()
            var total=0
            fun add(name:String,obj:Any){
                val bytes=obj.toString().encodeToByteArray()
                total+=bytes.size
                require(total<=LIMIT)
                z.putNextEntry(ZipEntry(name))
                z.write(bytes)
                z.closeEntry()
                if(name!="checksums.json") sums.put(name,hash(bytes))
            }
            add("manifest.json",manifest)
            groups.forEach { (k,v)->add("data/$k.json",JSONArray(v)) }
            add("checksums.json",sums)
        }
        return out.toByteArray().also { require(it.size<=LIMIT) }
    }
    fun read(file:File):List<JSONObject> {
        require(file.length() in 1..LIMIT.toLong())
        val entries=mutableMapOf<String,ByteArray>()
        val allowed=fields.keys.map { "data/$it.json" }+listOf("manifest.json","checksums.json")
        ZipFile(file).use { zip ->
            require(zip.size() in 3..allowed.size)
            var total=0
            for(e in zip.entries().asSequence()){
                require(e.name in allowed && e.name !in entries && e.size in 0..(LIMIT-total).toLong())
                val out=ByteArrayOutputStream()
                zip.getInputStream(e).use { input ->
                    val buf=ByteArray(8192)
                    while(true){
                        val n=input.read(buf)
                        if(n<0) break
                        total+=n
                        require(total<=LIMIT)
                        out.write(buf,0,n)
                    }
                }
                val bytes=out.toByteArray()
                require(bytes.size.toLong()==e.size && CRC32().apply { update(bytes) }.value==e.crc)
                entries[e.name]=bytes
            }
        }
        fun text(k:String)=entries.getValue(k).decodeToString(throwOnInvalidSequence=true)
        val sums=JSONObject(text("checksums.json"))
        require(sums.keys().asSequence().toSet()==entries.keys-"checksums.json")
        for(k in sums.keys()) require(sums.getString(k)==hash(entries.getValue(k)))
        val m=JSONObject(text("manifest.json"))
        require(m.get("schemaVersion")==1 && m.get("backupVersion")==1) { "请升级 L-HD 后再恢复" }
        require(m.getString("backupType") in listOf("manual","auto"))
        require(m.get("encrypted")==false && m.getString("platform") in listOf("android","windows","tv"))
        require(token.matches(m.getString("deviceId")) && m.getString("appVersion").isNotBlank() && m.getLong("createdAt")>=0)
        val cats=m.getJSONArray("categories")
        require(cats.length()==entries.size-2)
        val types=List(cats.length()){ cats.getString(it) }
        require(types.distinct()==types && types.all { it in fields })
        val result=mutableListOf<JSONObject>()
        val ids=mutableSetOf<String>()
        for(type in types){
            val a=JSONArray(text("data/$type.json"))
            require(a.length() in 1..(30000-result.size))
            for(i in 0 until a.length()){
                val r=a.getJSONObject(i)
                require(r.keys().asSequence().toSet()==setOf("recordId","recordType","deviceId","createdAt","updatedAt","revision","deleted","payload"))
                for(field in listOf("createdAt","updatedAt","revision"))require(r.get(field) is Long || r.get(field) is Int)
                val key=id(type,r.getJSONObject("payload"))
                require(r.getString("recordType")==type && r.getString("recordId")==key && ids.add(key))
                require(r.get("deleted")==false && r.getLong("revision")>0 && token.matches(r.getString("deviceId")))
                require(r.getLong("createdAt") in 0L..r.getLong("updatedAt"))
                result+=r
            }
        }
        require(result.size==m.getInt("recordCount"))
        return result
    }
}
