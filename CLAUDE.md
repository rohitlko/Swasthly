# Swasthly

A well-being Android app for public launch on the Play Store.

## Stack
Kotlin, Jetpack Compose, Material 3, MVVM, Hilt, Firebase Auth, Firestore (EU region, offline support), Room for the built-in food list. No Docker.

## Rules
- Work on ONE step only. Do not build anything from later steps.
- Before each step, show a short plan and wait for the user's OK.
- After each step, build, test, tell the user what to check on their phone, then commit to Git.
- Stop after each step. Start the next only when the user says "next".
- Explain choices in simple words.
- Never put secret API keys in the app or in Git.
- Target the API level Play currently requires.

## Steps (strictly one at a time)
Current: step 17c (Play Store) is PAUSED: the user wants to change the app and its look first, and does not want to publish now. Ask what should change, show a plan and wait for the OK. When launch is on again: retake the store pictures, check `store/` texts, forms and the privacy policy against the app, build a new signed file, then continue with Play support answer, test account, upload, Play signing SHA-1 in Firebase, support contact for Open Food Facts, testers, launch.

1. Email login: sign up, log in, log out (include only the setup this needs: Git, Hilt, Firebase, basic theme)
2. Password reset and email verification
3. Google login
4. Profile: weight, height, goal, activity level, with Firestore rules so users only access their own data
5. Daily calorie target from the profile
6. Water tracking
7. Habits and streaks
8. Food search and logging, using built-in USDA foods
9. My Indian dishes and saved meals
10. Barcode scan, using Open Food Facts with credit
11. Gym: weekday workout plan
12. Gym: log sets, reps, weight, rest timer, history, estimated calories burnt
13. Today screen: calories left = target - eaten + burnt, with a setting for adding burnt calories back
14. Reminders and daily weigh-in
15. Progress charts and weight calendar
16. Account and data deletion, web deletion link, privacy policy
17. Final design polish, crash reporting, Play Store closed test and launch

## After launch
Health Connect, home screen widget, Claude meal logging through a server, Home Assistant, paid tier.

