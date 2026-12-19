# Architecture

Single-module native Android app, package `com.arko.ultronai`, Kotlin, plain Android Views built in code (no XML layouts), min SDK 27.

Dependencies: only `androidx.core:core-ktx` and `androidx.appcompat:appcompat`. This is deliberate for a 1 GB phone and for build reliability when nothing can be compiled locally. It differs from the preferred stack in the brief:
- SQLite via `SQLiteOpenHelper` instead of Room (no annotation processor to break the build).
- `HttpURLConnection` + SSE parsing instead of Retrofit/OkHttp.
- Threads/`Executor` instead of coroutines.
- Views instead of Compose (smaller, lighter on RAM).
These can be swapped in later behind the same classes.

```
app/src/main/java/com/arko/ultronai/
  UltronApp.kt        Application: prefs, DB, appearance, performance profile, AI config
  MainActivity.kt     Shell: top bar, 5 tabs, back stack, TTS, file/intent helpers
  ai/Ai.kt            Providers, streaming client (Gemini + OpenAI-compatible), errors, cancel
  ai/Personality.kt   Profiles and the real system prompt
  data/Db.kt          SQLite: conversations, messages, memories, notes, tasks, actions
  data/Prefs.kt       Settings
  data/SecureStore.kt Keystore AES-GCM for API keys
  data/Exporter.kt    JSON backup/import (streaming)
  net/                Net status, Open-Meteo weather, Calc, Units
  ui/                 Ui helpers/theme palette, OrbView + OrbBus, Md (small Markdown), Screen/FormScreen
  screens/            Home, Chat, Library (history/notes/tasks/memory), Tools, Settings
```
Data separation: conversation history (tables `conversations`/`messages`), memory (`memories`), and cache (`cacheDir/ultron_cache`) are separate. "Clear cache" only deletes the cache folder.
