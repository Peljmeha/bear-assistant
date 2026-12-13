package com.bear.assistant

import android.content.Context
import org.json.JSONArray

object Feed {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("bear", Context.MODE_PRIVATE)

    private fun read(ctx: Context): JSONArray {
        val s = prefs(ctx).getString("feed", "[]") ?: "[]"
        return try { JSONArray(s) } catch (e: Exception) { JSONArray() }
    }

    fun add(ctx: Context, line: String) {
        val old = read(ctx)
        val out = JSONArray()
        out.put(line.take(300))
        var i = 0
        while (i < old.length() && i < 49) {
            out.put(old.getString(i))
            i++
        }
        prefs(ctx).edit().putString("feed", out.toString()).apply()
    }

    fun load(ctx: Context): List<String> {
        val arr = read(ctx)
        val res = ArrayList<String>()
        for (i in 0 until arr.length()) res.add(arr.getString(i))
        return res
    }

    fun clear(ctx: Context) {
        prefs(ctx).edit().remove("feed").apply()
    }
}
