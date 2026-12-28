package com.rohitlko.swasthly.ui.home

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.rohitlko.swasthly.data.food.FoodEntry
import com.rohitlko.swasthly.data.food.Meal
import com.rohitlko.swasthly.data.habits.Habit
import com.rohitlko.swasthly.data.profile.ActivityLevel
import com.rohitlko.swasthly.data.profile.Goal
import com.rohitlko.swasthly.data.profile.Profile
import com.rohitlko.swasthly.data.profile.Sex
import com.rohitlko.swasthly.data.profile.Units
import com.rohitlko.swasthly.data.settings.Appearance
import com.rohitlko.swasthly.domain.BodyPart
import com.rohitlko.swasthly.domain.CaloriesLeft
import com.rohitlko.swasthly.domain.DayExercise
import com.rohitlko.swasthly.domain.DayPlan
import com.rohitlko.swasthly.domain.HabitStreaks
import com.rohitlko.swasthly.domain.Nutrients
import com.rohitlko.swasthly.domain.PlannedExercise
import com.rohitlko.swasthly.domain.ShownDay
import com.rohitlko.swasthly.domain.WeightEnds
import com.rohitlko.swasthly.domain.WeightEntry
import com.rohitlko.swasthly.domain.calculateCaloriePlan
import com.rohitlko.swasthly.ui.food.DiaryState
import com.rohitlko.swasthly.ui.food.TodaysMeals
import com.rohitlko.swasthly.ui.gym.GymState
import com.rohitlko.swasthly.ui.habits.HabitItem
import com.rohitlko.swasthly.ui.habits.HabitsState
import com.rohitlko.swasthly.ui.profile.ProfileContent
import com.rohitlko.swasthly.ui.profile.ProfileLinks
import com.rohitlko.swasthly.ui.profile.ProfileState
import com.rohitlko.swasthly.ui.profile.texts
import com.rohitlko.swasthly.ui.theme.SwasthlyTheme
import com.rohitlko.swasthly.ui.water.WaterState
import com.rohitlko.swasthly.ui.weight.WeightState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

