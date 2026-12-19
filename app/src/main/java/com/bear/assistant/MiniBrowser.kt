package com.bear.assistant

import android.app.Activity
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONTokener
import java.net.URLEncoder

class MiniBrowser(private val act: Activity) {
    class Hit(val title: String, val url: String, val snippet: String)

    private val handler = Handler(Looper.getMainLooper())
    private val card = LinearLayout(act)
    private val statusView = TextView(act)
    private val web = WebView(act)
    private var currentUrl = ""
    private var token = 0

    val view: View
        get() = card

    init {
        val d = act.resources.displayMetrics.density
        val pad = (10 * d).toInt()
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(pad, pad, pad, pad)
        val bg = GradientDrawable()
        bg.cornerRadius = 14 * d
        bg.setColor(0x22808080)
        card.background = bg
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins((8 * d).toInt(), (4 * d).toInt(), (8 * d).toInt(), (4 * d).toInt())
        card.layoutParams = lp

        statusView.textSize = 14f
        statusView.text = "🌐 Браузер"
        card.addView(statusView)

        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.setOnTouchListener { _, _ -> true }
        card.addView(
            web,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (200 * d).toInt())
        )

        val open = Button(act)
        open.text = "Открыть в браузере"
        open.setOnClickListener {
            if (currentUrl.isNotEmpty()) {
                act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
            }
        }
        card.addView(open)
    }

    fun finish(text: String) {
        statusView.text = text
    }

    fun destroy() {
        token++
        handler.removeCallbacksAndMessages(null)
        (card.parent as? ViewGroup)?.removeView(card)
        web.stopLoading()
        web.destroy()
    }

    private fun load(url: String, my: Int, delayMs: Long, onReady: () -> Unit) {
        currentUrl = url
        var fired = false
        val fire = Runnable {
            if (!fired && my == token) {
                fired = true
                onReady()
            }
        }
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView?, u: String?) {
                if (u != null) currentUrl = u
                handler.postDelayed(fire, delayMs)
            }
        }
        handler.postDelayed(fire, 15000)
        web.loadUrl(url)
    }

    fun search(query: String, done: (List<Hit>) -> Unit) {
        trySearch(query, 0, done)
    }

    private fun trySearch(query: String, engine: Int, done: (List<Hit>) -> Unit) {
        val my = ++token
        val q = URLEncoder.encode(query, "UTF-8")
        val url: String
        val js: String
        if (engine == 0) {
            statusView.text = "🔎 Ищу: $query"
            url = "https://html.duckduckgo.com/html/?q=$q"
            js = "(function(){var r=[];document.querySelectorAll('.result').forEach(function(e){" +
                "var a=e.querySelector('a.result__a');var s=e.querySelector('.result__snippet');" +
                "if(a){r.push({t:a.innerText,u:a.href,s:s?s.innerText:''});}});" +
                "return JSON.stringify(r.slice(0,8));})()"
        } else {
            statusView.text = "🔎 Ищу (запасной поиск): $query"
            url = "https://www.bing.com/search?q=$q"
            js = "(function(){var r=[];document.querySelectorAll('li.b_algo').forEach(function(e){" +
                "var a=e.querySelector('h2 a');var s=e.querySelector('.b_caption p');" +
                "if(a){r.push({t:a.innerText,u:a.href,s:s?s.innerText:''});}});" +
                "return JSON.stringify(r.slice(0,8));})()"
        }
        load(url, my, 2500) {
            web.evaluateJavascript(js) { value ->
                if (my == token) {
                    val hits = parseHits(value)
                    if (hits.isEmpty() && engine == 0) trySearch(query, 1, done) else done(hits)
                }
            }
        }
    }

    private fun realUrl(raw: String): String {
        var u = raw
        try {
            val uri = Uri.parse(u)
            val host = uri.host ?: ""
            val uddg = uri.getQueryParameter("uddg")
            if (uddg != null) {
                u = uddg
            } else if (host.endsWith("bing.com") && (uri.path ?: "").startsWith("/ck/")) {
                val enc = uri.getQueryParameter("u")
                if (enc != null && enc.length > 2) {
                    val bytes = Base64.decode(enc.substring(2), Base64.URL_SAFE or Base64.NO_PADDING)
                    u = String(bytes)
                }
            }
        } catch (e: Exception) {
        }
        return u
    }

    private fun parseHits(value: String?): List<Hit> {
        val res = ArrayList<Hit>()
        try {
            val s = JSONTokener(value ?: "").nextValue() as? String ?: return res
            val arr = JSONArray(s)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val u = realUrl(o.optString("u"))
                if (!u.startsWith("http")) continue
                val host = Uri.parse(u).host ?: ""
                if (host.contains("duckduckgo.com") || host.endsWith("bing.com")) continue
                res.add(Hit(o.optString("t"), u, o.optString("s")))
            }
        } catch (e: Exception) {
        }
        return res
    }

    fun read(url: String, label: String, done: (String) -> Unit) {
        val my = ++token
        statusView.text = "📖 Читаю: $label"
        load(url, my, 2000) {
            web.evaluateJavascript(
                "(function(){return document.body?document.body.innerText:'';})()"
            ) { value ->
                if (my == token) {
                    var text = ""
                    try {
                        text = (JSONTokener(value ?: "").nextValue() as? String) ?: ""
                    } catch (e: Exception) {
                    }
                    done(text.replace(Regex("\\s+"), " ").trim().take(3500))
                }
            }
        }
    }
}
