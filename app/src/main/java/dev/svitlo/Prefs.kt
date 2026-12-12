package dev.svitlo

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private const val FILE = "svitlo"

    const val POWER_QUEUE = "power_queue"
    const val POWER_ADDRESS = "power_address"
    const val POWER_CITY = "power_city"
    const val POWER_STREET = "power_street"
    const val POWER_HOUSE = "power_house"
    const val LANG = "app_lang"

    fun sp(context: Context): SharedPreferences =
        (context.applicationContext ?: context).getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun queue(context: Context): String = sp(context).getString(POWER_QUEUE, "").orEmpty()

    fun address(context: Context): String = sp(context).getString(POWER_ADDRESS, "").orEmpty()
}
