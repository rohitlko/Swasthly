package com.rohitlko.swasthly.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.compose.rememberNavController
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.account.DeletionState
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.ui.account.ConsentScreen
import com.rohitlko.swasthly.ui.account.DeleteAccountScreen
import com.rohitlko.swasthly.ui.account.PrivacyScreen
import com.rohitlko.swasthly.ui.account.WithAccountDeletion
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
import com.rohitlko.swasthly.ui.habits.HabitFormScreen
import com.rohitlko.swasthly.ui.habits.HabitStatsScreen
import com.rohitlko.swasthly.ui.habits.HabitsScreen
import com.rohitlko.swasthly.ui.habits.HabitsSection
import com.rohitlko.swasthly.ui.home.CaloriesSection
import com.rohitlko.swasthly.ui.home.HomeScreen
import com.rohitlko.swasthly.ui.profile.ProfileFormScreen
import com.rohitlko.swasthly.ui.profile.ProfileFormViewModel
import com.rohitlko.swasthly.ui.progress.ProgressScreen
import com.rohitlko.swasthly.ui.reminders.RemindersScreen
import com.rohitlko.swasthly.ui.water.WaterScreen
import com.rohitlko.swasthly.ui.water.WaterSection
import com.rohitlko.swasthly.ui.weight.WeightCalendarScreen
import com.rohitlko.swasthly.ui.weight.WeightSection
import java.time.LocalDate

private const val LOGIN = "login"
private const val SIGN_UP = "signup"
private const val HOME = "home"
private const val HABITS = "habits"
private const val HABIT_FORM = "habits/form"
private const val HABIT_STATS = "habits/stats"
private const val WATER = "water"
private const val REMINDERS = "reminders"
private const val PROGRESS = "progress"
private const val DELETE_ACCOUNT = "delete_account"
private const val PRIVACY = "privacy"
private const val WEIGHT_CALENDAR = "weight_calendar"
private const val EDIT_PROFILE = "edit_profile"
private const val RESET_PASSWORD = "reset_password"

@Composable
fun SwasthlyApp(
    tappedReminder: ReminderKind?,
    onReminderOpened: () -> Unit,
    viewModel: SessionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val deletion by viewModel.deletion.collectAsStateWithLifecycle()
    if (deletion == DeletionState.Done || deletion == DeletionState.Failed) {
        DeletionResultDialog(isDone = deletion == DeletionState.Done, onClose = viewModel::dismissDeletion)
    }

    when (val current = state) {
        SessionState.LoggedOut -> LoggedOutNavigation()
        is SessionState.VerifyEmail -> WithAccountDeletion(current.user.id) { onDelete ->
            VerifyEmailScreen(user = current.user, onDelete = onDelete, onLogOut = viewModel::logOut)
        }
        SessionState.LoadingProfile -> LoadingScreen()
        SessionState.DeletingAccount -> DeletingAccountScreen()
        is SessionState.NeedsConsent -> WithAccountDeletion(current.user.id) { onDelete ->
            ConsentScreen(current.hasFailed, viewModel::agree, onDelete, viewModel::logOut)
        }
        is SessionState.ProfileUnavailable -> ProfileUnavailableScreen(
            isOffline = current.isOffline,
            onRetry = viewModel::retry,
            onLogOut = viewModel::logOut,
        )
        is SessionState.NeedsProfile -> WithAccountDeletion(current.user.id) { onDelete ->
            ProfileFormScreen(
                userId = current.user.id,
                // One per account, so nobody sees what another person typed.
                viewModel = hiltViewModel(key = "profile-${current.user.id}"),
                exitText = R.string.logout_button,
                onExit = viewModel::logOut,
                onDelete = onDelete,
            )
        }
        is SessionState.Ready -> 
            LoggedInNavigation(current, tappedReminder, onReminderOpened, onLogOut = viewModel::logOut)
    }
}

