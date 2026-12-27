package com.rohitlko.swasthly.data.settings

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** The names are saved: never rename one. */
enum class Appearance { System, Light, Dark }

/** Kept on this phone, for everyone who logs in here. */
interface AppearanceSettings {
    val appearance: StateFlow<Appearance>
    fun set(appearance: Appearance)
}

private const val KEY = "appearance"

@Singleton
class PhoneAppearanceSettings @Inject constructor(@ApplicationContext context: Context) : AppearanceSettings {

    private val preferences = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    private val current = MutableStateFlow(
        Appearance.entries.find { it.name == preferences.getString(KEY, null) } ?: Appearance.System,
    )
    override val appearance = current.asStateFlow()

    override fun set(appearance: Appearance) {
        preferences.edit { putString(KEY, appearance.name) }
        current.value = appearance
    }
}
