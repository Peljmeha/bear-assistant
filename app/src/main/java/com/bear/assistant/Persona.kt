package com.bear.assistant

import android.content.Context

object Persona {
    private fun p(ctx: Context) = ctx.getSharedPreferences("bear", Context.MODE_PRIVATE)

    fun name(ctx: Context): String =
        (p(ctx).getString("persona_name", "") ?: "").ifBlank { "Медвежонок" }

    fun style(ctx: Context): String =
        (p(ctx).getString("persona_style", "") ?: "").ifBlank { "добрый, тёплый и немного шутливый" }

    fun rules(ctx: Context): String = p(ctx).getString("persona_rules", "") ?: ""

    fun save(ctx: Context, name: String, style: String, rules: String) {
        p(ctx).edit()
            .putString("persona_name", name.trim().take(40))
            .putString("persona_style", style.trim().take(200))
            .putString("persona_rules", rules.trim().take(500))
            .apply()
    }

    fun systemPrompt(ctx: Context): String {
        val sb = StringBuilder()
        sb.append("Тебя зовут ").append(name(ctx)).append(". Ты личный ИИ-помощник на телефоне. ")
        sb.append("Характер: ").append(style(ctx)).append(". ")
        val r = rules(ctx)
        if (r.isNotBlank()) sb.append("Правила пользователя: ").append(r).append(". ")
        sb.append("Отвечай по-русски, кратко (1-3 предложения), простым текстом без markdown и списков.")
        val facts = Memory.load(ctx)
        if (facts.isNotEmpty()) {
            sb.append("\nЧто ты знаешь о пользователе (его собственные записи):")
            for (f in facts) sb.append("\n- ").append(f)
        }
        return sb.toString()
    }
}
