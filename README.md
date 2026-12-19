# JARVIS-ANDROID

A Persian-first Android assistant for the Honor 90 Lite and compatible Android devices.

## Project goal

Build a capable, voice-first Persian assistant with a JARVIS-inspired interface. The project is **free-first**: no subscription and no paid AI API are required by the intended architecture.

## Current working milestone (0.2.0)

- Persian voice input using Android SpeechRecognizer (availability and offline support depend on the device speech service).
- Persian spoken responses using Android TextToSpeech (a Persian voice package may need to be installed).
- Futuristic dark JARVIS interface.
- Basic device skills: time/date, battery level, opening Wi-Fi/Bluetooth/system settings, camera, and web search.
- Microphone starts only after the user taps the talk button.

This milestone is a prototype. It does **not** yet contain a conversational language model, always-on wake-word detection, camera understanding, or long-term memory.

## Free, offline-first AI architecture

1. **Local model runtime:** run an open-weight, quantized language model on the phone. No paid inference API and no embedded API key.
2. **Model download:** offer a user-initiated download of a compatible model, show its storage size, and allow deletion. Model weights are separate from the APK so the installer stays small.
3. **Assistant engine:** keep model inference behind an interface so the Android UI and device skills do not depend on one model vendor.
4. **Skill router:** use explicit, permission-checked Android intents for supported actions. Ask for confirmation before sensitive actions.
5. **Speech:** keep speech recognition and speech output replaceable; true offline speech depends on installed Android language packs or a separately bundled open-source engine.
6. **Optional online tools:** web search may use public/free endpoints when available, but availability and rate limits are not guaranteed. Core chat should remain usable offline after the model is downloaded.

### Device constraints

The target device is an Honor 90 Lite with 8 GB RAM. A small quantized model (initially in the 1B–3B range) is the practical evaluation target, not a promise of desktop-class performance. Actual speed, memory use, heat, battery drain, ABI compatibility, and model quality must be measured on the phone before choosing a default model.

## Roadmap

- [x] Native Android project and CI debug build.
- [x] Persian voice input/output and basic device skills.
- [ ] Add a real on-device model runtime and model lifecycle (download, storage check, load/unload).
- [ ] Connect model replies to a safe skill router.
- [ ] Improve Persian offline speech recognition and wake phrase with explicit opt-in and a persistent notification.
- [ ] Add optional camera understanding with explicit permission.
- [ ] Add user-controlled local memory with clear reset and privacy controls.

## Build and install

GitHub Actions builds a debug APK and uploads it as an artifact for 14 days. Open the Actions tab, select the latest successful Android build, and download the `JARVIS-ANDROID-debug-apk` artifact.

Requirements: Android Studio, Android SDK 35, JDK 17.

## Privacy and safety

- Microphone access is requested at runtime and starts only after user interaction in the current prototype.
- No AI provider API key is embedded in the Android application.
- Model files are stored on-device; the user should be able to remove them.
- Do not commit API keys, passwords, or personal tokens.
- Calls, messages, payments, unlocking, and other sensitive actions must require explicit user confirmation.

## License and model weights

The application code and each selected model have separate licenses. Before bundling or downloading any model, verify its license, redistribution terms, and commercial-use restrictions. Do not assume every open-weight model is unrestricted.
