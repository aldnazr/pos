package com.anydev.pos.data

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class ThemeMode(val key: String, val label: String) {
  LIGHT("light", "Light"),
  DARK("dark", "Dark"),
  SYSTEM("system", "System");

  companion object {
    fun fromKey(raw: String?): ThemeMode =
      entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: SYSTEM
  }
}

data class TerminalPreferences(
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val lowStockThreshold: Int = 5,
  val taxRatePercent: Double = 8.0,
  val beepOnScan: Boolean = true,
)

private val Context.terminalPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "tillcraft_terminal_prefs"
)

class TerminalPreferencesStore(context: Context) {
  private val dataStore = context.applicationContext.terminalPrefsDataStore

  val preferencesFlow: Flow<TerminalPreferences> = dataStore.data
    .catch { err ->
      if (err is IOException) {
        emit(emptyPreferences())
      } else {
        throw err
      }
    }
    .map { prefs ->
      TerminalPreferences(
        themeMode = ThemeMode.fromKey(prefs[KEY_THEME_MODE]),
        lowStockThreshold = (prefs[KEY_LOW_STOCK_THRESHOLD] ?: 5).coerceIn(1, 100),
        taxRatePercent = (prefs[KEY_TAX_RATE_PERCENT] ?: 8.0).coerceIn(0.0, 50.0),
        beepOnScan = prefs[KEY_BEEP_ON_SCAN] ?: true,
      )
    }

  suspend fun setThemeMode(mode: ThemeMode) {
    dataStore.edit { prefs ->
      prefs[KEY_THEME_MODE] = mode.key
    }
  }

  suspend fun setLowStockThreshold(units: Int) {
    val clamped = units.coerceIn(1, 100)
    dataStore.edit { prefs ->
      prefs[KEY_LOW_STOCK_THRESHOLD] = clamped
    }
  }

  suspend fun setTaxRatePercent(ratePercent: Double) {
    val clamped = ratePercent.coerceIn(0.0, 50.0)
    dataStore.edit { prefs ->
      prefs[KEY_TAX_RATE_PERCENT] = clamped
    }
  }

  suspend fun setBeepOnScan(enabled: Boolean) {
    dataStore.edit { prefs ->
      prefs[KEY_BEEP_ON_SCAN] = enabled
    }
  }

  private companion object {
    val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    val KEY_LOW_STOCK_THRESHOLD = intPreferencesKey("low_stock_threshold")
    val KEY_TAX_RATE_PERCENT = doublePreferencesKey("tax_rate_percent")
    val KEY_BEEP_ON_SCAN = booleanPreferencesKey("beep_on_scan")
  }
}

object ScanFeedbackPlayer {
  private const val TAG = "ScanFeedbackPlayer"

  fun playMatchBeep() {
    try {
      val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
      toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 140)
      android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
        {
          try {
            toneGen.release()
          } catch (_: Exception) {
          }
        },
        220L,
      )
    } catch (e: Exception) {
      Log.w(TAG, "Unable to play scan beep: ${e.message}")
    }
  }
}
