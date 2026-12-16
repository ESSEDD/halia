# Halia: project context

The why, the who and the how of Halia, for any person or agent about to touch the code. It
describes the app as it is. When a change makes a line here untrue, the same pull request fixes it.

1. [Vision](#1-vision)
2. [Principles and voice](#2-principles-and-voice)
3. [How the app behaves](#3-how-the-app-behaves)
4. [Architecture](#4-architecture)
5. [Quality and workflow](#5-quality-and-workflow)
6. [Design system](#6-design-system)
7. [Decisions and open questions](#7-decisions-and-open-questions)
8. [Known quirks](#8-known-quirks)

## 1. Vision

Vertical short-form video (TikTok, Reels, Shorts) works like a slot machine: you never know
whether the next one will be good, and that uncertainty is what keeps people scrolling.

Halia does not try to remove social media, which today would mean being cut off from other
people. It looks for balance, with three goals, in this order:

1. **Awareness:** you know how much time goes there.
2. **Friction:** something stands in front of the addictive formats, without forbidding them.
3. **Healthy use:** the person regains control; the app does not take it away.

**Who it is for:** anyone with a phone, from a teenager on TikTok to an older person on Facebook.
So it has to be understood without technical knowledge, the permissions need real guidance, and
the apps of every generation count.

## 2. Principles and voice

**Social media, for the social part.** Friends, messages and the people you follow are protected.
What an algorithm picks to keep you there (Reels, Shorts, Explore, "For you") is held back. Every
feature answers one question: *does this protect the social part or hold back the algorithmic one?*

1. **The problem is the design, not the person.** Halia never blames, shames or lectures.
2. **Accompany, don't prohibit.** The goal is moderation by choice, not abstinence.
3. **Start from real behaviour:** the reflex of taking the phone out, the endless scroll.
4. **A helper, not a watchdog.**
5. **It adapts to each person,** who can always adjust it.
6. **Absolute privacy.** Nothing leaves the phone: no ads, no analytics, no `INTERNET` permission.
7. **Halia takes care of it.** Good defaults; settings are never required.
8. **Stop the autopilot, not the intent.** A video chosen on purpose is never cut off halfway. A
   protection that gets in the way gets switched off, and then it protects nobody.
9. **Friction that repeats identically stops being friction.** It varies, and it grows with use.
10. **Halia lives outside its own app:** in the pause, the block and the widget. The app itself is
    understood at a glance; it is not a control panel.

**Voice:** an honest friend with a light touch of humour, a calm mirror, and a reminder of life
outside the screen. Short sentences, facts first, then a choice that belongs to the user.

> "11th time today. Looking for something, or is your hand going on its own?"

## 3. How the app behaves

```
Today      The day in a picture and one line from Halia.
Progress   The week told as a story: what changed and where the time goes.
Apps       The list. Each app's screen is the only place where that app is configured.
Settings   Level, night, schedules, permissions, privacy.

Outside the app: welcome · pause · block · time notice · widget · summaries
```

Every setting lives in exactly one place.

**The day** runs from 06:00 to 06:00 local time, so a late night belongs to the day being lived.
Times are stored as timestamps, and the day is worked out when reading (`HaliaDay`).

**The pause** appears when opening a supervised app and grows along the day:

| Level | Greeting | Question | Wait | Challenge |
|---|---|---|---|---|
| Gentle | 1st open | from the 2nd | never | never |
| Balanced (default) | 1st | 2nd to 5th | 6th to 10th | from the 11th, or at night |
| Firm | 1st | 2nd | 3rd to 5th | from the 6th, or at night |

- There is a general level, and each app can have its own.
- **The answer has consequences.** "See my friends" opens the app without Reels for a while;
  "nothing in particular" gives a shorter session. Asking without acting on it would be theatre.
- **Nothing moves.** The filled button at the bottom is always the way out, also on the first open,
  so a tap out of habit leaves. Ways in are outlined, above it, in a fixed order. What varies is
  the wording, the question and the kind of challenge.
- Waits ask something useful instead of only counting down, and screen readers hear them announced.
- The wait starts at 10 seconds and grows 2 with each open, up to 20.
- Two challenges take turns: a word backwards, and what for in three words. A wrong answer is never
  punished. The session that follows is of 5 minutes, as it is over the goal of the app.
- A schedule decides over the level.
- Every pause offers "Why?", which explains the rule in force.

**Reels, Shorts and Explore** are hidden when entering them, before anything plays. The block
screen never offers "ten more minutes": the choice between hidden and a daily quota is made in the
app's screen. The quota is 10 minutes, back at 06:00, and the video in progress always finishes.
**A Reel or a Short someone sends you is social:** it plays whole, and Halia stops
the move to the next one. TikTok has a quota of videos for each session.

**When the time of a session is up,** a card says so without covering the video for long: it offers five
more minutes or leaving, and then shrinks to a chip. Nothing is cut off.

**Lowering a protection waits 30 seconds;** raising it is immediate. That short wait is enough to
let an impulse pass.

**Goals belong to each app,** or the app has no goal. The general goal only counts the apps that
have one, so a long video chosen in an app without a goal never puts anybody "over". Reaching a
goal is said once, as a fact, and nothing is closed. A goal is information, not a protection, so it can
be changed at once.

**Time has to be felt, not studied:** proportions and everyday equivalents ("almost an episode and
a half of a series") instead of tables. App totals always add up to the headline. Progress says
what changed, never with a colour that judges.

**Halia stopped by Android:** Today says since when, and how to turn it back on.

**The welcome** has four steps: which apps, the permissions, battery, goals. The accessibility step
says in plain words what it is, what it is used for and what Halia never does, and warns about
Android's "full control" message beforehand. It is also the prominent disclosure that Google Play
asks for.

## 4. Architecture

```
  Screens (Compose + ViewModels)     Accessibility service
                 ↘                  ↙
             :domain, Halia's rules
                        ↓
                :data, all on the phone
```

| Module | What | Depends on |
|---|---|---|
| `:domain` | The rules. Pure Kotlin: time and settings come in as parameters | nothing |
| `:detection` | One sensor per app: turns a screen into facts. Pure Kotlin | `:domain` |
| `:data` | What Halia remembers: Room and DataStore | `:domain` |
| `:app` | Compose, view models, the service, overlays, the widget, Hilt | all of them |

The modules exist so that the compiler enforces the boundaries: a rule cannot import Android.

### The service: sensors → rules → actions

`AntiScrollAccessibilityService` only deals with Android's lifecycle. The work is in
`app.halia.service`, in small `@ServiceScoped` classes:

| Class | What it does |
|---|---|
| `Supervision` | Each event: which app is on screen, and measuring it |
| `AppGuard` | Applies to that app the protections it has |
| `SessionGate`, `PauseOpener` | Sessions, their end, schedules, opening the pause |
| `ShortFormGuard`, `VideoCovers`, `VideoExit` | Reels and Shorts: looking, covering, leaving |
| `TikTokGuard` | Video quota and strict mode |
| `ShortFormTime`, `TimeUp`, `GoalNotice` | The daily quota, the end of a session, a goal reached |
| `UsageRecorder` | Time on screen |
| `ActiveScreen`, `EventStream`, `ServiceOverlays` | The edges with Android |

Rules that are easy to break:

- **Never rename or move the service class, `HaliaWidget`, `TimePromptActivity`, `MainActivity`, the
  receivers or the notification channels.** Android stores those names. With a new one, an update
  would leave Halia switched off. That is why one class still carries the project's former name.
- **Halia's own screens tell the service that they are open through their lifecycle**
  (`OwnScreens`), not through window events, which Android can merge. Time on the pause is never time
  in the app.
- **An app in a floating window is not open.** An event only counts if its app has the active window.
- **What is drawn over other apps is plain views,** not Compose: they appear at once.
- **Screen reading costs calls into the other app.** Look ids up, do not walk the tree, and put a
  bound on any walk.

### Sensors

Ids and texts of other apps are not a public contract: they change without notice. So each app has
its own sensor, tested on captures of real screens whose texts were replaced on the phone.

Debug builds include `ScreenCaptureService`, which is never part of a release. It saves the screen
in front already sanitised: every text becomes a placeholder, and only names of resources pass as
ids. When an app changes its screens:

1. Note the value of `enabled_accessibility_services`, to restore it later, and enable the capture
   service alone:
   `adb shell settings put secure enabled_accessibility_services app.halia/app.halia.capture.ScreenCaptureService`
   and `adb shell settings put secure accessibility_enabled 1`.
2. Open the screen, wait for it to settle, and run
   `adb shell am broadcast -a app.halia.CAPTURE -p app.halia --es name youtube-home`.
3. `adb exec-out run-as app.halia cat files/captures/youtube-home.json > youtube-home.json`, then
   `adb shell run-as app.halia rm -r files/captures`.
4. **Read the file before committing it.** `FixturePrivacyTest` is a safety net, not the review.
5. Add it to the fixtures with a failing test, and fix the sensor. Keep the old captures: not
   everybody updates their apps.

A new id has to be in the sensor's `lookupIds`. Do not use `uiautomator dump`: it suspends the
accessibility services and keeps the texts.

### Data

| What | Where |
|---|---|
| Settings, schedules, added apps | DataStore, `settings.json` |
| Running sessions | DataStore, `sessions.json` |
| What happened | Room, `history.db`: one append-only table of events |

- An event is time on screen, a pause shown, going in, staying out or a block, with the app's package
  name. Nothing read from a screen is stored. Events older than 120 days are folded into a total per
  app.
- `SHORT_FORM` events (seconds in front of Reels or Shorts, only while there is a quota) are also
  inside the time on screen. Never add the two.
- The stored names never change. A change of schema needs a migration and its exported schema.
- A new setting is a new field with a default value.
- **The service's main thread never touches the disk.** `HaliaData` loads once in the background;
  from then on, reads come from memory and writes are queued.
- **No cloud backup.** Settings and history can only go straight from one phone to another.

### Screens

A screen is a composable that takes an immutable state and callbacks. Its view model offers a
`StateFlow`, null until the data is loaded. Whatever writes to the history goes through `Recorder`,
which also refreshes the widget. Every text is in `res/values/strings_*.xml`.

Kotlin, KSP, AGP and Hilt go up together: newer versions of Hilt need a newer Kotlin or AGP.

## 5. Quality and workflow

From `android/`, with JDK 17 or newer:

```sh
./gradlew assembleDebug test
./gradlew :domain:koverVerify :detection:koverVerify :data:koverVerifyDebug   # 90 % of lines
./gradlew lint detekt ktlintCheck                                             # no baselines
./gradlew verifyRoborazziDebug                                                # screens
```

| What | How |
|---|---|
| Rules | Many unit tests |
| Sensors | Hand-written shapes, and captures of real screens |
| The service | `ServiceTest` runs the real one on a simulated phone. **A bug of the service starts here, as a failing test** |
| Screens | An image of each one, in light and dark, the important ones also with text at 200 % |

After changing a screen on purpose, run `./gradlew recordRoborazziDebug` and look at the images. The
figures in them are invented and add up (`Samples`). Never use real ones, nor real profiles or feeds.

- `main` always works and is protected by CI. Every change goes on a short branch (`feat/`, `fix/`,
  `refactor/`, `docs/`, `chore/`) and becomes one commit.
- The repository is in English. The app speaks Spanish today; English comes later.
- No signing keys, builds or personal data in the repository.
- No networking or proprietary libraries, so that Halia stays compatible with F-Droid. No crash
  reporting: the diagnostic log stays on the phone, and only its owner can export it.

## 6. Design system

> Every element on screen must serve a principle. If it doesn't, it goes.

**Daylight.** Halia is the opposite of a feed: soft, natural light, like looking up from the screen
towards a window. The sky follows the time of day, which places you in the present. There is no
mascot and there are no chat bubbles: the personality is in the sky, the voice and the numbers.

**Type:** Outfit, for everything, in six roles. No other sizes exist.

| Role | Use | Size · weight |
|---|---|---|
| Number | The main figure (unit at 30) | 96 · 200, 250 on dark |
| Title | Screen name, the question of the pause | 28 · 700 |
| Line | What Halia says | 20 · 600 |
| Text | Explanations | 17 · 400 |
| Button | Actions | 17 · 700 |
| Label | Context and captions | 15 · 700 |

**Sky**, light and dark:

| Time | Light | Dark |
|---|---|---|
| Morning, 6 to 12 | `#CFE1F8 → #FBF8F3` | `#1B2540 → #3A3040` |
| Afternoon, 12 to 18 | `#BFD7F3 → #F7F8FB` | `#0F2238 → #151A24` |
| Sunset, 18 to 21 | `#F7C9A9 → #F4D6DE → #FBF6F1` | `#3A2233 → #18141E` |
| Night, 21 to 6 | `#1C2142 → #3A3B66` | `#0E1124 → #20244A` |

Colours are tokens in `HaliaColors`. Text is at least 4.5:1 and outlines at least 3:1. Dark mode is
designed, not inverted. **Colour never judges:** there is no alarm red.

**Colours of the apps** appear only in charts, next to the app's real icon, and are the ones people
already know. The order is fixed and neighbours stay apart for colour-blind people.

| App | Light | Dark |
|---|---|---|
| Instagram | `#EE8320` | `#F59A3C` |
| YouTube | `#E0261B` | `#F04A3E` |
| TikTok | `#1E2433` | `#D9DCE3` |
| Facebook | `#1877F2` | `#4A95F5` |

**Accessibility:** targets of 48 dp, text up to 200 % without cutting, labels for screen readers,
reduced motion respected. A countdown is announced at the start, at 5 s and at the end, not each
second.

## 7. Decisions and open questions

| Topic | Status |
|---|---|
| Business model | Free, open source, non-profit, GPL v3, so no derivative can be closed and filled with tracking |
| Syncing between devices | No: it would mean uploading data somewhere |
| Distribution | Not published yet. F-Droid and Google Play are options |
| Google Play | The main risk: it restricts accessibility services used for other purposes, and may reject the app even with a prominent disclosure |
| iOS | Apple only allows blocking whole apps, so "only Reels" is not possible there |
| "Messages only" from the pause | Idea: it needs a capture of Instagram's inbox |
| YouTube without recommendations or autoplay | Idea, not built |
| Watching specific sites in the browser | Idea, not built |

## 8. Known quirks

- **Shorts opened by a link:** the next one is not noticed if it is by the same creator. Sponsored
  ones show no creator and are let through. Up to about a second of the next one can be seen.
- **A link to a Short opened while another Short is on screen** can look like moving to the next one.
- **The Explore cover leaves a strip visible** behind Instagram's floating navigation bar.
- **A floating video stays over the pause.** The way out is as wide as the screen, so part of it is
  always free.
- **Restarting the service with a supervised app open** can leave it without scroll events until the
  next change of window. The place to fix it is `Supervision.onContent`.
- **The quota of Reels and Shorts** also counts the ones somebody sends, because from outside they look
  the same. It can be wrong by a second or two for each visit.
- **Facebook plays normal videos and Reels in one viewer** and nothing tells them apart. The one you
  open plays whole and the next one goes back, whatever it is. The viewer numbers its videos and the
  first one is 1. A quick swipe sends a single event, so that number cannot be learned on the way. Its
  Reels shelf on the home is not covered. Seen with version 590.1, in Spanish.
- **The TikTok quota is for each session,** not for the day.
- **Schedule timers** can fire an hour early or late on the day the clocks change.
