package com.rslab.bookhub.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue
import kotlin.random.Random
import java.time.ZoneId
import java.util.*


class WordRepository(
    private val context: Context,
    private val localAssetFileName: String = "words.json"
) {
    private val TAG = "WordRepository"

    // in-memory pools (category -> mutable queue consumed without repetition)
    private val pools: MutableMap<CategoryKey, MutableList<String>> = mutableMapOf()

    // full static lists loaded from JSON (category -> list)
    private var fullLists: Map<CategoryKey, List<String>> = mapOf()

    // load data (once) on demand
    private suspend fun ensureLoaded() {
        if (fullLists.isNotEmpty()) return
        withContext(Dispatchers.IO) {
            fullLists = LocalWordLoader.loadStructured(context, localAssetFileName)
            for ((k, v) in fullLists) {
                pools[k] = v.shuffled(Random(System.currentTimeMillis())).toMutableList()
                Log.d(TAG, "Initialized pool ${k.name} size=${pools[k]?.size ?: 0}")
            }
        }
    }

    private fun refillPool(cat: CategoryKey) {
        val full = fullLists[cat] ?: emptyList()
        pools[cat] = full.shuffled(Random(System.currentTimeMillis())).toMutableList()
    }

    /**
     * Pick and remove the next matching word from the pool that satisfies minLen..maxLen.
     * Returns uppercase word or null if none.
     */
    private fun pickFromPool(cat: CategoryKey, minLen: Int, maxLen: Int): String? {
        val pool = pools.getOrPut(cat) { fullLists[cat]?.shuffled()?.toMutableList() ?: mutableListOf() }
        val idx = pool.indexOfFirst { it.length in minLen..maxLen }
        if (idx >= 0) {
            return pool.removeAt(idx).uppercase(Locale.ROOT)
        }
        // try refill once
        refillPool(cat)
        val pool2 = pools[cat] ?: return null
        val idx2 = pool2.indexOfFirst { it.length in minLen..maxLen }
        if (idx2 >= 0) {
            return pool2.removeAt(idx2).uppercase(Locale.ROOT)
        }
        return null
    }

    /**
     * Fetch random word from the specified category that satisfies length constraints.
     * Tries fallback categories if requested category has no suitable word.
     */
    suspend fun fetchRandomWord(category: CategoryKey, minLen: Int = 4, maxLen: Int = 8): String = withContext(Dispatchers.IO) {
        ensureLoaded()
        // try requested category
        pickFromPool(category, minLen, maxLen)?.let { return@withContext it }

        // fallback to others
        val other = CategoryKey.values().filter { it != category }
        for (c in other) {
            pickFromPool(c, minLen, maxLen)?.let { return@withContext it }
        }

        // last resort: flatten and choose random
        val all = fullLists.values.flatten().filter { it.length in minLen..maxLen }
        if (all.isNotEmpty()) return@withContext all.random().uppercase(Locale.ROOT)

        throw IllegalStateException("No words available for category=${category.name} len=$minLen..$maxLen")
    }

    /**
     * Fetch a random word from any category (tries easy -> medium -> hard).
     */
    suspend fun fetchRandomWordAny(minLen: Int = 4, maxLen: Int = 8): String = withContext(Dispatchers.IO) {
        ensureLoaded()
        for (cat in CategoryKey.values()) {
            pickFromPool(cat, minLen, maxLen)?.let { return@withContext it }
        }
        val all = fullLists.values.flatten().filter { it.length in minLen..maxLen }
        if (all.isNotEmpty()) return@withContext all.random().uppercase(Locale.ROOT)
        throw IllegalStateException("No words available len=$minLen..$maxLen")
    }

    /**
     * Deterministic Daily Challenge word for the given category.
     * Does NOT consume the pool (so it doesn't affect "no repetition" behaviour).
     *
     * Uses a date string (yyyy-MM-dd) with category name hashed to pick index deterministically.
     * Works with older API levels (uses java.util.Calendar / SimpleDateFormat indirectly).
     */
    suspend fun dailyChallengeWord(category: CategoryKey, minLen: Int = 4, maxLen: Int = 12): String = withContext(Dispatchers.IO) {
        ensureLoaded()
        val list = fullLists[category] ?: emptyList()
        val filtered = list.filter { it.length in minLen..maxLen }
        if (filtered.isEmpty()) throw IllegalStateException("No words for daily challenge in ${category.name} for length $minLen..$maxLen")

        // compute date string yyyy-MM-dd in a backward-compatible way
        val todayString = try {
            val cal = Calendar.getInstance()
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            sdf.format(cal.time)
        } catch (e: Exception) {
            // fallback to epoch day
            (System.currentTimeMillis() / (24L * 60L * 60L * 1000L)).toString()
        }

        val seed = (todayString + category.name).hashCode()
        val idx = (seed.toLong().absoluteValue % filtered.size).toInt()
        return@withContext filtered[idx].uppercase(Locale.ROOT)
    }

    /**
     * Simple helper returns a deterministic Picsum image URL for UI backgrounds by level/seed.
     * This is only a string; the composable uses Coil/AsyncImage to load it.
     */
    fun picsumUrlForLevel(level: Int): String {
        return "https://picsum.photos/seed/level_$level/800/800"
    }
}
