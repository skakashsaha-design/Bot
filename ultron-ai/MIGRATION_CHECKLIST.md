# Migration from the previous project (ultron-source.zip)

You asked for a completely new project, so nothing was copied. I inspected the file list and manifest of the old zip only (I did not run it). It was the Atiurin "ultron" Compose test-framework sample with an assistant layer (Home, Ask, Chat, History, Memories, Notes, Tasks, Privacy activities, AI client).

| Existing feature | Old implementation | New implementation | Status | Tests | Final |
|---|---|---|---|---|---|
| Home | AssistantHomeActivity | HomeScreen | Replaced | none | Untested |
| Ask / Chat | AskActivity, ChatActivity, AiClient | ChatScreen + ai/Ai.kt | Replaced | none | Untested |
| History | HistoryActivity | History screen (search, pin, archive, export) | Replaced, expanded | none | Untested |
| Memories | MemoriesActivity | Memory screen (manual, on/off) | Replaced | none | Untested |
| Notes, Tasks | Activities | Notes / Tasks screens | Replaced | none | Untested |
| Privacy | page | Privacy screen | Replaced | none | Untested |
| Settings hub | partial | Settings hub | Replaced | none | Untested |
| Test framework, Compose/iOS/Wasm samples | KMP sample | not carried over | Dropped (not part of an assistant) | n/a | n/a |
| PDF Maker, splash, launcher icon, Google foundation, location | not verified in old zip | splash: plain dark window; icon: new vector; others not built | Not migrated | n/a | Not implemented |
