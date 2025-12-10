package com.rslab.bookhub.data

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

enum class CategoryKey { EASY, MEDIUM, HARD }

object LocalWordLoader {
    private const val TAG = "LocalWordLoader"

    // cached structured words
    private var cachedStructured: Map<CategoryKey, List<String>>? = null

    /**
     * Load structured JSON from assets/words.json and return Map<EASY,MEDIUM,HARD>.
     * Accepts either:
     *  - An object: { "easy": [...], "medium": [...], "hard": [...] }
     *  - A flat array: [ "apple", "baker", ... ]  -> automatically bucketed by length
     */
    fun loadStructured(context: Context, assetFileName: String = "words.json"): Map<CategoryKey, List<String>> {
        cachedStructured?.let { return it }

        return try {
            context.assets.open(assetFileName).use { inputStream ->
                BufferedReader(InputStreamReader(inputStream)).use { reader ->
                    val text = reader.readText().trim()
                    // try JSONObject first
                    val resultMap: MutableMap<CategoryKey, List<String>> = mutableMapOf(
                        CategoryKey.EASY to emptyList(),
                        CategoryKey.MEDIUM to emptyList(),
                        CategoryKey.HARD to emptyList()
                    )

                    when {
                        text.startsWith("{") -> {
                            val root = JSONObject(text)
                            for (key in CategoryKey.values()) {
                                val arrName = key.name.lowercase()
                                val list = mutableListOf<String>()
                                if (root.has(arrName)) {
                                    val jsonArr = root.optJSONArray(arrName)
                                    if (jsonArr != null) {
                                        for (i in 0 until jsonArr.length()) {
                                            val raw = jsonArr.optString(i)?.trim() ?: continue
                                            if (raw.isNotBlank()) {
                                                val cleaned = raw.lowercase()
                                                if (cleaned.all { ch -> ch.isLetter() }) list.add(cleaned)
                                            }
                                        }
                                    }
                                }
                                resultMap[key] = list
                                Log.d(TAG, "Loaded ${list.size} words for $arrName (object)")
                            }
                        }

                        text.startsWith("[") -> {
                            val arr = JSONArray(text)
                            val easy = mutableListOf<String>()
                            val medium = mutableListOf<String>()
                            val hard = mutableListOf<String>()
                            for (i in 0 until arr.length()) {
                                val raw = arr.optString(i)?.trim() ?: continue
                                if (raw.isBlank()) continue
                                val cleaned = raw.lowercase()
                                if (!cleaned.all { ch -> ch.isLetter() }) continue
                                when (cleaned.length) {
                                    in 0..3 -> { /* ignore too-short */ }
                                    4, 5 -> easy.add(cleaned)
                                    6, 7 -> medium.add(cleaned)
                                    else -> hard.add(cleaned)
                                }
                            }
                            resultMap[CategoryKey.EASY] = easy
                            resultMap[CategoryKey.MEDIUM] = medium
                            resultMap[CategoryKey.HARD] = hard
                            Log.d(TAG, "Loaded from flat array: easy=${easy.size}, medium=${medium.size}, hard=${hard.size}")
                        }

                        else -> {
                            Log.w(TAG, "Unknown JSON root, returning empty lists")
                        }
                    }

                    val final: Map<CategoryKey, List<String>> = resultMap.toMap()
                    cachedStructured = final
                    final
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to load local words: ${t.message}", t)
            val empty: Map<CategoryKey, List<String>> = mapOf(
                CategoryKey.EASY to emptyList(),
                CategoryKey.MEDIUM to emptyList(),
                CategoryKey.HARD to emptyList()
            )
            cachedStructured = empty
            empty
        }
    }

    fun loadAll(context: Context, assetFileName: String = "words.json"): List<String> {
        val structured = loadStructured(context, assetFileName)
        return structured.values.flatten()
    }
}
