package com.threepointogames.movierecap.data

import com.threepointogames.movierecap.model.Movie
import com.threepointogames.movierecap.model.MovieResponse
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * On-disk copy of the last successful movies.json, so Home can render the catalogue
 * instantly (and offline) while a fresh copy downloads. Stores the raw JSON exactly as the
 * server sent it, so the parsing path for cached and fresh data is the same.
 */
class MovieListCache(private val file: File) {

    /** The cached JSON, or null if there is none or it can't be read. */
    fun read(): String? = try {
        if (file.isFile) file.readText(Charsets.UTF_8).takeIf { it.isNotBlank() } else null
    } catch (e: IOException) {
        null
    }

    /**
     * Writes [json] atomically (temp file + rename) so a crash or a full disk mid-write
     * never leaves a truncated cache that would fail to parse on the next launch.
     */
    fun write(json: String): Boolean = try {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file) || run { tmp.delete(); false }
        } else {
            true
        }
    } catch (e: IOException) {
        false
    }

    companion object {
        const val FILE_NAME = "movies_cache.json"

        private val json = Json { ignoreUnknownKeys = true }

        /**
         * Parses the Firebase movies.json. The node is either `{"movies": {id: movie}}` or a
         * bare `{id: movie}` map; Firebase returns the literal `null` for an empty node.
         * Throws on anything else, so a broken payload is never written to the cache.
         */
        fun parse(body: String): List<Movie> {
            val trimmed = body.trim()
            if (trimmed == "null") return emptyList()
            return try {
                json.decodeFromString(MovieResponse.serializer(), trimmed).movies.values.toList()
            } catch (e: Exception) {
                json.decodeFromString<Map<String, Movie>>(trimmed).values.toList()
            }
        }
    }
}

/**
 * Keeps the catalogue order stable across refreshes within one process. The list is
 * shuffled once (first load); later loads keep every movie that is still present at its
 * position (with its updated data), drop removed ones, and append new ones (shuffled among
 * themselves) at the end — so a background refresh never makes visible rows jump.
 */
object StableOrder {
    fun merge(
        current: List<Movie>,
        fresh: List<Movie>,
        shuffle: (List<Movie>) -> List<Movie> = { it.shuffled() }
    ): List<Movie> {
        if (current.isEmpty()) return shuffle(fresh)
        val freshById = LinkedHashMap<String, Movie>()
        fresh.forEach { freshById[it.id] = it }
        val kept = current.mapNotNull { freshById.remove(it.id) }
        return kept + shuffle(freshById.values.toList())
    }
}
