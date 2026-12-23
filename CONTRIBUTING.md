# Contributing to Cadence

Cadence is a small Android app: one screen that says what today's training session is, one
that shows the week's volume, and a runner that walks you through the session. Everything
runs on the phone. There is no account, no server, and no network permission.

Bug reports, tests, documentation fixes and small features are all welcome. If you are
picking your first issue, look for `good first issue`.

## Set up

You need JDK 17. The `core` module is plain Kotlin and needs nothing else; the `app` module
also needs the Android SDK with `compileSdk 34`.

```bash
git clone https://github.com/phanindrasai27/cadence.git
cd cadence
```

Check what you have:

```bash
java -version        # 17
echo $ANDROID_HOME   # set for app-module work, e.g. ~/Android/Sdk
```

## Run the tests

```bash
gradle :core:test          # the logic suite, plain JVM, no device or emulator
gradle :app:assembleDebug  # builds the debug APK
```

The screenshot tests render the real composables on the JVM and write PNGs to `/tmp/shots`:

```bash
gradle :app:testDebugUnitTest --tests "dev.cadence.app.ScreenshotTest"
```

CI runs `:core:test`, the screenshot renders, the protocol checks, an unsigned release size
gate and a signed release. The signed release job needs repository secrets, so it does not
run on a pull request from a fork.

## What is where

```
core/       pure Kotlin: the catalogue, the session planner, energy, weekly volume, plans
            every behaviour here has a test file next to it in core/src/test
app/        Compose UI, dark only, one Activity, the rest timer service, the store
library/    the exercise data the app ships: library.json, the art, the licences
library/tools/  the scripts that build library.json (fetch_sources.py, then build_library.py)
protocols/  the protocol library, its schema, its validator and its lock files
```

## What a good pull request looks like

- One concern per pull request. A fix and a refactor in the same diff are two pull requests.
- A change to `core` comes with a test that fails before the change and passes after it.
  Say which command proves it in the description.
- A change to a screen comes with a screenshot, either from the screenshot tests or from a
  device.
- The subject line is lowercase, imperative, and says what changed:
  `day: a slot that does not fit is said out loud`, `build: fail before the artifact exists`.
- Keep the comments explaining *why*. The code already says what it does.

## Two things that will get a pull request closed

- **A network permission.** The app has none on purpose, and its README says so. Anything
  that phones home changes what the app is.
- **Hand edits to the protocol data.** `protocols/protocols.json`, `protocols/papers.lock.json`,
  `protocols/protocols.id-lock.json`, `protocols/validate.py` and the generated
  `protocols/AT-A-GLANCE.md` go through the diff review bot, not a direct edit. If something
  there is wrong, open an issue with the case that shows it and the validator's output.

## Claiming an issue

Comment on the issue with what you plan to do before you start, so two people do not write
the same patch. If your plan turns out to be wrong once you are in the code, say so on the
issue and change course there rather than in silence.

## Licence

The code is MIT. The exercise data in `library/` is CC BY 4.0 from MoveKit, and the
attribution in the README has to stay.
