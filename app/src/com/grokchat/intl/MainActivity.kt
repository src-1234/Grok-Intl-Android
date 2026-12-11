package com.grokchat.intl

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val bg = Color.parseColor("#0A0A0A")
    private val cardUser = Color.parseColor("#2B6CB0")
    private val cardAi = Color.parseColor("#1C1C1E")
    private val txtMain = Color.parseColor("#F2F2F2")
    private val txtSub = Color.parseColor("#8E8E93")

    private val history = ArrayList<Msg>()
    private var model = Config.MODELS[0]
    private var busy = false

    private lateinit var list: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var send: Button
    private lateinit var status: TextView
    private lateinit var chips: LinearLayout
    private val pool = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTitle("")

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(bg)

        root.addView(buildTopBar())
        root.addView(buildChips())

        scroll = ScrollView(this)
        scroll.isVerticalScrollBarEnabled = false
        list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        list.setPadding(dp(14), dp(10), dp(14), dp(10))
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        root.addView(buildInputBar())

        setContentView(root)
        welcome()
    }

    private fun buildTopBar(): View {
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setPadding(dp(16), dp(14), dp(16), dp(10))
        bar.setBackgroundColor(Color.parseColor("#111111"))

        val title = TextView(this)
        title.text = "Grok"
        title.setTextColor(txtMain)
        title.textSize = 22f
        title.setTypeface(Typeface.DEFAULT_BOLD)
        bar.addView(title)

        val intl = TextView(this)
        intl.text = " 国际版"
        intl.setTextColor(txtSub)
        intl.textSize = 13f
        bar.addView(intl)

        val sp = View(this)
        bar.addView(sp, LinearLayout.LayoutParams(0, 1, 1f))

        status = TextView(this)
        status.text = if (hasToken()) "已内置密钥" else "匿名通道"
        status.setTextColor(txtSub)
        status.textSize = 11f
        bar.addView(status)
        return bar
    }

    private fun buildChips(): View {
        chips = LinearLayout(this)
        chips.orientation = LinearLayout.HORIZONTAL
        val hs = HorizontalScrollView(this)
        hs.isHorizontalScrollBarEnabled = false
        hs.addView(chips)
        hs.setPadding(dp(12), dp(8), dp(12), dp(4))
        for (m in Config.MODELS) hs.addView(chip(m))
        return hs
    }

    private fun chip(name: String): View {
        val t = TextView(this)
        t.text = name
        t.textSize = 12f
        t.setPadding(dp(12), dp(6), dp(12), dp(6))
        val lp = LinearLayout.LayoutParams(-2, -2)
        lp.setMargins(dp(3), 0, dp(3), 0)
        t.layoutParams = lp
        paint(t, name == model)
        t.setOnClickListener {
            if (!busy) {
                model = name
                refreshChips()
                toast("已切换到 " + name)
            }
        }
        return t
    }

    private fun refreshChips() {
        for (i in 0 until chips.childCount) paint(chips.getChildAt(i) as TextView,
            (chips.getChildAt(i) as TextView).text.toString() == model)
    }

    private fun paint(t: TextView, on: Boolean) {
        t.setTextColor(if (on) Color.WHITE else txtSub)
        t.background = round(if (on) Color.parseColor("#2F2F33") else Color.parseColor("#17171A"), dp(16))
    }

    private fun buildInputBar(): View {
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.BOTTOM
        bar.setPadding(dp(10), dp(8), dp(10), dp(10))
        bar.setBackgroundColor(Color.parseColor("#0F0F0F"))

        input = EditText(this)
        input.hint = "给 Grok 发消息…"
        input.setTextColor(txtMain)
        input.setHintTextColor(txtSub)
        input.textSize = 15f
        input.maxLines = 5
        input.minLines = 1
        input.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        input.setPadding(dp(14), dp(10), dp(14), dp(10))
        input.background = round(Color.parseColor("#1C1C1E"), dp(22))
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) { send(); true } else false
        }
        bar.addView(input, LinearLayout.LayoutParams(0, -2, 1f))

        send = Button(this)
        send.text = "↑"
        send.textSize = 20f
        send.isAllCaps = false
        send.setTextColor(Color.WHITE)
        send.background = round(Color.parseColor("#2B6CB0"), dp(24))
        val lp = LinearLayout.LayoutParams(dp(50), dp(50))
        lp.setMargins(dp(8), 0, 0, 0)
        send.setOnClickListener { send() }
        bar.addView(send, lp)
        return bar
    }

    private fun welcome() {
        bubble("assistant",
            "我是 Grok。这里不需要你配置任何 API Key，直接输入问题就能开始对话。\n\n" +
            "上方可以切换模型；默认走内置通道，若当前模型不可用会自动回落到可用的免密模型。")
    }

    private fun send() {
        if (busy) return
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        input.setText("")
        hideKb()
        bubble("user", text)
        history.add(Msg("user", text))
        trim()

        busy = true
        send.isEnabled = false
        val thinking = bubble("assistant", "思考中…")
        val snapshot = ArrayList(history)
        val use = model

        pool.execute {
            val r = ChatApi.chat(snapshot, use)
            runOnUiThread {
                list.removeView(thinking)
                if (r.ok) {
                    history.add(Msg("assistant", r.text))
                    bubble("assistant", r.text)
                    if (r.model != use) toast("本次由 " + r.model + " 回复")
                } else {
                    bubble("assistant", errText(r.error))
                }
                busy = false
                send.isEnabled = true
                bottom()
            }
        }
    }

    private fun errText(e: String): String = when (e) {
        "RATE" -> "当前 IP 请求过于频繁，等 30 秒再发一次即可。"
        "AUTH" -> "内置密钥无效或额度不足，请重新打包时注入有效 token。"
        "NET" -> "网络连接失败，请检查手机网络后重试。"
        "MODEL_UNAVAILABLE" -> "该模型暂不在线，请点上方切换其他模型。"
        else -> "这次没有回复成功（" + e + "），再发一次试试。"
    }

    private fun bubble(role: String, text: String): TextView {
        val t = TextView(this)
        val user = role == "user"
        t.text = text
        t.setTextColor(Color.WHITE)
        t.setTextSize(15f)
        t.setLineSpacing(dp(3).toFloat(), 1.05f)
        t.setPadding(dp(14), dp(10), dp(14), dp(10))
        t.background = round(if (user) cardUser else cardAi, dp(18))
        t.setTextIsSelectable(true)
        val lp = LinearLayout.LayoutParams(-2, -2)
        lp.gravity = if (user) Gravity.END else Gravity.START
        lp.setMargins(0, dp(5), 0, dp(5))
        lp.width = -2
        t.maxWidth = (resources.displayMetrics.widthPixels * 0.82f).toInt()
        list.addView(t, lp)
        bottom()
        return t
    }

    private fun trim() {
        while (history.size > 20) history.removeAt(0)
    }

    private fun bottom() {
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun round(c: Int, r: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(c)
        g.cornerRadius = r.toFloat()
        return g
    }

    private fun hasToken(): Boolean =
        Config.TOKEN.isNotEmpty() && !Config.TOKEN.startsWith("__")

    private fun toast(s: String) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun hideKb() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(input.windowToken, 0)
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density + 0.5f).toInt()
}
