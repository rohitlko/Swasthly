package com.rohitlko.swasthly.ui.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rohitlko.swasthly.data.account.AccountData
import com.rohitlko.swasthly.data.account.UserFiles
import com.rohitlko.swasthly.data.account.exportText
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.settings.CrashReports
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

/** First the data is loaded, then the user picks a place, then the file is written. */
enum class Download { Idle, Loading, Loaded, Choosing, Saving, Saved, Failed }

data class PrivacyState(val sendsCrashReports: Boolean, val download: Download = Download.Idle) {
    val isBusy get() = download in setOf(Download.Loading, Download.Loaded, Download.Choosing, Download.Saving)
}

@HiltViewModel
class PrivacyViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val accountData: AccountData,
    private val files: UserFiles,
    private val crashReports: CrashReports,
    private val clock: Clock,
) : ViewModel() {

    var state by mutableStateOf(PrivacyState(crashReports.isOn))
        private set

    /** Only in memory, until it's written. */
    private var text: String? = null

    fun setCrashReports(on: Boolean) {
        crashReports.turn(on)
        state = state.copy(sendsCrashReports = on)
    }

    fun download() {
        val user = authRepository.user.value ?: return
        if (state.isBusy) return
        show(Download.Loading)
        viewModelScope.launch {
            text = accountData.readAll(user.id)?.let { exportText(user.email, clock.instant(), it) }
            show(if (text == null) Download.Failed else Download.Loaded)
        }
    }

    fun onPickerOpened() = show(Download.Choosing)

    /** This phone has no app for picking a place. */
    fun onPickerMissing() {
        text = null
        show(Download.Failed)
    }

    /** No [address] means the user went back. */
    fun onPlacePicked(address: String?) {
        val content = text
        text = null
        if (address == null) return show(Download.Idle)
        show(Download.Saving)
        viewModelScope.launch {
            // Android may have closed the app while the user was choosing. Then the text is gone.
            val isSaved = content != null && files.write(address, content)
            if (!isSaved) files.remove(address)
            show(if (isSaved) Download.Saved else Download.Failed)
        }
    }

    private fun show(download: Download) {
        state = state.copy(download = download)
    }
}
