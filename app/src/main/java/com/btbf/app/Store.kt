package com.btbf.app

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class Favorite(val url: String, val title: String)

/** Alles, was die App dauerhaft speichert. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("browser", Context.MODE_PRIVATE)

    var blockPopups: Boolean
        get() = prefs.getBoolean("block_popups", true)
        set(v) = prefs.edit { putBoolean("block_popups", v) }

    var blockAds: Boolean
        get() = prefs.getBoolean("block_ads", true)
        set(v) = prefs.edit { putBoolean("block_ads", v) }

    /** 0 = langsam, 1 = normal, 2 = schnell */
    var cursorSpeed: Int
        get() = prefs.getInt("cursor_speed", 1)
        set(v) = prefs.edit { putInt("cursor_speed", v) }

    var zoom: Int
        get() = prefs.getInt("zoom", 100)
        set(v) = prefs.edit { putInt("zoom", v) }

    var startPage: String?
        get() = prefs.getString("start_page", null)
        set(v) = prefs.edit { putString("start_page", v) }

    val favorites: List<Favorite>
        get() = try {
            val array = JSONArray(prefs.getString("favorites", "[]"))
            List(array.length()) { i -> array.getJSONObject(i).let { Favorite(it.getString("url"), it.getString("title")) } }
        } catch (_: JSONException) {
            emptyList()
        }

    fun isFavorite(url: String) = favorites.any { it.url == url }

    fun addFavorite(favorite: Favorite) = save(favorites.filter { it.url != favorite.url } + favorite)

    fun removeFavorite(url: String) = save(favorites.filter { it.url != url })

    private fun save(list: List<Favorite>) = prefs.edit {
        putString("favorites", JSONArray(list.map { JSONObject().put("url", it.url).put("title", it.title) }).toString())
    }
}

object Zoom {
    val levels = listOf(50, 67, 75, 90, 100, 110, 125, 150, 175, 200)
    fun larger(current: Int) = levels.firstOrNull { it > current } ?: levels.last()
    fun smaller(current: Int) = levels.lastOrNull { it < current } ?: levels.first()
}
