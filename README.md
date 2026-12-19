# ULTRON AI (alpha 2)

A native Android assistant (Kotlin, plain Android Views, minSdk 27 / Android 8.1) built to run on a 1 GB phone such as the Samsung Galaxy A2 Core.

**Honest status:** this source was written without a compiler or an Android SDK available, so it has **never been built or run**. The first GitHub Actions build may show compile errors. Send the red error lines back and they get fixed. See `FEATURE_STATUS.md` for the full truth about each feature.

## What works in this alpha (written, untested)
- Streaming AI chat: Google Gemini (native) and any OpenAI-compatible service (OpenAI, Groq, OpenRouter, custom URL). You supply your own API key.
- Chat history (SQLite): search, rename, pin, archive, delete, share/export, JSON backup and import.
- Personality Studio: 7 profiles, tone, formality, humor, length, language, custom instructions. These are written into the real system prompt.
- Memory: manual, on/off switch, view/edit/delete/clear. Nothing is saved automatically.
- Notes, Tasks, offline calculator, offline unit converter.
- Weather (Open-Meteo, no key), with saved copy offline.
- Open Google Maps / a website, only after you confirm; action history.
- Text-to-speech (read aloud) and speech-to-text (via your phone's speech service).
- Web search with citations (Gemini only) and image input (screenshots/photos, model must support images)
- Attach text-based files (txt, md, csv, json, code...) to a chat.
- Animated orb that shows real states; Lite/Balanced/Enhanced profiles; themes; text size; reduce motion.

## Not built yet
Web search/research, Google Workspace, shopping, image search, Image/Video/Photo studios, plugins, notifications, offline AI models, PDF/Office reading, syntax highlighting, 3D avatar. Full list in `FEATURE_STATUS.md`.

## Build
Phone only: read `TERMUX_BUILD.md` (Termux uploads the code to GitHub, GitHub builds the APK).
