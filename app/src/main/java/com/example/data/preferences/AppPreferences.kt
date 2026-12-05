package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.DEFAULT_UNIT_PRICE
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "stockolmo_app_prefs"
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val IS_INITIALIZED = booleanPreferencesKey("is_initialized")
        val UNIT_PRICE = intPreferencesKey("unit_price")
    }

    val isInitialized: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.IS_INITIALIZED] ?: false
    }

    val unitPrice: Flow<Int> = context.dataStore.data.map { prefs ->
        val stored = prefs[Keys.UNIT_PRICE] ?: DEFAULT_UNIT_PRICE
        if (stored > 0) stored else DEFAULT_UNIT_PRICE
    }

    suspend fun ensureInitialized() {
        val prefs = context.dataStore.data.first()
        if (prefs[Keys.IS_INITIALIZED] != true) {
            context.dataStore.edit { mutable ->
                mutable[Keys.IS_INITIALIZED] = true
                if (!mutable.contains(Keys.UNIT_PRICE)) {
                    mutable[Keys.UNIT_PRICE] = DEFAULT_UNIT_PRICE
                }
            }
        }
    }

    suspend fun updateUnitPrice(newPrice: Int) {
        if (newPrice > 0) {
            context.dataStore.edit { prefs ->
                prefs[Keys.UNIT_PRICE] = newPrice
            }
        }
    }
}
