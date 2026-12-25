package com.epicstudios.epicclient

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Small blocking web helpers. Call them from Dispatchers.IO. */
internal object EpicNet {
    fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("User-Agent", "EpicClient-Android")
    }

    fun text(url: String): String = bytes(url).decodeToString()
    fun json(url: String): JSONObject = JSONObject(text(url))
    fun array(url: String): JSONArray = JSONArray(text(url))
    /** Sends json and reads the json answer. */
    fun post(url: String, body: JSONObject): JSONObject {
        val connection = open(url)
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            if (connection.responseCode !in 200..299) throw IOException("$url answered ${connection.responseCode}")
            return JSONObject(connection.inputStream.use { it.readBytes().decodeToString() })
        } finally {
            connection.disconnect()
        }
    }

    fun bytes(url: String): ByteArray = EpicDownload.bytes(url)

    /** Downloads into [target] only when everything arrived and the checksum is right. */
    fun file(url: String, target: File, algorithm: String? = null, hash: String? = null, progress: (Long, Long) -> Unit = { _, _ -> }) {
        var told = 0L
        val some = EpicDownload.Progress { done, total ->
            val now = System.nanoTime() / 100_000_000
            if (now != told) { // ten times a second is plenty for a progress bar
                told = now
                progress(done, total)
            }
        }
        if (algorithm == null || hash == null) return EpicDownload.file(url, target, some)
        val fresh = File(target.path + ".new") // checked before it takes the place of the old file
        try {
            EpicDownload.file(url, fresh, some)
            val digest = MessageDigest.getInstance(algorithm)
            fresh.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            if (!digest.digest().joinToString("") { "%02x".format(it) }.equals(hash, true)) {
                throw IOException("${target.name} arrived damaged, please try again")
            }
            if (!fresh.renameTo(target)) throw IOException("Could not save ${target.name}")
        } finally {
            fresh.delete()
        }
    }

    /** For pictures: one missing picture isn't worth waiting for. */
    fun picture(url: String, target: File) = EpicDownload.file(url, target, null, 1)
}

internal fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }
internal fun JSONArray.strings(): List<String> = List(length()) { getString(it) }
