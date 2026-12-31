package iq.qawanin.app.assistant

import android.annotation.SuppressLint
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * تخزين مفتاح API الذي يدخله العميل بنفسه، مشفراً بـ AES-GCM ومفتاح التشفير داخل Android Keystore
 * (لا يغادر الجهاز). النص المشفر + IV فقط يُحفظان في SharedPreferences.
 */
class ApiKeyStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun hasKey(): Boolean = prefs.contains(KEY_CIPHER) && prefs.contains(KEY_IV)

    /** يرجع false عند فشل التشفير/الحفظ بدل إسقاط التطبيق. */
    // The caller runs this on Dispatchers.IO and needs the actual disk-write result.
    @SuppressLint("ApplySharedPref", "UseKtx")
    fun save(apiKey: String): Boolean {
        val trimmed = apiKey.trim()
        if (trimmed.isBlank()) {
            clear()
            return true
        }
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
            prefs
                .edit()
                .putString(KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .putString(KEY_CIPHER, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .commit()
        } catch (e: Exception) {
            false
        }
    }

    fun load(): String? {
        val ivB64 = prefs.getString(KEY_IV, null) ?: return null
        val cipherB64 = prefs.getString(KEY_CIPHER, null) ?: return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                secretKey(),
                GCMParameterSpec(128, Base64.decode(ivB64, Base64.NO_WRAP)),
            )
            String(cipher.doFinal(Base64.decode(cipherB64, Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (e: Exception) {
            // تشفير تالف/مفتاح Keystore مُبطل: صفّر الحالة حتى لا يظهر «يوجد مفتاح» كذباً
            clear()
            null
        }
    }

    fun clear() {
        prefs.edit { remove(KEY_IV).remove(KEY_CIPHER) }
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let {
            return it.secretKey
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                    ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFS = "assistant_secure"
        const val KEY_IV = "api_key_iv"
        const val KEY_CIPHER = "api_key_cipher"
        const val ALIAS = "qawanin_api_key_aes"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
