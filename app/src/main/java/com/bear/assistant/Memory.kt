package com.bear.assistant

import android.content.Context
import org.json.JSONArray

object Memory {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("bear", Context.MODE_PRIVATE)

    private fun read(ctx: Context): JSONArray {
        val s = prefs(ctx).getString("memory", "[]") ?: "[]"
        return try { JSONArray(s) } catch (e: Exception) { JSONArray() }
    }

    fun load(ctx: Context): List<String> {
        val arr = read(ctx)
        val res = ArrayList<String>()
        for (i in 0 until arr.length()) res.add(arr.getString(i))
        return res
    }

    private fun save(ctx: Context, list: List<String>) {
        val arr = JSONArray()
        for (s in list) arr.put(s)
        prefs(ctx).edit().putString("memory", arr.toString()).apply()
    }

    fun add(ctx: Context, fact: String) {
        val f = fact.trim().take(200)
        if (f.isEmpty()) return
        val list = load(ctx).toMutableList()
        if (list.contains(f)) return
        list.add(f)
        while (list.size > 100) list.removeAt(0)
        save(ctx, list)
    }

    fun remove(ctx: Context, index: Int) {
        val list = load(ctx).toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            save(ctx, list)
        }
    }

    fun clear(ctx: Context) {
        prefs(ctx).edit().remove("memory").apply()
    }
}
