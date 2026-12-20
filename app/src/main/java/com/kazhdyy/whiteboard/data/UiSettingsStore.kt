package com.kazhdyy.whiteboard.data

import android.content.Context

enum class UiSizePreset(
    val shortLabel: String,
    val label: String,
    val scale: Float,
) {
    COMPACT("S", "Small", 0.85f),
    MEDIUM("M", "Medium", 1.05f),
    LARGE("L", "Large", 1.25f),
    XLARGE("XL", "Smartboard XL", 1.45f),
    ;

    companion object {
        fun fromName(raw: String?): UiSizePreset =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

class UiSettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    fun loadUiSize(): UiSizePreset =
        UiSizePreset.fromName(prefs.getString(KEY_UI_SIZE, UiSizePreset.MEDIUM.name))

    fun saveUiSize(preset: UiSizePreset) {
        prefs.edit().putString(KEY_UI_SIZE, preset.name).apply()
    }

    companion object {
        private const val PREFS_NAME = "kazhdyy_ui_settings"
        private const val KEY_UI_SIZE = "ui_size_preset"
    }
}
