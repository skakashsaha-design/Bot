# Changelog

## 1.1.0-alpha2
- Identity: new vector launcher icon, animated splash (orb + "ULTRON AI" + "Beyond Intelligence."), tagline on Home and About.
- Web search with citations (Gemini provider only): uses Google Search grounding. Sources returned by Google are appended to the answer with titles and links. If none are returned, the answer says it is not verified.
- Images in chat: attach a jpg/png/webp (screenshot, photo, a page of text). It is shrunk to 1024 px, re-encoded and sent to the model, which can describe it, read its text (OCR by the model) or answer about it. Needs a vision-capable model.
- Performance profiles renamed Lite / Standard / Advanced.
- Version 1.1.0-alpha2 (versionCode 2). Data and settings from alpha1 are untouched (database version still 1).

## 1.0.0-alpha1
First version (see FEATURE_STATUS.md).
