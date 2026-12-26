package com.rohitlko.swasthly.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.ui.auth.LoginScreen
import com.rohitlko.swasthly.ui.auth.ResetPasswordScreen
import com.rohitlko.swasthly.ui.auth.SignUpScreen
import com.rohitlko.swasthly.ui.auth.VerifyEmailScreen
import com.rohitlko.swasthly.ui.food.FOOD_DIARY
import com.rohitlko.swasthly.ui.food.FoodSection
import com.rohitlko.swasthly.ui.food.foodScreens
import com.rohitlko.swasthly.ui.food.openFoodSearch
import com.rohitlko.swasthly.ui.gym.GYM
import com.rohitlko.swasthly.ui.gym.GymSection
import com.rohitlko.swasthly.ui.gym.gymScreens
import com.rohitlko.swasthly.ui.habits.HabitsScreen
import com.rohitlko.swasthly.ui.habits.HabitsSection
import com.rohitlko.swasthly.ui.home.CaloriesSection
import com.rohitlko.swasthly.ui.home.HomeScreen
import com.rohitlko.swasthly.ui.profile.ProfileFormScreen
import com.rohitlko.swasthly.ui.profile.ProfileFormViewModel
import com.rohitlko.swasthly.ui.water.WaterSection

private const val LOGIN = "login"
private const val SIGN_UP = "signup"
private const val HOME = "home"
private const val HABITS = "habits"
private const val EDIT_PROFILE = "edit_profile"
private const val RESET_PASSWORD = "reset_password"

@Composable
fun SwasthlyApp(viewModel: SessionViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    when (val current = state) {
        SessionState.LoggedOut -> LoggedOutNavigation()
        is SessionState.VerifyEmail ->
            VerifyEmailScreen(user = current.user, onLogOut = viewModel::logOut)
        SessionState.LoadingProfile -> LoadingScreen()
        is SessionState.ProfileUnavailable -> ProfileUnavailableScreen(
            isOffline = current.isOffline,
            onRetry = viewModel::retry,
            onLogOut = viewModel::logOut,
        )
        is SessionState.NeedsProfile -> ProfileFormScreen(
            userId = current.user.id,
            // One per account, so nobody sees what another person typed.
            viewModel = hiltViewModel(key = "profile-${current.user.id}"),
            exitText = R.string.logout_button,
            onExit = viewModel::logOut,
        )
        is SessionState.Ready -> LoggedInNavigation(current, onLogOut = viewModel::logOut)
    }
}

@Composable
private fun LoggedInNavigation(session: SessionState.Ready, onLogOut: () -> Unit) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = HOME) {
        composable(HOME) {
            HomeScreen(
                email = session.user.email,
                profile = session.profile,
                onEditProfile = { navController.navigate(EDIT_PROFILE) { launchSingleTop = true } },
                onLogOut = onLogOut,
                cards = {
                    CaloriesSection(
                        profile = session.profile,
                        onAddFood = { day, meal -> navController.openFoodSearch(day, meal) },
                        onOpenGym = { navController.navigate(GYM) { launchSingleTop = true } },
                    )
                    FoodSection(
                        onAddFood = { day, meal -> navController.openFoodSearch(day, meal) },
                        onOpenDiary = { navController.navigate(FOOD_DIARY) { launchSingleTop = true } },
                    )
                    GymSection(onOpen = { navController.navigate(GYM) { launchSingleTop = true } })
                    HabitsSection(
                        onOpenHabits = { navController.navigate(HABITS) { launchSingleTop = true } },
                    )
                    WaterSection(session.profile)
                },
            )
        }
        composable(HABITS) {
            HabitsScreen(onBack = { navController.popBackStack(HOME, inclusive = false) })
        }
        foodScreens(navController)
        gymScreens(navController, session.profile.units)
        composable(EDIT_PROFILE) {
            val newViewModel: ProfileFormViewModel = hiltViewModel()
            val formViewModel = remember(newViewModel) { newViewModel.apply { load(session.profile) } }
            val goHome: () -> Unit = { navController.popBackStack(HOME, inclusive = false) }
            ProfileFormScreen(
                userId = session.user.id,
                viewModel = formViewModel,
                exitText = R.string.cancel,
                onExit = goHome,
                onSaved = goHome,
            )
        }
    }
}

@Composable
private fun LoggedOutNavigation() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = LOGIN) {
        composable(LOGIN) {
            LoginScreen(
                onGoToSignUp = { navController.navigate(SIGN_UP) { launchSingleTop = true } },
                onForgotPassword = { navController.navigate(RESET_PASSWORD) { launchSingleTop = true } },
            )
        }
        composable(SIGN_UP) {
            SignUpScreen(
                onGoToLogin = { navController.popBackStack(LOGIN, inclusive = false) },
            )
        }
        composable(RESET_PASSWORD) {
            ResetPasswordScreen(
                onGoToLogin = { navController.popBackStack(LOGIN, inclusive = false) },
            )
        }
    }
}
