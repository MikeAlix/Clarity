package com.claritymind.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * Tiny local store. Answers are a few hundred small records at most, so a JSON file in the app's
 * private storage is enough and keeps the app free of database dependencies.
 */
class AnswerStore private constructor(context: Context) {
    private val file = File(context.filesDir, "answers.json")
    private val lock = Any()
    private var cache: List<Answer> = load()

    fun all(): List<Answer> = synchronized(lock) { cache }

    fun add(answer: Answer): List<Answer> = synchronized(lock) {
        cache = (cache + answer).sortedByDescending { it.timestamp }
        persist()
        cache
    }

    fun delete(id: String): Boolean = synchronized(lock) {
        val next = cache.filterNot { it.id == id }
        if (next.size == cache.size) {
            false
        } else {
            cache = next
            persist()
            true
        }
    }

    fun clear() {
        synchronized(lock) {
            cache = emptyList()
            persist()
        }
    }

    /** Replaces the whole history, used by backup restore. Returns false if the file was not written. */
    fun replaceAll(answers: List<Answer>): Boolean = synchronized(lock) {
        val next = answers.sortedByDescending { it.timestamp }
        if (!persist(next)) return@synchronized false
        cache = next
        true
    }

    private fun load(): List<Answer> {
        if (!file.exists()) return emptyList()
        return try {
            val array = JSONArray(file.readText())
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val timestamp = item.optLong("timestamp", -1L)
                    val id = item.optString("id", "")
                    if (timestamp <= 0L || id.isEmpty()) continue
                    add(Answer(id = id, timestamp = timestamp, sober = item.optBoolean("sober", true)))
                }
            }.sortedByDescending { it.timestamp }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persist(target: List<Answer> = cache): Boolean {
        val array = JSONArray()
        target.forEach { answer ->
            array.put(
                JSONObject()
                    .put("id", answer.id)
                    .put("timestamp", answer.timestamp)
                    .put("sober", answer.sober),
            )
        }
        return try {
            val temp = File(file.parentFile, "answers.json.tmp")
            temp.writeText(array.toString())
            if (!temp.renameTo(file)) {
                file.writeText(array.toString())
                temp.delete()
            }
            true
        } catch (_: IOException) {
            // Keep the in-memory list; the next successful write will persist it.
            false
        }
    }

    companion object {
        @Volatile
        private var instance: AnswerStore? = null

        fun get(context: Context): AnswerStore =
            instance ?: synchronized(this) {
                instance ?: AnswerStore(context.applicationContext).also { instance = it }
            }
    }
}
