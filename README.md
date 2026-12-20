# App Lock

A small personal Android app that locks the apps you choose behind your fingerprint. Open a locked app and App Lock covers it straight away, then asks for your fingerprint before showing it.

Built for, and only tested on, a Pixel 11 Pro XL running Android 17. It is meant to be sideloaded, not published on Google Play.

## Features

- **Pick apps to lock.** A searchable list of your installed apps, each with a switch.
- **Fingerprint only.** Uses the system biometric prompt with strong biometrics and no PIN fallback.
- **Relocks automatically.** Apps lock again when you go to the home screen or an unlocked app, and when the screen turns off.
- **Links between locked apps just work.** Opening one locked app from another (for example, a GitHub link in Slack) asks once per app and then stays open.
- **No content flash.** A black cover goes up the moment a locked app opens, before the lock screen appears.
- **Protect App Lock (optional).** Also locks Settings and the package installer, so App Lock can't be force-stopped, turned off or uninstalled without your fingerprint. If no fingerprint is enrolled, those stay open so you can't lock yourself out.
- **App Lock locks itself.** Its own settings need your fingerprint every time you open it.
- **Nothing leaves the phone.** No internet permission, no analytics. The locked-app list is stored on the device, and unlock state lives in memory only.

## How it works

```
locked app opens
      |
      v
Accessibility service sees the new active window
      |
      v
black cover drawn over the app  -->  lock screen opens in its own task
                                            |
                                            v
                                   fingerprint prompt
                                    |             |
                                 success        cancel
                                    |             |
                          lock screen closes   sent to home screen
                          app is revealed
```

| Part | File | Job |
|---|---|---|
| `LockService` | `app/src/main/java/dev/al/applock/LockService.kt` | Accessibility service that watches which app is in front, draws the cover and starts the lock screen |
| `LockPolicy` | `app/src/main/java/dev/al/applock/LockPolicy.kt` | Plain Kotlin rules for when to lock, fully unit tested |
| `LockActivity` | `app/src/main/java/dev/al/applock/LockActivity.kt` | The lock screen and fingerprint prompt |
| `MainActivity` | `app/src/main/java/dev/al/applock/MainActivity.kt` | App picker with search and the Protect App Lock switch |
| `Fingerprint` | `app/src/main/java/dev/al/applock/Fingerprint.kt` | Wrapper around the platform `BiometricPrompt` |

The app uses Kotlin, Jetpack Compose and Material 3 with your phone's dynamic colors. It needs no extra libraries beyond Compose and the Activity library.

## Install

You need the Android SDK (Android Studio includes it) and a phone with USB debugging turned on.

```sh
# Build the debug APK (Android Studio's bundled JDK works)
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :app:assembleDebug

# Install it on the phone
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then on the phone:

1. Open **App Lock** and unlock it with your fingerprint.
2. Tap **Open Accessibility settings**, find **App Lock**, and turn it on.
3. If the switch is greyed out, go to Settings > Apps > App Lock, tap the three-dot menu, choose **Allow restricted settings**, and try again.
4. Back in App Lock, switch on the apps you want to lock.

Try it with a harmless app such as Calculator before turning on **Protect App Lock**.

## Tests

```sh
./gradlew :app:testDebugUnitTest
```

The unit tests cover the lock rules in `LockPolicy` and the app search filter.

## Limits

App Lock is a privacy screen against someone casually picking up your phone. It is not encryption, and it can't stop someone who has your phone for a while.

- **Recent-apps previews** can still show a locked app's content. Android doesn't let one app hide another app's preview. Turn on the app's own privacy setting where it has one (for example Signal's Screen security), or use Private Space.
- **Split screen, picture-in-picture and external displays** aren't covered. Only the app you're actively using is checked.
- **Face unlock counts.** Android treats Pixel face unlock as a strong biometric, so it can unlock apps too. To keep it fingerprint only, open Settings > Security > Face & Fingerprint Unlock > Face and turn off **App sign-in and payments**.
- **Safe mode, ADB and notification previews** get around any app locker.

For apps that need real isolation, Android's **Private Space** is the stronger option: locked apps are stopped and hidden from recents, notifications and other apps.
