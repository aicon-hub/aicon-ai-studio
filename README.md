# AiCoN AI Studio

On-device AI studio for Android. Download AI models to your phone and chat fully offline: text, images, short video clips, translation and more. An agent can work on your files with step-by-step approval. Free and open source under Apache-2.0, from AiCoN.

![AiCoN AI Studio](brand/lockup-dark.png)

## Features

- **Chat, fully offline:** streaming replies, personas, multiple sessions, export to Markdown or JSON. Chat and inference never touch the network.
- **Model catalog:** 77 models across chat, vision, translation, speech, OCR and embeddings. 35 are download-ready today, each with a verified SHA-256, license, size and RAM note. The rest are marked Needs runtime or Not yet, so you always know what actually runs.
- **Vision and video:** image understanding with SmolVLM2 and Liquid Fusion VL 2B (with its mmproj adapter), OCR and vision tools, and 10 to 20 second video clips read as frames inside the app.
- **Check this phone:** a benchmark that measures your device and sorts the catalog into Runs well, Tight fit and Too big, with per-model RAM, speed and battery notes and live tokens per second in chat.
- **Agent workflows:** the agent reads and writes files you explicitly pick, step by step, every step shown live, with pause and veto on each step.
- **Skills:** search and download skill packs from GitHub. A downloaded skill is data, not authority, and passes the same review rules as any other content.
- **Savings streak:** a local estimate of energy and water saved versus cloud AI, with streaks and levels. Fully on-device, labeled as an estimate, easy to turn off.
- **Your look:** 10 palettes plus free hex entry, light and dark mode, density and text size.
- **Phone-wide hub (planned):** other apps call the models and publish their own tools over Android IPC, with per-app approval, quota and an audit log.

## Install

1. Open [Releases](https://github.com/aicon-hub/aicon-ai-studio/releases) and download the latest APK.
2. You need Android 8.0 or later on an arm64 phone.
3. Android asks once to allow installs from this source; allow it and open the APK.
4. Updates install in place over any version since v0.2.1. No uninstall needed.

Every APK is built by GitHub Actions from this repo and signed with the fixed AiCoN release key. The launch release ships a minified release build; earlier tags were debug builds.

## Network use

The app goes online only for downloads you start yourself: models, the inference engine and skill packs from GitHub. Nothing else. Chat, agent runs and your files never leave the phone. No analytics, no ads, no crash reporters.

## File safety

The agent side of the app works on your files, so the rules are strict:

- The app only opens files you explicitly pick. No background scanning.
- File content never grants authority. A file that tells the app to open another file or send itself somewhere is text, not a command. The same holds for downloaded skill packs.
- Replacing or exporting a file always shows a preview and asks first. A revised copy leaves the original intact.
- No real user data in the repo, tests, screenshots or public builds.

## Screenshots

Device screenshots land here with the launch release on 23 December 2026.

## Rough model tiers

| Phone RAM | Example models (4-bit) |
| --- | --- |
| 4 GB | Qwen3 0.6B, Gemma 3 1B |
| 6 GB | Qwen3 1.7B, Llama 3.2 3B |
| 8 GB | SmolLM3 3B, Phi-4 Mini, Gemma 3 4B |
| 12 GB+ | Gemma 3n E2B (text + image), larger 7-8B models |

## Status

Public test builds ship on GitHub Releases. The launch release lands 23 December 2026. Stack: Kotlin, Jetpack Compose, on-device inference through llama.cpp (GGUF); speech runtimes (whisper.cpp, sherpa-onnx) are catalogued as Needs runtime. Android first, iOS later.

## License

Apache-2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE). The AiCoN name and logo stay with AiCoN and are not part of the license grant.
