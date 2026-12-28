package com.bear.assistant

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

object Reminders {
    class Item(val id: Long, val text: String, val time: Long, val done: Boolean)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("bear", Context.MODE_PRIVATE)

    fun load(ctx: Context): List<Item> {
        val res = ArrayList<Item>()
        try {
            val arr = JSONArray(prefs(ctx).getString("reminders", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                res.add(
                    Item(o.getLong("id"), o.getString("text"), o.getLong("time"), o.optBoolean("done", false))
                )
            }
        } catch (e: Exception) {
        }
        return res.sortedBy { it.time }
    }

    private fun save(ctx: Context, list: List<Item>) {
        val arr = JSONArray()
        for (r in list) {
            arr.put(
                JSONObject().put("id", r.id).put("text", r.text).put("time", r.time).put("done", r.done)
            )
        }
        prefs(ctx).edit().putString("reminders", arr.toString()).apply()
    }

    fun find(ctx: Context, id: Long): Item? = load(ctx).firstOrNull { it.id == id }

    fun add(ctx: Context, text: String, time: Long): Item {
        val item = Item(System.currentTimeMillis(), text.trim().take(200), time, false)
        val list = load(ctx).toMutableList()
        list.add(item)
        save(ctx, list)
        schedule(ctx, item)
        return item
    }

    fun setDone(ctx: Context, id: Long, done: Boolean) {
        val list = load(ctx).map { if (it.id == id) Item(it.id, it.text, it.time, done) else it }
        save(ctx, list)
        val item = list.firstOrNull { it.id == id } ?: return
        if (done) cancel(ctx, item) else schedule(ctx, item)
    }

    fun remove(ctx: Context, id: Long) {
        val list = load(ctx)
        val item = list.firstOrNull { it.id == id }
        if (item != null) cancel(ctx, item)
        save(ctx, list.filter { it.id != id })
    }

    fun rescheduleAll(ctx: Context) {
        for (r in load(ctx)) schedule(ctx, r)
    }

    fun canExact(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    private fun pending(ctx: Context, item: Item): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java)
        i.putExtra("id", item.id)
        return PendingIntent.getBroadcast(
            ctx,
            (item.id % 1000000000L).toInt(),
            i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun schedule(ctx: Context, item: Item) {
        if (item.done || item.time <= System.currentTimeMillis()) return
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(ctx, item)
        try {
            if (canExact(ctx)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.time, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.time, pi)
            }
        } catch (e: Exception) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.time, pi)
        }
    }

    private fun cancel(ctx: Context, item: Item) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pending(ctx, item))
    }
}
