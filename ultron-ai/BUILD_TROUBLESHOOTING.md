# Build troubleshooting

- **Red run, lines starting `e: file:///...`**: Kotlin compile errors. Send those lines to Claude.
- **"SDK location not found"**: not an issue on GitHub; only for local builds.
- **"Could not resolve ..." / network errors in the run**: re-run the workflow (Re-run jobs).
- **"Unsupported class file major version"**: the workflow uses JDK 17; do not change it.
- **Push asks for password repeatedly**: use the token as the password, make sure it has Contents: Read and write on that repository.
- **App installs but crashes at start**: in Android, Settings > Apps > ULTRON AI cannot show logs. Tell Claude what you did and what you saw; a log can be added to the app if needed.
- **"App not installed"**: uninstall any older ULTRON build first (different signing key), then install again.
- **Chat says rate limit / key rejected**: see `API_SETUP.md`.
