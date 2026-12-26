package com.rohitlko.swasthly.ui.account

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalContext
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
import com.rohitlko.swasthly.ui.components.AppCard
import com.rohitlko.swasthly.ui.components.AppPage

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
    onBack: () -> Unit,
) = AppPage(stringResource(R.string.delete_title), onBack) { innerPadding ->
    val canDelete = state.understands && !state.isBusy
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AppCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.delete_what),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                listOf(
                    R.string.delete_item_profile, R.string.delete_item_food, R.string.delete_item_gym,
                    R.string.delete_item_rest, R.string.delete_item_login,
                ).forEach {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("•")
                        Text(stringResource(it))
                    }
                }
            }
        }
        Text(stringResource(R.string.delete_forever))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(state.understands, enabled = !state.isBusy, role = Role.Checkbox, onValueChange = onUnderstands)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(state.understands, onCheckedChange = null)
            Text(stringResource(R.string.delete_understand), Modifier.weight(1f))
        }
        FormError(state.error)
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
            Button(
                onClick = onDeleteWithPassword,
                enabled = canDelete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
            ) { Text(stringResource(R.string.delete_button)) }
        }
        if (LoginMethod.Google in state.methods) {
            Text(stringResource(R.string.delete_google_hint))
            GoogleButton(isLoading = state.isBusy, enabled = canDelete, onClick = onDeleteWithGoogle)
        }
    }
}
