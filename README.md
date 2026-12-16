<div align="center">

<img src="docs/images/logo.svg" alt="" width="96">

# Halia

**Social media, for the social part.**

An Android app that puts gentle friction in front of algorithmic feeds (Reels, Shorts, TikTok,
Explore) and leaves your friends and your messages alone. Everything stays on your phone.

[![CI](https://github.com/ESSEDD/halia/actions/workflows/android.yml/badge.svg)](https://github.com/ESSEDD/halia/actions/workflows/android.yml)
[![License: GPL v3](https://img.shields.io/badge/license-GPLv3-blue.svg)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?logo=kotlin&logoColor=white)
![No tracking](https://img.shields.io/badge/tracking-none-success)

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/screens-dark.png">
  <img src="docs/images/screens-light.png" alt="Five screens of Halia: the pause asking what you came for, the wait, Reels hidden, Today and Progress" width="100%">
</picture>

<sub>Screens of the app, with invented figures. The interface is in Spanish.</sub>

</div>

## Why

Short video feeds work like slot machines: you never know whether the next one will be good, and
that uncertainty is what keeps you scrolling. Halia starts from one idea: **the problem is the
design, not the person.** It never blames or lectures. It is on your side, against the algorithm.

## What it does

- **A pause before you go in.** The first time of the day it says hello. Later it asks what you came
  for, then it makes you wait, and after many opens it sets a small challenge. The way out is always
  the same button, in the same place.
- **Hides what the algorithm picks:** the Reels of Instagram and Facebook, Shorts and Explore, or gives
  short videos a small daily quota. A Reel that a friend sends you still plays whole; Halia only stops
  the jump to the next one.
- **Tells your time in human terms:** "almost an episode and a half of a series", instead of one
  more chart.
- **You set the pace:** three levels, a goal for each app or none, and schedules. Raising a
  protection is immediate; lowering it takes 30 seconds, enough for an impulse to pass.
- **Light and dark,** with a sky that follows the time of day.

## Privacy

**The app does not ask for the Internet permission,** so Android itself guarantees that nothing
leaves your phone. No accounts, ads or analytics, and no copy in the cloud.

Halia uses the Accessibility service to know which app and which screen are open. It stores times
and decisions, never what you read or write. It is open source so that anybody can check it.

## Download

[**Halia 2.0**](https://github.com/ESSEDD/halia/releases/tag/v2.0) is the first public version, for testing. It needs
Android 8.0 or newer. The page of the release says how to install it, step by step.

## Inside

| Path | What |
|---|---|
| [`android/domain`](android/domain) | The rules, in pure Kotlin |
| [`android/detection`](android/detection) | Reading the screen: one sensor per app, tested on sanitised captures of real screens |
| [`android/data`](android/data) | Room and DataStore, all on the phone |
| [`android/app`](android/app) | Jetpack Compose, the accessibility service and the widget |
| [`AGENTS.md`](AGENTS.md) | The context of the project: principles, architecture, design and known quirks |

## Build

You need JDK 17 or newer and the Android SDK; the JDK inside Android Studio works.

```sh
cd android
./gradlew assembleDebug                # debug APK
./gradlew test                         # unit tests
./gradlew lint detekt ktlintCheck      # analysis and formatting
./gradlew verifyRoborazziDebug         # compares every screen with its image
```

## Contributing

Problems, ideas and code are welcome, in English or Spanish. [`CONTRIBUTING.md`](CONTRIBUTING.md) says how.

Halia is designed and directed by [ESSEDD](https://github.com/ESSEDD) and written with the help of
AI coding tools, with tests and reviews at each step.

## License

[GNU GPL v3](LICENSE). Halia exists for the common good, not for profit. It comes without warranty.

Halia is an independent project. It is not affiliated with Instagram, Facebook, YouTube, TikTok or any
other app it works with; their names belong to their owners.
