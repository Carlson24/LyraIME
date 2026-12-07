/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 */
package com.osfans.trime.ui.texteditor

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.osfans.trime.R
import splitties.views.topPadding

class EditorOptionsActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var adapter: FontFallbackAdapter
    private lateinit var touchHelper: androidx.recyclerview.widget.ItemTouchHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_text_editor_options)

        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
        }

        val toolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = getString(R.string.text_editor_editor_options)
        }
        toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                leftMargin = bars.left
                rightMargin = bars.right
            }
            findViewById<View>(R.id.editorToolbar).topPadding = bars.top
            WindowInsetsCompat.CONSUMED
        }

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        setupTabWidth()
        setupFontSize()
        setupFontList()
    }

    override fun onResume() {
        super.onResume()
        refreshFontList()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    private fun setupTabWidth() {
        val tabWidthInput = findViewById<EditText>(R.id.tabWidthInput)
        tabWidthInput.setText(
            prefs.getInt(PREF_TAB_WIDTH, DEFAULT_TAB_WIDTH).toString(),
        )
        tabWidthInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val raw = s?.toString()?.toIntOrNull() ?: return
                val clamped = raw.coerceIn(MIN_TAB_WIDTH, MAX_TAB_WIDTH)
                prefs.edit().putInt(PREF_TAB_WIDTH, clamped).apply()
            }
        })
        tabWidthInput.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                val raw = tabWidthInput.text?.toString()?.toIntOrNull() ?: DEFAULT_TAB_WIDTH
                val clamped = raw.coerceIn(MIN_TAB_WIDTH, MAX_TAB_WIDTH)
                tabWidthInput.setText(clamped.toString())
                prefs.edit().putInt(PREF_TAB_WIDTH, clamped).apply()
            }
        }
    }

    private fun setupFontSize() {
        val fontSizeInput = findViewById<EditText>(R.id.fontSizeInput)
        fontSizeInput.setText(
            prefs.getInt(PREF_FONT_SIZE, DEFAULT_FONT_SIZE).toString(),
        )
        fontSizeInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val raw = s?.toString()?.toIntOrNull() ?: return
                val clamped = raw.coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE)
                prefs.edit().putInt(PREF_FONT_SIZE, clamped).apply()
            }
        })
        fontSizeInput.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                val raw = fontSizeInput.text?.toString()?.toIntOrNull() ?: DEFAULT_FONT_SIZE
                val clamped = raw.coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE)
                fontSizeInput.setText(clamped.toString())
                prefs.edit().putInt(PREF_FONT_SIZE, clamped).apply()
            }
        }
    }

    private fun setupFontList() {
        adapter = FontFallbackAdapter(
            entries = mutableListOf(),
            onChanged = { persistFontOrder() },
            onStartDrag = { holder -> touchHelper.startDrag(holder) },
        )
        findViewById<RecyclerView>(R.id.fontList).apply {
            layoutManager = LinearLayoutManager(this@EditorOptionsActivity)
            adapter = this@EditorOptionsActivity.adapter
        }
        touchHelper = FontFallbackAdapter.makeTouchHelper(adapter) { persistFontOrder() }
        touchHelper.attachToRecyclerView(findViewById(R.id.fontList))
    }

    private fun refreshFontList() {
        val entries = scanFontEntries(prefs.getString(PREF_FONT_FALLBACK, null).orEmpty())
        adapter.replaceAll(entries)
        persistFontOrder()
        updateEmptyHint()
    }

    private fun updateEmptyHint() {
        findViewById<TextView>(R.id.emptyHint).visibility = if (adapter.itemCount == 0) View.VISIBLE else View.GONE
    }

    private fun persistFontOrder() {
        val encoded = encodeFontOrder(adapter.snapshot())
        prefs.edit().putString(PREF_FONT_FALLBACK, encoded).apply()
    }

    companion object {
        const val PREFS_NAME = "text_editor"
        const val PREF_TAB_WIDTH = "tab_width"
        const val PREF_FONT_FALLBACK = "font_fallback_files"

        const val DEFAULT_TAB_WIDTH = 4
        const val MIN_TAB_WIDTH = 1
        const val MAX_TAB_WIDTH = 16

        const val PREF_FONT_SIZE = "font_size"
        const val DEFAULT_FONT_SIZE = 14
        const val MIN_FONT_SIZE = 10
        const val MAX_FONT_SIZE = 24

        private const val DISABLED_PREFIX = '!'

        fun scanFontEntries(raw: String): List<FontEntry> {
            val onDisk = FontLoader.listFontFiles().toMutableSet()
            val ordered = mutableListOf<FontEntry>()
            raw.split(',').forEach { token ->
                val t = token.trim()
                if (t.isEmpty()) return@forEach
                val disabled = t.startsWith(DISABLED_PREFIX)
                val name = if (disabled) t.substring(1) else t
                if (name in onDisk) {
                    ordered.add(FontEntry(name, enabled = !disabled))
                    onDisk.remove(name)
                }
            }
            onDisk.sorted().forEach { ordered.add(FontEntry(it, enabled = false)) }
            return ordered
        }

        fun encodeFontOrder(entries: List<FontEntry>): String = entries.joinToString(",") { if (it.enabled) it.name else "$DISABLED_PREFIX${it.name}" }

        fun enabledFontFiles(raw: String): List<String> = raw.split(',').mapNotNull { token ->
            val t = token.trim()
            when {
                t.isEmpty() -> null
                t.startsWith(DISABLED_PREFIX) -> null
                else -> t
            }
        }
    }
}
