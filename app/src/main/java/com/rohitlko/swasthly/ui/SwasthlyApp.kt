package com.rohitlko.swasthly.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.rohitlko.swasthly.ui.auth.LoginScreen
import com.rohitlko.swasthly.ui.auth.SignUpScreen
import com.rohitlko.swasthly.ui.home.HomeScreen

private const val LOGIN = "login"
private const val SIGN_UP = "signup"

@Composable
fun SwasthlyApp(viewModel: SessionViewModel = hiltViewModel()) {
    val user by viewModel.user.collectAsStateWithLifecycle()

    when (val loggedIn = user) {
        null -> LoggedOutNavigation()
        else -> HomeScreen(email = loggedIn.email, onLogOut = viewModel::logOut)
    }
}

@Composable
private fun LoggedOutNavigation() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = LOGIN) {
        composable(LOGIN) {
            LoginScreen(
                onGoToSignUp = { navController.navigate(SIGN_UP) { launchSingleTop = true } },
            )
        }
        composable(SIGN_UP) {
            SignUpScreen(
                onGoToLogin = { navController.popBackStack(LOGIN, inclusive = false) },
            )
        }
    }
}
