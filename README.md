# Zcar Driver Android

Zcar Driver is the driver-facing Android app for Zcar. Drivers can register their profile and vehicle, go online, share their live location, and respond to ride requests from the companion [Zcar Rider app](https://github.com/level-0-coder/zcar-rider-android).

[Features](#features) · [Architecture](#architecture) · [Getting started](#getting-started) · [Usage](#usage) · [Testing](#testing)

## Features

- **Driver onboarding.** Sign in with a phone verification code and complete driver and vehicle registration.
- **Driver profile.** Add driver details and a profile photo.
- **Online availability.** Toggle availability to control when nearby riders can discover the driver.
- **Live location.** Display the driver's position on a MapLibre map and publish location updates while online.
- **Ride requests.** View incoming requests and respond so the rider can receive the driver's decision.

## Tech stack

| Area | Technology |
| --- | --- |
| Android app | Kotlin, XML layouts, Fragments, ViewModels |
| Maps and location | MapLibre, Android location APIs, LocationIQ |
| Driver presence and ride updates | Firebase Realtime Database |
| Nearby-driver lookup | GeoFire |
| Profile media and messaging | Firebase Storage and Firebase Cloud Messaging |
| Build | Android Gradle Plugin and Gradle Wrapper |

## Architecture

```mermaid
flowchart TD
    GPS["Android location updates"] --> DRIVER["Driver app"]
    DRIVER --> MAP["MapLibre map"]
    DRIVER <-->|"Presence and ride responses"| FIREBASE["Firebase Realtime Database"]
    FIREBASE --> GEO["GeoFire driver locations"]
    GEO --> RIDER["Zcar Rider app"]
    RIDER -->|"Ride requests"| FIREBASE
```

When the driver goes online, the location repository publishes the driver's coordinates to GeoFire so the rider app can discover them by proximity. The repository also registers Firebase disconnect cleanup to remove stale driver location records. The two apps use their shared backend to exchange ride requests and responses.

## Project layout

| Path | Contents |
| --- | --- |
| [app/src/main/java](app/src/main/java) | Kotlin source for authentication, driver onboarding, home and map screens, repositories, and messaging services |
| [app/src/main/res](app/src/main/res) | XML layouts, navigation resources, strings, themes, and drawables |
| [app/build.gradle.kts](app/build.gradle.kts) | Android build configuration and app dependencies |
| [gradle](gradle) | Shared Gradle configuration and wrapper files |

Start with `LocationRepository.kt` for online presence and GeoFire updates, `HomeViewModel.kt` and `MapFragment.kt` for the driver home flow, and `RiderRequest.kt` and `DriverResponse.kt` for the request and response models.

## Getting started

### Prerequisites

- Android Studio and the Android SDK components requested by Gradle
- An emulator or device running Android API 24 or later. The app targets API 36.
- A development Firebase project and the service settings required by your build
- A compatible Zcar Rider build connected to the same backend for end-to-end testing

### Installation

```bash
git clone https://github.com/level-0-coder/zcar-driver-android.git
cd zcar-driver-android
```

1. Open the repository in Android Studio and sync Gradle.
2. Register the driver app with application ID `com.example.zcar` in Firebase and place the matching `google-services.json` in `app/`.
3. Configure the authentication provider, Realtime Database, Storage, messaging, and the map and LocationIQ settings used by your development environment.
4. Select the `app` configuration, run it on a device or emulator, and grant the location permissions requested by the app.

To build a debug APK after configuration, use `./gradlew :app:assembleDebug` on macOS or Linux, or `.\gradlew.bat :app:assembleDebug` in Windows PowerShell.

## Usage

1. Sign in and complete the driver profile and vehicle details.
2. Open the map and switch to **Online** to become discoverable.
3. From the companion Rider app, select a nearby pickup point and send a ride request.
4. Open the request on the Driver app, respond, and check that the rider receives the updated status.
5. Switch **Offline** when you finish testing.

## Testing

| Scenario | What to verify |
| --- | --- |
| Driver registration | Driver details and vehicle information are saved and available when reopening the app. |
| Availability toggle | The rider can discover the driver while online, and the driver disappears from discovery after going offline. |
| Location updates | The map marker follows the test device, and backend coordinates update while online. |
| Connection loss | The backend clears the driver's location when the Firebase connection drops. |
| Ride-request response | A request from a nearby rider reaches the driver, and the response reaches the rider. |

## Contributing

Use [GitHub Issues](https://github.com/level-0-coder/zcar-driver-android/issues) for bug reports. Include the Android version, steps to reproduce, and the expected result. For pull requests, describe the change and the driver flows you verified.

