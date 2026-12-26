package com.rohitlko.swasthly.ui.auth

import androidx.annotation.StringRes
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.AuthError

private val EMAIL_PATTERN = Regex("""[^\s@]+@[^\s@]+\.[^\s@]+""")

/** Returns the message to show, or null when the email looks fine. */
@StringRes
internal fun emailError(email: String): Int? =
    R.string.error_email_invalid.takeUnless { EMAIL_PATTERN.matches(email.trim()) }

@StringRes
internal fun AuthError.message(): Int = when (this) {
    AuthError.WrongCredentials -> R.string.error_wrong_credentials
    AuthError.InvalidEmail -> R.string.error_email_invalid
    AuthError.EmailInUse -> R.string.error_email_in_use
    AuthError.WeakPassword -> R.string.error_weak_password
    AuthError.NoInternet -> R.string.error_no_internet
    AuthError.TooManyAttempts -> R.string.error_too_many_attempts
    AuthError.NoGoogleAccount -> R.string.error_no_google_account
    AuthError.OtherGoogleAccount -> R.string.error_other_google_account
    AuthError.Unknown -> R.string.error_unknown
}
