# JARVIS-ANDROID

A Persian-first Android voice assistant for the Honor 90 Lite and other Android devices.

## First milestone
- Native Android application in Kotlin
- Persian interface
- Speech-to-text using Android SpeechRecognizer
- Spoken replies using Android TextToSpeech
- A safe, modular local command router
- Wake-word support is a later milestone; the first build uses a clear listen button to avoid always-on microphone use.

## Requirements
- Android Studio
- Android SDK 35
- JDK 17

## Build
Open the repository in Android Studio, let Gradle sync, then run the `app` configuration on an Android device (API 26 or newer).

## Privacy and safety
- Microphone permission is requested at runtime.
- Audio listening starts only after the user taps the listen button.
- Device-changing actions require explicit confirmation.
- Never commit API keys, passwords, or personal tokens.
