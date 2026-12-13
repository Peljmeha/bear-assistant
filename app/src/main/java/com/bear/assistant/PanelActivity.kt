package com.bear.assistant

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class PanelActivity : Activity() {
    private var screen = "menu"
    private var direct = false

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(
            if (getSharedPreferences("bear", MODE_PRIVATE).getBoolean("dark", false))
                android.R.style.Theme_Material_Dialog
            else android.R.style.Theme_Material_Light_Dialog
        )
        super.onCreate(savedInstanceState)
        direct = intent.hasExtra("open")
        val open = if (savedInstanceState != null) savedInstanceState.getString("screen")
        else intent.getStringExtra("open")
        when (open) {
            "settings" -> showSettings()
            "avatars" -> showAvatars()
            "update" -> showUpdate()
            "key" -> {
                show(column())
                askKey()
            }
            else -> showMenu()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("screen", screen)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun avatarId(): String =
        getSharedPreferences("bear", MODE_PRIVATE).getString("avatar_id", "bear1") ?: "bear1"

    private fun column(): LinearLayout =
        LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun title(t: String): TextView = TextView(this).apply {
        text = t
        textSize = 20f
        setPadding(0, dp(8), 0, dp(12))
    }

    private fun btn(t: String, onClick: () -> Unit): Button = Button(this).apply {
        text = t
        setOnClickListener { onClick() }
    }

    private fun show(content: View) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            addView(content)
        }
        setContentView(ScrollView(this).apply { addView(box) })
        window.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            (resources.displayMetrics.heightPixels * 0.85).toInt()
        )
    }

    private fun showMenu() {
        if (direct) {
            finish()
            return
        }
        screen = "menu"
        val c = column()
        val av = AvatarView(this, dp(120))
        av.setAvatar(avatarId(), false)
        c.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(8))
            addView(av)
        })
        c.addView(title("Медвежонок"))
        c.addView(btn("💬 Разговор с Gemini") {
            startActivity(Intent(this, ChatActivity::class.java))
        })
        c.addView(btn("🔑 API-ключ") { askKey() })
        c.addView(btn("🎭 Аватары") { showAvatars() })
        c.addView(btn("⚙️ Настройки") { showSettings() })
        c.addView(btn("⟳ Обновление") { showUpdate() })
        show(c)
    }

    private fun askKey() {
        val p = getSharedPreferences("bear", MODE_PRIVATE)
        val et = EditText(this).apply {
            hint = "Вставь ключ Gemini"
            setText(p.getString("key", ""))
        }
        AlertDialog.Builder(this)
            .setTitle("API-ключ Gemini")
            .setView(et)
            .setPositiveButton("Сохранить") { _, _ ->
                p.edit().putString("key", et.text.toString().trim()).apply()
            }
            .setNegativeButton("Отмена", null)
            .setOnDismissListener { if (direct) finish() }
            .show()
    }

    private fun showAvatars() {
        screen = "sub"
        val p = getSharedPreferences("bear", MODE_PRIVATE)
        var current = avatarId()
        val c = column()
        c.addView(title("Выбери аватар"))
        val preview = AvatarView(this, dp(140))
        preview.setAvatar(current, false)
        c.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(8))
            addView(preview)
        })
        val buttons = ArrayList<Pair<Avatars.Item, Button>>()
        fun refresh() {
            for ((item, b) in buttons) {
                b.text = (if (item.id == current) "✓  " else "") + item.emoji + "  " + item.name
            }
        }
        for (a in Avatars.all) {
            val b = Button(this)
            b.setOnClickListener {
                current = a.id
                p.edit().putString("avatar_id", a.id).apply()
                preview.setAvatar(a.id, true)
                BearService.instance?.setAvatar(a.id)
                refresh()
            }
            buttons.add(Pair(a, b))
            c.addView(b)
        }
        refresh()
        c.addView(btn("← Назад") { showMenu() })
        show(c)
    }

    private fun showSettings() {
        screen = "settings"
        val p = getSharedPreferences("bear", MODE_PRIVATE)
        val c = column()
        c.addView(title("Настройки"))

        val diag = TextView(this)
        diag.text = "Доступ к уведомлениям: " +
            (if (NotifListener.connected) "подключён ✅" else "НЕ подключён ❌") +
            "\nСлужба медвежонка: " +
            (if (BearService.instance != null) "работает ✅" else "не запущена ❌") +
            "\nПоследнее уведомление: " + NotifListener.lastInfo
        c.addView(diag)
        c.addView(btn("🔊 Проверить голос") { BearService.instance?.say("Проверка голоса") })
        c.addView(btn("🔄 Переподключить уведомления") {
            try {
                android.service.notification.NotificationListenerService.requestRebind(
                    android.content.ComponentName(this, NotifListener::class.java)
                )
            } catch (e: Exception) {
            }
            startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        })

        val theme = CheckBox(this)
        theme.text = "🌙 Тёмная тема (выключено: белая)"
        theme.isChecked = p.getBoolean("dark", false)
        theme.setOnCheckedChangeListener { _, on ->
            p.edit().putBoolean("dark", on).apply()
            BearService.instance?.refreshAvatar()
            recreate()
        }
        c.addView(theme)

        val contactsOnly = CheckBox(this)
        contactsOnly.text = "👤 Озвучивать только от контактов"
        contactsOnly.isChecked = p.getBoolean("contacts_only", false)
        contactsOnly.setOnCheckedChangeListener { _, on ->
            p.edit().putBoolean("contacts_only", on).apply()
            if (on) requestPermissions(arrayOf(android.Manifest.permission.READ_CONTACTS), 1)
        }
        c.addView(contactsOnly)

        val calls = CheckBox(this)
        calls.text = "📞 Озвучивать входящие звонки"
        calls.isChecked = p.getBoolean("announce_calls", false)
        calls.setOnCheckedChangeListener { _, on ->
            p.edit().putBoolean("announce_calls", on).apply()
            if (on) requestPermissions(
                arrayOf(
                    android.Manifest.permission.READ_PHONE_STATE,
                    android.Manifest.permission.READ_CALL_LOG,
                    android.Manifest.permission.READ_CONTACTS
                ),
                2
            )
        }
        c.addView(calls)

        c.addView(title("Озвучивать уведомления от:"))
        val muted = (p.getStringSet("muted", emptySet()) ?: emptySet()).toMutableSet()
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launch, 0)
            .map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }
            .filter { it.second != packageName }
            .distinctBy { it.second }
            .sortedBy { it.first.lowercase() }
        for ((label, pkg) in apps) {
            val box = CheckBox(this)
            box.text = label
            box.isChecked = pkg !in muted
            box.setOnCheckedChangeListener { _, on ->
                if (on) muted.remove(pkg) else muted.add(pkg)
                p.edit().putStringSet("muted", HashSet(muted)).apply()
            }
            c.addView(box)
        }
        c.addView(btn("← Назад") { showMenu() })
        show(c)
    }

    private fun showUpdate() {
        screen = "sub"
        val c = column()
        c.addView(title("Обновление"))
        val status = TextView(this)
        status.textSize = 16f
        status.text = "Текущая версия: " + packageManager.getPackageInfo(packageName, 0).versionName
        c.addView(status)
        c.addView(btn("Проверить обновления") {
            Updater.checkAndUpdate(this) { status.text = it }
        })
        c.addView(btn("← Назад") { showMenu() })
        show(c)
    }

    override fun onBackPressed() {
        if (screen != "menu" && !direct) showMenu() else super.onBackPressed()
    }
}
