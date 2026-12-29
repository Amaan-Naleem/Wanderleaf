<p align="center">
  <img src="docs/images/banner.gif" alt="Wanderleaf: animated landscapes drawn by the app" width="100%">
</p>

<p align="center">
  <b>A nature-inspired travel app for Android.</b><br>
  Plan each day, find places nearby, split the bills and keep your documents locked, even without internet.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B-1D6B49?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0 or newer">
  <img src="https://img.shields.io/badge/Java-17-C4681C?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 17">
  <img src="https://img.shields.io/badge/Firebase-Auth%20%2B%20Firestore-F2AD68?style=for-the-badge&logo=firebase&logoColor=white" alt="Firebase Auth and Firestore">
  <img src="https://img.shields.io/badge/OpenStreetMap-Maps-1F6E8C?style=for-the-badge&logo=openstreetmap&logoColor=white" alt="OpenStreetMap">
  <img src="https://img.shields.io/badge/Built%20with-Claude%20AI-12382A?style=for-the-badge" alt="Built with Claude AI">
</p>

<p align="center">
  <a href="#features">Features</a> ·
  <a href="#run-it">Run it</a> ·
  <a href="#connect-firebase">Connect Firebase</a> ·
  <a href="#how-it-works">How it works</a> ·
  <a href="#built-with-ai">Built with AI</a> ·
  <a href="../../releases">Releases</a>
</p>

## Landscapes that live

The scenery is not made of photos. The app draws six animated landscapes in code, with drifting clouds, birds, water and fireflies. They turn to night in dark mode.

<p align="center">
  <img src="docs/images/landscapes.jpg" alt="Six landscapes in light and dark mode: mountains, forest, beach, lake, tea hills and desert" width="100%">
</p>

<!--
Add your screenshots to docs/images, then delete this line and the closing line below.

## Screenshots

| Home | Trip | Explore | Budget |
|---|---|---|---|
| <img src="docs/images/home.png" width="200"> | <img src="docs/images/trip.png" width="200"> | <img src="docs/images/explore.png" width="200"> | <img src="docs/images/budget.png" width="200"> |
-->

## Features

| | |
|---|---|
| 🧭 **Trips** | Create trips, plan each day, drag stops into order and get reminders |
| 🗺️ **Maps** | Your stops, the route, attractions and mountains nearby, and offline country maps |
| 📍 **Places** | Hotels, food, sights, ATMs, fuel and hospitals, with photos, reviews and filters |
| 👥 **Friends** | Invite codes, group chat, shared photos and live location for a limited time |
| 💰 **Budget** | Spending by category, budget alerts, bill splitting and a currency converter |
| 🔐 **Documents** | Tickets, passport and visa copies, encrypted on the phone behind a PIN or fingerprint |
| 🧰 **Tools** | 7-day weather, a translator that works offline, packing lists and PDF export |
| 🆘 **Safety** | SOS screen, emergency numbers and one-tap location sharing |
| ✨ **Planner** | Builds a plan from real places nearby, or with AI if you add a Gemini key |
| 🌍 **Languages** | English, Sinhala and Tamil, in light and dark mode |
| 🛠️ **Admin** | Users, places, categories, reviews, messages and reports |

## How it works

Everything is saved on the phone first, so the app works offline. Changes sync when there is internet.

```mermaid
flowchart LR
    UI[Screens] --> DB[(SQLite on the phone)]
    DB <--> SYNC[Sync]
    SYNC <--> FS[(Cloud Firestore)]
    UI --> AUTH[Firebase Auth]
    UI --> API[Free services]
    API --> OSM[OpenStreetMap places and maps]
    API --> WX[Open-Meteo weather]
    API --> FX[Exchange rates]
    UI --> VAULT[Encrypted documents]
```

| Folder | What is in it |
|---|---|
| `data` | Database, accounts, sync, web services, reminders, encryption, backup |
| `ui` | Splash, onboarding, login and the five main tabs |
| `ui/trip` | Trips, itinerary, planner, budget, chat, PDF export, packing, memories |
| `ui/place` | Maps, places, saved places, offline maps |
| `ui/tools` | Weather, translator, currency, documents, safety, booking |
| `ui/account` | Profile, settings, notifications, support, admin |
| `ui/kit` | Shared design: landscapes, cards, buttons, languages |

## Run it

```bash
git clone https://github.com/Amaan-Naleem/Wanderleaf.git
```

1. In Android Studio, choose **File > Open** and select the `Wanderleaf` folder.
2. Wait for Gradle sync to finish. Install SDK 36 if Android Studio asks for it.
3. Press **Run**.

The app works straight away with accounts saved on the phone. Without Firebase, the first account you create gets the admin panel.

Run the tests with `./gradlew testDebugUnitTest`. They cover bill splitting, trip dates, money and distances.

## Connect Firebase

This switches on Google login, password reset, sync, invites, chat between phones and live location. The free Spark plan is enough.

1. Create a project at [console.firebase.google.com](https://console.firebase.google.com) and add an Android app with the package name `com.amaannaleem.wanderleaf`.
2. Run `./gradlew signingReport` and add your SHA-1 to the Android app in Firebase.
3. Under **Authentication**, turn on **Email/Password** and **Google**.
4. Create a **Firestore** database in production mode, then publish the rules from `firestore.rules`.
5. Download `google-services.json` and put it in the `app` folder. It is ignored by Git.
6. Sign up in the app. To become admin, add the field `role` with the value `admin` to your document in `users`.

## Built with AI

This app was made with AI. I planned the features, chose the design direction, set up Firebase and tested the app. The code was written by **Claude**, an AI assistant by Anthropic, from my instructions.

## Good to know

- Travel documents never leave the phone. They are not part of sync or backup.
- Hotels and flights open Booking.com and Google Flights. The Premium page sells nothing.
- With the app closed, friend updates arrive within about 15 minutes.
- The free map and weather services are for light use. Check their terms before a large or paid release.

## Credits

Map data © OpenStreetMap contributors. Offline maps: mapsforge.org. Weather: Open-Meteo. Exchange rates: ExchangeRate-API. Place photos: Wikimedia Commons. Icons: Material Icons (Apache 2.0). Fonts: Marcellus and Figtree (SIL Open Font License, in `licenses`).

<p align="center"><b>Made by Amaan Naleem</b><br>
<a href="https://amaannaleem.dev">Portfolio</a> · <a href="https://github.com/Amaan-Naleem">GitHub</a> · <a href="https://linkedin.com/in/amaan-naleem-developer">LinkedIn</a></p>
