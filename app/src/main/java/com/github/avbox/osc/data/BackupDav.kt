package com.github.avbox.osc.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Xml
import com.github.avbox.osc.util.AppContextHolder
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.IOException
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec

internal object BackupDav {
    private const val alias="CatTV.BackupDav.v1"
    private val config get()=AtomicFile(File(requireNotNull(AppContextHolder.context()).noBackupFilesDir,"dav-v1"))
    private val mutex=Mutex()
    private fun key():SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return store.getKey(alias,null) as? SecretKey ?: KeyGenerator.getInstance("AES","AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }
    private fun load():JSONObject {
        val b=config.readFully()
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,b,0,12))
        return JSONObject(cipher.doFinal(b,12,b.size-12).decodeToString())
    }
    suspend fun connected()=withContext(Dispatchers.IO){mutex.withLock { config.baseFile.exists() }}
    suspend fun disconnect()=withContext(Dispatchers.IO){mutex.withLock { config.delete();check(!config.baseFile.exists()) }}
    suspend fun connect(url:String,folder:String,user:String,password:String)=withContext(Dispatchers.IO){
        mutex.withLock {
            val data=JSONObject().put("url",url.trim()).put("folder",folder.trim('/')).put("user",user).put("password",password)
            DavClient(data).probe()
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE,key())
            require(cipher.iv.size==12)
            val encrypted=cipher.iv+cipher.doFinal(data.toString().encodeToByteArray())
            val target=config
            val stream=target.startWrite()
            try {stream.write(encrypted);target.finishWrite(stream)}
            catch(e:Throwable){target.failWrite(stream);throw e}
            check(target.readFully().contentEquals(encrypted))
        }
    }
    suspend fun <T> run(block:suspend DavClient.()->T):T=withContext(Dispatchers.IO){
        mutex.withLock { DavClient(load()).block() }
    }
}

internal class DavClient(data:JSONObject,private val http:OkHttpClient=client):ChangeFiles {
    companion object {
        private val client by lazy { OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .callTimeout(35,TimeUnit.SECONDS).retryOnConnectionFailure(false).build() }
        const val DIR="backups/v1/"
        val filename=Regex("[0-9a-f]{32}[.]lhdbackup")
        fun parseNames(xml:String):Set<String>{
            require("<!" !in xml && '\u0000' !in xml)
            val parser=Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES,true)
            parser.setInput(xml.reader())
            val result=mutableSetOf<String>()
            var root=false
            while(parser.next()!=XmlPullParser.END_DOCUMENT){
                if(parser.eventType!=XmlPullParser.START_TAG)continue
                if(parser.depth==1){require(parser.namespace=="DAV:" && parser.name=="multistatus");root=true}
                if(parser.namespace=="DAV:" && parser.name=="href"){
                    val name=parser.nextText().substringAfterLast('/')
                    if(name.isNotEmpty())result+=name
                }
            }
            require(root)
            return result
        }
    }
    private val root=data.getString("url").toHttpUrl().also {
        require(it.isHttps && it.username.isEmpty() && it.password.isEmpty() && it.query==null && it.fragment==null)
    }.toString().trimEnd('/')+"/"
    private val folder=data.getString("folder").also { require(it.matches(Regex("[A-Za-z0-9_-]{1,64}(/[A-Za-z0-9_-]{1,64}){0,5}"))) }
    private val auth=Credentials.basic(data.getString("user"),data.getString("password"),Charsets.UTF_8)
    private val base=root+folder+"/"
    private suspend fun request(method:String,path:String,ok:Set<Int>,bytes:ByteArray?=null,limit:Int=16*1024*1024,origin:String=base):ByteArray {
        require(path.matches(Regex("[A-Za-z0-9_./-]+")) && ".." !in path && !path.startsWith('/'))
        val request=Request.Builder().url(origin+path).header("Authorization",auth).header("Cache-Control","no-cache")
            .apply {
                if(method=="PUT")header("If-None-Match","*")
                if(method=="PROPFIND")header("Depth","1")
            }.method(method,bytes?.toRequestBody()).build()
        repeat(3){i->
            currentCoroutineContext().ensureActive()
            try {
                return http.newCall(request).execute().use {
                    if(it.code !in ok) {
                        if(it.code in 500..599 || it.code==429)throw IOException()
                        throw DavFailure(it.code)
                    }
                    val src=it.body.source()
                    require(!src.request(limit+1L))
                    src.readByteArray()
                }
            }catch(e:IOException){if(i==2)throw e;delay(750L shl i)}
        }
        error("DAV")
    }
    suspend fun list(dir:String=DIR)=parseNames(request("PROPFIND",dir,setOf(207),limit=4*1024*1024).decodeToString())
    suspend fun get(path:String,limit:Int=16*1024*1024)=request("GET",path,setOf(200),limit=limit)
    suspend fun put(path:String,bytes:ByteArray){
        request("PUT",path,setOf(200,201,204,412),bytes)
        check(get(path,bytes.size).contentEquals(bytes))
    }
    suspend fun delete(name:String){
        require(filename.matches(name))
        request("DELETE",DIR+name,setOf(200,204,404))
        check(name !in list())
    }
    private val changeDir="sync/v1/changes/"
    override suspend fun changes()=list(changeDir)
    override suspend fun readChange(name:String)=get(changeDir+name,65536)
    override suspend fun writeChange(name:String,body:ByteArray)=put(changeDir+name,body)
    override suspend fun retire(name:String){request("DELETE",changeDir+name,setOf(200,204,404))}
    private val namespace=digest((base+"\u0000"+data.getString("user")).encodeToByteArray())
    fun journal()=SyncJournal(File(requireNotNull(AppContextHolder.context()).noBackupFilesDir,namespace+".sqlite"))
    suspend fun probe(){
        var prefix=""
        for(part in folder.split('/')){
            prefix+=part+"/"
            request("MKCOL",prefix,setOf(201,405),origin=root)
        }
        val dir="sync/v1/changes/"
        for(p in listOf("sync/","sync/v1/",dir,"backups/",DIR))request("MKCOL",p,setOf(201,405))
        val name="probe-"+UUID.randomUUID()
        try {
            put(dir+name,name.encodeToByteArray())
            check(name in list(dir))
        }finally{withContext(NonCancellable){request("DELETE",dir+name,setOf(200,204,404))}}
        check(name !in list(dir))
        list()
    }
}
internal class DavFailure(val status:Int):Exception()
