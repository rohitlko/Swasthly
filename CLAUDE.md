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
Current: step 2 done. Next: step 3 (show a plan and wait for the OK first).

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
14. Reminders
15. Progress charts
16. Account and data deletion, web deletion link, privacy policy
17. Final design polish, crash reporting, Play Store closed test and launch

## After launch
Health Connect, home screen widget, Claude meal logging through a server, Home Assistant, paid tier.

## Project notes
- App ID: `com.rohitlko.swasthly` (permanent once published).
- `app/google-services.json` is not in Git; download it from the Firebase console.
- Kotlin stays on 2.4.x until Hilt supports 2.5.
- Hold text field values in Compose state, not StateFlow, or fast typing can lose letters.
