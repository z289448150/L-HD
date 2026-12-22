package com.github.avbox.osc.data

import java.io.File
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application=android.app.Application::class,sdk=[35])
class PortableBackupTest {
    private val examples = File("../docs/sync/examples")
    @Test fun tvWriterRoundTrip(){
        val file=File(examples, "tv-writer.cattvbackup")
        val rows=PortableBackup.read(file)
        val snapshot=MobileBackup.fromRows(rows)
        check(snapshot.favorites.single().name=="测试影片")
        check(snapshot.positions.values.single()==1200000L && snapshot.durations!!.values.single()==2400000L)
        check(snapshot.progressIndex.values.single().contains("demo|123|A|9|false|第10集"))
        check(rows.none { "never" in it.toString() })
    }
    @Test fun windowsRoundTrip(){
        val src=File(examples, "windows-worker.cattvbackup")
        val entries=PortableBackup.read(src)
        val snap=MobileBackup.fromRows(entries)
        check(snap.history.single().vodId=="123" && snap.favorites.single().name=="测试影片")
        check(snap.positions.values.single()==1200000L && snap.durations!!.values.single()==2400000L)
        check(snap.subscriptions.values.flatten().single()=="https://example.org/vod.json")
        val (back,skipped)=MobileBackup.toRows(snap,"android")
        check(skipped==0 && entries.map { it.getString("recordId") }.toSet()==back.map { it.getString("recordId") }.toSet())
        File("build/sync-fixtures").mkdirs()
        File("build/sync-fixtures/roundtrip.cattvbackup").writeBytes(PortableBackup.write(back,"android","test"))
    }
    private class Remote:ChangeFiles{
        val files=linkedMapOf<String,ByteArray>()
        var fail=false
        override suspend fun changes()=files.keys.toSet()
        override suspend fun readChange(name:String)=files.getValue(name)
        override suspend fun writeChange(name:String,body:ByteArray){
            files[name]=body
            if(fail)throw java.io.IOException()
        }
        override suspend fun retire(name:String){files.remove(name)}
    }
    @Test fun perEpisodeTime(){
        val legacy="""{"at":100,"eps":["first"]}"""
        val updated=WatchProgressIndex.withEp(legacy,"second",250)
        val entry=requireNotNull(WatchProgressIndex.decode(updated))
        check(entry.time("first")==100L && entry.time("second")==250L)
        val replay=WatchProgressIndex.withEp(updated,"first",200)
        check(WatchProgressIndex.decode(replay)?.at==250L)
        check(WatchProgressIndex.decode(WatchProgressIndex.withoutEp(replay,"second"))?.time("first")==200L)
    }
    @Test fun incremental()=kotlinx.coroutines.runBlocking {
        val dir=File("build/sync-fixtures").apply { mkdirs() }
        val db=File(dir,java.util.UUID.randomUUID().toString())
        val remote=Remote()
        val windows=File(examples, "windows-change.json").readBytes()
        val original=JSONObject(windows.decodeToString())
        remote.files[original.getString("deviceId")+"-"+digest(windows)+".json"]=windows
        val row=SyncJournal(db).use { j->
            val data=j.exchange(remote,emptyList())
            check(remote.files.size==1 && data.single().getJSONObject("payload").getLong("positionMs")==1200000L)
            data.single()
        }
        val next=PortableBackup.row("progress",row.getJSONObject("payload").put("positionMs",12000),row.getLong("updatedAt")+1,"local")
        remote.fail=true
        SyncJournal(db).use { j->
            check(runCatching { j.exchange(remote,listOf(next)) }.isFailure)
            check(j.pending==1)
        }
        remote.fail=false
        SyncJournal(db).use { j->
            j.exchange(remote,listOf(next))
            check(j.pending==0 && remote.files.size==2)
            File(dir,"android-change.json").writeBytes(remote.files.values.last())
            val other=File(dir,java.util.UUID.randomUUID().toString())
            SyncJournal(other).use { b->
                check(b.exchange(remote,emptyList()).single().getJSONObject("payload").getLong("positionMs")==12000L)
            }
            android.database.sqlite.SQLiteDatabase.deleteDatabase(other)
        }
        android.database.sqlite.SQLiteDatabase.deleteDatabase(db)
        Unit
    }
    @Test fun davProbe()=kotlinx.coroutines.runBlocking {
        val files=mutableMapOf<String,ByteArray>()
        var forbid=false
        val fake=okhttp3.OkHttpClient.Builder().addInterceptor { chain ->
            val req=chain.request()
            check(req.url.isHttps && req.header("Authorization")!=null)
            val path=req.url.encodedPath
            var body=byteArrayOf()
            val code=when(req.method){
                "MKCOL"->201
                "PROPFIND"->{
                    val items=files.keys.filter { it.startsWith(path) }.joinToString("") { "<response><href>$it</href></response>" }
                    body="""<multistatus xmlns="DAV:">$items</multistatus>""".encodeToByteArray()
                    207
                }
                "PUT"->{
                    val buffer=okio.Buffer()
                    req.body!!.writeTo(buffer)
                    check(req.header("If-None-Match")=="*")
                    files[path]=buffer.readByteArray()
                    201
                }
                "GET"->{body=files.getValue(path);200}
                "DELETE"->if(forbid)403 else {files.remove(path);204}
                else->error(req.method)
            }
            okhttp3.Response.Builder().request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(code).message("sample").body(body.toResponseBody()).build()
        }.build()
        val client=DavClient(JSONObject().put("url","https://example.org").put("folder","CatTV").put("user","test").put("password","example"),fake)
        client.probe()
        check(files.isEmpty())
        forbid=true
        check((runCatching { client.probe() }.exceptionOrNull() as? DavFailure)?.status==403)
    }
    @Test fun davNames(){
        val xml="""<D:multistatus xmlns:D="DAV:"><D:response><D:href>/CatTV/backups/v1/</D:href></D:response><D:response><D:href>/CatTV/backups/v1/sample</D:href></D:response></D:multistatus>"""
        check(DavClient.parseNames(xml)==setOf("sample"))
        check(runCatching { DavClient.parseNames("<html/>") }.isFailure)
        check(runCatching { DavClient.parseNames("<!DOCTYPE a>"+xml) }.isFailure)
        check(runCatching { DavClient(JSONObject().put("url","http://example.org").put("folder","CatTV").put("user","").put("password","")) }.isFailure)
    }
    @Test fun containers(){
        val dir=File("build/sync-fixtures").apply { mkdirs() }
        for(platform in listOf("android","windows","tv")){
            val p=JSONObject().put("url","https://example.org/vod.json").put("site","demo").put("vodId","123")
                .put("flag","A").put("index",9).put("reverse",false).put("episode","第10集")
                .put("positionMs",1200000).put("durationMs",2400000)
            val r=PortableBackup.row("progress",p,1700000000000,platform)
            val file=File(dir,"$platform.cattvbackup")
            val bytes=PortableBackup.write(listOf(r),platform,"test",platform)
            file.writeBytes(bytes)
            check(PortableBackup.read(file).single().getJSONObject("payload").getLong("positionMs")==1200000L)
            val bad=File(dir,"invalid.tmp")
            bad.writeBytes(bytes.copyOf(bytes.size/2))
            check(runCatching { PortableBackup.read(bad) }.isFailure)
            bad.writeBytes(PortableBackup.write(listOf(r,r),platform,"test",platform))
            check(runCatching { PortableBackup.read(bad) }.isFailure)
            bad.delete()
            val id=PortableBackup.id("progress",p)
            check(id!=PortableBackup.id("progress",p.put("index",10)))
            for(url in listOf("file:///x","https://a:b@host","https://host/test?token=x","https://host/api/key#secret"))
                check(runCatching { PortableBackup.id("progress",p.put("url",url)) }.isFailure)
        }
    }
}
