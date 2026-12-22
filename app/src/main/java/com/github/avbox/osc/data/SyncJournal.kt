package com.github.avbox.osc.data

import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

internal interface ChangeFiles {
    suspend fun changes():Set<String>
    suspend fun readChange(name:String):ByteArray
    suspend fun writeChange(name:String,body:ByteArray)
    suspend fun retire(name:String)
}

internal fun digest(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

internal class SyncJournal(path:File):java.io.Closeable {
    private val db=SQLiteDatabase.openOrCreateDatabase(path,null)
    private fun get(table:String,key:String):String? =
        db.rawQuery("SELECT v FROM $table WHERE k=?",arrayOf(key)).use { if(it.moveToFirst()) it.getString(0) else null }
    private fun set(table:String,key:String,value:String){
        db.execSQL("INSERT OR REPLACE INTO $table(k,v) VALUES(?,?)",arrayOf(key,value))
    }
    private fun transaction(block:()->Unit){
        db.beginTransaction()
        try { block();db.setTransactionSuccessful() } finally { db.endTransaction() }
    }
    init{
        for(table in listOf("meta","fronts","pending","seen"))db.execSQL("CREATE TABLE IF NOT EXISTS $table(k TEXT PRIMARY KEY,v TEXT NOT NULL)")
        if(get("meta","device")==null)set("meta","device",UUID.randomUUID().toString().replace("-",""))
    }
    val device=requireNotNull(get("meta","device"))
    val pending get()=db.rawQuery("SELECT count(*) FROM pending",null).use { it.moveToFirst();it.getInt(0) }
    val last get()=get("meta","last")?.toLongOrNull() ?: 0L
    override fun close()=db.close()
    private fun front(key:String):List<JSONObject>{
        val a=JSONArray(get("fronts",key)?:"[]")
        return List(a.length()){a.getJSONObject(it)}
    }
    private fun dominates(a:JSONObject,b:JSONObject):Boolean {
        val x=a.getJSONObject("clock")
        val y=b.getJSONObject("clock")
        return y.keys().asSequence().all { x.optLong(it,0)>=y.getLong(it) }
    }
    private fun winner(values:List<JSONObject>)=values.map { it.getJSONObject("row") }.maxWithOrNull(
        compareBy<JSONObject>({it.getBoolean("deleted")},{it.getLong("updatedAt")},{it.getLong("revision")},{it.getString("deviceId")}))
    private fun merge(op:JSONObject){
        val row=op.getJSONObject("row")
        val clock=op.getJSONObject("clock")
        val sender=op.getString("deviceId")
        require(op.get("schemaVersion")==1 && clock.length() in 1..256)
        require(op.keys().asSequence().toSet()==setOf("schemaVersion","clock","sequence","row","deviceId"))
        require(row.keys().asSequence().toSet()==setOf("recordId","recordType","deviceId","createdAt","updatedAt","revision","deleted","payload"))
        for(field in listOf("createdAt","updatedAt","revision"))require(row.get(field) is Long || row.get(field) is Int)
        require(row.get("deleted") is Boolean && row.getLong("createdAt") in 0L..row.getLong("updatedAt"))
        require(sender==row.getString("deviceId") && clock.get(sender)==op.get("sequence"))
        var total=0L
        for(d in clock.keys()){
            require(d.matches(Regex("[0-9a-f]{32}")) && (clock.get(d) is Long || clock.get(d) is Int))
            require(clock.getLong(d) in 1L..9007199254740991L)
            total+=clock.getLong(d)
        }
        require(total==row.getLong("revision"))
        val key=PortableBackup.id(row.getString("recordType"),row.getJSONObject("payload"))
        require(key==row.getString("recordId"))
        val old=front(key)
        for(v in old)if(dominates(v,op)){
            if(dominates(op,v))require(v.toString()==op.toString())
            return
        }
        set("fronts",key,JSONArray(old.filterNot { dominates(op,it) }+op).toString())
    }
    private fun stage(input:JSONObject){
        val key=input.getString("recordId")
        val stamp="input:"+key
        val fingerprint=digest(input.getJSONObject("payload").toString().encodeToByteArray())
        if(get("meta",stamp)==fingerprint)return
        val old=front(key)
        val current=winner(old)
        set("meta",stamp,fingerprint)
        if(current!=null && (current.getBoolean("deleted") || current.getLong("updatedAt")>=input.getLong("updatedAt")))return
        val clock=JSONObject()
        for(op in old){
            val c=op.getJSONObject("clock")
            for(k in c.keys())clock.put(k,maxOf(c.getLong(k),clock.optLong(k,0)))
        }
        val seq=maxOf(get("meta","seq")?.toLong()?:0L,clock.optLong(device,0))+1L
        clock.put(device,seq)
        val row=JSONObject(input.toString()).put("deviceId",device).put("revision",clock.keys().asSequence().sumOf { clock.getLong(it) })
        val op=JSONObject().put("schemaVersion",1).put("deviceId",device).put("sequence",seq).put("clock",clock).put("row",row)
        require(op.toString().encodeToByteArray().size<=65536)
        merge(op)
        set("pending",key,op.toString())
        set("meta","seq",seq.toString())
    }
    suspend fun exchange(remote:ChangeFiles,local:List<JSONObject>):List<JSONObject>{
        val inputs=local.associateBy { it.getString("recordId") }
        transaction { local.forEach(::stage) }
        val names=remote.changes().filter { it.matches(Regex("[a-f0-9]{32}-[a-f0-9]{64}[.]json")) }
        for(name in names){
            if(get("seen",name)!=null)continue
            val bytes=remote.readChange(name)
            val op=JSONObject(bytes.decodeToString(throwOnInvalidSequence=true))
            require(name==op.getString("deviceId")+"-"+digest(bytes)+".json")
            transaction {
                merge(op)
                set("seen",name,op.getJSONObject("row").getString("recordId"))
            }
        }
        val keys=db.rawQuery("SELECT k FROM pending",null).use { c->buildList { while(c.moveToNext())add(c.getString(0)) } }
        for(key in keys){
            val bytes=requireNotNull(get("pending",key)).encodeToByteArray()
            val name=device+"-"+digest(bytes)+".json"
            remote.writeChange(name,bytes)
            transaction {
                set("seen",name,key)
                db.execSQL("DELETE FROM pending WHERE k=?",arrayOf(key))
            }
        }
        // A replacement is a complete record. Keep the newest operation and all concurrent siblings.
        val own=names.filter { it.startsWith(device+"-") }
        if(own.size>=32)for((_,group) in own.groupBy { get("seen",it) }){
            if(group.size<2)continue
            val ops=group.associateWith {
                val bytes=remote.readChange(it)
                require(it==device+"-"+digest(bytes)+".json")
                JSONObject(bytes.decodeToString())
            }
            val latest=ops.values.maxBy { it.getLong("sequence") }
            for((name,op) in ops)if(op!==latest && dominates(latest,op)){
                remote.retire(name)
                db.execSQL("DELETE FROM seen WHERE k=?",arrayOf(name))
            }
        }
        val result=mutableListOf<JSONObject>()
        db.rawQuery("SELECT k,v FROM fronts",null).use { c->
            while(c.moveToNext()){
                val a=JSONArray(c.getString(1))
                val r=winner(List(a.length()){a.getJSONObject(it)}) ?: continue
                val here=inputs[c.getString(0)]
                if(!r.getBoolean("deleted") && (here==null || (r.getLong("updatedAt")>here.getLong("updatedAt") &&
                    r.getJSONObject("payload").toString()!=here.getJSONObject("payload").toString()))) result+=r
            }
        }
        set("meta","last",System.currentTimeMillis().toString())
        return result
    }
}
