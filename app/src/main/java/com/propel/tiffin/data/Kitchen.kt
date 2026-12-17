package com.propel.tiffin.data

data class Kitchen(
    val id: Int,
    val name: String,
    val cuisine: String,
    val price: Int,
    val isVeg: Boolean,
    val rating: Double,
    val description: String,
    val imageName: String,
    val weeklyMenu: List<MenuItem>
)

data class MenuItem(
    val day: String,
    val lunch: String,
    val dinner: String
)