/** Needs the device set to US English. */
class HomeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val profile = Profile(
        firstName = "Asha",
        birthDate = LocalDate.now().minusYears(36),
        sex = Sex.Female,
        heightCm = 165.0,
        weightKg = 70.0,
        activityLevel = ActivityLevel.Light,
        goal = Goal.Lose,
        targetWeightKg = 62.0,
        weeklyPaceKg = 0.5,
        units = Units.Metric,
    )

    private var settings by mutableStateOf(CalorieSettingsState(isLoading = false, addsBurnt = false))
    private var opened = ""

    private fun show(profile: Profile = this.profile, eaten: Int = 860) = compose.setContent {
        val plan = calculateCaloriePlan(profile, LocalDate.now())
        SwasthlyTheme {
            HomeScreen(
                firstName = profile.firstName,
                onOpenProfile = { opened = "profile" },
                clock = { LocalDateTime.of(2026, 12, 26, 14, 30) },
                cards = listOf {
                    CaloriesCard(
                        today = TodayCalories(
                            calories = CaloriesLeft(plan.target, eaten, 150, settings.addsBurnt == true),
                            eaten = Nutrients(eaten.toDouble(), 41.0, 102.0, 33.0),
                        ),
                        plan = plan,
                        profile = profile,
                        settings = settings,
                        onAddsBurntChange = { settings = settings.copy(addsBurnt = it) },
                        onOpenNutrition = { opened = "nutrition" },
                    )
                },
            )
        }
    }

    @Test
    fun showsWhatIsLeftAndExplainsTheTarget() {
        show()
        listOf("Good afternoon 👋", "Asha", "Saturday, 26 December", "860", "Eaten", "500", "calories left", "1,360", "41 g", "102 g", "33 g").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        compose.onNodeWithText("Target").performClick()
        listOf("1,390", "1,910", "-550", "not medical advice").forEach {
            compose.onNodeWithText(it, substring = true).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("-550").assertDoesNotExist()
        compose.onNodeWithText("41 g").performClick()
        assertEquals("nutrition", opened)
        compose.onNodeWithContentDescription("Profile and account").performClick()
        assertEquals("profile", opened)
    }

    @Test
    fun burntCaloriesCanBeAddedBack() {
        show()
        compose.onNodeWithText("150 burnt · not added").performClick()
        compose.onNodeWithText("already includes regular activity", substring = true).assertExists()
        compose.onNodeWithText("Add burnt calories back").assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("150 burnt · added back").assertIsDisplayed()
        compose.onNodeWithText("650").assertIsDisplayed()
    }

    @Test
    fun eatingMoreIsShownCalmly() {
        show(eaten = 1_500)
        compose.onNodeWithText("140").assertIsDisplayed()
        compose.onNodeWithText("over your target").assertIsDisplayed()
    }

    @Test
    fun explainsTheSafeMinimum() {
        show(profile.copy(weeklyPaceKg = 0.75, units = Units.Imperial))
        compose.onNodeWithText("1,200").assertIsDisplayed()
        compose.onNodeWithText(
            "We don't suggest less than 1,200 calories a day, so expect to lose about 1.3 lb a week.",
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun tilesSayWhatWasDoneTodayAndOpenTheirPages() {
        val today = LocalDate.of(2026, 12, 26)
        fun habit(id: String, isDone: Boolean) =
            HabitItem(Habit(id, id, DayOfWeek.entries.toSet(), emptySet()), HabitStreaks(1, 1), isPlanned = true, isDone)
        val squat = DayExercise(PlannedExercise("repdb:1", "Squat", BodyPart.Legs, 3, 8..12, null, null))
        val plan = DayPlan(today, "w", "Legs", listOf(squat, squat), isSaved = true)
        compose.setContent {
            SwasthlyTheme {
                HomeTiles(
                    WaterState(ShownDay(today), isLoading = false, totalMl = 1_250),
                    HabitsState(ShownDay(today), isLoading = false, habits = listOf(habit("a", true), habit("b", false))),
                    GymState(today, isLoading = false, plans = mapOf(today to plan)),
                    WeightState(today, isLoading = false, listOf(WeightEntry(today.minusDays(1), 69.4))),
                    profile.copy(weightKg = 70.0),
                    { opened = "water" }, { opened = "habits" }, { opened = "gym" }, { opened = "weight" },
                )
            }
        }
        for ((page, texts) in mapOf(
            "water" to listOf("Water", "1,250 ml"), "habits" to listOf("Habits", "1 of 2", "done"),
            "gym" to listOf("Workout", "Legs", "0 of 2 done"), "weight" to listOf("Weight", "69.4 kg", "Fri, 25 Dec"),
        )) {
            texts.forEach { compose.onNodeWithText(it).assertIsDisplayed() }
            compose.onNodeWithText(texts[0]).performClick()
            assertEquals(page, opened)
        }
    }

    @Test
    fun mealsShowTheirFoodAndEmptyOnesCanBeFilled() {
        val day = LocalDate.of(2026, 12, 26)
        fun food(id: String, name: String, calories: Double) =
            FoodEntry(id, day, Meal.Lunch, "usda:$id", name, null, 100.0, 100.0, Nutrients(calories, 1.0, 1.0, 1.0), 0)
        val state = DiaryState(day, isLoading = false, listOf(food("1", "Rice, white, cooked", 200.0), food("2", "Dal", 150.0)))
        compose.setContent {
            SwasthlyTheme { TodaysMeals(state, onAddFood = { opened = it.key }, onOpenDiary = { opened = "diary" }) }
        }
        compose.onNodeWithText("350 calories").assertIsDisplayed()
        compose.onNodeWithText("Rice, Dal").performClick()
        assertEquals("diary", opened)
        compose.onNodeWithContentDescription("Add to Lunch").performClick()
        assertEquals(Meal.Lunch.key, opened)
        compose.onNodeWithText("Add to Dinner").performClick()
        assertEquals(Meal.Dinner.key, opened)
    }

    @Test
    fun theMenuShowsWhereYouAre() {
        var tab by mutableStateOf(MenuTab.Home)
        compose.setContent {
            SwasthlyTheme { BottomMenu(tab, isAdding = false, onSelect = { tab = it }, onAdd = { opened = "add" }) }
        }
        compose.onNodeWithText("Home").assertIsSelected()
        listOf("Diary", "Gym", "Progress").forEach { compose.onNodeWithText(it).performClick().assertIsSelected() }
        compose.onNodeWithText("Home").assertIsNotSelected()
        compose.onNodeWithContentDescription("Add something").performClick()
        assertEquals("add", opened)
    }

    @Test
    fun theAddWindowAddsDrinksRightAway() {
        var water by mutableStateOf(WaterState(ShownDay(LocalDate.of(2026, 12, 26)), isLoading = false, totalMl = 500, customGoalMl = 2_000))
        compose.setContent {
            SwasthlyTheme {
                AddContent(
                    water, profile, { opened = "food" }, { opened = "scan" }, null, { opened = "weight" },
                    onDrink = { water = water.copy(totalMl = water.totalMl!! + it) },
                )
            }
        }
        compose.onNodeWithText("+250 ml").performClick()
        compose.onNodeWithText("750 of 2,000 ml").assertIsDisplayed()
        for ((text, page) in listOf("Food" to "food", "Scan" to "scan", "Weight" to "weight")) {
            compose.onNodeWithText(text).performClick()
            assertEquals(page, opened)
        }
    }

    @Test
    fun theProfilePageHasTheAccount() {
        val today = LocalDate.of(2026, 12, 27)
        var appearance by mutableStateOf(Appearance.System)
        var units = profile.units
        val links = ProfileLinks(
            { opened = it.name }, { opened = "water" }, { opened = "steps" }, { opened = "reminders" }, { opened = "privacy" },
            { opened = "photos" }, { opened = "delete" }, { opened = "log out" }, { opened = "back" },
        )
        val weights = WeightEnds(WeightEntry(today.minusDays(20), 72.0), WeightEntry(today, 70.0))
        compose.setContent {
            SwasthlyTheme {
                ProfileContent(ProfileState(today, weights, appearance, hasSteps = true), "asha@example.com", profile, links, { appearance = it }, { units = it })
            }
        }
        listOf("Asha", "asha@example.com", "8 kg to go", "72 kg", "62 kg").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        for ((text, page) in listOf(
            "Height" to "Body", "Age" to "AboutYou", "Activity" to "Goal", "Name, birthday and sex" to "AboutYou",
            "Height and weight" to "Body", "Goal and activity" to "Goal", "Water goal" to "water", "Steps" to "steps", "Reminders" to "reminders",
            "Privacy and data" to "privacy", "Photo credits" to "photos", "Delete account" to "delete",
        )) {
            compose.onNodeWithText(text).performScrollTo().performClick()
            assertEquals(page, opened)
        }
        compose.onNodeWithText("Appearance").performScrollTo().performClick()
        compose.onNodeWithText("Dark").performClick()
        assertEquals(Appearance.Dark, appearance)
        compose.onNodeWithText("Units").performScrollTo().performClick()
        compose.onNodeWithText("ft and lb").performClick()
        assertEquals(Units.Imperial, units)
        compose.onNodeWithText("Calorie target").performScrollTo().performClick()
        compose.onNodeWithText("OK").performClick()
        // One wrong tap doesn't log out.
        compose.onNodeWithText("Log out").performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals("delete", opened)
        compose.onNodeWithText("Log out").performClick()
        compose.onNode(hasText("Log out") and hasAnyAncestor(isDialog())).performClick()
        assertEquals("log out", opened)
    }
}
