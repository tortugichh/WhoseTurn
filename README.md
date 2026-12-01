# Whose Turn?

Whose Turn? helps a household share recurring chores. Each chore has an ordered list of participants. Completing a chore passes the turn to the next participant and moves its due date forward.

## Features

- Create, edit, complete, skip, and delete chores.
- Choose and reorder participants for each chore; see the current and last participant.
- Set a repeat interval and see chores that are due or overdue.
- Manage household participants and choose a light, dark, or system theme.
- View a multi-day Open-Meteo forecast with chore suggestions based on the weather.
- Store chores and schedules in Room, and preferences in DataStore.
- Schedule optional daily due-chore notifications. Tapping a reminder opens the chores list.

## Screenshots

| Chores | Weather forecast | Settings |
| --- | --- | --- |
| ![Chore list](docs/screenshots/chores.png) | ![Weather forecast](docs/screenshots/weather.png) | ![Settings](docs/screenshots/settings.png) |

## Architecture

The app uses MVVM. Compose screens observe `StateFlow` from ViewModels and send user actions back to them. ViewModels call repositories, which provide the data from Room, DataStore, or the weather API.

- **Chores and people:** Room entities, DAOs, and repositories persist chore rotations, participant order, and due dates.
- **Settings:** Preferences DataStore stores the selected theme and reminder preference.
- **Weather:** Retrofit calls Open-Meteo. Gson maps the JSON response into API models; the repository converts those into forecast models used by the UI.
- **Navigation:** Navigation Compose routes between chores, people, weather, settings, and a chore detail route that accepts a chore ID.
- **Reminders:** WorkManager checks for due chores and the notification opens `MainActivity` with an action that routes to the chores list.

## Technologies

Kotlin, Jetpack Compose, Material 3, Navigation Compose, ViewModel, Coroutines and Flow, Room, Preferences DataStore, Retrofit, Gson, Coil, WorkManager, JUnit, MockWebServer, and Android Compose UI tests.

## Build and run

Use JDK 21 and Android SDK 37. Open the project in Android Studio, allow Gradle sync, then run the `app` configuration on an emulator or device.

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

The weather screen needs an internet connection. Chores and saved preferences are local and remain available offline.

## Team contributions

- **Samedulla Askhat (240103056):** reminder settings, scheduling and notification delivery, plus reminder checks and tests.
- **Maksatuly Nurmukhamed (240103077):** weather API integration and forecast UI; weather request handling and tests; navigation behavior and tests; reminder-intent routing; final project documentation.
- **Otesh Daniyar (24010385):** chore and participant data flows, Room persistence and migration, due-date behavior, and chore workflow tests.

See [`app/README.md`](app/README.md) for the app-module overview.
