# JARVIS-ANDROID

A Persian-first Android assistant for the Honor 90 Lite and compatible Android devices.

## Current milestone (0.2.0)
- Persian voice input through Android SpeechRecognizer.
- Persian spoken responses through Android TextToSpeech (device language support required).
- Futuristic dark JARVIS interface.
- Safe on-device commands: tell the time/date, report battery percentage, open Wi-Fi/Bluetooth/system settings, launch camera, and search the web.
- Microphone is only activated after the user taps the talk button.

## Planned milestones
1. Conversational AI: connect to a secure AI backend. API secrets must stay on the backend, never inside the APK.
2. App and device skills: add supported Android actions with explicit confirmation for sensitive operations.
3. Wake phrase: evaluate an always-listening foreground service, with a visible notification, battery controls, and user opt-in. Android/OEM restrictions may limit background microphone operation.
4. Vision: optional camera/image understanding with explicit permission.
5. Memory and personalization: user-controlled memory with clear reset and privacy controls.

## Important limitations
This is an evolving assistant, not a fictional all-powerful system. Android permissions, background execution rules, network availability, model access, and device capabilities limit what it can do. Calls, messages, payments, unlocking, and other sensitive actions must require user confirmation.

## Build
The GitHub Actions workflow builds a debug APK and uploads it as an artifact for 14 days. Open the Actions tab, select the latest successful Android build, and download the `JARVIS-ANDROID-debug-apk` artifact.

Requirements: Android Studio, Android SDK 35, JDK 17.

## Privacy and security
- Microphone access is requested at runtime and starts only after user interaction.
- No AI provider API key is embedded in the Android application.
- Do not commit API keys, passwords, or personal tokens.
