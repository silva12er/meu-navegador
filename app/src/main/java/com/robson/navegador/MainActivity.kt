package com.robson.navegador

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar

class MainActivity : Activity() {

    private val allTabs = mutableListOf<WebView>()
    private var currentIndex = -1
    private val web: WebView get() = allTabs[currentIndex]

    private lateinit var urlBar: EditText
    private lateinit var loadingBar: ProgressBar
    private lateinit var webHolder: FrameLayout
    private lateinit var tabsButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val density = resources.displayMetrics.density
        fun px(v: Int) = (v * density).toInt()

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(px(4), px(4), px(4), px(4))
        }

        fun smallButton(label: String, onClick: () -> Unit) = Button(this).apply {
            text = label
            minWidth = 0
            minimumWidth = 0
            setPadding(px(10), 0, px(10), 0)
            setOnClickListener { onClick() }
        }

        urlBar = EditText(this).apply {
            setSingleLine(true)
            hint = "Pesquise ou digite o endereço"
            imeOptions = EditorInfo.IME_ACTION_GO
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setOnEditorActionListener { _, actionId, event ->
                val enter = event != null &&
                    event.keyCode == KeyEvent.KEYCODE_ENTER &&
                    event.action == KeyEvent.ACTION_DOWN
                if (actionId == EditorInfo.IME_ACTION_GO || enter) {
                    load(text.toString())
                    true
                } else {
                    false
                }
            }
        }

        tabsButton = smallButton("[1]") { showTabsDialog() }

        bar.addView(smallButton("<") { if (web.canGoBack()) web.goBack() })
        bar.addView(smallButton(">") { if (web.canGoForward()) web.goForward() })
        bar.addView(
            urlBar,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        bar.addView(smallButton("R") { web.reload() })
        bar.addView(smallButton("Ir") { load(urlBar.text.toString()) })
        bar.addView(tabsButton)

        loadingBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }

        webHolder = FrameLayout(this)

        root.addView(bar)
        root.addView(
            loadingBar,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(3))
        )
        root.addView(
            webHolder,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        setContentView(root)

        newTab()
    }

    private fun createWebView(): WebView {
        return WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    if (url != null && view === allTabs.getOrNull(currentIndex)) {
                        urlBar.setText(url)
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (view !== allTabs.getOrNull(currentIndex)) return
                    loadingBar.progress = newProgress
                    loadingBar.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
                }
            }
        }
    }

    private fun newTab(input: String? = null) {
        val wv = createWebView()
        allTabs.add(wv)
        switchTo(allTabs.size - 1)
        load(input ?: "https://www.google.com")
    }

    private fun switchTo(index: Int) {
        currentIndex = index
        webHolder.removeAllViews()
        webHolder.addView(
            allTabs[index],
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        urlBar.setText(allTabs[index].url ?: "")
        loadingBar.visibility = View.GONE
        tabsButton.text = "[" + allTabs.size + "]"
    }

    private fun closeCurrentTab() {
        if (allTabs.size == 1) {
            load("https://www.google.com")
            return
        }
        val old = allTabs.removeAt(currentIndex)
        webHolder.removeAllViews()
        old.destroy()
        switchTo(minOf(currentIndex, allTabs.size - 1))
    }

    private fun showTabsDialog() {
        val names = allTabs.mapIndexed { i, t ->
            val title = t.title
            val name = if (!title.isNullOrBlank()) title else (t.url ?: "Nova aba")
            val mark = if (i == currentIndex) "● " else ""
            mark + (i + 1) + ". " + name
        }
        val items = (names + listOf("+ Nova aba", "x Fechar aba atual")).toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Abas")
            .setItems(items) { _, which ->
                when {
                    which < allTabs.size -> switchTo(which)
                    which == allTabs.size -> newTab()
                    else -> closeCurrentTab()
                }
            }
            .show()
    }

    private fun load(input: String) {
        val t = input.trim()
        if (t.isEmpty()) return
        val url = when {
            t.startsWith("http://") || t.startsWith("https://") -> t
            t.contains(" ") || !t.contains(".") ->
                "https://www.google.com/search?q=" + Uri.encode(t)
            else -> "https://$t"
        }
        web.loadUrl(url)
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(urlBar.windowToken, 0)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        when {
            web.canGoBack() -> web.goBack()
            allTabs.size > 1 -> closeCurrentTab()
            else -> super.onBackPressed()
        }
    }
}
