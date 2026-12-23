package com.expentrak

import android.content.Context
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject

val categories = listOf("Food", "Travel", "Shopping", "Bills", "Health", "Other")
data class Expense(val time: Long, val paise: Long, val category: String, val note: String)

fun rupees(p: Long): String = java.text.NumberFormat
    .getCurrencyInstance(java.util.Locale("en", "IN")).format(p / 100.0)

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("expentrak", Context.MODE_PRIVATE)
    var items by mutableStateOf(load()); private set
    var budget by mutableStateOf(prefs.getLong("budget", 0L)); private set

    private fun load(): List<Expense> {
        val a = JSONArray(prefs.getString("items", "[]"))
        return List(a.length()) { i ->
            a.getJSONObject(i).run {
                Expense(getLong("t"), getLong("p"), getString("c"), getString("n"))
            }
        }
    }
    private fun save(list: List<Expense>) {
        items = list
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("t", it.time).put("p", it.paise).put("c", it.category).put("n", it.note)) }
        prefs.edit().putString("items", a.toString()).apply()
    }
    fun add(paise: Long, category: String, note: String) =
        save(listOf(Expense(System.currentTimeMillis(), paise, category, note.trim())) + items)
    fun delete(e: Expense) = save(items - e)
    fun updateBudget(p: Long) { budget = p; prefs.edit().putLong("budget", p).apply() }
}

/** Tiny on-device classifier: starter words plus what it learns from your saved notes. */
object SmartCategory {
    private val seeds = mapOf(
        "Food" to "food lunch dinner breakfast tea coffee swiggy zomato restaurant hotel snacks biryani grocery milk",
        "Travel" to "bus train auto cab uber ola rapido petrol diesel fuel metro flight ticket parking",
        "Shopping" to "amazon flipkart myntra clothes shirt shoes mall phone gift",
        "Bills" to "rent electricity water recharge wifi internet gas emi subscription netflix",
        "Health" to "medicine doctor hospital pharmacy clinic gym tablet dental"
    ).mapValues { it.value.split(" ").toSet() }

    private fun words(s: String) = s.lowercase().split(Regex("[^\\p{L}]+")).filter { it.length > 2 }

    fun guess(note: String, history: List<Expense>): String? {
        val learned = history.map { it.category to words(it.note).toSet() }
        val scores = categories.associateWith { c ->
            words(note).sumOf { w ->
                val seed = if (seeds[c]?.contains(w) == true) 2.0 else 0.0
                val mine = learned.count { it.first == c && w in it.second }
                val all = learned.count { w in it.second }
                (seed + 3.0 * mine) / (2.0 + 3.0 * all)
            }
        }
        return scores.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key
    }
}
