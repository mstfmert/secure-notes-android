package io.github.mstfmert.securenotes.data

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface SettingsRepository {
    /** Name shown to nearby devices. Not secret, but never leaves the device except in a handshake. */
    val displayName: StateFlow<String>
    /** When true the app sets FLAG_SECURE: no screenshots, no previews in Recents. */
    val screenSecurity: StateFlow<Boolean>
    fun setDisplayName(name: String)
    fun setScreenSecurity(enabled: Boolean)
}

class SharedPrefsSettingsRepository(context: Context) : SettingsRepository {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _displayName = MutableStateFlow(prefs.getString(KEY_NAME, null) ?: Build.MODEL ?: "Android")
    override val displayName: StateFlow<String> = _displayName.asStateFlow()

    private val _screenSecurity = MutableStateFlow(prefs.getBoolean(KEY_SCREEN_SECURITY, true))
    override val screenSecurity: StateFlow<Boolean> = _screenSecurity.asStateFlow()

    override fun setDisplayName(name: String) {
        val clean = name.trim().take(MAX_NAME_LENGTH)
        if (clean.isEmpty()) return
        prefs.edit { putString(KEY_NAME, clean) }
        _displayName.value = clean
    }

    override fun setScreenSecurity(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_SCREEN_SECURITY, enabled) }
        _screenSecurity.value = enabled
    }

    companion object {
        const val MAX_NAME_LENGTH = 40
        private const val KEY_NAME = "display_name"
        private const val KEY_SCREEN_SECURITY = "screen_security"
    }
}
