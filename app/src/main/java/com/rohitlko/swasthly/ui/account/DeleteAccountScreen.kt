package com.rohitlko.swasthly.ui.account

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.auth.LoginMethod
import com.rohitlko.swasthly.ui.auth.FormError
import com.rohitlko.swasthly.ui.auth.GoogleButton
import com.rohitlko.swasthly.ui.auth.PasswordField
import com.rohitlko.swasthly.ui.components.AppPage
import com.rohitlko.swasthly.ui.components.CardShape
import com.rohitlko.swasthly.ui.components.CardTitle
import com.rohitlko.swasthly.ui.components.Entering
import com.rohitlko.swasthly.ui.components.SpacedCard
import com.rohitlko.swasthly.ui.components.shakeWhen
import com.rohitlko.swasthly.ui.theme.DarkTiles
import com.rohitlko.swasthly.ui.theme.LightTiles
import com.rohitlko.swasthly.ui.theme.TileColors
import com.rohitlko.swasthly.ui.theme.isDarkTheme

/** For the screens before the app itself opens: someone can also stop there. */
@Composable
fun WithAccountDeletion(userId: String, content: @Composable (onDelete: () -> Unit) -> Unit) {
    var isDeleting by rememberSaveable(userId) { mutableStateOf(false) }
    if (isDeleting) DeleteAccountScreen(userId, onBack = { isDeleting = false }) else content { isDeleting = true }
}

@Composable
fun DeleteAccountScreen(
    userId: String,
    onBack: () -> Unit,
    /** Null before the app itself opens: there is nothing to download yet. */
    onDownload: (() -> Unit)? = null,
    // One per account, so nothing is kept from another person.
    viewModel: DeleteAccountViewModel = hiltViewModel(key = "delete-$userId"),
) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)
    DeleteAccountContent(
        state = viewModel.state,
        onUnderstands = viewModel::setUnderstands,
        onPassword = viewModel::setPassword,
        onDeleteWithPassword = viewModel::deleteWithPassword,
        onDeleteWithGoogle = { viewModel.deleteWithGoogle(context) },
        onDownload = onDownload,
        onBack = onBack,
    )
}

@Composable
fun DeleteAccountContent(
    state: DeleteAccountState,
    onUnderstands: (Boolean) -> Unit,
    onPassword: (String) -> Unit,
    onDeleteWithPassword: () -> Unit,
    onDeleteWithGoogle: () -> Unit,
    onDownload: (() -> Unit)?,
    onBack: () -> Unit,
) = AppPage(stringResource(R.string.delete_title), onBack) { innerPadding ->
    val canDelete = state.understands && !state.isBusy
    Box(
        Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .widthIn(max = 480.dp)
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Entering(0) { WhatGoes(onDownload.takeUnless { state.isBusy }) }
            Entering(1) { Forever() }
            Entering(2) { Understands(state.understands, enabled = !state.isBusy, onUnderstands) }
            Entering(3) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (state.error != null) Box(Modifier.shakeWhen(true)) { FormError(state.error) }
                    if (LoginMethod.Password in state.methods) {
                        PasswordField(
                            value = state.password,
                            onValueChange = onPassword,
                            label = R.string.password_label,
                            error = state.passwordError,
                            enabled = !state.isBusy,
                            contentType = ContentType.Password,
                            imeAction = ImeAction.Done,
                            hint = R.string.delete_password_hint,
                        )
                        DeleteEverything(canDelete, state.isBusy, onDeleteWithPassword)
                    }
                    if (LoginMethod.Google in state.methods) {
                        Text(stringResource(R.string.delete_google_hint))
                        GoogleButton(isLoading = state.isBusy, enabled = canDelete, onClick = onDeleteWithGoogle)
                    }
                }
            }
        }
    }
}

@Composable
private fun WhatGoes(onDownload: (() -> Unit)?) = SpacedCard {
    val tiles = if (isDarkTheme()) DarkTiles else LightTiles
    val teal = MaterialTheme.colorScheme.run { TileColors(primaryContainer, onPrimaryContainer) }
    CardTitle(R.string.delete_what)
    Item(R.drawable.ic_scale, R.string.delete_item_profile, tiles.weight)
    Item(R.drawable.ic_lunch, R.string.delete_item_food, teal)
    Item(R.drawable.ic_gym, R.string.delete_item_gym, tiles.workout)
    Item(R.drawable.ic_glass, R.string.delete_item_rest, tiles.water)
    Item(R.drawable.ic_person, R.string.delete_item_login, tiles.habits)
    if (onDownload != null) TextButton(onDownload) { Text(stringResource(R.string.delete_copy)) }
}

@Composable
private fun Item(@DrawableRes icon: Int, @StringRes text: Int, colors: TileColors) = Row(
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(
        painterResource(icon),
        contentDescription = null,
        modifier = Modifier
            .size(40.dp)
            .background(colors.background, CircleShape)
            .padding(9.dp),
        tint = colors.content,
    )
    Text(stringResource(text), Modifier.weight(1f))
}

@Composable
private fun Forever() {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(scheme.errorContainer)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides scheme.onErrorContainer) {
            CardTitle(R.string.delete_forever_title)
            Text(stringResource(R.string.delete_forever))
        }
    }
}

@Composable
private fun Understands(isTicked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val border by animateColorAsState(if (isTicked) scheme.error else scheme.outlineVariant, tween(300), label = "border")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .border(if (isTicked) 2.dp else 1.dp, border, CardShape)
            .toggleable(isTicked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(isTicked, onCheckedChange = null, colors = CheckboxDefaults.colors(scheme.error, checkmarkColor = scheme.onError))
        Text(stringResource(R.string.delete_understand), Modifier.weight(1f), fontWeight = FontWeight.Medium)
    }
}

/** Only turns red once it can be pressed. */
@Composable
private fun DeleteEverything(enabled: Boolean, isBusy: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(if (enabled) scheme.error else scheme.surfaceContainerHighest, tween(300), label = "button")
    val content by animateColorAsState(if (enabled) scheme.onError else scheme.onSurfaceVariant, tween(300), label = "text")
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(background, content, background, content),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) {
        if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = content, strokeWidth = 2.dp)
        else Text(stringResource(R.string.delete_button))
    }
}
