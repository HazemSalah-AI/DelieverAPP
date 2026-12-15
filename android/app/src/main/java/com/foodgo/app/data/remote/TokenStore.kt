package com.foodgo.app.data.remote

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton class TokenStore @Inject constructor(@ApplicationContext context:Context) {
    private val prefs=context.getSharedPreferences("foodgo_session",Context.MODE_PRIVATE)
    var token:String?
        get() {
            return try {
                val iv=prefs.getString("token_iv",null)?:return null
                val encrypted=prefs.getString("token_ciphertext",null)?:return null
                val cipher=Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)))
                String(cipher.doFinal(Base64.decode(encrypted,Base64.NO_WRAP)),Charsets.UTF_8)
            }catch(_:Exception){prefs.edit().remove("token_iv").remove("token_ciphertext").apply();null}
        }
        set(value){
            if(value==null){prefs.edit().remove("token_iv").remove("token_ciphertext").apply()}
            else{
                val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key())
                val iv=Base64.encodeToString(cipher.iv,Base64.NO_WRAP)
                val encrypted=Base64.encodeToString(cipher.doFinal(value.toByteArray(Charsets.UTF_8)),Base64.NO_WRAP)
                prefs.edit().putString("token_iv",iv).putString("token_ciphertext",encrypted).apply()
            }
        }
    var role:String? get()=prefs.getString("role",null);set(value){prefs.edit().putString("role",value).apply()}
    fun clear(){prefs.edit().clear().apply()}
    private fun key():SecretKey{
        val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (store.getKey("foodgo_access_token",null) as? SecretKey)?.let{return it}
        val generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder("foodgo_access_token",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }
}
