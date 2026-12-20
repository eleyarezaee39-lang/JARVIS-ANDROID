# JARVIS-ANDROID

A multilingual Android assistant built and tuned specifically for the user's Honor 90 Lite (8 GB RAM, ARM64). Other phones are outside the target scope.

## Project direction

JARVIS is designed to be free-first: local inference, no subscription, and no paid AI API. After a compatible model is copied to the phone, text generation runs on-device.

## Implemented in the current development branch

- Selectable speech recognition and text-to-speech languages: Persian, English, Arabic, Turkish, German, French, Spanish, Russian, Chinese and Hindi (actual availability depends on the device's installed speech services).
- Saved speech language, speech rate, avatar preference, and the latest eight conversation turns across app restarts.
- Basic device skills: time/date, battery, Wi-Fi/Bluetooth/system settings, camera intent, and web search.
- Manual import of a GGUF model into app-private storage, with file signature validation.
- Native Android JNI bridge to the open-source llama.cpp runtime, built for ARM64 CPU inference on the Honor 90 Lite; CPU thread count adapts to the available cores.
- Model-native chat-template formatting using each GGUF model's embedded default template when supported, with a plain-text fallback.
- Local prompt generation with a bounded 2K context and token batches sized for mobile memory.
- Automatic activation of the most recently imported GGUF model on app startup.
- Model weights are not bundled in the APK.

**Build verification is pending for the native llama.cpp integration.** A successful previous APK build predates this native runtime commit. The current Actions run must pass before this revision can be called installable.

## Model compatibility

The app currently expects the user to select a compatible GGUF file. The primary evaluation target for the Honor 90 Lite (8 GB RAM) is Qwen3 1.7B Q4_K_M; verify exact model format, chat template, memory use, speed, and Persian quality on the physical phone before treating it as final. A 1B–3B quantized model is only an evaluation target for an 8 GB phone, not a guarantee: actual RAM use, speed, heat, battery impact, tokenizer/chat-template behavior, and model quality must be tested on the Honor 90 Lite.

The current inference bridge uses a general multilingual assistant prompt, but does not yet apply each model's native chat template. This can materially reduce answer quality. A curated model download/catalog, model-specific templates, robust tool calling, and expanded skill routing remain follow-up work. Do not assume every GGUF file is a chat model or that every open-weight model has unrestricted licensing.

## Build

GitHub Actions builds a debug APK for ARM64 only, targeting the Honor 90 Lite. The current minimum Android version remains API 33 (Android 13), matching the upstream llama.cpp Android example. The native build requires Android SDK 36, NDK 29.0.13113456, CMake 3.31.6, JDK 17, and Gradle 8.13. The llama.cpp source is pinned as a Git submodule.

## Next steps

- Verify the native CI build and fix any NDK/CMake/API incompatibilities.
- Test model loading and Persian generation on the physical Honor 90 Lite.
- Add a curated model selector/download flow with size and storage checks.
- Tune memory use, thermal behavior, CPU threading, audio, and local model settings specifically on the Honor 90 Lite.
- Test model-native chat-template behavior across recommended GGUF files and improve inference cancellation (basic conversation persistence is now implemented).
- Connect the model to a permission-checked skill router; sensitive actions must require confirmation.
- Add offline wake phrase only with explicit opt-in and a persistent foreground notification.
- Add optional camera understanding and user-controlled local memory.

## Privacy and safety

- Microphone access starts only after the user taps the talk button.
- Model files are stored in app-private storage and can be removed by uninstalling the app.
- No AI API key is embedded in the APK.
- Device actions must be limited to explicit, permission-checked Android intents. Calls, messages, payments, and other sensitive actions require confirmation.
