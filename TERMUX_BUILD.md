# From ZIP to installed APK, using only your phone

Building with Gradle directly inside Termux on a 1 GB phone is **not realistic**: the Android build tools need roughly 2 GB of RAM, and Google's aapt2 tool is not available for Termux's ARM environment without unofficial patches. So Termux is used for what it does well: unpack the ZIP and push the code to GitHub. GitHub builds the APK for free.

## One-time setup
1. Install **Termux from F-Droid** (not the old Play Store version).
2. Create a free GitHub account and a **new empty private repository** (for example `ultron-ai`). Do not tick "add README".
3. On GitHub: Settings > Developer settings > Personal access tokens > Fine-grained tokens > Generate. Choose only your repository, permission **Contents: Read and write**. Copy the token.

## Commands (Termux)
```
pkg update -y && pkg upgrade -y
pkg install -y git unzip
termux-setup-storage
```
(Allow the storage permission.) Put `ultron-ai.zip` in your phone's Download folder, then:
```
cd ~
unzip -o /sdcard/Download/ultron-ai.zip
cd ultron-ai
git config --global user.name "Your Name"
git config --global user.email "you@example.com"
git init
git branch -M main
git add .
git commit -m "ULTRON AI alpha 1"
git remote add origin https://github.com/YOUR_USER/ultron-ai.git
git push -u origin main
```
When asked for a password, paste the **token** (nothing shows while pasting; press Enter).

## Get the APK
1. In your browser open the repository > **Actions**. The "Build debug APK" run starts by itself (or tap it > Run workflow).
2. Wait for a green tick (about 4 to 8 minutes the first time).
3. Open the run > **Artifacts** > `ultron-ai-debug-apk` and download. It is a ZIP: extract it with your Files app to get `app-debug.apk`.
4. Tap the APK and allow "Install unknown apps" for your Files/browser app.

## If the run is red
Open the run, open the failed step, scroll to lines starting with `e:` (Kotlin errors). Copy them and send them to Claude. The code could not be compiled where it was written, so a few fixes may be needed.

## Updating later
After new code arrives as a new ZIP: unzip it over the folder, then `git add . && git commit -m "update" && git push`.

## Experimental: building inside Termux (not recommended)
Only for phones with 4 GB+ RAM: `pkg install openjdk-17 gradle`, an Android SDK for ARM and a patched aapt2 are also needed and are not covered here. This path was not tested.
