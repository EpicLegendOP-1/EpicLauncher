package com.epicstudios.epicclient

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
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

    private fun <T> read(url: String, block: (HttpURLConnection, InputStream) -> T): T {
        val connection = open(url)
        try {
            if (connection.responseCode !in 200..299) throw IOException("$url answered ${connection.responseCode}")
            return connection.inputStream.use { block(connection, it) }
        } finally {
            connection.disconnect()
        }
    }

    fun text(url: String): String = read(url) { _, input -> input.readBytes().decodeToString() }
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

    fun bytes(url: String): ByteArray = read(url) { _, input -> input.readBytes() }

    /** Downloads into [target] only when everything arrived and the checksum is right. */
    fun file(url: String, target: File, algorithm: String? = null, hash: String? = null, progress: (Long, Long) -> Unit = { _, _ -> }) {
        target.parentFile?.mkdirs()
        val part = File(target.path + ".part")
        try {
            val digest = if (algorithm != null && hash != null) MessageDigest.getInstance(algorithm) else null
            read(url) { connection, input ->
                val total = connection.contentLengthLong
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    var told = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        digest?.update(buffer, 0, count)
                        done += count
                        val now = System.nanoTime() / 100_000_000
                        if (now != told) { // ten times a second is plenty for a progress bar
                            told = now
                            progress(done, total)
                        }
                    }
                }
            }
            if (digest != null && !digest.digest().joinToString("") { "%02x".format(it) }.equals(hash, true)) {
                throw IOException("${target.name} arrived damaged, please try again")
            }
            if (!part.renameTo(target)) throw IOException("Could not save ${target.name}")
        } finally {
            part.delete()
        }
    }
}

internal fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }
internal fun JSONArray.strings(): List<String> = List(length()) { getString(it) }
