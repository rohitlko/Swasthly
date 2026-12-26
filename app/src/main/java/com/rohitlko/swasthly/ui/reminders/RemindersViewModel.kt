package com.rohitlko.swasthly.ui.reminders

import androidx.lifecycle.ViewModel
import com.rohitlko.swasthly.domain.ReminderSettings
import com.rohitlko.swasthly.reminders.Reminders
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@HiltViewModel
class RemindersViewModel @Inject constructor(private val reminders: Reminders) : ViewModel() {

    private val _settings = MutableStateFlow(reminders.load())
    val settings: StateFlow<ReminderSettings> = _settings.asStateFlow()

    fun change(settings: ReminderSettings) {
        _settings.value = settings
        reminders.save(settings)
    }
}
