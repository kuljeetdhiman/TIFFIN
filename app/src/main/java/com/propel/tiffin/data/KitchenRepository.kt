package com.propel.tiffin.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

class KitchenRepository(private val context: Context) {
    suspend fun getKitchens(): Result<List<Kitchen>> = withContext(Dispatchers.IO) {
        runCatching {
            val json = context.assets.open("kitchens.json").bufferedReader().use { it.readText() }
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    val menuJson = item.getJSONArray("weeklyMenu")
                    val menu = buildList {
                        for (j in 0 until menuJson.length()) {
                            val entry = menuJson.getJSONObject(j)
                            add(MenuItem(
                                day = entry.getString("day"),
                                lunch = entry.getString("lunch"),
                                dinner = entry.getString("dinner")
                            ))
                        }
                    }
                    add(Kitchen(
                        id = item.getInt("id"),
                        name = item.getString("name"),
                        cuisine = item.getString("cuisine"),
                        price = item.getInt("price"),
                        isVeg = item.getBoolean("isVeg"),
                        rating = item.getDouble("rating"),
                        description = item.getString("description"),
                        imageName = item.optString("imageName", "kitchen_everyday"),
                        weeklyMenu = menu
                    ))
                }
            }
        }
    }
}
