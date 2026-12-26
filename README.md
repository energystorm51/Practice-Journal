# Practice Journal · 功课本

An offline Android app that turns long-term goals into daily practice targets.

I used to track my practice goals across different notepad pages on my phone. It was easy to miscalculate or forget to log, and I couldn't see how much I was practising each day. Practice Journal keeps it all in one place and does the maths.

- **Daily goals:** set a target for each practice, then log a count or tick it off.
- **Long-term goals:** set a total and a deadline, and the app works out how much to do each day, week, month or year. If you fall behind or get ahead, it spreads what's left over the time remaining. Goals can also be open-ended.
- **Calendar and streaks:** a lotus marks every day you met all your daily goals. It gains gold rays when you're also on track with your long-term goals.
- **Reminders:** they repeat through the day at times you choose, and stop once your daily goals are done.
- **Private:** no account, no ads and no internet permission.

The interface is in Mandarin Chinese, and the practice types are the ones I use. What changed in each release is in the [changelog](CHANGELOG.md).

## Install

### On an Android phone

You need Android 13 or later on an arm64 phone, which covers most recent ones.

**Download it:** get the APK from the [latest release](https://github.com/energystorm51/practice-journal/releases/latest) and open it on your phone. If asked, allow your browser or file app to install unknown apps.

**Or build it yourself:** do the [Mac setup](#mac-setup) below once, turn on USB debugging on the phone and connect it to your computer. Then, from the project folder, run:

```bash
./gradlew installDebug
```

This builds the app and installs it on the phone. The downloaded and self-built versions are signed with different keys, so uninstall one before installing the other. Uninstalling deletes the app's data.

**If reminders don't arrive:** some phones, Xiaomi and Redmi especially, close apps in the background. Allow notifications, turn on autostart (自启动) and set the battery saver to no restrictions (无限制) for the app. The app's settings page (设置) has shortcuts to these.

### Mac setup

Install JDK 17 and the Android SDK with [Homebrew](https://brew.sh), then get the code:

```bash
brew install --cask temurin@17 android-commandlinetools
export ANDROID_HOME="$HOME/Library/Android/sdk"   # also add this line to ~/.zshrc
sdkmanager --sdk_root="$ANDROID_HOME" "platform-tools" "platforms;android-37.2" "build-tools;36.0.0"

git clone https://github.com/energystorm51/practice-journal.git
cd practice-journal
```

### On a Mac, with the emulator

You need a Mac with Apple silicon. After the [Mac setup](#mac-setup) above, create a virtual phone once:

```bash
sdkmanager --sdk_root="$ANDROID_HOME" "emulator" "cmdline-tools;latest" "system-images;android-36;google_apis;arm64-v8a"
echo no | "$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager" create avd \
  -n practice-journal -k "system-images;android-36;google_apis;arm64-v8a" -d pixel_9_pro
```

Start it, wait for the home screen, then build and install the app:

```bash
"$ANDROID_HOME/emulator/emulator" -avd practice-journal &
./gradlew installDebug
```

Open 功课本 from the app drawer.

## How it's built

Kotlin, Jetpack Compose (Material 3), Room, DataStore and AlarmManager, with no dependency-injection framework.

| Module | What's in it |
|---|---|
| `app/` | Screens, ViewModels, notifications and the design system |
| `core/` | Repositories, business rules and the database |

- **Store facts, derive status.** Only goals, their history and counts are stored. Streaks, targets and progress are calculated, so correcting a past day updates everything that depends on it.
- **Business rules are pure Kotlin.** They have no Android imports, so they're tested quickly on the JVM.
- **Never lose data.** Every database change ships with a migration and a test for it.

[`CLAUDE.md`](CLAUDE.md) has the full architecture and product rules. I build the app with [Claude Code](https://claude.com/claude-code), which follows the same file.

## Contributing

Pull requests are welcome. For anything bigger than a small fix, please open an issue first so we can agree on the approach.

1. Fork the repo and create a branch.
2. Make your change, following the rules in [`CLAUDE.md`](CLAUDE.md). Changes to business rules need unit tests.
3. Run the checks, which must both pass:

   ```bash
   ./gradlew test   # unit tests
   ./gradlew lint   # Android Lint, including the translation checks
   ```

4. Open a pull request against `main`, saying what changed and why. Add a screenshot if it changes the interface.

To try your change, install it with `./gradlew installDebug`, as in [Install](#install). I sign and publish the releases myself.
