# 6. Kotlin Multiplatform mobile app

- Status: accepted
- Date: 2026-09-29
- Related: [ADR 1: Web frontend stack](0001-web-frontend-stack.md)

## Context

Lexis needs a phone app as well as the web app, so a reader can photograph a page in a library or a museum and read it on the spot. It has to run on Android and iOS, use the same backend and account as the web app, and be built and tested by the one or two people working on mobile. The course grades testing and CI, so the shared code has to be testable from the start.

## Decision

- Kotlin Multiplatform with Compose Multiplatform, over two native apps in Kotlin and Swift. The screens, view models, networking and tests are written once in `mobile/shared`. `androidApp` and `iosApp` only start the app.
- Platform code only where the platforms differ, with `expect`/`actual`: the camera and photo decoding and cropping, the HTTP engine (Ktor with CIO on Android and Darwin on iOS), and storing the session cookie and the theme.
- The app calls the backend's REST API directly, with the same cookie session as the web app. The backend address is read from `mobile/local.properties` when the app is built.
- MVI screens: each screen has a `ViewModel` with a `StateFlow` of its state, events in and effects out. Koin wires the dependencies.
- Shared tests in `commonTest` with kotlin.test and Ktor's `MockEngine`. `mobile/check.sh` runs them on Android and iOS and builds the Android app.

## Consequences

- A feature is written once and appears on both platforms. About 10,500 lines of the app are shared and fewer than 400 are platform code.
- The mobile app follows the web app closely, because both use the same API and the same words.
- iOS builds need a Mac with Xcode. CI runs on Linux, so it runs the shared tests on Android only; the iOS tests run in `check.sh` on a Mac.
- The camera can't be tested in the iOS simulator; there you choose a photo from the library.
- A phone has to reach the backend on the same network, and changing its address means rebuilding the app.