## Project notes
- App ID: `com.rohitlko.swasthly` (permanent once published).
- `app/google-services.json` is not in Git; download it from the Firebase console.
- Kotlin stays on 2.4.x until Hilt supports 2.5.
- Hold text field values in Compose state, not StateFlow, or fast typing can lose letters.
- Open the release build on an emulator in every step, not just the debug one: shrinking can cause crashes that debug builds never show. Do not add R8 `packageScope` back; it crashed the app at launch.
- Google login needs the SHA-1 of every signing key in Firebase. The Play signing key must be added in step 17.
- Step 4 also stores first name, date of birth, sex, target weight and weekly pace. The app is 18+ only.
- Firestore: one document per user at `users/{userId}`. After changing `firestore.rules`, test it, then the user has to publish it by hand in the Firebase console.
- Rules test server: `https://storage.googleapis.com/firebase-preview-drop/emulator/cloud-firestore-emulator-v1.21.0.jar`. Run it with `java -jar <jar> --host 127.0.0.1 --port 8099 --rules firestore.rules --project_id demo-swasthly`.
- Device tests (`app/src/androidTest`): run on a spare emulator started with `-read-only`, because the main one holds the user's own login.
- The calorie target is worked out in `domain/CaloriePlan.kt` and never stored. Its activity level already includes usual exercise, so in step 13 the "add burnt calories back" setting is off by default and explained.
- Water: one document per day at `users/{userId}/water/{yyyy-MM-dd}`, always in ml, changed with `FieldValue.increment`. A custom goal is in `users/{userId}/settings/water`.
- Habits: `users/{userId}/habits/{id}`, with the done dates in a list inside the habit. Streaks are worked out in `domain/HabitStreaks.kt` and never stored. What the user fills in is `HabitDetails` (look, Build or Quit, target, unit); everything except name and days is optional, so older habits still load. Enum names of icons, colours and types are saved: never rename or remove one. For a Build habit with a target, `amounts` holds the amount per day, and `doneDates` still says whether the day was done, so a new target counts from today on. A Quit habit is only ticked, also with a limit: a forgotten day must not count as a success (the user agreed).
- Habits and Water pages open from their tile on Home (and the habits card there). `domain/ShownDay.kt` holds the chosen day and month, `ui/components/MonthCalendar.kt` draws the month with rings (`CalendarButton` in the top bar, `DayBar` for the day). Any past day can be changed, never the future. Old water days are compared with today's goal, because old goals aren't saved. The streak of all habits together is `sharedStreaks` in `domain/Progress.kt`; days before a habit was made never count as missed.
- Habits page: `ui/habits/HabitCard.kt` has the cards. Every past day can be ticked directly in a card's seven circles or its own month (`Habit.canTick`); the date bar (`DayBar`) stays on screen. Animations are in `ui/components/Motion.kt` (tick, sliding days, rolling numbers, pulse, confetti when a day is complete). The user likes lively animations.
- Water page: `ui/water/WaterGlass.kt` has the round glass (tapping it corrects the total; the user wanted no button for it), the last seven days and the drink buttons. The waves stop a few seconds after a change, to save battery. `month` and `week` in `WaterViewModel` ask for the same days, so Firestore reads them once.
- Add and edit a habit: `ui/habits/HabitFormScreen.kt`, a full page that shares the habits page's ViewModel. `ui/habits/HabitLook.kt` has the icons (Google Material Symbols, Apache 2.0) and 12 colours; `HabitTheme` gives everything inside a habit's colour, and `HabitColorTest` checks that each is readable. The user's example is HabitKit: use it as a guide, don't copy it. Idea for later: weekly targets.
- Habit statistics: `ui/habits/HabitStatsScreen.kt` and `HabitGrid.kt` (a year of squares), with the maths in `domain/HabitStats.kt`. Tapping a habit's name on the Habits page opens it and the circle ticks; on Today the whole row still ticks. The rate leaves out an open today and empty days from before the habit was added.
- In device tests, a tappable card is one element with all its texts: `performClick` hits its middle, which may be a button inside it. Tap the title with `performTouchInput`.
- Built-in foods: `app/src/main/assets/foods.db`, made by `tools/build_foods.py` from USDA's survey list (FNDDS 2021-2023), plus dry staples such as dals, rice and flours from the standard list (SR Legacy 2018). To change the list, rebuild it, raise the version in `FoodDatabase` and set the same `user_version` in the script. Other names, such as "aloo", are in the script.
- Food log: `users/{userId}/foodLog/{id}`, one document per food eaten, with its nutrients stored for the whole amount. `foodKey` says where a food comes from (`usda:<code>`); the user's dishes use `dish:<id>`, and packaged products use `barcode:<number>`. `grams` is missing when a dish has no known weight.
- Food diary: opens by tapping "Eaten today". `FoodDayViewModel` keeps every loaded day in `FoodDays`; it loads two whole weeks, and a month only while the calendar is open, because every food is one read. `DiaryViewModel` is only for the Today screen. `FoodRing.kt` has the ring, `DiaryMealCard.kt` the meals (swipe left to delete, with undo). On purpose no confetti, no red and no ticks for calories: eating isn't passing or failing. The colours of protein, carbs and fat are in `Color.kt`, checked for colour blindness.
- Add food: `FoodSearchScreen.kt` (meal buttons, tabs, quick add of last time's amount with undo; the user stays on the page) and `FoodAmountScreen.kt` (columns for protein, carbs and fat, − and + steps, what's left after this food). Quick add gives new entries their own id, so undo can delete them. `FoodDaysLoader` loads food with burnt calories for both the diary and the amount page. Without a meal and quick add when picking food for a dish or saved meal.
- Food pictures: `domain/FoodPicture.kt` picks an emoji from the food's name (the last known word before the first comma decides) and a photo if one fits. `PHOTOS` says which names have a photo, `LOOKS_DIFFERENT` which words rule it out ("fried" for the boiled egg); better the emoji than the wrong food. After changing them, look at which built-in foods get which photo. `ui/food/FoodImage.kt` draws both (`FoodHeader` is the large photo on the amount page). Emoji newer than Android 9 need an older stand-in. For a dish the user can choose one, saved as `picture` in the dish (a photo's id or an emoji, at most 10 characters because of the rules: never rename an id); screens look it up by food key, so old diary entries show it too.
- Food photos: `app/src/main/assets/food_photos`, 137 squares from Wikimedia Commons, made by `tools/get_food_photos.py` from `credits.json`. Only CC0, public domain and CC BY (no SA). The page "Photo credits" (from the profile page) must stay: the licences need it. Without a photo on purpose: ghee, olive oil, cola, namkeen, vada, protein powder, halwa (only Greek halva found).
- Nutrition page: `ui/food/NutritionScreen.kt`, opened from the ring or "All nutrients" in the diary; the amount page has a folded list. `domain/Nutrition.kt` has the 15 nutrients with the EU's daily values and the maths. `Nutrients.more` holds what is known: a missing nutrient is unknown, never zero, and a total only has what every part has (a "+" on the page). Saved as a `more` map in food entries, dishes and products; the names in it can never change. `data/food/MoreNutrients.kt` fills in food logged before that. USDA's values are in the table `more` of `foods.db`; salt is sodium × 2.5. The week leaves out today and days without food. No ticks and no red here either.
- Ideas from a picture the user sent (a guide, don't copy it), not planned yet: daily goals for each nutrient, the user's own photos of dishes (needs online storage and a privacy policy change).
- My food: `users/{userId}/dishes/{id}` (nutrients are for the whole dish; no ingredients means the user typed the numbers) and `users/{userId}/savedMeals/{id}`. Saved meals use the newest version of a dish, but the diary never changes. A dish can't be an ingredient of another dish.
- Barcodes: Google's code scanner (no camera permission), then Open Food Facts (`data/food/OpenFoodFacts.kt`). Its licence needs the credit with a link, and its data must stay apart from the USDA list. Only the barcode is sent; say so in the privacy policy (step 16). Numbers the user typed from a packet are at `users/{userId}/products/{barcode}`, per 100 g, and win over Open Food Facts.
- An emulator can't scan, but typing a barcode number in the food search does the same.
- Exercises: RepDB's free set (747 exercises, ~22 MB) in `app/src/main/assets/exercises`, NOT in Git because its licence forbids republishing and this repository is public. After cloning, run `python3 tools/get_exercises.py`. The app must keep the visible "Exercise data by RepDB (repdb.co)" link. Never use the pictures as input for image-generating AI. Each exercise has a `met` value for step 12's calories.
- Gym: `users/{userId}/workouts/{id}`; `settings/gym` holds the weekly plans, each with its start date, so past weeks keep their old plan; `gymDays/{yyyy-MM-dd}` exists only when a date was ticked or changed and keeps a copy of the exercises; own exercises are in `exercises/{id}`. `domain/Gym.kt` (`planFor`) decides what a date shows. Exercise keys: `repdb:<id>` and `own:<id>`.
- Gym page: `ui/gym/GymScreen.kt` (week strip, week and month with `TotalsRow`) and `DayPanel.kt` (gradient card with `HeroRing`, shared with Home, set chips, start or continue). Body parts have seven colour groups (`BodyGroup` in `GymComponents.kt`, colours in `Color.kt`), always next to the name. "Kg lifted" is repetitions times weight (`liftedKg`), never stored. `ExerciseSummary` (picture, coloured body part, name) and `SetChip` are shared by all gym pages.
- Log sets page: `ui/gym/LogScreen.kt`. The picture gets smaller while typing or resting, so "Done" stays in view. A new best (`newBest` in `domain/WorkoutLog.kt`: heavier, or as heavy with more repetitions) is compared with the 90 days of history, never stored, and the first time with an exercise isn't one. The chart in the history shows the heaviest weight of each workout, or repetitions or seconds without weights. Holding − or + in `Stepper` counts faster. The rest ring is drawn from the clock on purpose: an endless animation costs battery and makes device tests hang.
- Workout log: the sets really done are in `gymDays/{date}` as `logged` inside each exercise. `calories` is estimated when saving and already leaves out what the body burns at rest, so step 13 can add it as it is. `minutes` is only there if the user corrected the time. The maths is in `domain/WorkoutLog.kt`. History reads the last 90 saved days.
- Rest timer: `reminders/RestAlert.kt` vibrates while the app is on screen and otherwise shows a notification, also with the phone locked. Android 14 and later may drop it when the user switches to another app. Android 12 needs `SCHEDULE_EXACT_ALARM` for it (declared up to API 32 only), or the app crashes.
- Reminders: `domain/Reminders.kt` works out the times, `reminders/` sets Android's alarms and shows the notifications. Settings are kept on the phone only, for one account, and logging out clears them. `ReminderChecker` skips a reminder when the thing is already done. They may be a few minutes late on purpose: exact alarms need a special permission.
- Weigh-ins: `users/{userId}/weights/{yyyy-MM-dd}`, one per day, always in kg. The newest one also updates `weightKg` in the profile, except when the target weight is reached: the rules need the target to be past the current weight, so the app asks for a new goal.
- `NotificationsTest` measures real time: run it while nothing else is building, or the rest alert can look late.
- Don't build with Gradle's `--parallel`: lint fails while the release build runs.
- Home: `ui/home/HomeScreen.kt` gets a list of cards from `homeCards` in `SwasthlyApp.kt`, which rise into place one after another (`Entering`): calories on a teal gradient, search with scan, four tiles (`HomeTiles.kt`), today's meals (`food/FoodSection.kt`), habits. The user's example was a green nutrition app: a guide, teal stays. The tiles' colours are in `Color.kt`, checked by `HomeColorTest`.
- Bottom menu: `ui/home/BottomMenu.kt` with Home, Diary, +, Gym, Progress (the user wanted Gym instead of Profile). It only shows on these four pages (`TABS` in `SwasthlyApp.kt`), which have no back arrow; each lies right on Home. The + opens `AddSheet.kt`, which shares Home's water and weight ViewModels. The profile page opens with the round initial on Home. The weight page is the weight calendar with today's weight on top.
- Calories on Home: `ui/home/CaloriesCard.kt` puts food, workout and `users/{userId}/settings/calories` (`addsBurnt`, off by default) together. It shows an error rather than a wrong number when something is missing.
- Progress: `domain/Progress.kt` has the maths, `ui/progress/Charts.kt` draws the charts itself (no library). Averages leave out today and days without anything logged. The weight trend is the average of the week around each weigh-in. Three months is the longest range, because every food is one Firestore read; a year view would need saved daily totals. The user wants lively, modern charts: bars and lines glide to their new place, and the value bubble follows the finger.
- Weight calendar: adding a weight for an old day only updates the profile if it is the newest weigh-in.
- Design: teal and coral (`ui/theme/Color.kt`, chosen by the user), icon "heart in the ring". Colours also live in `res/values/colors.xml`, `values-night/colors.xml`, `web/public/style.css` and `icon.svg`: change them together. Every screen uses `ui/components/AppPage.kt` (top bar, `Tag`, `RoundIcon`, `EmptyNote`) and `AppCard.kt`. Coral is for goals reached and streaks. Icons are vector files in `res/drawable`, there is no icon library. The user wants the app to look beautiful and professional.
- Check new screens in dark mode and with large text on a small phone (`font_scale 1.4`, `wm density 600`).
- Run `assembleRelease` and `lintDebug` as separate commands: when lint fails, no new release file is made and an old one is easily tested by mistake.
- When a step changes `firestore.rules`, ask the user to publish them BEFORE they test the app.
- Start the spare emulator with `-no-window -gpu host`: device tests run several times faster than with software graphics.
- Account deletion: `data/account/`. It deletes every collection from the server in batches, then the settings and profile, and the login last, so a failed try can be repeated. A new collection or settings document must be added to `AccountData.kt`, `web/public/delete-account.js` and get `delete` in the rules; `AccountDeletionTest` fails if one is forgotten. Test it only with temporary accounts, never the user's.
- `AccountDataTest` is SKIPPED (and still says OK) unless a test database runs on this computer: same jar as the rules test, `--host 127.0.0.1 --port 8098 --project_id demo-swasthly`, without `--rules`. Run it on an idle machine.
- Consent: `users/{userId}/settings/consent` (`version`, `updatedAt`). Raise `CONSENT_VERSION` in `AccountData.kt` when everyone has to agree again.
- Web pages: `web/public`, for Firebase Hosting (`swasthly.web.app`). The user chose the developer name and public contact email shown there. `firebase.json` refuses to publish pages with a `{{gap}}`. They are online. Publish changes with `firebase deploy --only hosting --project swasthly` (installed with Homebrew, the user is logged in), and ask the user before putting anything online. Keep the privacy policy true: update it when a step saves or sends something new (crash reporting in step 17).
- Crash reports: Firebase Crashlytics, off until the user turns it on (`data/settings/CrashReports.kt`), and off again after logging out or deleting the account. Never add user IDs, emails or health data to a report, also not in the text of an exception. Never switch on "heap dump collection" in the Firebase console: it uploads the app's memory, which holds health data. Every release build sends its mapping file to Firebase, so crashes show real names and lines.
- "Download my data": `FirestoreAccountData.readAll` and `data/account/DataExport.kt`. It uses the same lists as account deletion, so a new collection is included by itself.
- Signing: `tools/create_upload_key.sh` (the user runs it) puts the upload key and its password in `~/Swasthly-private`, outside the project. Never read, print or copy `upload-key.properties` or the key. With the key, `./gradlew :app:bundleRelease` makes the signed file for Play; without it, release builds are unsigned.
- `~/Swasthly-private` also has private GDPR drafts (data record, risk assessment, leak plan). Keep them out of Git and update them when the app saves or sends something new.
- Raise `versionCode` for every upload to Play.
- Play Store: `store/` has the page texts, pictures, form answers (`forms.md`) and the message to Play support. Update `forms.md` together with the privacy policy. Store pictures use real screens with made-up data and never show RepDB's exercise pictures. The user has a personal developer account; when it was made isn't known yet, so plan for the 12 testers for 14 days.