@Composable
private fun LoggedInNavigation(
    session: SessionState.Ready,
    tappedReminder: ReminderKind?,
    onReminderOpened: () -> Unit,
    onLogOut: () -> Unit,
) {
    val navController = rememberNavController()
    val openReminders = { navController.navigate(REMINDERS) { launchSingleTop = true } }
    val openCalendar = { navController.navigate(WEIGHT_CALENDAR) { launchSingleTop = true } }
    var opensWeighIn by remember { mutableStateOf(false) }
    NavHost(navController = navController, startDestination = HOME) {
        composable(REMINDERS) {
            RemindersScreen(onBack = { navController.popBackStack(REMINDERS, inclusive = true) })
        }
        composable(HOME) {
            HomeScreen(
                email = session.user.email,
                profile = session.profile,
                onEditProfile = { navController.navigate(EDIT_PROFILE) { launchSingleTop = true } },
                onOpenReminders = openReminders,
                onOpenProgress = { navController.navigate(PROGRESS) { launchSingleTop = true } },
                onOpenPrivacy = { navController.navigate(PRIVACY) { launchSingleTop = true } },
                onDeleteAccount = { navController.navigate(DELETE_ACCOUNT) { launchSingleTop = true } },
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
                    WeightSection(
                        profile = session.profile,
                        opensDialog = opensWeighIn,
                        onDialogOpened = { opensWeighIn = false },
                        onOpenCalendar = openCalendar,
                        onOpenReminders = openReminders,
                        onEditProfile = { navController.navigate(EDIT_PROFILE) { launchSingleTop = true } },
                    )
                    HabitsSection(
                        onOpenHabits = { navController.navigate(HABITS) { launchSingleTop = true } },
                    )
                    WaterSection(
                        profile = session.profile,
                        onOpen = { navController.navigate(WATER) { launchSingleTop = true } },
                    )
                },
            )
        }
        composable(HABITS) {
            HabitsScreen(
                onOpenForm = { id ->
                    navController.navigate(HABIT_FORM + id?.let { "?id=$it" }.orEmpty()) { launchSingleTop = true }
                },
                onOpenStats = { navController.navigate("$HABIT_STATS/$it") { launchSingleTop = true } },
                onBack = { navController.popBackStack(HOME, inclusive = false) },
            )
        }
        composable("$HABIT_STATS/{id}") { entry ->
            val habitsPage = remember(entry) { navController.getBackStackEntry(HABITS) }
            val id = entry.arguments?.getString("id").orEmpty()
            HabitStatsScreen(
                habitId = id,
                onEdit = { navController.navigate("$HABIT_FORM?id=$id") { launchSingleTop = true } },
                onBack = { navController.popBackStack(HABITS, inclusive = false) },
                viewModel = hiltViewModel(habitsPage),
            )
        }
        composable("$HABIT_FORM?id={id}", listOf(navArgument("id") { nullable = true })) { entry ->
            val habitsPage = remember(entry) { navController.getBackStackEntry(HABITS) }
            HabitFormScreen(
                habitId = entry.arguments?.getString("id"),
                // Back to the page it was opened from.
                onBack = { navController.popBackStack("$HABIT_FORM?id={id}", inclusive = true) },
                viewModel = hiltViewModel(habitsPage),
            )
        }
        composable(WATER) {
            WaterScreen(session.profile, onBack = { navController.popBackStack(WATER, inclusive = true) })
        }
        composable(PRIVACY) {
            PrivacyScreen(onBack = { navController.popBackStack(PRIVACY, inclusive = true) })
        }
        composable(DELETE_ACCOUNT) {
            DeleteAccountScreen(
                userId = session.user.id,
                onBack = { navController.popBackStack(DELETE_ACCOUNT, inclusive = true) },
            )
        }
        composable(PROGRESS) {
            ProgressScreen(
                profile = session.profile,
                onOpenCalendar = openCalendar,
                onBack = { navController.popBackStack(PROGRESS, inclusive = true) },
            )
        }
        composable(WEIGHT_CALENDAR) {
            WeightCalendarScreen(
                profile = session.profile,
                onBack = { navController.popBackStack(WEIGHT_CALENDAR, inclusive = true) },
            )
        }
        foodScreens(navController, session.profile)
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
    // After the NavHost, so there is something to navigate in.
    LaunchedEffect(tappedReminder) {
        val kind = tappedReminder ?: return@LaunchedEffect
        val meal = kind.meal
        when {
            meal != null -> navController.openFoodSearch(LocalDate.now(), meal)
            kind == ReminderKind.Workout -> navController.navigate(GYM) { launchSingleTop = true }
            kind == ReminderKind.Habits -> navController.navigate(HABITS) { launchSingleTop = true }
            else -> {
                navController.popBackStack(HOME, inclusive = false)
                opensWeighIn = kind == ReminderKind.Weight
            }
        }
        onReminderOpened()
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
