# Answers for the forms in Play Console

Play Console → App content. The questions can change: if one doesn't match, don't guess, check first.

| Form | Answer |
|---|---|
| Privacy policy | https://swasthly.web.app/privacy |
| Ads | No ads |
| App access | Some parts need a login. Give reviewers a test account (see below) |
| Target audience | 18 and over only |
| Content rating | Category: utility or other app. No violence, sex, drugs or gambling; users can't talk to each other or share content; no location shared |
| Government app, financial features, news | No |
| Health apps | Activity and fitness; Nutrition and weight management. No medical features, no research, no Health Connect |
| Advertising ID | Not used |

## Data safety

- Collects or shares required data types: **Yes**
- All data encrypted in transit: **Yes**
- Users can create an account: **Yes**, with email and password, or Google
- Delete account link: https://swasthly.web.app/delete-account
- Shared with others: **No** for every type. Google Firebase only stores and handles data for us (a service provider)

| Data type | Collected | Required or optional | Purpose |
|---|---|---|---|
| Name | Yes | Optional | App functionality, Account management |
| Email address | Yes | Required | App functionality, Account management |
| User IDs | Yes | Required | App functionality, Account management |
| Other personal info (date of birth, sex) | Yes | Required | App functionality, Personalization |
| Health info (weight, height, food, water) | Yes | Required | App functionality, Personalization |
| Fitness info (workouts, activity level) | Yes | Required | App functionality, Personalization |
| Other user-generated content (habits, dishes) | Yes | Optional | App functionality |
| Crash logs | Yes | Optional | Analytics (finding and fixing crashes) |
| Diagnostics | Yes | Optional | Analytics (finding and fixing crashes) |
| Device or other IDs (random installation number) | Yes | Optional | Analytics (finding and fixing crashes) |
| Everything else (location, contacts, photos, messages, payments, browsing) | No | | |

Barcodes go to Open Food Facts without any account data, and only when the user looks up a product.

## Test account for Google's reviewers

Never write the password in this file: this repository is public. Type it into Play Console only.

1. In the app, sign up with an extra email address of yours and a new password. Don't use Google login: it can ask reviewers for a code.
2. Open the verification email, agree to the consent, and fill in a made-up profile.
3. Add a few foods, a workout and a habit, so reviewers see something.
4. In Play Console, enter that email and password, with this note:

> Log in with email and password. The account is verified and has sample data. All features are available after login. There are no payments.
