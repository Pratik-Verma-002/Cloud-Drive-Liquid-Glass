package com.glarry.filemanager.core.preferences

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small one-time flags that are not part of the theme. */
object AppPreferences {

    private const val PREFS_NAME = "glarry_preferences"
    private const val KEY_ONBOARDED = "onboarding_complete"
    private const val KEY_SHOW_HIDDEN = "show_hidden_files"

    private val _onboarded = MutableStateFlow(false)
    val onboarded: StateFlow<Boolean> = _onboarded.asStateFlow()

    private val _showHiddenFiles = MutableStateFlow(false)
    val showHiddenFiles: StateFlow<Boolean> = _showHiddenFiles.asStateFlow()

    @Volatile
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val store = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = store
            _onboarded.value = store.getBoolean(KEY_ONBOARDED, false)
            _showHiddenFiles.value = store.getBoolean(KEY_SHOW_HIDDEN, false)
        }
    }

    fun completeOnboarding() {
        _onboarded.value = true
        prefs?.edit()?.putBoolean(KEY_ONBOARDED, true)?.apply()
    }

    fun setShowHiddenFiles(show: Boolean) {
        if (_showHiddenFiles.value == show) return
        _showHiddenFiles.value = show
        prefs?.edit()?.putBoolean(KEY_SHOW_HIDDEN, show)?.apply()
    }
}
