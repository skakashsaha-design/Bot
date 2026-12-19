# AI provider setup

Open the app: Settings > AI provider.

## Google Gemini (has a free tier, may change)
1. Go to Google AI Studio (aistudio.google.com) and create an API key.
2. In ULTRON: Provider = Google Gemini, tap API key, paste, then **Test connection**.
Model names change over time. If you see "model not found", edit the Model field to a current model name from Google's documentation.

## OpenAI, Groq, OpenRouter, others
Choose the matching preset (or "Custom"). Base URL must be OpenAI-compatible and end before `/chat/completions` (for example `https://api.openai.com/v1`). Paste the key and a valid model name.

## Safety
- The key is encrypted on the phone with the Android Keystore, but it is still used directly by the app. Anyone with root access to your phone could recover it. Use a key you can revoke and set a spending limit.
- Do not share an APK that contains your key. Keys are never inside the APK; you enter them on the phone.
- For a shared/public app you would need your own secure backend. This app does not include one.
