package com.rohitlko.swasthly.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.data.account.DeletionState
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.food.barcodeKey
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.Workout
import com.rohitlko.swasthly.ui.account.ConsentScreen
import com.rohitlko.swasthly.ui.account.DeleteAccountScreen
import com.rohitlko.swasthly.ui.account.PrivacyScreen
import com.rohitlko.swasthly.ui.account.WithAccountDeletion
import com.rohitlko.swasthly.ui.auth.EmailConfirmedScreen
import com.rohitlko.swasthly.ui.auth.LoginScreen
import com.rohitlko.swasthly.ui.auth.ResetPasswordScreen
import com.rohitlko.swasthly.ui.auth.SignUpScreen
import com.rohitlko.swasthly.ui.auth.VerifyEmailScreen
import com.rohitlko.swasthly.ui.food.FOOD_DIARY
import com.rohitlko.swasthly.ui.food.MealsSection
import com.rohitlko.swasthly.ui.food.PhotoCreditsScreen
import com.rohitlko.swasthly.ui.food.foodScreens
import com.rohitlko.swasthly.ui.food.openFood
import com.rohitlko.swasthly.ui.food.openFoodSearch
import com.rohitlko.swasthly.ui.food.openNutrition
import com.rohitlko.swasthly.ui.food.scanBarcode
import com.rohitlko.swasthly.ui.gym.GYM
import com.rohitlko.swasthly.ui.gym.gymScreens
import com.rohitlko.swasthly.ui.habits.HabitFormScreen
import com.rohitlko.swasthly.ui.habits.HabitStatsScreen
import com.rohitlko.swasthly.ui.habits.HabitsScreen
import com.rohitlko.swasthly.ui.habits.HabitsSection
import com.rohitlko.swasthly.ui.home.AddSheet
import com.rohitlko.swasthly.ui.home.BottomMenu
import com.rohitlko.swasthly.ui.home.CaloriesSection
import com.rohitlko.swasthly.ui.home.HomeScreen
import com.rohitlko.swasthly.ui.home.HomeSearch
import com.rohitlko.swasthly.ui.home.MenuTab
import com.rohitlko.swasthly.ui.home.TilesSection
import com.rohitlko.swasthly.ui.profile.ProfileFormScreen
import com.rohitlko.swasthly.ui.profile.ProfileFormViewModel
import com.rohitlko.swasthly.ui.profile.ProfileLinks
import com.rohitlko.swasthly.ui.profile.ProfilePage
import com.rohitlko.swasthly.ui.profile.ProfileScreen
import com.rohitlko.swasthly.ui.progress.ProgressLinks
import com.rohitlko.swasthly.ui.progress.ProgressScreen
import com.rohitlko.swasthly.ui.reminders.RemindersScreen
import com.rohitlko.swasthly.ui.steps.StepsScreen
import com.rohitlko.swasthly.ui.steps.StepsSection
import com.rohitlko.swasthly.ui.water.WaterScreen
import com.rohitlko.swasthly.ui.weight.WeighIn
import com.rohitlko.swasthly.ui.weight.WeightCalendarScreen
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime

private const val LOGIN = "login"
private const val SIGN_UP = "signup"
private const val HOME = "home"
private const val HABITS = "habits"
private const val HABIT_FORM = "habits/form"
private const val HABIT_STATS = "habits/stats"
private const val WATER = "water"
private const val STEPS = "steps"
private const val REMINDERS = "reminders"
private const val PROGRESS = "progress"
private const val DELETE_ACCOUNT = "delete_account"
private const val PRIVACY = "privacy"
private const val PHOTO_CREDITS = "photo_credits"
private const val WEIGHT_CALENDAR = "weight_calendar"
private const val PROFILE = "profile"
private const val EDIT_PROFILE = "edit_profile"
private const val EDIT_PROFILE_PAGE = "$EDIT_PROFILE/{page}"
private const val RESET_PASSWORD = "reset_password"

/** The pages of the bottom menu. Everything else opens on top, without the menu. */
private val TABS = mapOf(HOME to MenuTab.Home, FOOD_DIARY to MenuTab.Diary, GYM to MenuTab.Gym, PROGRESS to MenuTab.Progress)

