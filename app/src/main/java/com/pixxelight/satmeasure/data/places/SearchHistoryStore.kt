package com.pixxelight.satmeasure.data.places

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.searchHistoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "search_history"
)

data class SearchHistoryItem(
    val name: String,
    val secondaryText: String,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long
)

class SearchHistoryStore(private val context: Context) {

    companion object {
        private val KEY_HISTORY_JSON = stringPreferencesKey("history_items_json")
        private const val MAX_HISTORY_ITEMS = 50
    }

    val historyFlow: Flow<List<SearchHistoryItem>> = context.searchHistoryDataStore.data.map { prefs ->
        decodeItems(prefs[KEY_HISTORY_JSON])
    }

    suspend fun addEntry(
        name: String,
        secondaryText: String,
        latitude: Double,
        longitude: Double
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return

        context.searchHistoryDataStore.edit { prefs ->
            val current = decodeItems(prefs[KEY_HISTORY_JSON]).toMutableList()
            current.removeAll { it.name.equals(cleanName, ignoreCase = true) }
            current.add(
                0,
                SearchHistoryItem(
                    name = cleanName,
                    secondaryText = secondaryText.trim(),
                    latitude = latitude,
                    longitude = longitude,
                    timestamp = System.currentTimeMillis()
                )
            )
            val trimmed = current.take(MAX_HISTORY_ITEMS)
            prefs[KEY_HISTORY_JSON] = encodeItems(trimmed)
        }
    }

    suspend fun removeEntry(item: SearchHistoryItem) {
        context.searchHistoryDataStore.edit { prefs ->
            val current = decodeItems(prefs[KEY_HISTORY_JSON]).toMutableList()
            current.removeAll {
                it.name == item.name && it.timestamp == item.timestamp
            }
            prefs[KEY_HISTORY_JSON] = encodeItems(current)
        }
    }

    suspend fun clearAll() {
        context.searchHistoryDataStore.edit { prefs ->
            prefs.remove(KEY_HISTORY_JSON)
        }
    }

    private fun encodeItems(items: List<SearchHistoryItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("name", item.name)
                    put("secondary", item.secondaryText)
                    put("lat", item.latitude)
                    put("lng", item.longitude)
                    put("ts", item.timestamp)
                }
            )
        }
        return array.toString()
    }

    private fun decodeItems(raw: String?): List<SearchHistoryItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "")
                    if (name.isBlank()) continue
                    add(
                        SearchHistoryItem(
                            name = name,
                            secondaryText = obj.optString("secondary", ""),
                            latitude = obj.optDouble("lat", 0.0),
                            longitude = obj.optDouble("lng", 0.0),
                            timestamp = obj.optLong("ts", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
