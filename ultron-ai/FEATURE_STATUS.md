# FEATURE_STATUS (1.1.0-alpha2)

Nothing below has been compiled or run yet. "Implemented, not tested" means code is written but unverified.

## Implemented, not tested
- Chat: streaming (Gemini native, OpenAI-compatible), stop, regenerate, continue, edit & resend, copy, share, read aloud, temporary chat, timestamps, long-message collapse, code blocks with copy, bold/headings/bullets
- Context trimming (last 30 messages / 16k characters)
- History: save, reload, search (titles + messages), rename, pin, archive, delete, share as text, JSON export/import
- Personality Studio (7 profiles + controls + custom instructions + reset)
- Memory (manual, on/off, view/edit/delete/clear, "save to memory" from a message with confirmation)
- Notes, Tasks, Calculator, Unit converter (offline)
- Weather via Open-Meteo: current, 7-day forecast, sunrise/sunset, max UV, units, saved copy, live/saved label
- Maps/website launcher with confirmation + action history
- Speech input (system recognizer), text-to-speech with speed/pitch
- Text file attachments (up to 3, 100 KB each) with disclosure
- Orb with real states, Lite/Balanced/Enhanced, reduce motion, battery-saver respect
- Themes (5), text size, 12/24h time, Home card toggles, cache clear (never touches history), storage sizes, backup, reset, delete-all
- Online/offline indicator; unsent message kept while offline
- API key encrypted with Android Keystore

## Added in alpha2 (implemented, not tested)
- Web search with source citations: Gemini provider only (Google Search grounding). Needs internet and your Gemini key. Not available for OpenAI-compatible providers.
- Image input (screenshot analysis, model-based OCR): needs a vision-capable model and internet. Images are not stored in history; only a note "[Image attached: name]" is saved, so regenerate after reloading an old chat will not include the picture.
- Animated splash screen, new launcher icon, "Beyond Intelligence." tagline.
- Performance modes named Lite / Standard / Advanced.

## Partially implemented
- Thinking modes: prompt-level only (all providers); no real reasoning controls
- Units: weather units + time format only
- Offline mode: local features work offline; no request queue
- Markdown: no tables, math or syntax highlighting
- Battery & performance: profiles and shortcut to Android settings; no battery measurement

## Requires API credentials
- AI chat (your own Gemini/OpenAI-compatible key)

## Requires Google Cloud configuration
- All Google integrations (not implemented)

## Not implemented
Deep research workflows, research workspace, non-Gemini web search; plugins; Google Workspace; shopping; online image search; Image/Video/Photo studios; PDF/DOCX/XLSX/PPTX reading or creation; on-device OCR (OCR happens inside the AI model instead); notifications and reminders (WorkManager); permission manager screen (the app requests no runtime permissions); news, sports, gaming; Python/Termux helper beyond ordinary chat; Library of files; Explore; personalization feed; end-of-chat suggestions; local AI models; fallback provider; token usage; 3D avatar; custom wallpapers/fonts/orb colors; Bengali font bundling; unit tests and instrumented tests; Android 8.1 and 1 GB device testing.

## Unsupported
- Hidden chain-of-thought access (not offered by this app or described as such)
- Downloading Google Maps tiles