/** Every tab lies right on Home, so back always leads there. */
private fun NavController.openTab(tab: MenuTab) {
    popBackStack(HOME, inclusive = false)
    if (tab != MenuTab.Home) navigate(TABS.entries.first { it.value == tab }.key) { launchSingleTop = true }
}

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

    // Set while the email waits to be confirmed, and until the tick for it was shown.
    var showsConfirmed by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (state is SessionState.VerifyEmail) showsConfirmed = true
        if (state is SessionState.LoggedOut) showsConfirmed = false
    }
    val isInside = state !is SessionState.VerifyEmail && state !is SessionState.LoggedOut && state !is SessionState.DeletingAccount
    if (showsConfirmed && isInside) {
        EmailConfirmedScreen { showsConfirmed = false }
        return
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
    val editProfile = { page: ProfilePage -> navController.navigate("$EDIT_PROFILE/$page") { launchSingleTop = true } }
    var isWeighingIn by rememberSaveable { mutableStateOf(false) }
    var isAdding by rememberSaveable { mutableStateOf(false) }
    val page by navController.currentBackStackEntryAsState()
    val tab = TABS[page?.destination?.route ?: HOME]
    Column {
        Box(
            Modifier
                .weight(1f)
                // The menu already keeps clear of the phone's own buttons.
                .then(if (tab != null) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier),
        ) {
            Pages(session, navController, onLogOut, openReminders, openCalendar, editProfile)
        }
        if (tab != null) BottomMenu(tab, isAdding, onSelect = navController::openTab, onAdd = { isAdding = true })
    }
    // Home is always underneath, so these share its water and weight.
    if (isAdding) {
        val home = remember(page) { navController.getBackStackEntry(HOME) }
        val close = { isAdding = false }
        AddSheet(
            profile = session.profile,
            waterViewModel = hiltViewModel(home),
            onAddFood = {
                close()
                navController.openFoodSearch(LocalDate.now(), Meal.suggestedAt(LocalTime.now()))
            },
            onScanned = {
                close()
                navController.openFood(LocalDate.now(), Meal.suggestedAt(LocalTime.now()), barcodeKey(it))
            },
            onWeighIn = {
                close()
                isWeighingIn = true
            },
            onClose = close,
        )
    }
    if (isWeighingIn) {
        val home = remember(page) { navController.getBackStackEntry(HOME) }
        WeighIn(session.profile, onClose = { isWeighingIn = false }, viewModel = hiltViewModel(home))
    }
    // After the NavHost, so there is something to navigate in.
    LaunchedEffect(tappedReminder) {
        val kind = tappedReminder ?: return@LaunchedEffect
        val meal = kind.meal
        isAdding = false
        when {
            meal != null -> navController.openFoodSearch(LocalDate.now(), meal)
            kind == ReminderKind.Workout -> navController.openTab(MenuTab.Gym)
            kind == ReminderKind.Habits -> navController.navigate(HABITS) { launchSingleTop = true }
            else -> {
                navController.openTab(MenuTab.Home)
                isWeighingIn = kind == ReminderKind.Weight
            }
        }
        onReminderOpened()
    }
}

