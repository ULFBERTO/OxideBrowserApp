package com.stilted.oxide

import android.webkit.WebView
import java.util.UUID

data class Tab(
    val id: String,
    val webView: WebView,
    var url: String,
    var title: String = "Nueva pestaña"
)

class TabManager {
    private val tabs = mutableListOf<Tab>()

    fun addTab(webView: WebView, url: String): String {
        val id = UUID.randomUUID().toString()
        tabs.add(Tab(id, webView, url))
        return id
    }

    fun removeTab(tabId: String): String? {
        val index = tabs.indexOfFirst { it.id == tabId }
        if (index == -1) return null
        
        tabs[index].webView.destroy()
        tabs.removeAt(index)
        
        return when {
            tabs.isEmpty() -> null
            index >= tabs.size -> tabs.last().id
            else -> tabs[index].id
        }
    }

    fun getTab(tabId: String): Tab? = tabs.find { it.id == tabId }

    fun getAllTabs(): List<Tab> = tabs.toList()

    fun getTabCount(): Int = tabs.size

    fun updateTitle(tabId: String, title: String) {
        tabs.find { it.id == tabId }?.title = title
    }

    fun updateUrl(tabId: String, url: String) {
        tabs.find { it.id == tabId }?.url = url
    }
}
