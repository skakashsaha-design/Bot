# Google integrations

**Not implemented in this alpha.** Gmail, Calendar, Drive, Docs, Sheets, Slides, Contacts, Tasks, YouTube and Photos need Google OAuth 2.0, a Google Cloud project, an Android OAuth client (package `com.arko.ultronai` plus your signing certificate SHA-1) and, for sensitive scopes, Google app verification. None of that exists in the code yet, so no Google screen is shown.

When it is built it will follow: Google Cloud project > enable each API > OAuth consent screen > Android OAuth client > request scopes one service at a time > verify granted scopes > store tokens encrypted.
