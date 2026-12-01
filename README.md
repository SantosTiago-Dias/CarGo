# CarGo

CarGo is an Android app that turns car spotting into a collection game, a bit like Pokémon GO but for cars.
You take a photo of a car on the street, an AI model identifies it (make, model, year, engine, power…) and
gives it a **rarity**. The car goes into your **garage**, you earn **XP** and level up, and the sighting is
shared on a **map** so other players can see what was spotted near them.

The app's interface is in Portuguese.

---

## Summary

| | |
|---|---|
| **Platform** | Android (min. Android 7.0 / API 24, target API 37) |
| **Language** | Kotlin |
| **UI** | XML layouts + ViewBinding, Material 3 (dark purple theme) |
| **Build system** | Gradle (Kotlin DSL) with a version catalog (`gradle/libs.versions.toml`) |
| **Local storage** | SQLite (`SQLiteOpenHelper`, database `cargo.db`) |
| **Cloud** | Firebase Authentication + Cloud Firestore |
| **AI** | Groq API (vision model `qwen/qwen3.8-27b`) through Volley |
| **Map** | osmdroid (OpenStreetMap library) with Esri street tiles |
| **Camera** | CameraX |
| **Location** | Google Play Services (Fused Location) |
| **Async** | Kotlin Coroutines |
| **Tests** | JUnit (unit) and AndroidX Test / Espresso (instrumented) |

---

## Features

- **Login / Register** with email and password (Firebase Auth).
- **Camera**: take a photo of a car with CameraX.
- **AI identification**: the photo is sent to Groq, which returns the make, model, year range, colour,
  engine, horsepower, modifications and a rarity tier.
- **Review screen**: confirm or correct what the AI found before saving the car.
- **Garage**: every car you found, with search, sorting (recent / rarity) and *sets* (the same make + model
  found several times is grouped as one car with several sightings).
- **Car details**: specs, rarity, first sighting and all your sightings of that car, with the place
  where each photo was taken.
- **Rarity and XP**:

  | Tier | XP |
  |---|---|
  | Common (Comum) | 10 |
  | Uncommon (Incomum) | 30 |
  | Rare | 100 |
  | Epic | 300 |
  | Legendary | 1000 |

  Every 1000 XP is one level.
- **Map**: shows your live position and the cars other players spotted within **30 km**. Pins are
  coloured by rarity, and tapping one shows the photo. The map refreshes every 30 seconds.
- **Profile**: level, total XP, number of cars found, points needed for the next level, and logout.
- **Cloud backup**: your profile, cars and photos are stored in Firestore, so if you reinstall the app
  and log in again everything comes back.

---

## Project structure

```
Projeto/
├── app/
│   ├── build.gradle.kts           # app module: dependencies, BuildConfig secrets
│   ├── google-services.json       # Firebase project configuration
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/cargo/ui/
│       │   │   ├── activity/      # Login, Register, Main (bottom bar), Camera, ReviewCar
│       │   │   ├── fragment/      # Home (garage), DataCar (details), Map, Profile
│       │   │   ├── adapter/       # IdentifyCar (Groq), CarAdapter, XpUpdater, PlaceResolver, ImageLoader
│       │   │   ├── cloud/         # CloudRepository (players/cars), ServerRepository (map spots)
│       │   │   ├── data/          # AuthRepository (login, register, restore from cloud)
│       │   │   ├── database/      # SQLite helpers (DBHelper, CarDBHelper, PlayerDBHelper)
│       │   │   └── Model/         # Car, Player, Spot, Tier, PasswordHasher
│       │   └── res/               # layouts, drawables, icons, strings (Portuguese)
│       ├── test/                  # unit tests
│       └── androidTest/           # instrumented tests (run on an emulator/phone)
├── scripts/
│   └── reinstall_restore_test.sh  # end-to-end test: uninstall, reinstall, check cloud restore
├── gradle/libs.versions.toml      # library versions
└── local.properties               # YOUR secrets and SDK path (not in git, see below)
```

### How the pieces fit together

