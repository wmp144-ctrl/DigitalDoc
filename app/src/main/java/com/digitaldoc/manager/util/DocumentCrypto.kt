package com.digitaldoc.manager.util

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object DocumentCrypto {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "digital_docs_file_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        val existing = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    fun encrypt(source: File, destination: File) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        FileOutputStream(destination).use { output ->
            output.write(cipher.iv)
            CipherOutputStream(output, cipher).use { stream ->
                source.inputStream().use { input -> input.copyTo(stream, 64 * 1024) }
            }
        }
    }

    fun decrypt(source: File, destination: File) {
        FileInputStream(source).use { input ->
            val iv = ByteArray(IV_BYTES)
            readFully(input, iv)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            CipherInputStream(input, cipher).use { stream ->
                FileOutputStream(destination).use { output ->
                    stream.copyTo(output, 64 * 1024)
                }
            }
        }
    }

    fun encryptInPlace(file: File) {
        val temp = File(file.parentFile, "${file.name}.enc")
        temp.delete()
        try {
            encrypt(file, temp)
            replace(file, temp)
        } catch (error: Exception) {
            temp.delete()
            throw error
        }
    }

    fun decryptInPlace(file: File) {
        val temp = File(file.parentFile, "${file.name}.dec")
        temp.delete()
        try {
            decrypt(file, temp)
            replace(file, temp)
        } catch (error: Exception) {
            temp.delete()
            throw error
        }
    }

    private fun replace(target: File, replacement: File) {
        if (!target.delete()) throw IOException("cannot remove original file")
        if (!replacement.renameTo(target)) {
            replacement.inputStream().use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output, 64 * 1024) }
            }
            replacement.delete()
        }
    }

    private fun readFully(input: InputStream, buffer: ByteArray) {
        var offset = 0
        while (offset < buffer.size) {
            val read = input.read(buffer, offset, buffer.size - offset)
            if (read < 0) throw IOException("truncated encrypted file")
            offset += read
        }
    }
}
