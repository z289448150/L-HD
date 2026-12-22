package com.github.avbox.osc.util

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object MediaRefKey {
    private const val alias = "CatTV.MediaRef.v1"
    private val file get() = AtomicFile(File(requireNotNull(AppContextHolder.context()).noBackupFilesDir,"mediaref.v1"))
    private fun key():SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return store.getKey(alias,null) as? SecretKey ?: KeyGenerator.getInstance("AES","AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }
    @Synchronized fun read():String = runCatching {
        val bytes=file.readFully()
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes,0,12))
            doFinal(bytes,12,bytes.size-12).decodeToString()
        }
    }.getOrDefault("")
    @Synchronized fun save(value:String) {
        if(value.isEmpty()){ file.delete(); return }
        require(value.matches(Regex("mref_[A-Za-z0-9_-]{16,256}")))
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        require(cipher.iv.size==12)
        val bytes=cipher.iv+cipher.doFinal(value.encodeToByteArray())
        val dest=file
        val out=dest.startWrite()
        try { out.write(bytes);dest.finishWrite(out) }
        catch(e:Exception){dest.failWrite(out);throw e}
    }
}
