# Wanderleaf

A nature-inspired travel app for Android, written in Java. Plan trips day by day, find places nearby, split bills and keep travel documents locked, even without internet.

Made by Amaan Naleem

## Run it

1. Unzip the project.
2. In Android Studio, choose **File > Open** and select the `Wanderleaf` folder.
3. Wait for Gradle sync to finish. Install SDK 36 if Android Studio asks for it.
4. Choose a phone or emulator with Android 8.0 or newer.
5. Press **Run**.

The app works straight away with accounts saved on the phone. The first account you create gets the admin panel.

## Connect Firebase (free Spark plan)

This switches on Google login, password reset, sync, inviting friends and live location.

1. Open console.firebase.google.com and create a project.
2. Add an Android app with the package name `com.amaannaleem.wanderleaf`.
3. In Android Studio's terminal, run `./gradlew signingReport` and add the SHA-1 to the Android app in Firebase.
4. Open **Authentication > Sign-in method** and turn on **Email/Password** and **Google**.
5. Open **Firestore Database** and create a database in production mode.
6. Open its **Rules** tab, paste everything from `firestore.rules` and publish.
7. Open **Project settings**, download `google-services.json` and put it in the `app` folder.
8. Sync Gradle and run the app.
9. Create your account in the app. In Firestore, open `users`, then your document, and add a text field `role` with the value `admin`.

Accounts made before Firebase was connected stay on the phone and are not moved. Save a backup in Settings first, then restore it after you sign up again.

## AI trip planner

Without a key, plans are built from real places on OpenStreetMap. For plans written by AI, get a Gemini API key at aistudio.google.com and add it in **Settings > AI trip planner**.

## Tests

Run `./gradlew testDebugUnitTest`. The tests cover bill splitting, trip dates, money and distances.

## Privacy policy page

`docs/privacy.html` can be published with GitHub Pages: open the repository settings, choose **Pages**, then the `main` branch and the `/docs` folder.

## Project structure

| Folder | What is in it |
|---|---|
| `data` | Database, accounts, sync, web services, reminders, encryption, backup |
| `ui` | Splash, onboarding, login and the five main tabs |
| `ui/trip` | Trips, chat, PDF export, itinerary, planner, budget, packing, memories, invites |
| `ui/place` | Maps, places, saved places, offline maps |
| `ui/tools` | Weather, translator, currency, documents, safety, booking |
| `ui/account` | Profile, settings, notifications, support, premium, admin |
| `ui/kit` | Shared design: landscapes, cards, buttons, languages |
| `assets/lang` | Sinhala and Tamil words |

## Good to know

- Trip photos sync with the people in the trip, as smaller copies in Firestore. Cover and profile pictures and travel documents stay on the phone.
- The Premium page shows a plan but sells nothing. Payments need Google Play Billing and a Play Console account.
- Hotels and flights open Booking.com and Google Flights.
- Friend updates and messages are instant while the app is open. When it is closed they arrive within about 15 minutes. Instant push with the app closed needs a server.
- The free map services (OpenStreetMap, Overpass, Nominatim, OSRM, Open-Meteo, ExchangeRate-API) are for light use. Check their terms before a large or paid release.

## Credits

Map data © OpenStreetMap contributors. Offline maps: mapsforge.org. Weather: Open-Meteo. Exchange rates: ExchangeRate-API. Place photos: Wikimedia Commons. Icons: Material Icons (Apache 2.0). Fonts: Marcellus and Figtree (SIL Open Font License).
