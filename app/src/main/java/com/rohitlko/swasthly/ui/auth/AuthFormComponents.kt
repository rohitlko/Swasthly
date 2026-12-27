package com.rohitlko.swasthly.ui.auth

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.HabitDay
import com.rohitlko.swasthly.ui.components.TickMark
import com.rohitlko.swasthly.ui.components.shakeWhen

@Composable
fun EmailField(
    value: String,
    onValueChange: (String) -> Unit,
    @StringRes error: Int?,
    enabled: Boolean,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(R.string.email_label)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_mail), contentDescription = null) },
        supportingText = error?.let { { Text(stringResource(it)) } },
        isError = error != null,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Email,
            imeAction = imeAction,
        ),
        keyboardActions = if (imeAction == ImeAction.Done) KeyboardActions(onDone = { onDone() }) else KeyboardActions.Default,
        modifier = Modifier
            .shakeWhen(error != null)
            .fillMaxWidth()
            .semantics { contentType = ContentType.EmailAddress },
    )
}

@Composable
fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    @StringRes label: Int,
    @StringRes error: Int?,
    enabled: Boolean,
    contentType: ContentType,
    imeAction: ImeAction,
    @StringRes hint: Int? = null,
    /** A rule for a new password, and whether it is met. */
    @StringRes rule: Int? = null,
    isRuleMet: Boolean = false,
    onDone: () -> Unit = {},
) {
    var visible by remember { mutableStateOf(false) }
    val fieldType = contentType

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(label)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_lock), contentDescription = null) },
        supportingText = when {
            error != null -> { { Text(stringResource(error)) } }
            rule != null -> { { Rule(rule, isRuleMet) } }
            hint != null -> { { Text(stringResource(hint)) } }
            else -> null
        },
        isError = error != null,
        enabled = enabled,
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton({ visible = !visible }) {
                Icon(
                    painterResource(if (visible) R.drawable.ic_eye_off else R.drawable.ic_eye),
                    stringResource(if (visible) R.string.hide_password else R.string.show_password),
                )
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier
            .shakeWhen(error != null)
            .fillMaxWidth()
            .semantics { this.contentType = fieldType },
    )
}

@Composable
fun FormError(@StringRes error: Int?) {
    if (error == null) return
    Text(
        text = stringResource(error),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
fun SubmitButton(
    @StringRes text: Int,
    isLoading: Boolean,
    enabled: Boolean = !isLoading,
    onClick: () -> Unit,
) = SubmitButton(stringResource(text), isLoading, enabled, onClick)

@Composable
fun SubmitButton(text: String, isLoading: Boolean, enabled: Boolean = !isLoading, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Text(text, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun GoogleButton(isLoading: Boolean, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Image(painterResource(R.drawable.ic_google), contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.google_button),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** Between logging in with email and with Google. */
@Composable
fun OrLine() = Row(
    Modifier.padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    HorizontalDivider(Modifier.weight(1f))
    Text(stringResource(R.string.auth_or), color = MaterialTheme.colorScheme.onSurfaceVariant)
    HorizontalDivider(Modifier.weight(1f))
}

/** A rule for the password, with a tick as soon as it's met. */
@Composable
private fun Rule(@StringRes text: Int, isMet: Boolean) {
    val name = stringResource(text)
    val spoken = if (isMet) stringResource(R.string.auth_rule_met, name) else name
    Row(
        Modifier
            .padding(top = 2.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TickMark(if (isMet) HabitDay.Done else HabitDay.Missed, Modifier.size(16.dp))
        Text(name)
    }
}

/** [part] of the text stands out, for example the email address. */
internal fun boldPart(text: String, part: String): AnnotatedString = buildAnnotatedString {
    append(text)
    val start = text.indexOf(part)
    if (start >= 0 && part.isNotEmpty()) addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, start + part.length)
}
