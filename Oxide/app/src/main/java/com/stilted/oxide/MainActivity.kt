package com.stilted.oxide

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.stilted.oxide.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val tabManager = TabManager()
    private var currentTabId: String? = null
    
    companion object {
        const val HOME_URL = "https://oxide-browser.vercel.app/"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
        createNewTab(HOME_URL)
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent?.data?.toString()?.let { url ->
            if (url.startsWith("http://") || url.startsWith("https://")) {
                getCurrentWebView()?.loadUrl(url) ?: createNewTab(url)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupUI() {
        // Barra de URL
        binding.urlInput.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_GO ||
                (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)) {
                navigateToUrl(binding.urlInput.text.toString())
                true
            } else false
        }

        // Botones de navegación
        binding.btnBack.setOnClickListener { getCurrentWebView()?.goBack() }
        binding.btnForward.setOnClickListener { getCurrentWebView()?.goForward() }
        binding.btnRefresh.setOnClickListener { getCurrentWebView()?.reload() }
        binding.btnNewTab.setOnClickListener { createNewTab(HOME_URL) }
        binding.btnHome.setOnClickListener { getCurrentWebView()?.loadUrl(HOME_URL) }

        // Swipe to refresh
        binding.swipeRefresh.setOnRefreshListener {
            getCurrentWebView()?.reload()
        }
    }

    private fun createNewTab(url: String): String {
        val webView = createWebView()
        val tabId = tabManager.addTab(webView, url)
        switchToTab(tabId)
        webView.loadUrl(url)
        updateTabsUI()
        return tabId
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(): WebView {
        return WebView(this).apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                loadWithOverviewMode = true
                useWideViewPort = true
                setSupportMultipleWindows(true)
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                cacheMode = WebSettings.LOAD_DEFAULT
                userAgentString = settings.userAgentString.replace("; wv", "")
            }

            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    binding.progressBar.visibility = View.VISIBLE
                    url?.let { binding.urlInput.setText(it) }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    binding.progressBar.visibility = View.GONE
                    binding.swipeRefresh.isRefreshing = false
                    updateNavigationButtons()
                    updateTabsUI()
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url?.toString() ?: return false
                    return if (url.startsWith("http://") || url.startsWith("https://")) {
                        false
                    } else {
                        try {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        } catch (e: Exception) {
                            Toast.makeText(this@MainActivity, "No se puede abrir: $url", Toast.LENGTH_SHORT).show()
                        }
                        true
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    binding.progressBar.progress = newProgress
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    currentTabId?.let { tabManager.updateTitle(it, title ?: "Nueva pestaña") }
                    updateTabsUI()
                }

                override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean {
                    val newWebView = createWebView()
                    val transport = resultMsg?.obj as? WebView.WebViewTransport
                    transport?.webView = newWebView
                    resultMsg?.sendToTarget()
                    val tabId = tabManager.addTab(newWebView, "about:blank")
                    switchToTab(tabId)
                    updateTabsUI()
                    return true
                }
            }
        }
    }


    private fun switchToTab(tabId: String) {
        currentTabId?.let { tabManager.getTab(it)?.webView?.visibility = View.GONE }
        currentTabId = tabId
        tabManager.getTab(tabId)?.let { tab ->
            binding.webViewContainer.removeAllViews()
            tab.webView.visibility = View.VISIBLE
            binding.webViewContainer.addView(tab.webView)
            binding.urlInput.setText(tab.webView.url ?: tab.url)
            updateNavigationButtons()
        }
    }

    private fun closeTab(tabId: String) {
        if (tabManager.getTabCount() <= 1) {
            Toast.makeText(this, "No puedes cerrar la última pestaña", Toast.LENGTH_SHORT).show()
            return
        }
        val nextTabId = tabManager.removeTab(tabId)
        nextTabId?.let { switchToTab(it) }
        updateTabsUI()
    }

    private fun navigateToUrl(input: String) {
        val url = normalizeUrl(input)
        getCurrentWebView()?.loadUrl(url)
    }

    private fun normalizeUrl(input: String): String {
        val trimmed = input.trim()
        return when {
            trimmed.isEmpty() -> HOME_URL
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${Uri.encode(trimmed)}"
        }
    }

    private fun getCurrentWebView(): WebView? = currentTabId?.let { tabManager.getTab(it)?.webView }

    private fun updateNavigationButtons() {
        getCurrentWebView()?.let { webView ->
            binding.btnBack.isEnabled = webView.canGoBack()
            binding.btnForward.isEnabled = webView.canGoForward()
            binding.btnBack.alpha = if (webView.canGoBack()) 1f else 0.5f
            binding.btnForward.alpha = if (webView.canGoForward()) 1f else 0.5f
        }
    }

    private fun updateTabsUI() {
        binding.tabsContainer.removeAllViews()
        tabManager.getAllTabs().forEach { tab ->
            val tabView = layoutInflater.inflate(R.layout.item_tab, binding.tabsContainer, false)
            val tabTitle = tabView.findViewById<android.widget.TextView>(R.id.tabTitle)
            val tabClose = tabView.findViewById<android.widget.ImageButton>(R.id.tabClose)

            tabTitle.text = tab.title.take(15) + if (tab.title.length > 15) "..." else ""
            tabView.isSelected = tab.id == currentTabId
            tabView.setOnClickListener { switchToTab(tab.id) }
            tabClose.setOnClickListener { closeTab(tab.id) }

            binding.tabsContainer.addView(tabView)
        }
        binding.tabCount.text = tabManager.getTabCount().toString()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        getCurrentWebView()?.let {
            if (it.canGoBack()) {
                it.goBack()
                return
            }
        }
        super.onBackPressed()
    }

    override fun onDestroy() {
        tabManager.getAllTabs().forEach { it.webView.destroy() }
        super.onDestroy()
    }
}
