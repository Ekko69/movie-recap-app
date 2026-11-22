package com.threepointogames.movierecap.data

import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream

/**
 * Tiny shared HTTP helper. java.net.URL.readText() has no timeouts at all, so on a stalled
 * mobile link a request could hang until the OS killed the socket (minutes). Every request
 * here has bounded connect/read timeouts and asks for gzip, which shrinks JSON several-fold.
 */
object Http {
    const val CONNECT_TIMEOUT_MS = 10_000
    const val READ_TIMEOUT_MS = 20_000

    /** GETs [url] and returns the body as UTF-8. Throws [IOException] on network errors and non-2xx. */
    @Throws(IOException::class)
    fun getString(url: String): String {
        val conn = open(url)
        try {
            conn.requestMethod = "GET"
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code for $url")
            return readBody(conn)
        } finally {
            conn.disconnect()
        }
    }

    /** POSTs [jsonBody] to [url]; returns true on 2xx. Throws [IOException] on network errors. */
    @Throws(IOException::class)
    fun postJson(url: String, jsonBody: String): Boolean {
        val conn = open(url)
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            val bytes = jsonBody.toByteArray(StandardCharsets.UTF_8)
            conn.setFixedLengthStreamingMode(bytes.size)
            conn.outputStream.use { it.write(bytes) }
            return conn.responseCode in 200..299
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            // Setting this explicitly turns off HttpURLConnection's transparent gzip, so the
            // body is decompressed in readBody() instead.
            setRequestProperty("Accept-Encoding", "gzip")
        }

    private fun readBody(conn: HttpURLConnection): String {
        val raw: InputStream = conn.inputStream
        val stream = if ("gzip".equals(conn.contentEncoding, ignoreCase = true)) GZIPInputStream(raw) else raw
        return stream.use { it.readBytes().toString(StandardCharsets.UTF_8) }
    }
}