```
 Camera ──photo──► IdentifyCar ──HTTP──► Groq AI
                         │
                         ▼
                   ReviewCarActivity ──save──► SQLite (local)
                         │                        │
                         │                        └──► Firestore "players" / "cars" (backup)
                         └──share──► Firestore "spots" ──► MapFragment (other players)
```

### Firestore collections

| Collection | Contents |
|---|---|
| `players` | One document per user (username, level, XP progress) |
| `cars` | The cars each user found, including the photo as Base64 |
| `spots` | Sightings shared on the map (position, photo, car name, rarity, author) |

---

## How to run it on your computer

### 1. Install the tools

- **Android Studio** (latest stable version). It already comes with the JDK (17+) and the Android SDK.
- In Android Studio open **SDK Manager** and install **Android SDK Platform 37**.
- **Git**.

### 2. Get the code

```bash
git clone https://github.com/SantosTiago-Dias/CarGo.git
```

Then in Android Studio: **File → Open** and choose the project folder. Wait for the Gradle sync to finish.

### 3. Create `local.properties`

This file is **not** in git because it holds secret keys. Create it (or edit the one Android Studio
created) in the project root, next to `settings.gradle.kts`:

```properties
# Path to your Android SDK (Android Studio usually fills this in)
sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk

# Groq API key: create one for free at https://console.groq.com/keys
GROQ_API_KEY=gsk_...
```

- Without `GROQ_API_KEY` the app builds, but car identification will fail.
- The password hashing parameters (`PASSWORD_SIGNER_KEY`, `PASSWORD_SALT_SEPARATOR`, `PASSWORD_SALT`)
  are already in `gradle.properties`, so you don't need to set them. Don't change them, or existing
  accounts can no longer log in.

The values can also come from environment variables with the same names.

### 4. Firebase

`app/google-services.json` is already in the project, so the app talks to the existing Firebase project
and you don't need to set anything up.

If you want to use **your own** Firebase project instead:
1. Create a project at https://console.firebase.google.com and add an Android app with the package
   `com.example.cargo`.
2. Download its `google-services.json` and replace `app/google-services.json`.
3. Enable **Authentication → Email/Password** and create a **Cloud Firestore** database.

### 5. Run the app

1. Start an emulator (**Device Manager**, a phone with a Google Play image) or plug in a phone with
   USB debugging on.
2. Press **Run ▶** in Android Studio.

Or from the command line:

```bash
./gradlew assembleDebug      # build the APK (app/build/outputs/apk/debug/)
./gradlew installDebug       # build and install on the connected device
```

### Tips for the emulator

- **Location**: the map needs a position. In the emulator open **⋮ → Location**, choose a place and
  press *Set location*.
- **Camera**: in the emulator settings set the back camera to *Webcam* or *VirtualScene*, or point it at
  a picture of a car on your screen.
- The app asks for **camera** and **location** permissions the first time; accept both.

---

## Tests

```bash
./gradlew test                    # unit tests (no device needed)
./gradlew connectedAndroidTest    # instrumented tests (needs an emulator/phone)
```

The instrumented tests (`AppFlowTest`, `CloudRestoreTest`) use a real account and the real Groq API.
The Groq free tier allows only a few photos per minute, so these tests wait between requests.

End-to-end reinstall test (Git Bash, from the project root, with a **test** account):

```bash
scripts/reinstall_restore_test.sh <email> <password>
```

It saves a car, uninstalls the app, installs it again, logs in and checks that the level, XP, cars and
photos are restored from the cloud.

---

## Security notes

- The Groq key is read from `local.properties` at build time (`BuildConfig`) so it is not on GitHub.
- The password-hashing parameters are in `gradle.properties` so anyone can build the project. On their
  own they don't reveal any password.
- The Groq key still ends up inside the APK. To hide them completely, the Groq calls would need to go through
  a server of our own.
- Passwords are hashed in the app (scrypt, `PasswordHasher.kt`) before they are sent to Firebase, so the
  plain-text password is never stored.
