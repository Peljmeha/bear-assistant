package com.bear.assistant

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class HomeActivity : Activity() {
    companion object {
        val messages = ArrayList<Pair<Boolean, String>>()
    }

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var avatar: AvatarView
    private lateinit var status: TextView
    private lateinit var titleView: TextView
    private lateinit var muteBtn: Button
    private lateinit var content: FrameLayout
    private lateinit var tabs: List<TextView>
    private var integrations = false
    private var darkAtStart = false
    private var chatLog: LinearLayout? = null
    private var chatScroll: ScrollView? = null
    private var sendButton: Button? = null
    private var input: EditText? = null
    private var browser: MiniBrowser? = null

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun prefs() = getSharedPreferences("bear", MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        darkAtStart = prefs().getBoolean("dark", false)
        setTheme(
            if (darkAtStart) android.R.style.Theme_Material_NoActionBar
            else android.R.style.Theme_Material_Light_NoActionBar
        )
        super.onCreate(savedInstanceState)
        buildUi()
        selectTab(0)
    }

    override fun onResume() {
        super.onResume()
        if (prefs().getBoolean("dark", false) != darkAtStart) {
            recreate()
            return
        }
        avatar.setAvatar(prefs().getString("avatar_id", "bear1") ?: "bear1", false)
        titleView.text = Persona.name(this)
        updateMuteIcon()
        if (integrations) showIntegrations()
    }

    override fun onDestroy() {
        browser?.destroy()
        browser = null
        super.onDestroy()
    }

    private fun updateMuteIcon() {
        muteBtn.text = if (prefs().getBoolean("mute_all", false)) "🔇" else "🔊"
    }

    private fun buildUi() {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL

        val top = LinearLayout(this)
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(dp(8), dp(8), dp(8), 0)
        val menuBtn = Button(this)
        menuBtn.text = "☰"
        menuBtn.setOnClickListener { showMenu() }
        titleView = TextView(this)
        titleView.text = Persona.name(this)
        titleView.textSize = 20f
        titleView.setPadding(dp(12), 0, 0, 0)
        muteBtn = Button(this)
        updateMuteIcon()
        muteBtn.setOnClickListener {
            val now = !prefs().getBoolean("mute_all", false)
            prefs().edit().putBoolean("mute_all", now).apply()
            if (now) BearService.instance?.stopSpeaking()
            BearService.instance?.refreshMute()
            updateMuteIcon()
            Toast.makeText(
                this,
                if (now) "Уведомления не озвучиваются" else "Озвучка уведомлений включена",
                Toast.LENGTH_SHORT
            ).show()
        }
        top.addView(menuBtn)
        top.addView(titleView, LinearLayout.LayoutParams(0, WRAP, 1f))
        top.addView(muteBtn)
        root.addView(top)

        avatar = AvatarView(this, dp(110))
        avatar.setAvatar(prefs().getString("avatar_id", "bear1") ?: "bear1", false)
        status = TextView(this)
        status.text = "Готов помочь"
        status.textSize = 14f
        status.gravity = Gravity.CENTER
        status.alpha = 0.7f
        val head = LinearLayout(this)
        head.orientation = LinearLayout.VERTICAL
        head.gravity = Gravity.CENTER_HORIZONTAL
        head.setPadding(0, dp(8), 0, dp(8))
        head.addView(avatar, LinearLayout.LayoutParams(WRAP, WRAP))
        head.addView(status)
        root.addView(head)

        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))

        val nav = LinearLayout(this)
        nav.setPadding(0, dp(6), 0, dp(6))
        val names = listOf("💬\nЧат", "📰\nЛента", "💡\nИдеи", "✅\nЦели", "📚\nБиблиотека")
        val list = ArrayList<TextView>()
        for ((i, n) in names.withIndex()) {
            val t = TextView(this)
            t.text = n
            t.gravity = Gravity.CENTER
            t.textSize = 12f
            t.setPadding(0, dp(8), 0, dp(8))
            t.setOnClickListener { selectTab(i) }
            nav.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f))
            list.add(t)
        }
        tabs = list
        root.addView(nav)
        setContentView(root)
    }

    private fun highlight(index: Int) {
        for ((k, t) in tabs.withIndex()) {
            t.alpha = if (k == index) 1f else 0.5f
            t.setTypeface(null, if (k == index) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    private fun selectTab(i: Int) {
        integrations = false
        highlight(i)
        content.removeAllViews()
        when (i) {
            0 -> showChat()
            1 -> showFeed()
            2 -> showPlaceholder("💡 Идеи", "Здесь помощник будет предлагать идеи и подсказки. Появится позже.")
            3 -> showGoals()
            else -> showLibrary()
        }
    }

    private fun showMenu() {
        val items = arrayOf(
            "🔌 Интеграции", "🧸 Персонаж", "🎭 Аватары",
            "🔑 API-ключ", "⚙️ Настройки", "⟳ Обновление"
        )
        AlertDialog.Builder(this)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> showIntegrations()
                    1 -> showPersona()
                    2 -> openPanel("avatars")
                    3 -> openPanel("key")
                    4 -> openPanel("settings")
                    else -> openPanel("update")
                }
            }
            .show()
    }

    private fun openPanel(what: String) {
        startActivity(Intent(this, PanelActivity::class.java).putExtra("open", what))
    }

    private fun showPersona() {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(20), dp(8), dp(20), 0)
        val n = EditText(this)
        n.hint = "Имя помощника"
        n.setText(Persona.name(this))
        val s = EditText(this)
        s.hint = "Характер (например: строгий и краткий)"
        s.setText(Persona.style(this))
        val r = EditText(this)
        r.hint = "Твои правила (например: зови меня по имени)"
        r.setText(Persona.rules(this))
        col.addView(n)
        col.addView(s)
        col.addView(r)
        AlertDialog.Builder(this)
            .setTitle("Персонаж")
            .setView(col)
            .setPositiveButton("Сохранить") { _, _ ->
                Persona.save(this, n.text.toString(), s.text.toString(), r.text.toString())
                titleView.text = Persona.name(this)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showPlaceholder(heading: String, message: String) {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.gravity = Gravity.CENTER
        c.setPadding(dp(24), dp(24), dp(24), dp(24))
        val h = TextView(this)
        h.text = heading
        h.textSize = 22f
        h.gravity = Gravity.CENTER
        val m = TextView(this)
        m.text = message
        m.textSize = 15f
        m.gravity = Gravity.CENTER
        m.setPadding(0, dp(12), 0, 0)
        c.addView(h)
        c.addView(m)
        content.addView(c)
    }

    private fun bubble(fromUser: Boolean, msg: String): TextView {
        val t = TextView(this)
        t.text = msg
        t.textSize = 16f
        t.setTextIsSelectable(true)
        t.setPadding(dp(12), dp(8), dp(12), dp(8))
        val bg = GradientDrawable()
        bg.cornerRadius = dp(14).toFloat()
        bg.setColor(if (fromUser) 0x442F80ED else 0x33808080)
        t.background = bg
        val lp = LinearLayout.LayoutParams(WRAP, WRAP)
        lp.setMargins(dp(8), dp(4), dp(8), dp(4))
        lp.gravity = if (fromUser) Gravity.END else Gravity.START
        t.layoutParams = lp
        return t
    }

    private fun scrollDown() {
        chatScroll?.post { chatScroll?.fullScroll(android.view.View.FOCUS_DOWN) }
    }

    private fun showChat() {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        val log = LinearLayout(this)
        log.orientation = LinearLayout.VERTICAL
        val sc = ScrollView(this)
        sc.addView(log)
        chatLog = log
        chatScroll = sc
        if (messages.isEmpty()) {
            log.addView(
                bubble(
                    false,
                    "Привет! Спроси меня о чём-нибудь 🐻\nПоискать в интернете: «найди в интернете …»\nНапоминание: «напомни завтра в 9 позвонить маме»"
                )
            )
        }
        for ((u, m) in messages) log.addView(bubble(u, m))
        col.addView(sc, LinearLayout.LayoutParams(MATCH, 0, 1f))

        val et = EditText(this)
        et.hint = "Напиши вопрос"
        et.maxLines = 4
        input = et
        val mic = Button(this)
        mic.text = "🎤"
        mic.setOnClickListener { startVoice() }
        val sendBtn = Button(this)
        sendBtn.text = "➤"
        sendBtn.setOnClickListener { sendMessage() }
        sendButton = sendBtn
        val row = LinearLayout(this)
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(8), 0, dp(8), 0)
        row.addView(mic)
        row.addView(et, LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(sendBtn)
        col.addView(row)
        content.addView(col)
        scrollDown()
    }

    private fun setBusy(busy: Boolean) {
        avatar.setPose(if (busy) "typing" else "idle")
        status.text = if (busy) "Думаю…" else "Готов помочь"
    }

    private fun localReply(q: String, answer: String) {
        messages.add(Pair(true, q))
        chatLog?.addView(bubble(true, q))
        messages.add(Pair(false, answer))
        chatLog?.addView(bubble(false, answer))
        scrollDown()
        BearService.instance?.say(answer)
    }

    private fun sendMessage() {
        val q = input?.text?.toString()?.trim() ?: ""
        if (q.isEmpty()) return
        val low = q.lowercase()

        if (low == "забудь всё" || low == "забудь все") {
            input?.setText("")
            Memory.clear(this)
            localReply(q, "Хорошо, всё забыл.")
            return
        }
        if (low.startsWith("запомни") && (low.length == 7 || !low[7].isLetter())) {
            input?.setText("")
            var fact = q.substring(7).trim()
            if (fact.startsWith(":") || fact.startsWith(",") || fact.startsWith("-")) {
                fact = fact.substring(1).trim()
            }
            if (fact.lowercase().startsWith("что ")) fact = fact.substring(4).trim()
            if (fact.isBlank()) {
                localReply(q, "Что именно запомнить?")
            } else {
                Memory.add(this, fact)
                localReply(q, "Запомнил: $fact")
            }
            return
        }

        val key = prefs().getString("key", "") ?: ""
        if (key.isBlank()) {
            Toast.makeText(this, "Сначала вставь API-ключ: меню ☰ → API-ключ", Toast.LENGTH_LONG).show()
            return
        }

        val isReminder = (low.startsWith("напомни") && (low.length == 7 || !low[7].isLetter())) ||
            low.startsWith("поставь напоминание")
        if (isReminder) {
            input?.setText("")
            messages.add(Pair(true, q))
            chatLog?.addView(bubble(true, q))
            val wait = bubble(false, "Ставлю напоминание…")
            chatLog?.addView(wait)
            scrollDown()
            createReminder(q, key) { msg, ok ->
                wait.text = msg
                messages.add(Pair(false, msg))
                scrollDown()
                BearService.instance?.say(
                    if (ok) "Хорошо, напомню" else "Не получилось поставить напоминание"
                )
            }
            return
        }

        val first = low.substringBefore(' ')
        if (first in listOf("найди", "поищи", "загугли", "погугли") && low.length > first.length + 1) {
            var query = q.substring(first.length).trim()
            if (query.lowercase().startsWith("в интернете")) query = query.substring(11).trim()
            if (query.isNotBlank()) {
                webSearch(q, query, key)
                return
            }
        }

        input?.setText("")
        messages.add(Pair(true, q))
        chatLog?.addView(bubble(true, q))
        val wait = bubble(false, "Думаю…")
        chatLog?.addView(wait)
        scrollDown()
        sendButton?.isEnabled = false
        setBusy(true)
        val appCtx = applicationContext
        Thread {
            var ok = true
            val reply = try {
                Gemini.ask(appCtx, key, q)
            } catch (e: Exception) {
                ok = false
                "Ошибка: ${e.message}"
            }
            runOnUiThread {
                setBusy(false)
                sendButton?.isEnabled = true
                wait.text = reply
                messages.add(Pair(false, reply))
                scrollDown()
                if (ok) BearService.instance?.say(reply)
            }
        }.start()
    }

    private fun parseReminder(key: String, phrase: String): Pair<String, Long> {
        val now = Date()
        val loc = Locale("ru")
        val date = SimpleDateFormat("yyyy-MM-dd", loc).format(now)
        val dow = SimpleDateFormat("EEEE", loc).format(now)
        val clock = SimpleDateFormat("HH:mm", loc).format(now)
        val tz = TimeZone.getDefault().id
        val system = "Ты разбираешь просьбы о напоминании. Сегодня $date ($dow), сейчас $clock, часовой пояс $tz. " +
            "Верни ТОЛЬКО JSON без пояснений и без markdown: {\"text\":\"о чём напомнить\",\"time\":\"yyyy-MM-dd HH:mm\"}. " +
            "В поле text убери слово «напомни» и указание времени. Если время суток не указано, поставь 09:00. " +
            "Если из просьбы нельзя понять, что и когда, верни {\"error\":\"причина\"}."
        val raw = Gemini.oneShot(key, system, phrase)
        val s = raw.indexOf('{')
        val e = raw.lastIndexOf('}')
        if (s < 0 || e <= s) throw Exception("не удалось разобрать ответ")
        val o = JSONObject(raw.substring(s, e + 1))
        if (o.has("error")) throw Exception(o.getString("error"))
        val text = o.getString("text")
        val t = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).parse(o.getString("time"))
            ?: throw Exception("не понял время")
        return Pair(text, t.time)
    }

    private fun createReminder(phrase: String, key: String, onDone: (String, Boolean) -> Unit) {
        val appCtx = applicationContext
        Thread {
            var msg = ""
            var ok = true
            try {
                val (text, time) = parseReminder(key, phrase)
                if (time <= System.currentTimeMillis()) throw Exception("это время уже прошло")
                val item = Reminders.add(appCtx, text, time)
                val whenStr = SimpleDateFormat("d MMMM, HH:mm", Locale("ru")).format(Date(item.time))
                msg = "⏰ Напомню $whenStr: ${item.text}"
                if (!Reminders.canExact(appCtx)) {
                    msg += "\n(Точные будильники не разрешены, сработает с небольшой задержкой.)"
                }
            } catch (e: Exception) {
                ok = false
                msg = "Не получилось поставить напоминание: ${e.message}"
            }
            runOnUiThread {
                if (ok) ensureReminderPermissions()
                onDone(msg, ok)
            }
        }.start()
    }

    private fun ensureReminderPermissions() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 20)
            return
        }
        if (Build.VERSION.SDK_INT >= 31 && !Reminders.canExact(this) && !prefs().getBoolean("asked_exact", false)) {
            prefs().edit().putBoolean("asked_exact", true).apply()
            try {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))
                )
            } catch (e: Exception) {
            }
        }
    }

    private fun showGoals() {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(12), dp(8), dp(12), dp(8))
        val head = TextView(this)
        head.text = "Напоминания и задачи"
        head.textSize = 18f
        col.addView(head)
        val list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        val items = Reminders.load(this)
        if (items.isEmpty()) {
            val empty = TextView(this)
            empty.text = "Пока пусто. Напиши в чате «напомни завтра в 9 позвонить маме» или нажми «Добавить»."
            empty.setPadding(0, dp(12), 0, 0)
            list.addView(empty)
        }
        val fmt = SimpleDateFormat("d MMM, HH:mm", Locale("ru"))
        val now = System.currentTimeMillis()
        for (r in items) {
            val row = LinearLayout(this)
            row.gravity = Gravity.CENTER_VERTICAL
            val tv = TextView(this)
            val mark = if (r.done) "✅ " else if (r.time < now) "⚠️ " else "⏰ "
            tv.text = mark + fmt.format(Date(r.time)) + "\n" + r.text
            tv.textSize = 15f
            tv.alpha = if (r.done) 0.5f else 1f
            val okBtn = Button(this)
            okBtn.text = if (r.done) "↩" else "✓"
            okBtn.setOnClickListener {
                Reminders.setDone(this, r.id, !r.done)
                selectTab(3)
            }
            val del = Button(this)
            del.text = "✕"
            del.setOnClickListener {
                Reminders.remove(this, r.id)
                selectTab(3)
            }
            row.addView(tv, LinearLayout.LayoutParams(0, WRAP, 1f))
            row.addView(okBtn)
            row.addView(del)
            list.addView(row)
        }
        val sc = ScrollView(this)
        sc.addView(list)
        col.addView(sc, LinearLayout.LayoutParams(MATCH, 0, 1f))
        val add = Button(this)
        add.text = "➕ Добавить напоминание"
        add.setOnClickListener { askReminder() }
        col.addView(add)
        content.addView(col)
    }

    private fun askReminder() {
        val key = prefs().getString("key", "") ?: ""
        if (key.isBlank()) {
            Toast.makeText(this, "Сначала вставь API-ключ: меню ☰ → API-ключ", Toast.LENGTH_LONG).show()
            return
        }
        val et = EditText(this)
        et.hint = "Например: завтра в 9 позвонить маме"
        AlertDialog.Builder(this)
            .setTitle("О чём и когда напомнить?")
            .setView(et)
            .setPositiveButton("Поставить") { _, _ ->
                val phrase = et.text.toString().trim()
                if (phrase.isNotEmpty()) {
                    createReminder("напомни $phrase", key) { msg, _ ->
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                        selectTab(3)
                    }
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun finishWeb(wait: TextView, shown: String, ok: Boolean, spoken: String) {
        setBusy(false)
        sendButton?.isEnabled = true
        wait.text = shown
        messages.add(Pair(false, shown))
        scrollDown()
        if (ok) BearService.instance?.say(spoken)
    }

    private fun webSearch(original: String, query: String, key: String) {
        input?.setText("")
        messages.add(Pair(true, original))
        chatLog?.addView(bubble(true, original))
        browser?.destroy()
        val b = MiniBrowser(this)
        browser = b
        chatLog?.addView(b.view)
        val wait = bubble(false, "Ищу в интернете…")
        chatLog?.addView(wait)
        scrollDown()
        sendButton?.isEnabled = false
        setBusy(true)
        status.text = "Ищу в интернете…"
        val appCtx = applicationContext

        b.search(query) { hits ->
            if (hits.isEmpty()) {
                b.finish("🌐 Ничего не найдено")
                val msg = "Не удалось получить результаты поиска. Попробуй переформулировать запрос."
                finishWeb(wait, msg, false, msg)
                return@search
            }
            val pages = hits.take(3)
            val collected = StringBuilder()
            val sources = ArrayList<String>()

            fun next(i: Int) {
                if (i >= pages.size) {
                    b.finish("✅ Прочитано страниц: ${sources.size}")
                    wait.text = "Думаю над ответом…"
                    status.text = "Думаю над ответом…"
                    Thread {
                        var ok = true
                        val reply = try {
                            Gemini.ask(appCtx, key, original, collected.toString())
                        } catch (e: Exception) {
                            ok = false
                            "Ошибка: ${e.message}"
                        }
                        val full = if (ok && sources.isNotEmpty())
                            reply + "\n\nИсточники:\n" + sources.joinToString("\n")
                        else reply
                        runOnUiThread { finishWeb(wait, full, ok, reply) }
                    }.start()
                    return
                }
                val h = pages[i]
                val host = Uri.parse(h.url).host ?: h.url
                wait.text = "Читаю (${i + 1}/${pages.size}): $host"
                status.text = "Читаю: $host"
                b.read(h.url, host) { text ->
                    val n = sources.size + 1
                    if (text.length > 200) {
                        collected.append("[").append(n).append("] ").append(h.title)
                            .append(" (").append(h.url).append(")\n").append(text).append("\n\n")
                        sources.add("$n. ${h.url}")
                    } else if (h.snippet.isNotBlank()) {
                        collected.append("[").append(n).append("] ").append(h.title)
                            .append(" (").append(h.url).append(")\n").append(h.snippet).append("\n\n")
                        sources.add("$n. ${h.url}")
                    }
                    next(i + 1)
                }
            }
            next(0)
        }
    }

    private fun startVoice() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
        status.text = "Слушаю…"
        try {
            startActivityForResult(i, 1)
        } catch (e: Exception) {
            status.text = "Готов помочь"
            Toast.makeText(this, "Голосовой ввод недоступен", Toast.LENGTH_LONG).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        status.text = "Готов помочь"
        if (requestCode == 1 && resultCode == RESULT_OK) {
            val t = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!t.isNullOrBlank()) {
                input?.setText(t)
                sendMessage()
            }
        }
    }

    private fun showFeed() {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(12), dp(8), dp(12), dp(8))
        val head = TextView(this)
        head.text = "Что медвежонок услышал"
        head.textSize = 18f
        col.addView(head)
        val list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        val items = Feed.load(this)
        if (items.isEmpty()) {
            val empty = TextView(this)
            empty.text = "Пока пусто. Когда придут уведомления, они появятся здесь."
            empty.setPadding(0, dp(12), 0, 0)
            list.addView(empty)
        }
        for (line in items) {
            val tv = TextView(this)
            tv.text = line
            tv.textSize = 14f
            tv.setPadding(0, dp(6), 0, dp(6))
            list.addView(tv)
        }
        val sc = ScrollView(this)
        sc.addView(list)
        col.addView(sc, LinearLayout.LayoutParams(MATCH, 0, 1f))
        val clear = Button(this)
        clear.text = "Очистить ленту"
        clear.setOnClickListener {
            Feed.clear(this)
            selectTab(1)
        }
        col.addView(clear)
        content.addView(col)
    }

    private fun showLibrary() {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(12), dp(8), dp(12), dp(8))
        val head = TextView(this)
        head.text = "Что я о тебе помню"
        head.textSize = 18f
        col.addView(head)
        val list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        val facts = Memory.load(this)
        if (facts.isEmpty()) {
            val empty = TextView(this)
            empty.text = "Пока ничего. Напиши в чате «запомни, что …» или нажми «Добавить»."
            empty.setPadding(0, dp(12), 0, 0)
            list.addView(empty)
        }
        for ((i, f) in facts.withIndex()) {
            val r = LinearLayout(this)
            r.gravity = Gravity.CENTER_VERTICAL
            val tv = TextView(this)
            tv.text = "• $f"
            tv.textSize = 15f
            val del = Button(this)
            del.text = "✕"
            del.setOnClickListener {
                Memory.remove(this, i)
                selectTab(4)
            }
            r.addView(tv, LinearLayout.LayoutParams(0, WRAP, 1f))
            r.addView(del)
            list.addView(r)
        }
        val sc = ScrollView(this)
        sc.addView(list)
        col.addView(sc, LinearLayout.LayoutParams(MATCH, 0, 1f))
        val add = Button(this)
        add.text = "➕ Добавить факт"
        add.setOnClickListener { askFact() }
        col.addView(add)
        content.addView(col)
    }

    private fun askFact() {
        val et = EditText(this)
        et.hint = "Например: я не ем орехи"
        AlertDialog.Builder(this)
            .setTitle("Что запомнить?")
            .setView(et)
            .setPositiveButton("Сохранить") { _, _ ->
                Memory.add(this, et.text.toString())
                selectTab(4)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showIntegrations() {
        integrations = true
        highlight(-1)
        content.removeAllViews()
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(8), dp(16), dp(16))
        val head = TextView(this)
        head.text = "Интеграции и доступы"
        head.textSize = 20f
        head.setPadding(0, 0, 0, dp(8))
        col.addView(head)

        fun row(ok: Boolean, label: String, action: String, onClick: () -> Unit) {
            val r = LinearLayout(this)
            r.gravity = Gravity.CENTER_VERTICAL
            val tv = TextView(this)
            tv.text = (if (ok) "✅ " else "❌ ") + label
            tv.textSize = 15f
            r.addView(tv, LinearLayout.LayoutParams(0, WRAP, 1f))
            if (!ok) {
                val b = Button(this)
                b.text = action
                b.setOnClickListener { onClick() }
                r.addView(b)
            }
            col.addView(r)
        }

        row(Settings.canDrawOverlays(this), "Поверх других приложений", "Включить") {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        }
        row(NotifListener.connected, "Доступ к уведомлениям", "Включить") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        row(BearService.instance != null, "Служба медвежонка", "Запустить") {
            startForegroundService(Intent(this, BearService::class.java))
        }
        row(!(prefs().getString("key", "") ?: "").isBlank(), "Ключ Gemini", "Вставить") {
            openPanel("key")
        }
        row(
            checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED,
            "Контакты", "Разрешить"
        ) {
            requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), 10)
        }
        row(
            checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED,
            "Звонки", "Разрешить"
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG),
                11
            )
        }
        row(Reminders.canExact(this), "Точные напоминания", "Разрешить") {
            try {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))
                )
            } catch (e: Exception) {
            }
        }
        row(packageManager.canRequestPackageInstalls(), "Установка обновлений", "Включить") {
            startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
            )
        }

        val note = TextView(this)
        note.text = "\n🔋 На Xiaomi включи «Автозапуск» и «Нет ограничений» в экономии заряда для Bear Assistant, иначе система усыпляет приложение."
        note.textSize = 14f
        col.addView(note)
        val appBtn = Button(this)
        appBtn.text = "Открыть настройки приложения"
        appBtn.setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            )
        }
        col.addView(appBtn)

        val sc = ScrollView(this)
        sc.addView(col)
        content.addView(sc)
    }
}