@Composable
private fun Pages(
    session: SessionState.Ready,
    navController: NavHostController,
    onLogOut: () -> Unit,
    openReminders: () -> Unit,
    openCalendar: () -> Unit,
    editProfile: (ProfilePage) -> Unit,
) {
    NavHost(navController = navController, startDestination = HOME) {
        composable(REMINDERS) {
            RemindersScreen(onBack = { navController.popBackStack(REMINDERS, inclusive = true) })
        }
        composable(HOME) {
            HomeScreen(
                firstName = session.profile.firstName,
                onOpenProfile = { navController.navigate(PROFILE) { launchSingleTop = true } },
                cards = homeCards(session.profile, navController, openCalendar),
            )
        }
        composable(PROFILE) {
            ProfileScreen(
                email = session.user.email,
                profile = session.profile,
                links = ProfileLinks(
                    onEdit = editProfile,
                    onWater = { navController.navigate(WATER) { launchSingleTop = true } },
                    onSteps = { navController.navigate(STEPS) { launchSingleTop = true } },
                    onReminders = openReminders,
                    onPrivacy = { navController.navigate(PRIVACY) { launchSingleTop = true } },
                    onPhotoCredits = { navController.navigate(PHOTO_CREDITS) { launchSingleTop = true } },
                    onDeleteAccount = { navController.navigate(DELETE_ACCOUNT) { launchSingleTop = true } },
                    onLogOut = onLogOut,
                    onBack = { navController.popBackStack(PROFILE, inclusive = true) },
                ),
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
        composable(STEPS) {
            StepsScreen(onBack = { navController.popBackStack(STEPS, inclusive = true) })
        }
        composable(PHOTO_CREDITS) {
            PhotoCreditsScreen(onBack = { navController.popBackStack(PHOTO_CREDITS, inclusive = true) })
        }
        composable(PRIVACY) {
            PrivacyScreen(
                onDeleteAccount = { navController.backOrOpen(DELETE_ACCOUNT) },
                onBack = { navController.popBackStack(PRIVACY, inclusive = true) },
            )
        }
        composable(DELETE_ACCOUNT) {
            DeleteAccountScreen(
                userId = session.user.id,
                onBack = { navController.popBackStack(DELETE_ACCOUNT, inclusive = true) },
                onDownload = { navController.backOrOpen(PRIVACY) },
            )
        }
        composable(PROGRESS) {
            ProgressScreen(
                profile = session.profile,
                links = ProgressLinks(
                    onWeight = openCalendar,
                    onFood = { navController.openTab(MenuTab.Diary) },
                    onGym = { navController.openTab(MenuTab.Gym) },
                    onWater = { navController.navigate(WATER) { launchSingleTop = true } },
                    onHabits = { navController.navigate(HABITS) { launchSingleTop = true } },
                    onSteps = { navController.navigate(STEPS) { launchSingleTop = true } },
                ),
                onBack = null,
            )
        }
        composable(WEIGHT_CALENDAR) {
            WeightCalendarScreen(
                profile = session.profile,
                onOpenReminders = openReminders,
                // Reaching the target asks for a new goal.
                onEditProfile = { editProfile(ProfilePage.Goal) },
                onBack = { navController.popBackStack(WEIGHT_CALENDAR, inclusive = true) },
            )
        }
        foodScreens(navController, session.profile)
        gymScreens(navController, session.profile.units)
        composable(EDIT_PROFILE_PAGE) { entry ->
            val page = ProfilePage.entries.find { it.name == entry.arguments?.getString("page") }
            val newViewModel: ProfileFormViewModel = hiltViewModel()
            val formViewModel = remember(newViewModel) { newViewModel.apply { load(session.profile, page) } }
            val close: () -> Unit = { navController.popBackStack(EDIT_PROFILE_PAGE, inclusive = true) }
            ProfileFormScreen(
                userId = session.user.id,
                viewModel = formViewModel,
                exitText = R.string.cancel,
                onExit = close,
                onSaved = close,
            )
        }
    }
}

/** Home from top to bottom. */
private fun homeCards(
    profile: Profile,
    navController: NavController,
    openWeight: () -> Unit,
): List<@Composable () -> Unit> {
    val openHabits = { navController.navigate(HABITS) { launchSingleTop = true } }
    return listOf(
        { CaloriesSection(profile, onOpenNutrition = navController::openNutrition) },
        {
            val context = LocalContext.current
            var scanError by remember { mutableStateOf<Int?>(null) }
            HomeSearch(
                onOpen = { navController.openFoodSearch(LocalDate.now(), Meal.suggestedAt(LocalTime.now())) },
                onScan = {
                    scanError = null
                    scanBarcode(
                        context,
                        { navController.openFood(LocalDate.now(), Meal.suggestedAt(LocalTime.now()), barcodeKey(it)) },
                        { scanError = it },
                    )
                },
                scanError = scanError,
            )
        },
        {
            // Together, because steps may not be there at all.
            Column {
                StepsSection(onOpen = { navController.navigate(STEPS) { launchSingleTop = true } })
                TilesSection(
                    profile = profile,
                    onOpenWater = { navController.navigate(WATER) { launchSingleTop = true } },
                    onOpenHabits = openHabits,
                    onOpenGym = { navController.openTab(MenuTab.Gym) },
                    onOpenWeight = openWeight,
                )
            }
        },
        {
            MealsSection(
                onAddFood = navController::openFoodSearch,
                onOpenDiary = { navController.openTab(MenuTab.Diary) },
            )
        },
        { HabitsSection(onOpenHabits = openHabits) },
    )
}

@Composable
private fun LoggedOutNavigation() {
    val navController = rememberNavController()
    // Later pages come from the right, and coming back goes the other way.
    NavHost(
        navController = navController,
        startDestination = LOGIN,
        enterTransition = { slideInHorizontally(tween(350)) { it } },
        exitTransition = { slideOutHorizontally(tween(350)) { -it } },
        popEnterTransition = { slideInHorizontally(tween(350)) { -it } },
        popExitTransition = { slideOutHorizontally(tween(350)) { it } },
    ) {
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

/** For two pages that lead to each other, so they don't pile up. */
private fun NavHostController.backOrOpen(route: String) {
    if (!popBackStack(route, inclusive = false)) navigate(route) { launchSingleTop = true }
}
